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

import java.util.Locale

/** Checks a JDBC URL entered for a database schema before it is saved.
  *
  * Refuses URLs that do not match the configured driver, or that carry connection settings which
  * load a Java class or read a file on the server.
  */
object JdbcUrlValidator {
  private val POSTGRES_DRIVER      = "org.postgresql.Driver"
  private val SQL_SERVER_DRIVER    = "com.microsoft.sqlserver.jdbc.SQLServerDriver"
  private val ORACLE_DRIVER        = "oracle.jdbc.OracleDriver"
  private val ORACLE_LEGACY_DRIVER = "oracle.jdbc.driver.OracleDriver"

  private val SETTING_NAME = """[;?&]([a-z0-9_.]+)=""".r

  /** Oracle is allow-listed rather than deny-listed: descriptors (`@(DESCRIPTION=...)`), TNS
    * aliases, config providers (`@config-*://`) and EZConnect Plus parameters
    * (`?wallet_location=...`) can all carry settings, so only the installer's direct forms are
    * accepted. Expects a normalised URL, as produced by [[normalise]].
    */
  private object OracleUrl {
    private val HOST = "[a-z0-9_.-]+"
    private val PORT = """\d{1,5}"""
    // '$' and '#' are legal in SIDs/service names; keep as a plain string, not s"".
    private val IDENT = "[a-z0-9_.$#-]+"

    private val SID_URL     = s"jdbc:oracle:thin:@$HOST:$PORT:$IDENT".r // @host:port:sid
    private val SERVICE_URL =
      s"jdbc:oracle:thin:@(?://)?$HOST:$PORT/$IDENT".r // @host:port/service, @//host:port/service

    def isDirect(url: String): Boolean = SID_URL.matches(url) || SERVICE_URL.matches(url)
  }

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

  private def normalise(url: String): String =
    Option(url).fold("")(_.toLowerCase(Locale.ROOT).replaceAll("\\s", ""))

  private def expectedPrefix(driverClass: String): Option[String] = driverClass match {
    case POSTGRES_DRIVER                      => Some("jdbc:postgresql:")
    case SQL_SERVER_DRIVER                    => Some("jdbc:sqlserver:")
    case ORACLE_DRIVER | ORACLE_LEGACY_DRIVER => Some("jdbc:oracle:thin:")
    case _                                    => None
  }

  private def hasBlockedSetting(url: String, blockedPrefixes: Seq[String]): Boolean =
    SETTING_NAME.findAllMatchIn(url).exists { m =>
      val settingName = m.group(1)
      blockedPrefixes.exists(settingName.startsWith)
    }

  /** Whether the URL is for the configured driver. */
  def matchesDriver(url: String, driverClass: String): Boolean =
    expectedPrefix(driverClass).exists(normalise(url).startsWith)

  /** Whether the URL is safe to save for the configured driver. Fails closed: a URL that does not
    * match the driver is never allowed.
    */
  def isAllowed(url: String, driverClass: String): Boolean = {
    val normalisedUrl = normalise(url)
    matchesDriver(url, driverClass) && (driverClass match {
      case POSTGRES_DRIVER   => !hasBlockedSetting(normalisedUrl, POSTGRES_BLOCKED_PREFIXES)
      case SQL_SERVER_DRIVER =>
        !hasBlockedSetting(normalisedUrl, SQL_SERVER_BLOCKED_PREFIXES)
      case ORACLE_DRIVER | ORACLE_LEGACY_DRIVER => OracleUrl.isDirect(normalisedUrl)
      case _                                    => false
    })
  }
}
