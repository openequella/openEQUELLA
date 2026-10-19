package com.tle.web.resources;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.tle.core.plugins.PluginService;
import com.tle.web.stream.ContentStream;
import com.tle.web.stream.ContentStreamWriter;
import java.io.File;
import java.io.IOException;
import java.net.URL;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;

public class AbstractResourcesServletTest {

  @TempDir Path tempDir;

  private TestResourcesServlet servlet;
  private PluginService pluginService;
  private ContentStreamWriter contentStreamWriter;
  private HttpServletRequest request;
  private HttpServletResponse response;
  private ClassLoader classLoader;

  private File rootDir;
  private File testFile;

  /** Concrete test implementation of AbstractResourcesServlet for testing. */
  private static class TestResourcesServlet extends AbstractResourcesServlet {
    private final String pluginId;
    private final String rootPath;

    public TestResourcesServlet(
        String pluginId,
        String rootPath,
        PluginService pluginService,
        ContentStreamWriter contentStreamWriter) {
      super(pluginService, contentStreamWriter);
      this.pluginId = pluginId;
      this.rootPath = rootPath;
    }

    @Override
    public String getRootPath() {
      return rootPath;
    }

    @Override
    public String getPluginId(HttpServletRequest request) {
      return pluginId;
    }

    // Expose protected service method for testing
    public void testService(
        HttpServletRequest request,
        HttpServletResponse response,
        String resourcePath,
        String mimeType)
        throws IOException {
      service(request, response, resourcePath, mimeType);
    }
  }

  @BeforeEach
  public void setUp() throws Exception {
    // Create mock dependencies
    pluginService = mock(PluginService.class);
    contentStreamWriter = mock(ContentStreamWriter.class);
    request = mock(HttpServletRequest.class);
    response = mock(HttpServletResponse.class);
    classLoader = mock(ClassLoader.class);

    // Create servlet instance with injected dependencies (no reflection needed)
    servlet = new TestResourcesServlet("test.plugin", "web/", pluginService, contentStreamWriter);

    // Create test directory structure
    rootDir = Files.createDirectories(tempDir.resolve("plugin-root").resolve("web")).toFile();
    testFile = new File(rootDir, "test.txt");
    Files.write(testFile.toPath(), "test content".getBytes());

    // Setup common mock behavior
    when(pluginService.getClassLoader("test.plugin")).thenReturn(classLoader);
    when(classLoader.getResource("web/")).thenReturn(rootDir.toURI().toURL());
    doNothing()
        .when(contentStreamWriter)
        .outputStream(any(), any(), any(ContentStream.class), anyBoolean());
  }

  @Test
  public void testLegitimateResourcePath() throws Exception {
    // Test serving a legitimate file
    servlet.testService(request, response, "test.txt", "text/plain");

    verifyContentStreamWritten();
  }

  @Test
  public void testLegitimateResourcePathWithLeadingSlash() throws Exception {
    // Test serving a file with leading slash (should be normalized)
    servlet.testService(request, response, "/test.txt", "text/plain");

    verifyContentStreamWritten();
  }

  @Test
  public void testSubdirectoryResourcePath() throws Exception {
    // Create subdirectory and file
    File subDir = new File(rootDir, "subdir");
    subDir.mkdir();
    File subFile = new File(subDir, "subtest.txt");
    Files.write(subFile.toPath(), "sub content".getBytes());

    servlet.testService(request, response, "subdir/subtest.txt", "text/plain");

    verifyContentStreamWritten();
  }

  @Test
  public void testBasicPathTraversal() throws Exception {
    // Test basic path traversal attempt with ../
    assertPathTraversalBlocked("../etc/passwd");
  }

  @Test
  public void testPathTraversalWithBackslash() throws Exception {
    // Test path traversal with Windows-style separator
    assertPathTraversalBlocked("..\\etc\\passwd");
  }

  @Test
  public void testPathTraversalInMiddle() throws Exception {
    // Test path traversal in the middle of path
    assertPathTraversalBlocked("subdir/../../../etc/passwd");
  }

  @Test
  public void testPathTraversalWithEncodedDots() throws Exception {
    // This test demonstrates that the string "..%2F..%2Fetc%2Fpasswd" is caught
    // because it contains literal ".." sequences.
    //
    // In a real HTTP request scenario:
    // 1. Client sends: GET /resource/%2e%2e%2fetc%2fpasswd
    // 2. Tomcat decodes: %2e%2e → ..  (URL decoding happens automatically)
    // 3. Servlet receives: "../etc/passwd" (already decoded)
    // 4. validateResourcePath(): Detects ".." and blocks
    //
    // This test passes because even the test string contains ".." literals,
    // simulating what the servlet would receive after HTTP container decoding.
    assertPathTraversalBlocked("..%2F..%2Fetc%2Fpasswd");
  }

