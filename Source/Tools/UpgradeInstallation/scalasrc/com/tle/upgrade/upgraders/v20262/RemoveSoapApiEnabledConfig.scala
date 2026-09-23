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
import java.nio.file.{Files, Path}
import scala.jdk.CollectionConverters._

/** Removes the now-dead `soapapi.enabled` documentation block from an existing installation's
  * `optional-config.properties`. All legacy SOAP API endpoints this property used to gate have been
  * removed except SoapHarvesterService, so the property has nothing left to control.
  *
  * The property ships commented out by default, so it's invisible to `PropertiesConfiguration` (a
  * commented line isn't a key) - this can't be handled the way `RemoveClusterGroupName` removes an
  * active property. Instead this matches the exact banner/comment block, whether or not an operator
  * ever uncommented the property underneath it.
  */
class RemoveSoapApiEnabledConfig extends AbstractUpgrader {
  private val BlockLines = List(
    "###################################################################################################",
    "# SOAP API (Deprecated)",
    "###################################################################################################",
    "# The legacy SOAP API is deprecated and will be removed in a future release.",
    "# Only the Harvester SOAP service (/services/SoapHarvesterService) remains available",
    "# by default. Set to true only if you still rely on the legacy SOAP API and have not",
    "# yet migrated to the REST API."
  )

  private val PropertyLinePattern = "^#?\\s*soapapi\\.enabled\\s*=.*$".r

  override def getId: String = "RemoveSoapApiEnabledConfig"

  override def canBeRemoved: Boolean = false

  @throws[Exception]
  override def upgrade(result: UpgradeResult, tleInstallDir: File): Unit = {
    val configFile =
      new File(
        new File(tleInstallDir, AbstractUpgrader.CONFIG_FOLDER),
        PropertyFileModifier.OPTIONAL_CONFIG
      )
    if (!configFile.exists()) {
      result.addLogMessage(s"${configFile.getName} does not exist, nothing to remove")
      return
    }

    val path: Path          = configFile.toPath
    val lines: List[String] = Files.readAllLines(path, StandardCharsets.UTF_8).asScala.toList

    findBlock(lines) match {
      case Some((start, end)) =>
        result.addLogMessage("Removing the now-dead soapapi.enabled configuration block")

        val before     = lines.take(start)
        val afterBlock = lines.drop(end)
        // Drop one adjacent blank line too, so we don't leave a doubled-up blank gap behind -
        // the block's own leading blank line (kept in `before`) is enough of a separator.
        val after = afterBlock match {
          case blank :: rest if blank.trim.isEmpty => rest
          case _                                   => afterBlock
        }

        Files.write(path, (before ++ after).asJava, StandardCharsets.UTF_8)
      case None =>
        result.addLogMessage("soapapi.enabled configuration block not found, nothing to remove")
    }
  }

  /** Finds the `[start, end)` line-index range of the SOAP block - the known banner/comment lines
    * immediately followed by the `soapapi.enabled` property line (commented or not) - if present.
    */
  private def findBlock(lines: List[String]): Option[(Int, Int)] = {
    val blockSize = BlockLines.size
    lines.zipWithIndex
      .sliding(blockSize)
      .collectFirst {
        case window
            if window.map(_._1) == BlockLines &&
              lines
                .lift(window.last._2 + 1)
                .exists(l => PropertyLinePattern.findFirstIn(l.trim).isDefined) =>
          (window.head._2, window.last._2 + 2)
      }
  }
}
