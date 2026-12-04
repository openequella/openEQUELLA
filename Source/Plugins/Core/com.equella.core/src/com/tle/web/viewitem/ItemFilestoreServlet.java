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

package com.tle.web.viewitem;

import com.google.common.net.HttpHeaders;
import com.tle.beans.item.ItemId;
import com.tle.beans.item.ItemKey;
import com.tle.beans.item.ItemTaskId;
import com.tle.beans.item.attachments.Attachment;
import com.tle.beans.item.attachments.IAttachment;
import com.tle.beans.item.attachments.UnmodifiableAttachments;
import com.tle.common.beans.exception.NotFoundException;
import com.tle.common.collection.AttachmentConfigConstants;
import com.tle.common.filesystem.handle.FileHandle;
import com.tle.common.filesystem.handle.StagingFile;
import com.tle.common.security.SecurityConstants;
import com.tle.common.usermanagement.user.CurrentUser;
import com.tle.core.filesystem.staging.StagingFileRef;
import com.tle.core.filesystem.staging.StagingFileUrl;
import com.tle.core.filesystem.staging.service.AuthorisedStagingFile;
import com.tle.core.filesystem.staging.service.StagingAccessService;
import com.tle.core.filesystem.staging.token.StagingFileToken;
import com.tle.core.guice.Bind;
import com.tle.core.item.service.ItemFileService;
import com.tle.core.item.service.ItemService;
import com.tle.core.mimetypes.MimeTypeService;
import com.tle.core.services.FileSystemService;
import com.tle.exceptions.AccessDeniedException;
import com.tle.web.login.LogonSection;
import com.tle.web.resources.PluginResourceHelper;
import com.tle.web.resources.ResourcesService;
import com.tle.web.sections.SectionsController;
import com.tle.web.stream.ContentStreamWriter;
import com.tle.web.stream.WrappedContentStream;
import com.tle.web.viewitem.service.FileFilterService;
import com.tle.web.viewurl.ViewAuditEntry;
import java.io.IOException;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

@Bind
@Singleton
public class ItemFilestoreServlet extends HttpServlet {
  private static final long serialVersionUID = 1L;

  /**
   * The Content-Security-Policy that serves a file as if from an origin of its own, with scripts
   * blocked.
   */
  private static final String SANDBOX = "sandbox";

  @Inject private FileSystemService fileSystemService;
  @Inject private ItemFileService itemFileService;
  @Inject private MimeTypeService mimeService;
  @Inject private ViewItemAuditor auditor;
  @Inject private ItemService itemService;
  @Inject private SectionsController controller;
  @Inject private ContentStreamWriter contentStreamWriter;
  @Inject private FileFilterService fileFilterService;
  @Inject private StagingAccessService stagingAccessService;

  private static PluginResourceHelper urlHelper =
      ResourcesService.getResourceHelper(ItemFilestoreServlet.class);

  @Override
  protected void doGet(HttpServletRequest request, HttpServletResponse response)
      throws ServletException, IOException {
    String path = request.getPathInfo();
    int firstPath = path.indexOf('/', 1);
    String uuid = path.substring(1, firstPath);
    int secondPath = path.indexOf('/', firstPath + 1);
    String version = path.substring(firstPath + 1, secondPath);
    path = path.substring(secondPath + 1);

    FileHandle fileHandle;
    ItemKey itemId = null;
    try {
      Attachment attachment = null;

      if (StagingFileUrl.isStagingVersion(version)) {
        fileHandle = getStagingArea(request, new StagingFileRef(uuid, path));
        sandboxSignedStagingFile(request, response);
      } else {
        itemId = ItemTaskId.parse(uuid + '/' + version);
        attachment = getRequestedAttachment(itemId, path);
        fileHandle = getItemFile(itemId, attachment);
      }
      String mimeType = mimeService.getMimeTypeForFilename(path);
      InitialFilestoreStream contentStream =
          new InitialFilestoreStream(itemId, fileHandle, path, mimeType);

      if (!contentStream.exists()) {
        response.sendError(404);
        return;
      }
      FilestoreContentStream filteredStream = contentStream;
      List<FilestoreContentFilter> filterList = fileFilterService.getFilters();
      for (FilestoreContentFilter filter : filterList) {
        filteredStream = filter.filter(filteredStream, request, response);
        if (filteredStream == null) {
          return;
        }
      }
      if (itemId != null) {
        auditor.audit(request, new ViewAuditEntry("file:" + mimeType, path), itemId, attachment);
      }
      contentStreamWriter.outputStream(request, response, filteredStream);
    } catch (AccessDeniedException ade) {
      if (CurrentUser.isGuest()) {
        LogonSection.forwardToLogon(
            controller,
            request,
            response,
            "file" + request.getPathInfo(),
            LogonSection.STANDARD_LOGON_PATH);
      } else {
        response.sendError(403);
      }
    } catch (NotFoundException notFound) {
      response.sendError(HttpServletResponse.SC_NOT_FOUND);
    }
  }

