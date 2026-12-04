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

package com.tle.web.viewitem.viewer;

import com.dytech.edge.common.Constants;
import com.dytech.edge.web.WebConstants;
import com.google.common.base.Strings;
import com.tle.beans.item.attachments.UnmodifiableAttachments;
import com.tle.common.i18n.CurrentLocale;
import com.tle.common.usermanagement.user.CurrentUser;
import com.tle.core.guice.Bind;
import com.tle.core.services.user.UserService;
import com.tle.encoding.UrlEncodedString;
import com.tle.web.resources.PluginResourceHelper;
import com.tle.web.resources.ResourcesService;
import com.tle.web.sections.Bookmark;
import com.tle.web.sections.SectionInfo;
import com.tle.web.sections.SectionResult;
import com.tle.web.sections.SectionTree;
import com.tle.web.sections.events.RenderContext;
import com.tle.web.sections.standard.ComponentFactory;
import com.tle.web.sections.standard.model.SimpleBookmark;
import com.tle.web.stream.ContentStreamWriter;
import com.tle.web.viewable.ViewableItem;
import com.tle.web.viewurl.ResourceViewerConfigDialog;
import com.tle.web.viewurl.ViewAuditEntry;
import com.tle.web.viewurl.ViewItemResource;
import com.tle.web.viewurl.ViewItemViewer;
import com.tle.web.viewurl.ViewableResource;
import com.tle.web.viewurl.attachments.AttachmentResourceService;
import java.util.Collection;
import javax.inject.Inject;
import javax.inject.Singleton;

/**
 * A file viewing utility to generate a URL which invokes google's doc viewer to render various mime
 * types of the MS office suite and other proprietary mime types:
 *
 * <ul>
 *   <li>Microsoft Word (.DOC and .DOCX)
 *   <li>Microsoft Excel (.XLS and .XLSX)
 *   <li>Microsoft PowerPoint 2007 / 2010 (.PPTX)
 *   <li>Apple Pages (.PAGES)
 *   <li>Adobe Illustrator (.AI)
 *   <li>Adobe Photoshop (.PSD)
 *   <li>Autodesk AutoCad (.DXF)
 *   <li>Scalable Vector Graphics (.SVG)
 *   <li>PostScript (.EPS, .PS)
 *   <li>TrueType (.TTF)
 *   <li>XML Paper Specification (.XPS)
 *   <li>... and more!
 * </ul>
 *
 * @author larry
 */
@Bind
@Singleton
public class GoogleDocViewer extends FileViewer implements ViewItemViewer {
  /**
   * The string which acts as a link between specified mime types and the GoogleDoc action (in
   * attributes.conf), and also serves as the key for the dialogue title.
   */
  public static final String MIME_ACTION_KEY = "googledocviewer";

  /**
   * There probably wont be any locale-specific alternatives to docs.google.com, but it makes more
   * sense to preserve the URL In a properties file than hard-coded into java. Expected to evaluate
   * to<br>
   * <i>http://docs.google.com/viewer?url=</i>
   */
  private static final String GOOGLE_DOC_URL_KEY = "googledoc.url";

  private static final PluginResourceHelper RESOURCES =
      ResourcesService.getResourceHelper(GoogleDocViewer.class);

  private final UserService userService;
  private final ContentStreamWriter contentStreamWriter;
  private final ComponentFactory componentFactory;
  private final AttachmentResourceService attachmentResourceService;

  @Inject
  public GoogleDocViewer(
      UserService userService,
      ContentStreamWriter contentStreamWriter,
      ComponentFactory componentFactory,
      AttachmentResourceService attachmentResourceService) {
    this.userService = userService;
    this.contentStreamWriter = contentStreamWriter;
    this.componentFactory = componentFactory;
    this.attachmentResourceService = attachmentResourceService;
  }

  @Override
  public String getViewerId() {
    return MIME_ACTION_KEY;
  }

  @Override
  public ResourceViewerConfigDialog createConfigDialog(
      String parentId, SectionTree tree, ResourceViewerConfigDialog defaultDialog) {
    GoogleDocViewerConfigDialog gdvcd =
        componentFactory.createComponent(
            parentId, "dfcd", tree, GoogleDocViewerConfigDialog.class, true);
    gdvcd.setTemplate(dialogTemplate);
    return gdvcd;
  }

  /**
   * Gets the canonical string for the Equella resource. Converts that string to its URL encoded
   * variant, so "http://mumble.com" becomes "http%3A%2F%2Fmumble.com" Prefix with the Google URL
   * and package into a Bookmark we can return.
   */
  @Override
  public Bookmark createStreamUrl(SectionInfo info, ViewableResource resource) {
    // the plain URL for the resource we are sending to Google
    String canonical = resource.createCanonicalUrl().getHref();

    return new SimpleBookmark(getViewerUrl(canonical));
  }

  /**
   * Gets the URL of Google's viewer for a file. Google's servers fetch the file themselves, so its
   * URL carries a login token for the current user.
   *
   * @param fileUrl the absolute URL of the file to view
   * @return the URL of Google's viewer, showing the file
   */
  private String getViewerUrl(String fileUrl) {
    String googleViewerUrl = CurrentLocale.get(RESOURCES.key(GOOGLE_DOC_URL_KEY));
    UrlEncodedString encodedFileUrl = UrlEncodedString.createFromValue(appendLoginToken(fileUrl));

    return googleViewerUrl + encodedFileUrl;
  }

  private String appendLoginToken(String fileUrl) {
    String token =
        userService.getGeneratedToken(Constants.APPLET_SECRET_ID, CurrentUser.getUsername());
    UrlEncodedString encodedToken = UrlEncodedString.createFromValue(token);
    String separator = fileUrl.contains("?") ? "&" : "?";

    return fileUrl + separator + WebConstants.TOKEN_AUTHENTICATION_PARAM + "=" + encodedToken;
  }

  @Override
  public ViewItemViewer getViewer(SectionInfo info, ViewItemResource resource) {
    return this;
  }

  @Override
  public ViewAuditEntry getAuditEntry(SectionInfo info, ViewItemResource resource) {
    return null;
  }

  @Override
  public Collection<String> ensureOnePrivilege() {
    return VIEW_ITEM_AND_VIEW_ATTACHMENTS_PRIV;
  }

  @Override
  public SectionResult view(RenderContext info, ViewItemResource resource) {
    // FIXME: this should render a redirect...
    if (!Strings.isNullOrEmpty(resource.getFilepath())) {
      ViewableItem<?> vitem = resource.getViewableItem();
      ViewableResource viewableResource =
          attachmentResourceService.getViewableResource(
              info,
              vitem,
              new UnmodifiableAttachments(vitem.getItem())
                  .getAttachmentByFilename(resource.getFilepath()));

      info.forwardToUrl(getViewerUrl(viewableResource.createCanonicalUrl().getHref()));
    } else {
      info.setRendered();
      contentStreamWriter.outputStream(
          info.getRequest(),
          info.getResponse(),
          new AttachmentContentStream(resource.getContentStream()));
    }
    return null;
  }

  @Override
  public boolean supports(SectionInfo info, ViewableResource resource) {
    return true;
  }
}
