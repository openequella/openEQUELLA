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

package com.tle.core.filesystem;

import com.tle.annotation.NonNullByDefault;
import com.tle.common.PathUtils;
import com.tle.common.filesystem.FileHandleUtils;
import java.io.Serial;

@NonNullByDefault
public class CachedFile extends InstitutionFile {
  @Serial private static final long serialVersionUID = 1L;

  /** The folder, relative to an institution's filestore, under which all cached files live. */
  public static final String CACHE_FOLDER = "Cache";

  private final String hashedPath;

  public CachedFile(String uuid) {
    super();
    hashedPath = PathUtils.filePath(CACHE_FOLDER, FileHandleUtils.getHashedPath(uuid));
    FileHandleUtils.checkPath(hashedPath);
  }

  @Override
  protected String createAbsolutePath() {
    return PathUtils.filePath(super.createAbsolutePath(), hashedPath);
  }
}
