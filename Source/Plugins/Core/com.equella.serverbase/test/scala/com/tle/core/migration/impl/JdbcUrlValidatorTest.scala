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

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks._

class JdbcUrlValidatorTest extends AnyFunSpec with Matchers {
  private val POSTGRES_DRIVER      = "org.postgresql.Driver"
  private val SQL_SERVER_DRIVER    = "com.microsoft.sqlserver.jdbc.SQLServerDriver"
  private val ORACLE_DRIVER        = "oracle.jdbc.OracleDriver"
  private val ORACLE_LEGACY_DRIVER = "oracle.jdbc.driver.OracleDriver"

  // The installer's own URL forms, and names that only look like blocked settings.
  private val accepted = Table(
    ("driver", "url"),
    POSTGRES_DRIVER -> "jdbc:postgresql://localhost:5432/equella",
    POSTGRES_DRIVER -> "JDBC:POSTGRESQL://localhost:5432/equella",
    POSTGRES_DRIVER -> "jdbc:postgresql://db.example.edu:5432/equella?ssl=true&sslmode=require",
    POSTGRES_DRIVER -> "jdbc:postgresql://service-db:5432/equella",
    POSTGRES_DRIVER -> "jdbc:postgresql://h/db?sspiServiceClass=POSTGRES",
    SQL_SERVER_DRIVER -> "jdbc:sqlserver://localhost:1433;databaseName=equella;trustServerCertificate=true",
    SQL_SERVER_DRIVER    -> "jdbc:sqlserver://h;encrypt=true;hostNameInCertificate=*.example.edu",
    SQL_SERVER_DRIVER    -> "jdbc:sqlserver://h;databaseName=keystore",
    ORACLE_DRIVER        -> "jdbc:oracle:thin:@localhost:1521:XE",
    ORACLE_DRIVER        -> "jdbc:oracle:thin:@ldap01:1521/equella.example.edu",
    ORACLE_LEGACY_DRIVER -> "jdbc:oracle:thin:@//db.example.edu:1521/equella"
  )

  private val mismatched = Table(
    ("driver", "url"),
    SQL_SERVER_DRIVER           -> "jdbc:postgresql://localhost:5432/equella",
    POSTGRES_DRIVER             -> "jdbc:sqlserver://localhost:1433;databaseName=equella",
    POSTGRES_DRIVER             -> "jdbc:mysql://localhost:3306/equella",
    ORACLE_DRIVER               -> "jdbc:oracle:oci:@localhost:1521:XE",
    "com.example.UnknownDriver" -> "jdbc:postgresql://localhost:5432/equella",
    POSTGRES_DRIVER             -> "",
    POSTGRES_DRIVER             -> "   ",
    POSTGRES_DRIVER             -> (null: String),
    (null: String)              -> "jdbc:postgresql://localhost:5432/equella"
  )

  // Settings that load a class, read a file, or use a native library or the server's identity.
  private val POSTGRES_BLOCKED_SETTINGS = Seq(
    "socketFactory",
    "socketFactoryArg",
    "sslfactory",
    "sslhostnameverifier",
    "sslpasswordcallback",
    "authenticationPluginClassName",
    "connectExecutor",
    "xmlFactoryFactory",
    "classLoaderStrategy",
    "sslcert",
    "sslkey",
    "sslrootcert",
    "loggerFile",
    "service"
  )

  private val SQL_SERVER_BLOCKED_SETTINGS = Seq(
    "socketFactoryClass",
    "trustManagerClass",
    "accessTokenCallbackClass",
    "trustStore",
    "keyStoreLocation",
    "clientCertificate",
    "clientKey",
    "serverCertificate",
    "integratedSecurity",
    "authentication"
  )

  private val refusedCases =
    POSTGRES_BLOCKED_SETTINGS.map(name => POSTGRES_DRIVER -> s"jdbc:postgresql://h/db?$name=x") ++
      SQL_SERVER_BLOCKED_SETTINGS.map(name => SQL_SERVER_DRIVER -> s"jdbc:sqlserver://h;$name=x") ++
      Seq(
        // Case, spacing and position
        POSTGRES_DRIVER   -> "jdbc:postgresql://h/db?ssl=true&SSLFACTORY=x",
        SQL_SERVER_DRIVER -> "jdbc:sqlserver://h;databaseName=db; socketFactoryClass =x",
        // Oracle: anything but the installer's forms
        ORACLE_DRIVER -> "jdbc:oracle:thin:@config-file:///etc/oracle.json",
        ORACLE_DRIVER -> "jdbc:oracle:thin:@ldap://ldap.example.edu:389/orcl,cn=OracleContext",
        ORACLE_DRIVER -> "jdbc:oracle:thin:@(DESCRIPTION=(ADDRESS=(HOST=h)(PORT=1521)))",
        ORACLE_DRIVER -> "jdbc:oracle:thin:@myalias",
        ORACLE_DRIVER -> "jdbc:oracle:thin:@h:1521/s?oracle.net.wallet_location=/k",
        ORACLE_DRIVER -> "jdbc:oracle:thin:@//h:1521:xe"
      )

  private val refused = Table(("driver", "url"), refusedCases: _*)

  describe("JdbcUrlValidator.matchesDriver") {
    it("accepts URLs whose prefix matches the configured driver") {
      forEvery(accepted) { (driver, url) =>
        JdbcUrlValidator.matchesDriver(url, driver) shouldBe true
      }
    }

    it("rejects URLs that are not for the configured driver") {
      forEvery(mismatched) { (driver, url) =>
        JdbcUrlValidator.matchesDriver(url, driver) shouldBe false
      }
    }
  }

  describe("JdbcUrlValidator.isAllowed") {
    it("accepts the installer's URLs and names that only look blocked") {
      forEvery(accepted) { (driver, url) =>
        JdbcUrlValidator.isAllowed(url, driver) shouldBe true
      }
    }

    it("refuses settings and Oracle forms that load classes or read files") {
      forEvery(refused) { (driver, url) =>
        JdbcUrlValidator.matchesDriver(url, driver) shouldBe true
        JdbcUrlValidator.isAllowed(url, driver) shouldBe false
      }
    }

    it("fails closed when the URL does not match the configured driver") {
      forEvery(mismatched) { (driver, url) =>
        JdbcUrlValidator.isAllowed(url, driver) shouldBe false
      }
    }
  }
}
