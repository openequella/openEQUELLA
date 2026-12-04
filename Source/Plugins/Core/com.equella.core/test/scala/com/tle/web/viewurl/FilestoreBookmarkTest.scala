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

import com.tle.beans.item.ItemId
import com.tle.core.filesystem.staging.{StagingFileRef, StagingFileUrl}
import com.tle.core.institution.InstitutionServiceFixtures.{INSTITUTION_URL, mockInstitutionService}
import com.tle.web.sections.standard.model.SimpleBookmark
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import java.util.{Optional, UUID}

class FilestoreBookmarkTest extends AnyFunSpec with Matchers {
  private val FILE_PATH    = "folder/page.html"
  private val STAGING_FILE = StagingFileRef(UUID.randomUUID().toString, FILE_PATH)

  private def stagingBookmark(): FilestoreBookmark =
    new FilestoreBookmark(mockInstitutionService(), STAGING_FILE.stagingUuid, STAGING_FILE.path)

  private def itemBookmark(): FilestoreBookmark =
    new FilestoreBookmark(
      mockInstitutionService(),
      new ItemId(UUID.randomUUID().toString, 1),
      FILE_PATH
    )

  describe("A bookmark for a staging file") {
    it("links to the file's staging URL") {
      stagingBookmark().getHref shouldBe INSTITUTION_URL + StagingFileUrl.getPath(STAGING_FILE)
    }

    it("gives the staging file it links to") {
      FilestoreBookmark.getStagingFile(stagingBookmark()) shouldBe Optional.of(STAGING_FILE)
    }
  }

  describe("A bookmark for an item's file") {
    it("gives no staging file") {
      FilestoreBookmark.getStagingFile(itemBookmark()) shouldBe Optional.empty()
    }
  }

  describe("Any other bookmark") {
    it("gives no staging file") {
      val bookmark = new SimpleBookmark(INSTITUTION_URL + FILE_PATH)

      FilestoreBookmark.getStagingFile(bookmark) shouldBe Optional.empty()
    }
  }
}
