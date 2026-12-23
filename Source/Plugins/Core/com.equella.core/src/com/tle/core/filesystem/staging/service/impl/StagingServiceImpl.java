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

package com.tle.core.filesystem.staging.service.impl;

import com.dytech.common.io.FileUtils;
import com.tle.beans.Staging;
import com.tle.beans.item.Item;
import com.tle.common.beans.exception.NotFoundException;
import com.tle.common.filesystem.handle.AllStagingFile;
import com.tle.common.filesystem.handle.StagingFile;
import com.tle.common.security.SecurityConstants;
import com.tle.common.usermanagement.user.CurrentUser;
import com.tle.core.filesystem.staging.StagingFileRef;
import com.tle.core.filesystem.staging.StagingFileUrl;
import com.tle.core.filesystem.staging.dao.StagingDao;
import com.tle.core.filesystem.staging.service.StagingService;
import com.tle.core.guice.Bind;
import com.tle.core.institution.InstitutionService;
import com.tle.core.item.security.ItemSecurityConstants;
import com.tle.core.security.TLEAclManager;
import com.tle.core.services.FileSystemService;
import com.tle.exceptions.AccessDeniedException;
import com.tle.exceptions.PrivilegeRequiredException;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import javax.inject.Inject;
import javax.inject.Singleton;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.annotation.Transactional;

@Bind(StagingService.class)
@Singleton
public class StagingServiceImpl implements StagingService {
  private static final Logger LOGGER = LoggerFactory.getLogger(StagingServiceImpl.class);

  private final StagingDao stagingDao;
  private final FileSystemService fileSystemService;
  private final TLEAclManager aclService;
  private final InstitutionService institutionService;

  @Inject
  public StagingServiceImpl(
      StagingDao stagingDao,
      FileSystemService fileSystemService,
      TLEAclManager aclService,
      InstitutionService institutionService) {
    this.stagingDao = stagingDao;
    this.fileSystemService = fileSystemService;
    this.aclService = aclService;
    this.institutionService = institutionService;
  }

  @Override
  @Transactional
  public StagingFile createStagingArea() {
    LOGGER.debug("Creating staging area");

    Staging s = new Staging();
    s.setStagingID(UUID.randomUUID().toString());
    s.setUserSession(CurrentUser.getSessionID());

    stagingDao.save(s);

    StagingFile file = new StagingFile(s.getStagingID());
    fileSystemService.mkdir(file, "");

    LOGGER.debug("Created new staging area [{}] - {}", s.getStagingID(), file.getAbsolutePath());
    return file;
  }

  @Override
  @Transactional
  public void removeStagingArea(StagingFile staging, boolean removeFiles) {
    Staging s = stagingDao.findById(staging.getUuid());
    if (s == null) {
      LOGGER.error("Staging area does not exist");
      return;
    }

    LOGGER.debug("Deleting Staging entry in DB [{}]", s.getStagingID());
    stagingDao.delete(s);

    if (removeFiles) {
      LOGGER.debug("Removing Staging area in the filestore [{}]", s.getStagingID());
      fileSystemService.removeFile(staging);
    }
  }

  @Override
  @Transactional
  public boolean stagingExists(String stagingId) {
    return stagingDao.findById(stagingId) != null;
  }

  @Transactional
  @Override
  public void removeAllStagingAreas(String sessionId) {
    stagingDao.deleteAllForUserSession(sessionId);
  }

  @Override
  @Transactional
  public void removeUnusedStagingAreas() {
    fileSystemService.apply(
        new AllStagingFile(),
        "",
        "*/*",
        (file, relFilepath) -> {
          String uuid = file.getFileName().toString();
          if (!stagingExists(uuid)) {
            try {
              LOGGER.debug("Deleting staging area [{}]", uuid);
              FileUtils.delete(file, null, true);
            } catch (IOException ex) {
              LOGGER.warn("Could not delete staging area [{}]", uuid, ex);
            }
          }
        });
  }

  @Override
  public boolean deleteFile(String stagingUuid, String filepath) {
    final StagingFile stagingFile = getStagingFile(stagingUuid);
    ensureFileExists(stagingFile, filepath);

    return fileSystemService.removeFile(stagingFile, filepath);
  }

  @Override
  public StagingFile getStagingFile(String stagingUuid) {
    ensureStaging(stagingUuid);
    return new StagingFile(stagingUuid);
  }

  @Override
  public URI getStagingFileUrl(StagingFileRef file) {
    return institutionService.getInstitutionUri().resolve(StagingFileUrl.getPath(file));
  }

  @Override
  public void ensureFileExists(String stagingUuid, String filepath) {
    final StagingFile stagingFile = getStagingFile(stagingUuid);
    if (!fileSystemService.fileExists(stagingFile, filepath)) {
      throw new NotFoundException("File does not exist in staging area: " + filepath);
    }
  }

  @Override
  public void ensureFileExists(StagingFile staging, String filepath) {
    if (!fileSystemService.fileExists(staging, filepath)) {
      throw new NotFoundException("File does not exist in staging area: " + filepath);
    }
  }

  @Override
  public void checkStagingPrivileges() {
    // Explicitly block guest users even if they hold the required privileges,
    // e.g. when CREATE_ITEM is granted to Everyone on a collection.
    if (CurrentUser.isGuest()) {
      throw new AccessDeniedException("Guest (unauthenticated) users cannot access staging area.");
    }

    final List<String> requiredStagingPermissions =
        Arrays.asList(SecurityConstants.CREATE_ITEM, SecurityConstants.EDIT_ITEM);

    if (aclService.filterNonGrantedPrivileges(requiredStagingPermissions).isEmpty()) {
      throw new PrivilegeRequiredException(requiredStagingPermissions);
    }
  }

  @Override
  public void checkCopyPrivileges(Item item) {
    final List<String> PRIVS_COPY_ITEM_FILES =
        List.of(
            ItemSecurityConstants.EDIT_ITEM,
            ItemSecurityConstants.NEWVERSION_ITEM,
            ItemSecurityConstants.CLONE_ITEM,
            ItemSecurityConstants.REDRAFT_ITEM);

    if (aclService.filterNonGrantedPrivileges(item, PRIVS_COPY_ITEM_FILES).isEmpty()) {
      LOGGER.warn(
          "User {} denied access to copy item {} - insufficient privileges",
          CurrentUser.getUserID(),
          item.getId());
      throw new PrivilegeRequiredException(PRIVS_COPY_ITEM_FILES);
    }
  }

  private void ensureStaging(String stagingUuid) {
    if (!stagingExists(stagingUuid)
        || !fileSystemService.fileExists(new StagingFile(stagingUuid), null)) {
      throw new NotFoundException("Staging area does not exist: " + stagingUuid);
    }
  }
}