  /**
   * Gets the staging area holding the requested file, if the request may read it. A request
   * carrying a staging token may read only the file the token was signed for, which is always the
   * requested file. A request without a token may read it only from the session that owns the
   * staging area.
   *
   * @param request the request for the file
   * @param requested the staging file identified by the request's URL
   * @return the staging area holding the file
   * @throws NotFoundException if the request's token does not grant access to the file, or if it
   *     has no token and its session does not own the staging area
   */
  private StagingFile getStagingArea(HttpServletRequest request, StagingFileRef requested) {
    return getStagingToken(request)
        .map(encodedToken -> stagingAccessService.getStagingFileWithToken(requested, encodedToken))
        .map(AuthorisedStagingFile::area)
        .orElseGet(() -> stagingAccessService.getOwnedStagingArea(requested.stagingUuid()));
  }

  /**
   * Sandboxes a staging file served to a request carrying a staging token. Its signed URL works for
   * anyone holding it, so it could be sent to another user. Sandboxed, a file such as an SVG or
   * HTML page can't run a script in that user's session.
   *
   * @param request the request for the file, already granted access to it
   * @param response the response the file will be written to
   */
  private void sandboxSignedStagingFile(HttpServletRequest request, HttpServletResponse response) {
    getStagingToken(request)
        .ifPresent(_token -> response.setHeader(HttpHeaders.CONTENT_SECURITY_POLICY, SANDBOX));
  }

  private Optional<String> getStagingToken(HttpServletRequest request) {
    return Optional.ofNullable(request.getParameter(StagingFileToken.PARAMETER()));
  }

  /**
   * Gets the attachment a request for an item file is for, which for a gallery preview is the
   * attachment it previews.
   *
   * @param itemId the item the file belongs to
   * @param path the path of the requested file within the item
   * @return the attachment, or null if the file is not an attachment
   */
  private Attachment getRequestedAttachment(ItemKey itemId, String path) {
    if (path.contains(FileSystemService.GALLERY_PREVIEW_EXTENSION)) {
      String sourcePath = path.replace(FileSystemService.GALLERY_PREVIEW_EXTENSION, "");
      sourcePath = sourcePath.replace(FileSystemService.THUMBS_FOLDER + "/", "");
      return ((Attachment) getAttachmentWithDifferentPriv(itemId, sourcePath));
    } else {
      return ((Attachment) getAttachmentWithDifferentPriv(itemId, path));
    }
  }

  /**
   * Gets the file store of an item, if the current user may view the requested attachment.
   *
   * @param itemId the item the file belongs to
   * @param attachment the attachment requested, or null if the file is not an attachment
   * @return the item's file store
   * @throws AccessDeniedException if the user may not view the item or its attachments, or the
   *     attachment is restricted and the user may not view restricted attachments
   */
  private FileHandle getItemFile(ItemKey itemId, Attachment attachment) {
    FileHandle fileHandle = itemFileService.getItemFile(ItemId.fromKey(itemId), null);
    Set<String> privs = itemService.getCachedPrivileges(itemId);
    if (privs == null) {
      privs = itemService.getItemPrivsFast(itemId);
    }
    if (privs == null
        || (!privs.contains(SecurityConstants.VIEW_ITEM)
            && !privs.contains(AttachmentConfigConstants.VIEW_ATTACHMENTS))) {
      String privileges =
          SecurityConstants.VIEW_ITEM + ", " + AttachmentConfigConstants.VIEW_ATTACHMENTS;
      throw new AccessDeniedException(
          urlHelper.getString("viewitem.missingprivileges", privileges));
    }
    // check restricted attachments (FIXME: needs to cache this,
    // probably by invoking something on item service much like
    // getCachedPrivileges)
    if (!privs.contains(AttachmentConfigConstants.VIEW_RESTRICTED_ATTACHMENTS)) {
      if (attachment != null && attachment.isRestricted()) {
        throw new AccessDeniedException(
            urlHelper.getString(
                "viewitem.missingprivileges",
                AttachmentConfigConstants.VIEW_RESTRICTED_ATTACHMENTS));
      }
    }
    return fileHandle;
  }

  private IAttachment getAttachmentWithDifferentPriv(ItemKey itemId, String path) {
    try {
      return new UnmodifiableAttachments(itemService.get(itemId).getAttachments())
          .getAttachmentByFilename(path);
    } catch (Exception e) {
      return new UnmodifiableAttachments(
              itemService.getItemWithViewAttachmentPriv(itemId).getAttachments())
          .getAttachmentByFilename(path);
    }
  }

  public class InitialFilestoreStream extends WrappedContentStream
      implements FilestoreContentStream {
    private final ItemKey itemId;
    private final FileHandle handle;
    private final String filepath;

    public InitialFilestoreStream(
        ItemKey itemId, FileHandle fileHandle, String path, String mimeType) {
      super(fileSystemService.getContentStream(fileHandle, path, mimeType));
      this.handle = fileHandle;
      this.filepath = path;
      this.itemId = itemId;
    }

    @Override
    public boolean useDefaultCacheControl() {
      return true;
    }

    @Override
    public String getFileDirectoryPath() {
      String path = getFilepath();
      int ind = path.lastIndexOf('/');
      if (ind == -1) {
        return "";
      }
      return path.substring(0, ind);
    }

    @Override
    public FileHandle getFileHandle() {
      return handle;
    }

    @Override
    public String getFilepath() {
      return filepath;
    }

    @Override
    public ItemKey getItemId() {
      return itemId;
    }
  }
}
