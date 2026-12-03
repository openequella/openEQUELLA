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

import com.tle.core.filesystem.{CachedFile, InstitutionFile}
import com.tle.core.guice.Bind
import com.tle.core.scheduler.ScheduledTask
import com.tle.core.scheduler.standard.task.PurgeCacheFiles._
import com.tle.core.services.FileSystemService
import org.apache.commons.io.file.{PathUtils => CommonsPathUtils}
import org.slf4j.{Logger, LoggerFactory}

import java.io.IOException
import java.nio.file.attribute.BasicFileAttributes
import java.nio.file.{FileVisitResult, Files, Path, SimpleFileVisitor}
import java.time.{Clock, Duration, Instant}
import javax.inject.{Inject, Named, Singleton}
import scala.collection.mutable
import scala.util.Try

/** Purges files from the current institution's cache folder once they are older than a configured
  * age.
  *
  * The maximum age is set in hours by the optional config property [[MAX_AGE_HOURS_PROPERTY]],
  * defaulting to [[DEFAULT_MAX_AGE_HOURS]]. A value of zero or less disables the task.
  */
@Bind
@Singleton
class PurgeCacheFiles @Inject() (
    fileSystemService: FileSystemService,
    clock: Clock,
    @Named(MAX_AGE_HOURS_PROPERTY) maxAgeHours: Int
) extends ScheduledTask {

  override def execute(): Unit =
    if (maxAgeHours > 0) {
      val cacheRoot  = fileSystemService.getExternalFile(new InstitutionFile, CACHE_FOLDER).toPath
      val cutoffTime = clock.instant().minus(Duration.ofHours(maxAgeHours))
      val result     = purge(cacheRoot, cutoffTime)

      LOGGER.info(
        s"Purged ${result.files} cache files and ${result.folders} empty folders older than " +
          s"$maxAgeHours hours from $cacheRoot"
      )
    } else {
      LOGGER.info(s"Not purging cache files as $MAX_AGE_HOURS_PROPERTY is $maxAgeHours")
    }
}

object PurgeCacheFiles {
  private val LOGGER: Logger = LoggerFactory.getLogger(classOf[PurgeCacheFiles])

  /** Optional config property specifying the maximum age of cached files in hours. */
  final val MAX_AGE_HOURS_PROPERTY = "com.tle.core.tasks.PurgeCacheFiles.maxAgeHours"

  /** Allows sufficient time for cached files to be reused without retaining them unnecessarily. */
  final val DEFAULT_MAX_AGE_HOURS = 24

  private val CACHE_FOLDER = CachedFile.CACHE_FOLDER

  /** Counts of what a purge removed. */
  final case class PurgeResult(files: Int, folders: Int)

  /** Deletes files under `root` last modified before `cutoff`, followed by empty directories that
    * also meet the age threshold.
    *
    * @param root
    *   the root directory to purge
    * @param cutoff
    *   the timestamp before which files and empty directories are eligible for deletion
    * @return
    *   the result of the purge
    */
  def purge(root: Path, cutoff: Instant): PurgeResult =
    if (Files.isDirectory(root)) {
      val purger = new Purger(root, cutoff)
      Files.walkFileTree(root, purger)
      purger.result
    } else {
      PurgeResult(0, 0)
    }

  /** Walks the tree under `root` depth first, deleting expired files on the way and expired folders
    * on the way back up, once their contents have been dealt with. Single use - a new instance is
    * needed for each walk, as it accumulates counts and folder ages.
    *
    * @param root
    *   the cache folder being purged, which is itself never deleted
    * @param cutoff
    *   files and folders last modified before this are expired
    */
  private class Purger(root: Path, cutoff: Instant) extends SimpleFileVisitor[Path] {

    /** Number of files deleted so far. */
    private var filesDeleted = 0

    /** Number of folders deleted so far. */
    private var foldersDeleted = 0

    /** Each folder's last modified time, captured in [[preVisitDirectory]] before its contents are
      * visited. Deleting a folder's contents bumps its modified time to now, so by
      * [[postVisitDirectory]] the live value no longer says whether the folder itself is old.
      * Entries are removed once their folder is done with, so this only ever holds the folders on
      * the current path from `root`.
      */
    private val originalDirectoryModifiedTimes = mutable.Map.empty[Path, Instant]

    /** What this walk has deleted, to be read once the walk is over. */
    def result: PurgeResult = PurgeResult(filesDeleted, foldersDeleted)

    /** Preserves the directory's original modification time, as deleting its contents may update
      * it.
      */
    override def preVisitDirectory(dir: Path, attrs: BasicFileAttributes): FileVisitResult = {
      originalDirectoryModifiedTimes(dir) = attrs.lastModifiedTime.toInstant
      FileVisitResult.CONTINUE
    }

    /** Deletes the file if it is expired, counting it only if it was actually deleted. */
    override def visitFile(file: Path, attrs: BasicFileAttributes): FileVisitResult = {
      if (isExpired(attrs.lastModifiedTime.toInstant) && delete(file)) {
        filesDeleted += 1
      }
      FileVisitResult.CONTINUE
    }

    /** Logs inspection failures and continues traversal instead of aborting it. */
    override def visitFileFailed(file: Path, e: IOException): FileVisitResult = {
      LOGGER.warn(s"Could not inspect cache $file", e)
      FileVisitResult.CONTINUE
    }

    /** Deletes empty, expired directories after visiting their contents.
      */
    override def postVisitDirectory(dir: Path, e: IOException): FileVisitResult = {
      val originalModifiedTime = originalDirectoryModifiedTimes.remove(dir)
      if (dir != root && originalModifiedTime.exists(isExpired) && isEmptyDir(dir) && delete(dir)) {
        foldersDeleted += 1
      }
      FileVisitResult.CONTINUE
    }

    // Whether something last modified at `modified` is old enough to purge.
    private def isExpired(lastModifiedTime: Instant): Boolean = lastModifiedTime.isBefore(cutoff)

    /** Whether `dir` has no entries. A folder that cannot be listed is treated as not empty, so
      * that it is left alone.
      */
    private def isEmptyDir(dir: Path): Boolean =
      Try(CommonsPathUtils.isEmptyDirectory(dir)).getOrElse(false)

    // Deletes a file or folder.
    private def delete(path: Path): Boolean =
      try {
        val deleted = Files.deleteIfExists(path)
        if (deleted) {
          LOGGER.debug("Purged cache {}", path)
        }
        deleted
      } catch {
        case e: IOException =>
          LOGGER.warn(s"Could not purge cache $path", e)
          false
      }
  }
}
