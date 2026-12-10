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

import com.tle.common.beans.exception.NotFoundException
import com.tle.common.filesystem.handle.StagingFile
import com.tle.common.usermanagement.user.CurrentUser
import com.tle.core.filesystem.staging.dao.StagingDao
import com.tle.core.filesystem.staging.service.StagingAccessServiceImpl._
import com.tle.core.filesystem.staging.{StagingFileRef, StagingFileUrl}
import com.tle.core.filesystem.staging.token.{StagingFileToken, StagingTokenSigner}
import com.tle.core.guice.Bind
import com.tle.core.institution.InstitutionService
import com.tle.exceptions.AccessDeniedException
import org.slf4j.{Logger, LoggerFactory}
import org.springframework.transaction.annotation.Transactional

import java.net.URI
import javax.inject.{Inject, Singleton}

@Bind(classOf[StagingAccessService])
@Singleton
class StagingAccessServiceImpl @Inject() (
    stagingService: StagingService,
    stagingDao: StagingDao,
    signer: StagingTokenSigner,
    institutionService: InstitutionService
) extends StagingAccessService {

  @Transactional
  override def getOwnedStagingArea(stagingUuid: String): StagingFile = {
    val user = Option(CurrentUser.getUserState).getOrElse(throw new AccessDeniedException(NO_USER))
    val ownsStagingArea =
      !user.isGuest && getOwningSession(stagingUuid).contains(user.getSessionID)

    if (ownsStagingArea) stagingService.getStagingFile(stagingUuid) else throw notFound()
  }

  override def getStagingFileWithToken(
      file: StagingFileRef,
      encodedToken: String
  ): AuthorisedStagingFile = {
    val token = getVerifiedToken(file, encodedToken)

    authorise(token.payload.file)
  }

  override def getSignedStagingFileUrl(file: StagingFileRef): URI = {
    val token = signer.sign(file)
    institutionService.getInstitutionUri.resolve(StagingFileUrl.getSignedPath(token))
  }

  private def getVerifiedToken(file: StagingFileRef, encodedToken: String): StagingFileToken =
    StagingFileToken.decode(file, encodedToken) match {
      case Left(problem) =>
        // Every token is one this server issued, so a malformed one means it was tampered with.
        LOGGER.warn(s"Rejected a malformed staging token: $problem")
        throw notFound()
      case Right(token) if signer.verify(token) => token
      case Right(_)                             => throw notFound()
    }

  private def authorise(file: StagingFileRef): AuthorisedStagingFile =
    AuthorisedStagingFile(stagingService.getStagingFile(file.stagingUuid), file.path)

  private def getOwningSession(stagingUuid: String): Option[String] =
    Option(stagingDao.findById(stagingUuid)).flatMap(staging => Option(staging.getUserSession))
}

object StagingAccessServiceImpl {
  private val LOGGER: Logger = LoggerFactory.getLogger(classOf[StagingAccessServiceImpl])

  private val NO_USER            = "No user is associated with this request"
  private[service] val NOT_FOUND = "Staging area not found"

  /** Marks the refusal as caused by the request, so it renders as the standard 404 page. */
  private val FROM_REQUEST = true

  private def notFound() = new NotFoundException(NOT_FOUND, FROM_REQUEST)
}
