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

import com.tle.core.filesystem.FilestoreUrl
import com.tle.core.filesystem.FilestoreUrl.{FILE_SERVLET, THUMBNAIL_SERVLET}
import com.tle.core.services.FileSystemService
import com.tle.core.filesystem.staging.token.StagingFileToken

/** Builds and recognises the URLs that serve staging files. */
object StagingFileUrl {

  /** What stands in place of an item version in the URL of a staging file. */
  private val STAGING_VERSION = "$"

  /** Checks whether a URL's version segment marks a staging file rather than an item version.
    *
    * @param version
    *   the segment of a file or thumbnail URL that follows the UUID
    * @return
    *   whether the UUID is a staging area's
    */
  def isStagingVersion(version: String): Boolean = version == STAGING_VERSION

  /** Gets the URL of a staging file.
    *
    * @param file
    *   the staging file
    * @return
    *   the URL, relative to the institution URL
    */
  def getPath(file: StagingFileRef): String = getServletPath(FILE_SERVLET, file)

  /** Gets the URL of a staging file's thumbnail. It names the file with a `.jpeg` extension added,
    * which the thumbnail servlet strips, so that browsers treat the response as an image.
    *
    * @param file
    *   the staging file whose thumbnail to get
    * @return
    *   the URL, relative to the institution URL
    */
  def getThumbnailPath(file: StagingFileRef): String = {
    val thumbnail = file.copy(path = file.path + FileSystemService.THUMBNAIL_EXTENSION)
    getServletPath(THUMBNAIL_SERVLET, thumbnail)
  }

  /** Gets the URL that serves a staging file to whoever holds a token for it, with no session
    * needed. The file is taken from the token, so the URL always names the file the token was
    * signed for.
    *
    * @param token
    *   the token for the file
    * @return
    *   the URL, relative to the institution URL, with the token in its
    *   [[StagingFileToken.PARAMETER]] query parameter
    */
  def getSignedPath(token: StagingFileToken): String =
    s"${getPath(token.payload.file)}?${StagingFileToken.PARAMETER}=${token.encoded}"

  private def getServletPath(servlet: String, file: StagingFileRef): String =
    FilestoreUrl.getPath(Seq(servlet, file.stagingUuid, STAGING_VERSION), file.path)
}
