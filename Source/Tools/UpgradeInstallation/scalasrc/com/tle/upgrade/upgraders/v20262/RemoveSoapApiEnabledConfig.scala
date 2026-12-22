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

package com.tle.upgrade.upgraders.v20262

import com.tle.upgrade.{PropertyFileModifier, UpgradeResult}
import com.tle.upgrade.upgraders.AbstractUpgrader

import java.io.File
import java.nio.charset.StandardCharsets
import java.nio.file.{Files, Path, StandardCopyOption}
import java.util.regex.Pattern
import scala.io.Source
import scala.util.{Failure, Success, Try, Using}

/** Removes the optional configuration `soapapi.enabled`, which is no longer needed since 2026.2
  * because all legacy SOAP API endpoints it used to gate have been removed except
  * SoapHarvesterService, so the configuration has nothing left to control.
  */
class RemoveSoapApiEnabledConfig extends AbstractUpgrader {

  private val DOC_BLOCK =
    """###################################################################################################
      |# SOAP API (Deprecated)
      |###################################################################################################
      |# The legacy SOAP API is deprecated and will be removed in a future release.
      |# Only the Harvester SOAP service (/services/SoapHarvesterService) remains available
      |# by default. Set to true only if you still rely on the legacy SOAP API and have not
      |# yet migrated to the REST API.""".stripMargin

  // Support both LF and CRLF because the installer uses the platform-specific line separator.
  private val LINE_BREAK = "\\r?\\n"

  // The leading line break absorbs the blank line that always separates the doc block from the
  // preceding property in the shipped file, so removal doesn't leave a double blank line behind.
  private val DOC_BLOCK_PATTERN = DOC_BLOCK.linesIterator
    .map(Pattern.quote)
    .mkString(s"(?:$LINE_BREAK)?", LINE_BREAK, s"(?:$LINE_BREAK)?")
    .r

  private val PROPERTY_LINE_PATTERN = s"(?m)^#?soapapi\\.enabled\\s*=[^\\r\\n]*(?:$LINE_BREAK)?".r

  override def getId: String = "RemoveSoapApiEnabledConfig"

  /** This migration can be removed in the future because the target optional config and its
    * documentation should have been dropped by this migration by then. Even if 2026.2 is skipped
    * during upgrade, the target optional config is dead code and can be dropped manually at any
    * time.
    */
  override def canBeRemoved: Boolean = true

  @throws[Exception]
  override def upgrade(result: UpgradeResult, tleInstallDir: File): Unit = {
    val configFile =
      new File(
        new File(tleInstallDir, AbstractUpgrader.CONFIG_FOLDER),
        PropertyFileModifier.OPTIONAL_CONFIG
      )

    def doUpdate(updatedContent: String): Unit =
      Try {
        implicit val deleteOnRelease: Using.Releasable[Path] =
          path => Files.deleteIfExists(path)

        // Update by writing the new content to a temp file and then replacing the original file
        // with the temp file.
        val tempFile =
          Files.createTempFile(configFile.getParentFile.toPath, configFile.getName, ".tmp")

        Using.resource(tempFile) { path =>
          Files.write(path, updatedContent.getBytes(StandardCharsets.UTF_8))
          Files.move(
            path,
            configFile.toPath,
            StandardCopyOption.REPLACE_EXISTING,
            StandardCopyOption.ATOMIC_MOVE
          )
        }
      } match {
        case Success(_) =>
          result.info("Successfully removed the soapapi.enabled configuration.")
        case Failure(error) =>
          result.info(s"Failed to remove soapapi.enabled configuration: ${error.getMessage}")
      }

    val update = Using.resource(Source.fromFile(configFile, StandardCharsets.UTF_8.name)) {
      source =>
        val original        = source.mkString
        val withoutDocBlock = DOC_BLOCK_PATTERN.replaceFirstIn(original, "")
        val updated         = PROPERTY_LINE_PATTERN.replaceFirstIn(withoutDocBlock, "")

        Option.when(original != updated)(updated)
    }

    update match {
      case Some(u) => doUpdate(u)
      case None    =>
        result.info("Optional config 'soapapi.enabled' not found - skipping this migration")
    }
  }
}
