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

package com.tle.core.filesystem.staging

import com.google.common.net.HttpHeaders

/** The response header that sandboxes a staging file. A browser then serves the file as if from an
  * origin of its own, with scripts blocked, so a file such as an SVG or HTML page can't act in the
  * session of a user it was sent to.
  */
object StagingFileSandbox {

  /** The name of the header. */
  val HEADER: String = HttpHeaders.CONTENT_SECURITY_POLICY

  /** The header's value: a sandbox that allows nothing. */
  val POLICY: String = "sandbox"
}
