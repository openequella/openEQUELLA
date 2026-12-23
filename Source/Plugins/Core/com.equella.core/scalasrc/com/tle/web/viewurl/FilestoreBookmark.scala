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

package com.tle.web.viewurl

import com.tle.beans.item.ItemKey
import com.tle.core.filesystem.FilestoreUrl
import com.tle.core.filesystem.staging.{StagingFileRef, StagingFileUrl}
import com.tle.core.institution.InstitutionService
import com.tle.web.sections.Bookmark

import java.util.Optional
import scala.jdk.OptionConverters._

/** A link to a file in an item, or in a staging area, served by the file servlet.
  *
  * @param institutionService
  *   makes the link absolute
  * @param relativeUrl
  *   the link, relative to the institution URL
  * @param stagingFile
  *   the staging file linked to, if the link is to one
  */
class FilestoreBookmark private (
    institutionService: InstitutionService,
    relativeUrl: String,
    private val stagingFile: Option[StagingFileRef]
) extends Bookmark {

  /** Links to a file in an item.
    *
    * @param institutionService
    *   makes the link absolute
    * @param itemId
    *   the item holding the file
    * @param path
    *   the path of the file within the item
    */
  def this(institutionService: InstitutionService, itemId: ItemKey, path: String) =
    this(institutionService, FilestoreUrl.getItemFilePath(itemId, path), None)

  private def this(institutionService: InstitutionService, file: StagingFileRef) =
    this(institutionService, StagingFileUrl.getPath(file), Some(file))

  /** Links to a file in a staging area.
    *
    * @param institutionService
    *   makes the link absolute
    * @param stagingId
    *   the UUID of the staging area holding the file
    * @param path
    *   the path of the file within the staging area
    */
  def this(institutionService: InstitutionService, stagingId: String, path: String) =
    this(institutionService, StagingFileRef(stagingId, path))

  override def getHref: String = institutionService.institutionalise(relativeUrl)
}

object FilestoreBookmark {

  /** Gets the staging file a bookmark links to.
    *
    * @param bookmark
    *   any bookmark
    * @return
    *   the staging file, or empty if the bookmark links to anything else
    */
  def getStagingFile(bookmark: Bookmark): Optional[StagingFileRef] = bookmark match {
    case filestoreBookmark: FilestoreBookmark => filestoreBookmark.stagingFile.toJava
    case _                                    => Optional.empty()
  }
}