  @Test
  public void testMultipleTraversalSequences() throws Exception {
    // Test multiple traversal sequences
    assertPathTraversalBlocked("../../../../../../etc/passwd");
  }

  @Test
  public void testNullResourcePath() {
    // Test null resource path
    assertThrows(
        NullPointerException.class,
        () -> servlet.testService(request, response, null, "text/plain"));
  }

  @Test
  public void testCanonicalPathVerification() throws Exception {
    // Create a file outside root directory
    File outsideDir = Files.createDirectory(tempDir.resolve("outside")).toFile();
    File outsideFile = new File(outsideDir, "evil.txt");
    Files.write(outsideFile.toPath(), "evil content".getBytes());

    // Create symbolic link (if supported by filesystem) that points outside root
    final String evilLinkName = "evil-link";
    Path linkPath = new File(rootDir, evilLinkName).toPath();
    try {
      Files.createSymbolicLink(linkPath, outsideFile.toPath());

      // Attempt to access via symlink - should be caught by canonical path check
      // Note: This test may not work on all filesystems that don't support symlinks
      assertSecurityViolation(
          evilLinkName, AbstractResourcesServlet.CANONICAL_PATH_OUTSIDE_ROOT_MESSAGE);
    } catch (UnsupportedOperationException | IOException e) {
      // Skip test if symlinks not supported
      System.out.println("Skipping symlink test - not supported on this filesystem");
    }
  }

  @Test
  public void testRootPathNotFound() {
    // Test when root path doesn't exist
    when(classLoader.getResource("web/")).thenReturn(null);

    IllegalStateException exception =
        assertThrows(
            IllegalStateException.class,
            () -> servlet.testService(request, response, "test.txt", "text/plain"));

    assertTrue(exception.getMessage().contains("Plugin root path not found"));
  }

  @Test
  public void testNormalSecurityExceptionPropagates() throws Exception {
    // Only the ResourceAccessDeniedException become a 404 - any other SecurityException is a
    // genuine
    // failure and must not be hidden behind one.
    SecurityException normal = new SecurityException("normal");
    when(classLoader.getResource("web/")).thenThrow(normal);

    SecurityException exception =
        assertThrows(
            SecurityException.class,
            () -> servlet.testService(request, response, "test.txt", "text/plain"));

    assertEquals(normal, exception);
    verify(response, never()).sendError(anyInt());
  }

  @Test
  public void testMimeTypePassedThrough() throws Exception {
    servlet.testService(request, response, "test.txt", "application/custom");

    // Capture the ContentStream argument
    ArgumentCaptor<ContentStream> streamCaptor = ArgumentCaptor.forClass(ContentStream.class);
    verify(contentStreamWriter)
        .outputStream(eq(request), eq(response), streamCaptor.capture(), eq(false));

    ContentStream capturedStream = streamCaptor.getValue();
    assertEquals("application/custom", capturedStream.getMimeType());
  }

  @Test
  public void testETagCalculationEnabled() throws Exception {
    servlet.isCalculateETag = true;
    servlet.testService(request, response, "test.txt", "text/plain");

    verify(contentStreamWriter)
        .outputStream(eq(request), eq(response), any(ContentStream.class), eq(true));
  }

  @Test
  public void testFilenameParsedCorrectly() throws Exception {
    servlet.testService(request, response, "path/to/file.jpg", "image/jpeg");

    ArgumentCaptor<ContentStream> streamCaptor = ArgumentCaptor.forClass(ContentStream.class);
    verify(contentStreamWriter)
        .outputStream(eq(request), eq(response), streamCaptor.capture(), eq(false));

    ContentStream capturedStream = streamCaptor.getValue();
    assertEquals("file.jpg", capturedStream.getFilenameWithoutPath());
  }

  @Test
  public void testPathWithDotsInFilename() throws Exception {
    // Create file with dots in name (but not traversal sequence)
    final String dottedFilename = "my.config.file.txt";
    File dottedFile = new File(rootDir, dottedFilename);
    Files.write(dottedFile.toPath(), "config content".getBytes());

    servlet.testService(request, response, dottedFilename, "text/plain");

    verifyContentStreamWritten();
  }

  @Test
  public void testTraversalAtEndOfPath() throws Exception {
    assertPathTraversalBlocked("somepath/..");
  }

  @Test
  public void testTraversalAtBeginningOfPath() throws Exception {
    assertPathTraversalBlocked("../somepath");
  }

  @Test
  public void testLeadingDoubleSlashBlocked() throws Exception {
    // A leading "//" is a network-path reference: URI treats "test.txt" as an authority. Such a
    // path is rejected at input validation rather than normalized, since it can be reinterpreted
    // during URL resolution.
    assertSchemeOverrideBlocked("//test.txt");
  }

  @Test
  public void testEmptyResourcePathResolvesWithinRoot() throws Exception {
    servlet.testService(request, response, "", "text/plain");

    verifyContentStreamWritten();
  }

