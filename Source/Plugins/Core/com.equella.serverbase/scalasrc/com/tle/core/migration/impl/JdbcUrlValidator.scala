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

package com.tle.core.migration.impl

import java.util.{Locale, Optional}
import scala.jdk.OptionConverters._

/** Checks a JDBC URL entered for a database schema before it is saved.
  *
  * Refuses URLs that do not match the configured driver, or that carry connection settings which
  * load a Java class or read a file on the server.
  */
object JdbcUrlValidator {
  val DRIVER_MISMATCH = "drivermismatch"
  val NOT_ALLOWED     = "notallowed"

  private val SETTING_NAME = """[;?&]([a-z0-9_.]+)=""".r

  // Only the installer's direct forms: @host:port:sid, @host:port/service, @//host:port/service.
  private val ORACLE_DIRECT_URL =
    """jdbc:oracle:thin:@(?://)?(?!config-)[a-z0-9_.-]+:\d{1,5}[:/][a-z0-9_.$#-]+""".r

  private val POSTGRES_BLOCKED_PREFIXES = Seq(
    "socketfactory",
    "sslfactory",
    "sslhostnameverifier",
    "sslpasswordcallback",
    "authenticationplugin",
    "connectexecutor",
    "xmlfactoryfactory",
    "classloaderstrategy",
    "sslcert",
    "sslkey",
    "sslrootcert",
    "loggerfile",
    "service"
  )

  private val SQL_SERVER_BLOCKED_PREFIXES = Seq(
    "socketfactory",
    "trustmanager",
    "accesstokencallback",
    "truststore",
    "keystore",
    "clientcertificate",
    "clientkey",
    "servercertificate",
    "integratedsecurity",
    "authentication"
  )

  private def hasBlockedSetting(url: String, blockedPrefixes: Seq[String]): Boolean =
    SETTING_NAME.findAllMatchIn(url).exists { m =>
      val settingName = m.group(1)
      blockedPrefixes.exists(settingName.startsWith)
    }

  /** Checks a JDBC URL against the configured driver, returning [[DRIVER_MISMATCH]] or
    * [[NOT_ALLOWED]] when refused, or empty when valid.
    */
  def check(url: String, driverClass: String): Optional[String] = {
    val normalisedUrl = Option(url).fold("")(_.toLowerCase(Locale.ROOT).replaceAll("\\s", ""))
    val error         = driverClass match {
      case "org.postgresql.Driver" if normalisedUrl.startsWith("jdbc:postgresql:") =>
        Option.when(hasBlockedSetting(normalisedUrl, POSTGRES_BLOCKED_PREFIXES))(NOT_ALLOWED)
      case "com.microsoft.sqlserver.jdbc.SQLServerDriver"
          if normalisedUrl.startsWith("jdbc:sqlserver:") =>
        Option.when(hasBlockedSetting(normalisedUrl, SQL_SERVER_BLOCKED_PREFIXES))(NOT_ALLOWED)
      case "oracle.jdbc.OracleDriver" | "oracle.jdbc.driver.OracleDriver"
          if normalisedUrl.startsWith("jdbc:oracle:thin:") =>
        Option.when(!ORACLE_DIRECT_URL.matches(normalisedUrl))(NOT_ALLOWED)
      case _ =>
        Some(DRIVER_MISMATCH)
    }
    error.toJava
  }
}
