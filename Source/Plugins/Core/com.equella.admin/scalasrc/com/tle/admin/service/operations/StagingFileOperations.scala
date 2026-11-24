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

package com.tle.admin.service.operations

import com.tle.admin.rest.{
  splitPath,
  RestConfiguration,
  RestError,
  StagingApi,
  StagingFileTree,
  StatusCodeError
}
import com.tle.admin.service.{AdminEntityService, RestRequestException}
import com.tle.beans.entity.BaseEntity
import com.tle.common.filesystem.FileEntry
import sttp.model.StatusCode

/** Staging file operations over the REST staging API, for the entity services whose editors manage
  * files in an entity's staging area.
  *
  * These operate purely on the staging area identified by the staging ID, with no entity type
  * involved. Only mix this in where the Admin Console actually uses them.
  */
trait StagingFileOperations[E <: BaseEntity] extends AdminEntityService[E] {

  /** Configuration for the REST API client. Satisfied by the mixing service via an injected
    * constructor parameter.
    */
  protected implicit def restCfg: RestConfiguration

  /** The REST counterpart of `handleEither`: unwraps a REST client `Either` result, throwing a
    * `RestRequestException` on errors.
    *
    * @throws RestRequestException
    *   on REST errors
    */
  private def handleRestEither[A, B](
      result: Either[RestError, A],
      errorMessage: String
  )(onSuccess: A => B): B =
    unwrapOrThrow(result, errorMessage, new RestRequestException(_, _))(onSuccess)

  override def uploadFile(stagingID: String, filename: String, bytes: Array[Byte]): Unit =
    handleRestEither(
      StagingApi.putFile(stagingID, filename, bytes),
      s"Error uploading file '$filename' to staging area: $stagingID"
    )(identity)

  override def downloadFile(stagingID: String, filename: String): Array[Byte] =
    handleRestEither(
      StagingApi.getFile(stagingID, filename),
      s"Error downloading file '$filename' from staging area: $stagingID"
    )(identity)

  /** Treats a NotFound response as success: deleting a path that no longer exists (e.g. a stale
    * tree entry) is a silent no-op, matching the legacy invoker behaviour.
    */
  private def ignoreNotFound(result: Either[RestError, Unit]): Either[RestError, Unit] =
    result match {
      case Left(StatusCodeError(_, code)) if code == StatusCode.NotFound => Right(())
      case other                                                         => other
    }

  override def deleteFileFolder(stagingID: String, path: String): Unit =
    handleRestEither(
      ignoreNotFound(StagingApi.deleteFile(stagingID, path)),
      s"Error deleting '$path' from staging area: $stagingID"
    )(identity)

  override def createFolder(stagingID: String, path: String, name: String): Unit =
    handleRestEither(
      // path + name preserves the caller's concatenation (path arrives with a trailing slash)
      StagingApi.createFolder(stagingID, path + name),
      s"Error creating folder '$name' in staging area: $stagingID"
    )(identity)

  override def buildStagingTree(stagingID: String, path: String): FileEntry =
    handleRestEither(
      StagingApi.getStaging(stagingID, Some(path)),
      s"Error listing files in staging area: $stagingID"
    ) { listing =>
      StagingFileTree.buildFileEntryTree(listing.files, splitPath(path).lastOption.getOrElse(""))
    }
}