  @Test
  public void testConsecutiveSlashesInPath() throws Exception {
    // Test path with consecutive slashes in the middle
    // Should be normalized by collapsing multiple slashes
    File subDir = new File(rootDir, "subdir");
    subDir.mkdir();
    File subFile = new File(subDir, "test.txt");
    Files.write(subFile.toPath(), "test content".getBytes());

    servlet.testService(request, response, "subdir//test.txt", "text/plain");

    verifyContentStreamWritten();
  }

  @Test
  public void testURLResourceFallback() throws Exception {
    // Test with a URL that doesn't resolve to a file (stays as URL)
    URL jarUrl = new URL("jar:file:/path/to/plugin.jar!/web/");
    when(classLoader.getResource("web/")).thenReturn(jarUrl);

    // This should work with URLContentStream instead of FileContentStream. JAR resources do not
    // reach canonical path verification, but are still confined beneath the root URL.
    servlet.testService(request, response, "resource.js", "application/javascript");

    verifyContentStreamWritten();
  }

  @Test
  public void testFileSchemeOverrideBlocked() throws Exception {
    // file: would escape to an arbitrary file on disk, e.g. hibernate.properties
    assertSchemeOverrideBlocked("file:/etc/passwd");
  }

  @Test
  public void testJarSchemeOverrideBlocked() throws Exception {
    // jar: would read an entry from an arbitrary JAR on disk
    assertSchemeOverrideBlocked("jar:file:/path/to/other.jar!/secret.properties");
  }

  @Test
  public void testHttpSchemeOverrideBlocked() throws Exception {
    // http: would turn the endpoint into a server-side request forwarder
    assertSchemeOverrideBlocked("http://example.com/payload");
  }

  @Test
  public void testSchemeOverrideBlockedByUrlContainmentCheck() throws Exception {
    // A leading slash hides the scheme from input validation (URI("/file:/x").isAbsolute() is
    // false), so this path reaches buildResourceUrl, where the leading slash is stripped and the
    // path resolves to an absolute file: URL. The URL containment check is the layer that catches
    // it - a defense-in-depth backstop should the input check ever be bypassed.
    String path = "/file:" + createOutsideFile().getAbsolutePath();

    assertSecurityViolation(path, AbstractResourcesServlet.URL_OUTSIDE_ROOT_MESSAGE);
  }

  /** Verifies that the content stream writer was called to output a stream (without ETag). */
  private void verifyContentStreamWritten() {
    verify(contentStreamWriter)
        .outputStream(eq(request), eq(response), any(ContentStream.class), eq(false));
  }

  /**
   * Asserts that the given path is rejected by the check identified by the expected message, and
   * that serving it sends a plain 404 without writing any content or exposing the rejection.
   *
   * @param path the resource path expected to be rejected
   * @param expectedMessage the message of the check expected to reject the path
   */
  private void assertSecurityViolation(String path, String expectedMessage) throws IOException {
    ResourceAccessDeniedException exception =
        assertThrows(
            ResourceAccessDeniedException.class,
            () -> servlet.resolveContentStream(request, path, null));
    assertEquals(expectedMessage, exception.getMessage());

    assertDoesNotThrow(() -> servlet.testService(request, response, path, null));
    verify(response).sendError(HttpServletResponse.SC_NOT_FOUND);
    verifyNoContentStreamWritten();
  }

  /**
   * Asserts that the given path is blocked as a directory traversal attempt.
   *
   * @param maliciousPath the path expected to trigger a SecurityException
   */
  private void assertPathTraversalBlocked(String maliciousPath) throws IOException {
    assertSecurityViolation(maliciousPath, AbstractResourcesServlet.TRAVERSAL_SEQUENCE_MESSAGE);
  }

  /**
   * Asserts that the given absolute URL is rejected at input validation, before the plugin root is
   * resolved. The rejection therefore does not depend on the root being available or on its type.
   *
   * @param absoluteUrl a resource path that is itself an absolute URL
   */
  private void assertSchemeOverrideBlocked(String absoluteUrl) throws IOException {
    assertSecurityViolation(absoluteUrl, AbstractResourcesServlet.PATH_NOT_RELATIVE_MESSAGE);
    // Blocked at input validation - the plugin root is never resolved
    verify(pluginService, never()).getClassLoader(anyString());
  }

  /** Verifies that no content stream was written to the response. */
  private void verifyNoContentStreamWritten() {
    verify(contentStreamWriter, never()).outputStream(any(), any(), any(), anyBoolean());
  }

  /** Creates a file outside the plugin root, standing in for a sensitive file on the server. */
  private File createOutsideFile() throws IOException {
    File outsideDir = Files.createDirectories(tempDir.resolve("outside")).toFile();
    File outsideFile = new File(outsideDir, "hibernate.properties");
    Files.write(outsideFile.toPath(), "secret content".getBytes());
    return outsideFile;
  }
}
