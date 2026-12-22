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

package com.tle.core.filesystem.staging.service;

import com.tle.beans.item.Item;
import com.tle.common.beans.exception.NotFoundException;
import com.tle.common.filesystem.handle.StagingFile;
import com.tle.core.filesystem.staging.StagingFileRef;
import com.tle.exceptions.AccessDeniedException;
import com.tle.exceptions.PrivilegeRequiredException;
import java.net.URI;

public interface StagingService {
  StagingFile createStagingArea();

  void removeStagingArea(StagingFile staging, boolean deleteFiles);

  void removeAllStagingAreas(String sessionId);

  boolean stagingExists(String stagingId);

  void removeUnusedStagingAreas();

  /**
   * Deletes the file from the staging area. If the file does not exist, it will return false.
   *
   * @param stagingUuid The UUID of the staging area
   * @param filepath The path of the file to delete
   * @return true if the file was successfully deleted, false if it did not exist
   * @throws NotFoundException if no staging area with the given UUID exists or if the file path is
   *     invalid
   */
  boolean deleteFile(String stagingUuid, String filepath);

  /**
   * Retrieves a staging file by its UUID.
   *
   * @param stagingUuid The UUID of the staging area
   * @return The StagingFile object corresponding to the given UUID
   * @throws NotFoundException if no staging area with the given UUID exists
   */
  StagingFile getStagingFile(String stagingUuid);

  /**
   * Gets the URL of a staging file in the current institution. It serves the file only to the
   * session that owns the staging area.
   *
   * @param file the staging file
   * @return the file's absolute URL
   */
  URI getStagingFileUrl(StagingFileRef file);

  /**
   * Ensures that a file exists in the staging area. If the file does not exist, it will throw an
   * exception.
   *
   * @param stagingUuid The UUID of the staging area
   * @param filepath The path of the file to ensure exists
   * @throws NotFoundException if no staging area with the given UUID exists or if the file path is
   *     invalid
   */
  void ensureFileExists(String stagingUuid, String filepath);

  /**
   * Ensures that a file exists in the staging area. If the file does not exist, it will throw an
   * exception.
   *
   * @param staging The StagingFile object representing the staging area
   * @param filepath The path of the file to ensure exists
   * @throws NotFoundException if no staging area with the given UUID exists or if the file path is
   *     invalid
   */
  void ensureFileExists(StagingFile staging, String filepath);

  /**
   * Checks if the current user has the required privileges to create or modify staging areas.
   *
   * @throws AccessDeniedException if the current user is a guest, even one holding the privileges
   * @throws PrivilegeRequiredException if the user does not have the necessary permissions
   */
  void checkStagingPrivileges();

  /**
   * Checks if the current user has the required privileges to copy an item's files to a staging
   * area.
   *
   * @param item The item to copy from
   * @throws PrivilegeRequiredException if the user does not have the necessary permissions
   */
  void checkCopyPrivileges(Item item);
}
