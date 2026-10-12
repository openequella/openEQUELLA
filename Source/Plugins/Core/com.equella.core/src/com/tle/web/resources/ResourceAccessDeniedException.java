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

import java.io.Serial;

/**
 * Thrown when {@link AbstractResourcesServlet} rejects a resource request that could escape the
 * plugin root.
 *
 * <p>The message says which check rejected the request, for logs and tests. It is never sent to the
 * client: the servlet answers every rejection with a plain 404, so a rejected request cannot be
 * told apart from one for a resource that does not exist.
 */
final class ResourceAccessDeniedException extends SecurityException {
  @Serial private static final long serialVersionUID = 1L;

  ResourceAccessDeniedException(String message) {
    super(message);
  }

  ResourceAccessDeniedException(String message, Throwable cause) {
    super(message, cause);
  }
}
