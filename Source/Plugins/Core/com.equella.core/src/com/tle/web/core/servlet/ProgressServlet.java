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

package com.tle.web.core.servlet;

import com.tle.common.Check;
import com.tle.common.beans.progress.ProgressCallback;
import com.tle.core.guice.Bind;
import com.tle.core.services.user.UserSessionService;
import java.io.IOException;
import javax.inject.Inject;
import javax.inject.Singleton;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import net.sf.json.JSONSerializer;
import org.apache.commons.fileupload2.core.ProgressListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Reports, as JSON, the progress of a long-running task that a section has registered under an id
 * with {@link #addCallback}. Polled by the legacy UI's progress bars.
 */
@Bind
@Singleton
public class ProgressServlet extends HttpServlet {
  private static final String KEY_PREFIX = "progress";

  /** Error message the client ({@code upload.js}) matches to recognise an unknown progress id. */
  private static final String PROGRESS_ID_NOT_FOUND = "PROGRESSID_NOT_FOUND";

  private static final Logger LOGGER = LoggerFactory.getLogger(ProgressServlet.class);

  @Inject private UserSessionService sessionService;

  public void addCallback(String id, ProgressCallback callback) {
    // TODO: Callback needs to be immutable
    sessionService.setAttribute(getKey(id), callback);
  }

  public void addListener(String id, ProgressListener listener) {
    sessionService.setAttribute(getKey(id), listener);
  }

  @Override
  protected void service(HttpServletRequest request, HttpServletResponse resp) throws IOException {
    final ProgressCallback callback = findCallback(getKey(request.getParameter("id")));

    resp.setHeader("Cache-Control", "no-cache, no-store");
    resp.setContentType("application/json");
    resp.getWriter().write(JSONSerializer.toJSON(callback.getResponse()).toString());
  }

  /**
   * FIXME: the progress bar can request the callback before it has been added to the session, but
   * it will also keep requesting it forever when the session is lost, and the two cannot be told
   * apart.
   */
  private ProgressCallback findCallback(String key) {
    try {
      final ProgressCallback callback = sessionService.getAttribute(key);
      return callback != null ? callback : finishedWithError(PROGRESS_ID_NOT_FOUND);
    } catch (final Exception e) {
      LOGGER.error("ProgressServlet Error", e);
      return finishedWithError(e.getMessage());
    }
  }

  private static ProgressCallback finishedWithError(String errorMessage) {
    return new ProgressCallback() {
      private static final long serialVersionUID = 1L;

      @Override
      public ProgressResponse getResponse() {
        return new ProgressResponse() {
          @Override
          public String getErrorMessage() {
            return errorMessage;
          }

          @Override
          public boolean isFinished() {
            return true;
          }
        };
      }

      @Override
      public boolean isFinished() {
        return true;
      }

      @Override
      public void setFinished() {
        // Already finished
      }
    };
  }

  private String getKey(String id) {
    return Check.isEmpty(id) ? KEY_PREFIX : KEY_PREFIX + '_' + id;
  }
}
