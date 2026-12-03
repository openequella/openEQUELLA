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

import com.dytech.edge.common.Constants
import com.google.common.collect.Lists
import com.tle.common.util.EquellaConfig
import com.tle.upgrade.upgraders.AbstractUpgrader
import com.tle.upgrade.upgraders.v20262.AddPurgeCacheFilesConfig._
import com.tle.upgrade.{LineFileModifier, PropertyFileModifier, UpgradeResult}

import java.io.File
import java.util
import scala.util.{Failure, Success, Try}

/** Adds the `com.tle.core.tasks.PurgeCacheFiles.maxAgeHours` property to
  * `optional-config.properties` as a commented-out default.
  *
  * The property controls how long the daily Purge Cache Files task retains an institution's cached
  * files.
  */
class AddPurgeCacheFilesConfig extends AbstractUpgrader {

  override def getId: String = "AddPurgeCacheFilesConfig"

  override def canBeRemoved: Boolean = false

  override def upgrade(result: UpgradeResult, tleInstallDir: File): Unit = {
    val configFile =
      new File(new EquellaConfig(tleInstallDir).getConfigDir, PropertyFileModifier.OPTIONAL_CONFIG)

    result.addLogMessage(s"Adding $PROPERTY to optional-config.properties")
    Try(appendDocumentation(configFile, result)) match {
      case Success(_) =>
        result.info(s"Successfully added the configuration of $PROPERTY.")
      case Failure(error) =>
        result.info(s"Failed to add $PROPERTY: ${error.getMessage}")
    }
  }

  private def appendDocumentation(configFile: File, result: UpgradeResult): Unit =
    new LineFileModifier(configFile, result) {
      override protected def processLine(line: String): String = line

      override protected def addLines(): util.List[String] =
        Lists.newArrayList(Constants.BLANK, COMMENT_LINE_1, COMMENT_LINE_2, PROPERTY_LINE)
    }.update()
}

object AddPurgeCacheFilesConfig {

  /** The property's name, matching `PurgeCacheFiles.MAX_AGE_HOURS_PROPERTY` in the server. */
  private val PROPERTY = "com.tle.core.tasks.PurgeCacheFiles.maxAgeHours"

  // The same lines as the installer's optional-config.properties template.
  private val COMMENT_LINE_1 =
    "# Hours a file in an institution's cache is kept before the daily Purge Cache Files task deletes"
  private val COMMENT_LINE_2 =
    "# it. Defaults to 24 hours if not set. Zero or less disables the task."
  private val PROPERTY_LINE = s"#$PROPERTY = 24"
}
