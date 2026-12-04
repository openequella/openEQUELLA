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

package com.tle.core.scheduler.standard.task

import com.tle.common.filesystem.handle.FileHandle
import com.tle.core.filesystem.CachedFile
import com.tle.core.scheduler.standard.task.PurgeCacheFiles.PurgeResult
import com.tle.core.services.FileSystemService
import org.apache.commons.io.file.PathUtils
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.Mockito.{mock, when}
import org.scalatest.BeforeAndAfterEach
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import java.nio.file.attribute.FileTime
import java.nio.file.{Files, NotDirectoryException, Path}
import java.time.{Clock, Instant, ZoneOffset}

class PurgeCacheFilesTest extends AnyFunSpec with Matchers with BeforeAndAfterEach {
  private val NOW             = Instant.parse("2026-12-02T02:00:00Z")
  private val CUTOFF_TIME     = NOW.minus(PurgeCacheFiles.MAX_AGE)
  private val EXPIRED_TIME    = CUTOFF_TIME.minusSeconds(1)
  private val VALID_TIME      = CUTOFF_TIME.plusSeconds(1)
  private val REPORT_FOLDER   = "ab/report-uuid"
  private val RSS_FEED_FOLDER = "cd/portlet-uuid"
  private val FEED_FILE       = s"$RSS_FEED_FOLDER/feed.xml"

  private var root: Path = _

  override def beforeEach(): Unit = root = Files.createTempDirectory("test-purge-cache-root")

  override def afterEach(): Unit = PathUtils.deleteDirectory(root)

  /** Creates a file at `path` under the cache root, last modified at `modified`. */
  private def createCachedFile(path: String, modified: Instant): Path = {
    val file = root.resolve(path)
    Files.createDirectories(file.getParent)
    Files.writeString(file, "cached")
    Files.setLastModifiedTime(file, FileTime.from(modified))
  }

  /** Sets the modification time of the specified directory and its ancestors, excluding `root`.
    * Must be called after creating files, as file creation updates directory modification times.
    */
  private def setDirectoryModifiedTimes(path: String, modified: Instant): Unit = {
    val modifiedTime = FileTime.from(modified)

    Iterator
      .iterate(root.resolve(path))(_.getParent)
      .takeWhile(_ != root)
      .foreach(Files.setLastModifiedTime(_, modifiedTime))
  }

  private def exists(path: String): Boolean = Files.exists(root.resolve(path))

  describe("purge") {
    it("deletes files last modified before the cutoff, and keeps the rest") {
      val oldReport = s"$REPORT_FOLDER/old.pdf"
      val oldImage  = s"$REPORT_FOLDER/image/chart.png"
      val newReport = s"$REPORT_FOLDER/new.pdf"
      createCachedFile(oldReport, EXPIRED_TIME)
      createCachedFile(oldImage, EXPIRED_TIME)
      createCachedFile(newReport, VALID_TIME)
      setDirectoryModifiedTimes(s"$REPORT_FOLDER/image", VALID_TIME)

      PurgeCacheFiles.purge(root, CUTOFF_TIME) shouldBe PurgeResult(files = 2, folders = 0)

      exists(oldReport) shouldBe false
      exists(oldImage) shouldBe false
      exists(newReport) shouldBe true
    }

    it("removes folders it leaves empty, up to but excluding the cache root") {
      val imageFolder = s"$REPORT_FOLDER/image"
      createCachedFile(s"$imageFolder/chart.png", EXPIRED_TIME)
      createCachedFile(FEED_FILE, EXPIRED_TIME)
      setDirectoryModifiedTimes(imageFolder, EXPIRED_TIME)
      setDirectoryModifiedTimes(RSS_FEED_FOLDER, EXPIRED_TIME)

      PurgeCacheFiles.purge(root, CUTOFF_TIME) shouldBe PurgeResult(files = 2, folders = 5)

      Files.list(root).count() shouldBe 0
    }

    it("keeps a folder still holding a current file") {
      val oldReport = s"$REPORT_FOLDER/old.pdf"
      createCachedFile(oldReport, EXPIRED_TIME)
      createCachedFile(FEED_FILE, VALID_TIME)
      setDirectoryModifiedTimes(REPORT_FOLDER, EXPIRED_TIME)
      setDirectoryModifiedTimes(RSS_FEED_FOLDER, EXPIRED_TIME)

      PurgeCacheFiles.purge(root, CUTOFF_TIME) shouldBe PurgeResult(files = 1, folders = 2)

      exists(FEED_FILE) shouldBe true
      exists(oldReport) shouldBe false
      exists(REPORT_FOLDER) shouldBe false
    }

    it("keeps an empty folder modified since the cutoff, as it may be about to be written to") {
      Files.createDirectories(root.resolve(REPORT_FOLDER))
      setDirectoryModifiedTimes(REPORT_FOLDER, VALID_TIME)

      PurgeCacheFiles.purge(root, CUTOFF_TIME) shouldBe PurgeResult(files = 0, folders = 0)

      exists(REPORT_FOLDER) shouldBe true
    }

    it("fails when the cache root is not a directory") {
      val notDirectory = createCachedFile("not-a-directory", EXPIRED_TIME)

      a[NotDirectoryException] should be thrownBy PurgeCacheFiles.purge(notDirectory, CUTOFF_TIME)
    }
  }

  describe("execute") {
    def task(cacheRoot: Path = root): PurgeCacheFiles = {
      val fileSystemService = mock(classOf[FileSystemService])
      when(fileSystemService.getExternalFile(any[FileHandle](), eqTo(CachedFile.CACHE_FOLDER)))
        .thenReturn(cacheRoot.toFile)

      new PurgeCacheFiles(fileSystemService, Clock.fixed(NOW, ZoneOffset.UTC))
    }

    it("purges the institution's cache folder of files older than the maximum age") {
      val oldReport = s"$REPORT_FOLDER/old.pdf"
      val newReport = s"$REPORT_FOLDER/new.pdf"
      createCachedFile(oldReport, EXPIRED_TIME)
      createCachedFile(newReport, VALID_TIME)

      task().execute()

      exists(oldReport) shouldBe false
      exists(newReport) shouldBe true
    }

    it("skips the purge when the institution has no cache folder yet") {
      noException should be thrownBy task(root.resolve("missing")).execute()
    }
  }
}
