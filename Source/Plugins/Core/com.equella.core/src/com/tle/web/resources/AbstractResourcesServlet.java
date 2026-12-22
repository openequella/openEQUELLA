/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0, (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.tle.web.resources;

import com.tle.common.PathUtils;
import com.tle.core.plugins.PluginService;
import com.tle.web.stream.ContentStream;
import com.tle.web.stream.ContentStreamWriter;
import com.tle.web.stream.FileContentStream;
import com.tle.web.stream.URLContentStream;
import java.io.File;
import java.io.IOException;
import java.io.Serial;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;
import javax.inject.Inject;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.java.plugin.util.IoUtil;
import org.jspecify.annotations.NonNull;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Abstract servlet for serving plugin resources with path traversal protection.
 *
 * <p>This servlet provides a secure base for serving static resources from plugin directories.
 * Multiple layers of security validation prevent directory traversal attacks:
 *
 * <ul>
 *   <li>Early input validation rejects paths containing ".." sequences
 *   <li>URL verification ensures the resolved URL remains beneath the plugin root URL, so an
 *       absolute URL cannot replace the root
 *   <li>Canonical path verification ensures resolved files remain within the plugin root directory
 *   <li>Security events are logged for audit purposes
 * </ul>
 *
 * <p>A rejected request receives a plain 404, the same response as a resource that does not exist,
 * so the response does not reveal that a check caught the request, or which one did.
 *
 * <p><b>Subclass Requirements:</b>
 *
 * <ul>
 *   <li>{@link #getRootPath()} must return a path relative to the plugin root (e.g., "web/")
 *   <li>{@link #getPluginId(HttpServletRequest)} must return the plugin ID for resource resolution
 * </ul>
 *
 * <p><b>Thread Safety:</b> This servlet is thread-safe. Subclasses must ensure their
 * implementations of abstract methods are also thread-safe.
 *
 * @see #service(HttpServletRequest, HttpServletResponse, String, String)
 */
public abstract class AbstractResourcesServlet extends HttpServlet {
  @Serial private static final long serialVersionUID = 1L;
  private static final Logger LOGGER = LoggerFactory.getLogger(AbstractResourcesServlet.class);

  /** Parent directory traversal sequence used in path traversal attacks. */
  private static final String PARENT_DIR_SEQUENCE = "..";

  // Rejection messages, one per check, so it is clear which check rejected a request. They are
  // never sent to the client, which only sees a 404. Those asserted on by tests are
  // package-private.
  static final String TRAVERSAL_SEQUENCE_MESSAGE =
      accessDeniedMessage("resource path contains directory traversal sequences");

  private static final String INVALID_PATH_MESSAGE = accessDeniedMessage("invalid resource path");

  static final String PATH_NOT_RELATIVE_MESSAGE =
      accessDeniedMessage("resource path must be relative");

  static final String URL_OUTSIDE_ROOT_MESSAGE =
      accessDeniedMessage("resource URL resolves outside plugin root");

  private static final String ROOT_NOT_DIRECTORY_MESSAGE =
      accessDeniedMessage("file resource requested but plugin root is not a directory");

  static final String CANONICAL_PATH_OUTSIDE_ROOT_MESSAGE =
      accessDeniedMessage("canonical path resolves outside plugin root directory");

  /**
   * Flag to determine if ETag should be calculated for the resource. Subclasses can set this to
   * true if needed. Keep in mind there is an overhead to calculating ETags, especially for large
   * files, so it should only be enabled when necessary.
   */
  protected boolean isCalculateETag = false;

  @Inject private PluginService pluginService;
  @Inject private ContentStreamWriter contentStreamWriter;

  /**
   * Package-private constructor for testing purposes.
   *
   * <p>Allows tests to inject mock dependencies without using reflection. Production code should
   * use the default constructor with {@code @Inject} annotations for dependency injection via
   * Guice.
   *
   * @param pluginService the plugin service for resolving plugin resources
   * @param contentStreamWriter the writer for streaming content to HTTP responses
   */
  AbstractResourcesServlet(PluginService pluginService, ContentStreamWriter contentStreamWriter) {
    this.pluginService = pluginService;
    this.contentStreamWriter = contentStreamWriter;
  }

  /** Default constructor for Guice dependency injection. */
  protected AbstractResourcesServlet() {
    // Dependencies injected via @Inject annotations
  }

  /**
   * Serves a plugin resource file with comprehensive security validation.
   *
   * <p>This method performs multiple security checks to prevent path traversal attacks:
   *
   * <ol>
   *   <li>Validates the input path does not contain directory traversal sequences
   *   <li>Constructs the resource URL from the plugin's root path
   *   <li>Verifies the canonical path of the resolved file remains within the root directory
   * </ol>
   *
   * <p>If any check rejects the request, a 404 is sent instead of the resource. The check that
   * rejected it has already logged the details.
   *
   * @param request the HTTP request
   * @param response the HTTP response
   * @param resourcePath relative path from plugin root, must not contain ".." sequences
   * @param mimeType MIME type for the resource, may be null for auto-detection
   * @throws IOException if resource cannot be read or streamed
   */
  protected void service(
      HttpServletRequest request,
      HttpServletResponse response,
      String resourcePath,
      String mimeType)
      throws IOException {
    final ContentStream stream;
    try {
      stream = resolveContentStream(request, resourcePath, mimeType);
    } catch (ResourceAccessDeniedException e) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND);
      return;
    }

    contentStreamWriter.outputStream(request, response, stream, isCalculateETag);
  }

  /**
   * Validates the resource path and resolves it to a content stream beneath the plugin root.
   *
   * @param request the HTTP request for plugin ID resolution
   * @param resourcePath relative path from plugin root, must not contain ".." sequences
   * @param mimeType MIME type for the resource, may be null for auto-detection
   * @return the content stream for the resource
   * @throws IOException if the resource URL cannot be constructed
   * @throws ResourceAccessDeniedException if path contains traversal sequences or resolves outside
   *     root directory
   */
  ContentStream resolveContentStream(
      HttpServletRequest request, String resourcePath, String mimeType) throws IOException {
    Objects.requireNonNull(resourcePath, "resourcePath cannot be null");

    // Early validation: reject traversal sequences and absolute URLs before any processing
    validateResourcePath(resourcePath);

    final String filename = PathUtils.getFilenameFromFilepath(resourcePath);
    final String normalizedPath = normalizeLeadingSlash(resourcePath);

    final URL resourceUrl = buildResourceUrl(request, normalizedPath);

    // Use Optional to functionally handle file vs URL resources
    return Optional.ofNullable(IoUtil.url2file(resourceUrl))
        .map(file -> createAndValidateFileContentStream(file, request, mimeType, filename))
        .orElseGet(() -> createURLContentStream(resourceUrl, filename, mimeType));
  }

  /**
   * Creates a file content stream for resources that resolve to files.
   *
   * <p>Performs canonical path verification to ensure the file is within the plugin root directory.
   *
   * @param file the resolved file for the resource
   * @param request the HTTP request for plugin ID resolution
   * @param mimeType the MIME type, may be null
   * @param filename the filename for content disposition
   * @return File content stream for the resource
   * @throws ResourceAccessDeniedException if file path is outside root directory
   */
  private ContentStream createAndValidateFileContentStream(
      File file, HttpServletRequest request, String mimeType, String filename) {
    // Canonical path verification for file resources
    verifyCanonicalPath(request, file);
    return new FileContentStream(file, filename, mimeType);
  }

  /**
   * Validates the raw resource path.
   *
   * <p>Two checks are applied:
   *
   * <ol>
   *   <li>{@link #rejectParentDirSequence} - rejects directory traversal sequences ("..")
   *   <li>{@link #rejectAbsoluteUrl} - rejects paths that are themselves absolute URLs
   * </ol>
   *
   * @param resourcePath the path to validate (already URL-decoded by the HTTP container)
   * @throws ResourceAccessDeniedException if the path contains ".." sequences or is an absolute URL
   */
  private void validateResourcePath(String resourcePath) {
    rejectParentDirSequence(resourcePath);
    rejectAbsoluteUrl(resourcePath);
  }

  /**
   * Rejects a resource path that contains a directory traversal sequence ("..").
   *
   * <p><b>URL Encoding Defense:</b> This string-based check is effective against URL-encoded
   * attacks (e.g., {@code %2e%2e%2f}) because the HTTP container (Tomcat) automatically decodes
   * URL-encoded paths <em>before</em> they reach the servlet. By the time this method executes,
   * {@code %2e%2e} has already been decoded to {@code ..}, so the string check catches it.
   *
   * <p><b>Defense-in-Depth:</b> Even if this check were bypassed, the canonical path verification
   * in {@link #verifyCanonicalPath} provides a second layer of defense by comparing resolved file
   * paths.
   *
   * @param resourcePath the path to validate (already URL-decoded by the HTTP container)
   * @throws ResourceAccessDeniedException if path contains ".." sequences
   */
  private void rejectParentDirSequence(String resourcePath) {
    if (resourcePath.contains(PARENT_DIR_SEQUENCE)) {
      String sanitizedPath = getSanitizedPath(resourcePath);
      LOGGER.warn("Path traversal attempt detected in resource path: {}", sanitizedPath);
      throw new ResourceAccessDeniedException(TRAVERSAL_SEQUENCE_MESSAGE);
    }
  }

  private static @NonNull String getSanitizedPath(String resourcePath) {
    return resourcePath.replace(PARENT_DIR_SEQUENCE, "[REDACTED]");
  }

  /**
   * Builds the message for a rejected request, giving every rejection the same "Access denied: "
   * prefix.
   *
   * @param reason why the request was rejected
   * @return the access denied message
   */
  private static String accessDeniedMessage(String reason) {
    return "Access denied: " + reason;
  }

  /**
   * Rejects resource paths that can override the plugin root URL.
   *
   * <p>A resource path must be relative so that it resolves beneath the plugin root. Paths that
   * specify their own scheme (for example {@code file:/etc/passwd} or {@code
   * jar:file:/other.jar!/entry}) can cause URL resolution to ignore the plugin root. Network-path
   * references with their own authority (for example {@code //host/path}) are rejected for the same
   * reason.
   *
   * @param resourcePath the path to validate
   * @throws ResourceAccessDeniedException if the path specifies its own scheme or authority, or is
   *     not a valid URI
   */
  private void rejectAbsoluteUrl(String resourcePath) {
    final URI uri;
    String sanitizedPath = getSanitizedPath(resourcePath);

    try {
      uri = new URI(resourcePath);
    } catch (URISyntaxException e) {
      LOGGER.warn("Invalid resource path rejected: {}", sanitizedPath);
      throw new ResourceAccessDeniedException(INVALID_PATH_MESSAGE, e);
    }

    if (uri.isAbsolute() || uri.getAuthority() != null) {
      LOGGER.warn("Absolute URL rejected in resource path: {}", sanitizedPath);
      throw new ResourceAccessDeniedException(PATH_NOT_RELATIVE_MESSAGE);
    }
  }

  /**
   * Normalizes the resource path by removing leading slashes and collapsing multiple consecutive
   * slashes.
   *
   * <p>This prevents issues with paths like "//test.txt" which can be interpreted as
   * protocol-relative URLs by the URL constructor.
   *
   * @param resourcePath the path to normalize
   * @return normalized path without leading slash and with consecutive slashes collapsed
   */
  private String normalizeLeadingSlash(String resourcePath) {
    return resourcePath
        .replaceFirst("^/+", "") // Remove all leading slashes
        .replaceAll("/+", "/"); // Collapse consecutive slashes to single slash
  }

  /**
   * Retrieves the root URL for the plugin's resource directory.
   *
   * @param request the HTTP request for plugin ID resolution
   * @return Optional containing the root URL if it exists, empty otherwise
   */
  private Optional<URL> getRootUrl(HttpServletRequest request) {
    ClassLoader classLoader = pluginService.getClassLoader(getPluginId(request));
    return Optional.ofNullable(classLoader.getResource(getRootPath()));
  }

  /**
   * Builds the resource URL from the plugin's root path and resource path.
   *
   * @param request the HTTP request for plugin ID resolution
   * @param resourcePath the normalized resource path
   * @return URL pointing to the resource
   * @throws IOException if URL construction fails
   * @throws ResourceAccessDeniedException if the resolved URL is not beneath the plugin root
   */
  private URL buildResourceUrl(HttpServletRequest request, String resourcePath) throws IOException {
    URL rootUrl =
        getRootUrl(request)
            .orElseThrow(
                () -> new IllegalStateException("Plugin root path not found: " + getRootPath()));
    URL resourceUrl = new URL(rootUrl, resourcePath);
    verifyWithinRootUrl(rootUrl, resourceUrl);
    return resourceUrl;
  }

  /**
   * Verifies that the resolved resource URL is beneath the plugin's root URL.
   *
   * <p>{@code new URL(rootUrl, resourcePath)} discards {@code rootUrl} entirely when the resource
   * path is itself an absolute URL, such as {@code file:/etc/passwd} or {@code
   * jar:file:/other.jar!/entry}. A request like {@code /p/r/<version>/<plugin>//file:/etc/passwd}
   * delivers exactly such a path. Comparing the resolved URL with the root catches this for every
   * kind of root, including a root inside a JAR, where {@link #verifyCanonicalPath} has no
   * directory to compare against.
   *
   * <p>Both URLs are normalized before comparison so that any residual {@code .} or {@code ..}
   * segments are resolved rather than compared literally, and the comparison does not rely on the
   * earlier {@code ..} rejection holding.
   *
   * <p><b>Prefix matching semantics:</b> containment is a string prefix test, so the root must end
   * with a slash for it to be a directory boundary. Without it, root {@code file:/plugins/web}
   * would also match the sibling {@code file:/plugins/web-evil}. The root always ends with a slash
   * here (it comes from {@code getRootPath()} values such as "web/", and {@code new URL(root,
   * path)} only resolves correctly when it does), but {@link #ensureTrailingSlash} enforces it so
   * the check does not depend on that invariant holding elsewhere.
   *
   * @param rootUrl the plugin's root URL
   * @param resourceUrl the resolved resource URL
   * @throws ResourceAccessDeniedException if the resolved URL is not beneath the root URL
   */
  private void verifyWithinRootUrl(URL rootUrl, URL resourceUrl) {
    final String normalizedRoot = ensureTrailingSlash(normalizeUrl(rootUrl));
    final String normalizedResource = normalizeUrl(resourceUrl);
    if (!normalizedResource.startsWith(normalizedRoot)) {
      LOGGER.warn(
          "Resource URL traversal attempt detected: {} is outside root {}",
          getSanitizedPath(normalizedResource),
          normalizedRoot);
      throw new ResourceAccessDeniedException(URL_OUTSIDE_ROOT_MESSAGE);
    }
  }

  /** Appends a trailing slash if the given URL string does not already end with one. */
  private String ensureTrailingSlash(String url) {
    return url.endsWith("/") ? url : url + "/";
  }

  /**
   * Returns a normalized string form of a URL for prefix comparison, resolving {@code .} and {@code
   * ..} segments where possible. Falls back to the raw external form if the URL cannot be parsed as
   * a URI.
   *
   * @param url the URL to normalize
   * @return the normalized external form
   */
  private String normalizeUrl(URL url) {
    try {
      return new URI(url.toExternalForm()).normalize().toString();
    } catch (URISyntaxException e) {
      LOGGER.warn(
          "URL normalization failed, using raw form: {}",
          getSanitizedPath(url.toExternalForm()),
          e);
      return url.toExternalForm();
    }
  }

  /**
   * Verifies that the canonical path of the resolved file is within the plugin root directory.
   *
   * <p>This is the final security check to prevent path traversal attacks that may bypass earlier
   * validations through URL encoding, normalization, or other techniques.
   *
   * <p><b>Fail Closed:</b> If the root is not a directory (e.g., the plugin is packaged as a JAR),
   * the request is rejected. A file-based resource can only sit inside a directory root, so a file
   * resolved from any other kind of root is necessarily outside it. Legitimate resources in a JAR
   * resolve to {@code jar:} URLs and are served as URL streams, so they never reach this check.
   *
   * @param request the HTTP request for plugin ID resolution
   * @param file the resolved file to verify
   * @throws RuntimeException wrapping IOException if canonical paths cannot be resolved
   * @throws ResourceAccessDeniedException if file path is outside root directory, or the root is
   *     not a directory
   */
  private void verifyCanonicalPath(HttpServletRequest request, File file) {
    try {
      final Path canonicalFilePath = file.getCanonicalFile().toPath();

      final File rootFile =
          getRootFile(request)
              .orElseThrow(
                  () -> {
                    LOGGER.warn(
                        "File-based resource {} rejected: plugin root is not a directory",
                        getSanitizedPath(canonicalFilePath.toString()));
                    return new ResourceAccessDeniedException(ROOT_NOT_DIRECTORY_MESSAGE);
                  });
      checkPathWithinRoot(canonicalFilePath, rootFile);
    } catch (IOException e) {
      throw new RuntimeException("Failed to verify canonical path", e);
    }
  }

  /**
   * Retrieves the root directory file for the plugin.
   *
   * @param request the HTTP request for plugin ID resolution
   * @return Optional containing the root file if it exists, empty otherwise
   */
  private Optional<File> getRootFile(HttpServletRequest request) {
    return getRootUrl(request).flatMap(url -> Optional.ofNullable(IoUtil.url2file(url)));
  }

  /**
   * Checks that the canonical file path is within the canonical root path.
   *
   * @param canonicalFilePath the canonical path of the file to verify
   * @param rootFile the root directory file
   * @throws RuntimeException wrapping IOException if canonical root path cannot be resolved
   * @throws ResourceAccessDeniedException if file path is outside root directory
   */
  private void checkPathWithinRoot(Path canonicalFilePath, File rootFile) {
    try {
      Path canonicalRootPath = rootFile.getCanonicalFile().toPath();

      if (!canonicalFilePath.startsWith(canonicalRootPath)) {
        String sanitizedPath = getSanitizedPath(canonicalFilePath.toString());
        LOGGER.warn(
            "Canonical path traversal attempt detected: file path {} is outside root directory",
            sanitizedPath);
        throw new ResourceAccessDeniedException(CANONICAL_PATH_OUTSIDE_ROOT_MESSAGE);
      }
    } catch (IOException e) {
      throw new RuntimeException("Failed to resolve canonical root path", e);
    }
  }

  /**
   * Creates a URL content stream for resources that don't resolve to files.
   *
   * @param resourceUrl the resource URL
   * @param filename the filename for content disposition
   * @param mimeType the MIME type, may be null
   * @return URL content stream for the resource
   */
  private URLContentStream createURLContentStream(
      URL resourceUrl, String filename, String mimeType) {
    try {
      return new URLContentStream(resourceUrl, filename, mimeType);
    } catch (IOException e) {
      throw new RuntimeException("Failed to create URL content stream", e);
    }
  }

  /**
   * Returns the root path within the plugin for serving resources.
   *
   * <p>This path is relative to the plugin root directory (e.g., "web/", "icons/"). It defines the
   * base directory from which resources can be served.
   *
   * <p><b>Implementation Note:</b> Must be thread-safe.
   *
   * @return root path relative to plugin directory
   */
  public abstract String getRootPath();

  /**
   * Returns the plugin ID for the given request.
   *
   * <p>This method determines which plugin's resources should be served. Implementations may
   * extract the plugin ID from the request path, parameters, or use a fixed plugin ID.
   *
   * <p><b>Implementation Note:</b> Must be thread-safe.
   *
   * @param request the HTTP request
   * @return plugin ID for resource resolution
   */
  public abstract String getPluginId(HttpServletRequest request);
}
