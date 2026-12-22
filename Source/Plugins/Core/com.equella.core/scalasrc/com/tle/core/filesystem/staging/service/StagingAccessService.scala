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

package com.tle.core.filesystem.staging.service

import com.tle.common.filesystem.handle.StagingFile
import com.tle.core.filesystem.staging.StagingFileRef

import java.net.URI

/** One file in a staging area that a request has been authorised to read, and no other.
  *
  * Staging areas are directories, and their files are read by path, so the path comes with the
  * area. Read the file at this `path`, not one of your own: it is the one the authorisation
  * covered.
  *
  * @param area
  *   the staging area holding the file
  * @param path
  *   the path of the file within the staging area
  */
final case class AuthorisedStagingFile(area: StagingFile, path: String)

/** Decides whether a request may read a staging area, or one file in it, and grants access to one
  * file to whoever holds its signed URL.
  *
  * A staging area belongs to the session that created it, so only that session may read its files.
  * The exception is a request carrying a signed token for one file, as the harvester's downloads
  * do. Those tokens are issued here too, through [[getSignedStagingFileUrl]].
  *
  * Every refusal other than a missing user is a
  * [[com.tle.common.beans.exception.NotFoundException]] with the same message, so a refused request
  * cannot tell whether the staging area exists.
  */
trait StagingAccessService {

  /** Gets a staging area owned by the current session, all of whose files that session may read.
    *
    * @param stagingUuid
    *   the UUID of the staging area
    * @return
    *   the staging area
    * @throws com.tle.exceptions.AccessDeniedException
    *   if there is no current user
    * @throws com.tle.common.beans.exception.NotFoundException
    *   if the current user is a guest, the staging area belongs to another session, or it does not
    *   exist
    */
  def getOwnedStagingArea(stagingUuid: String): StagingFile

  /** Gets the one file a signed token grants access to. Only the token is checked; whoever the
    * current user is, if anyone, makes no difference.
    *
    * @param file
    *   the staging file identified by the request's URL
    * @param encodedToken
    *   the value of the request's
    *   [[com.tle.core.filesystem.staging.token.StagingFileToken.PARAMETER]] query parameter
    * @return
    *   the file, as its staging area and its path within it
    * @throws com.tle.common.beans.exception.NotFoundException
    *   if the token is malformed, was not issued by this server for `file`, has expired, or the
    *   staging area does not exist
    */
  def getStagingFileWithToken(file: StagingFileRef, encodedToken: String): AuthorisedStagingFile

  /** Gets a URL that serves a staging file with no session needed, for a server that fetches it
    * without one. The URL carries a token granting access to that file alone, until
    * [[com.tle.core.filesystem.staging.token.StagingTokenSigner.MAX_TOKEN_LIFETIME]] has passed.
    *
    * @param file
    *   the staging file to grant access to
    * @return
    *   the file's absolute URL, including its token
    */
  def getSignedStagingFileUrl(file: StagingFileRef): URI
}
