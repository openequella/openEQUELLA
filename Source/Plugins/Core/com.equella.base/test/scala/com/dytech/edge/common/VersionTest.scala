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

package com.dytech.edge.common

import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks._

import java.time.{Instant, ZoneOffset}
import java.util.Properties
import scala.util.chaining._

class VersionTest extends AnyFunSpec with Matchers with GivenWhenThen {
  private val DISPLAY_VERSION        = "2026.2.0-Stable.OSE"
  private val COMMIT                 = "gcce2e79"
  private val BUILD_YEAR             = 2026
  private val LAST_HALF_HOUR_OF_YEAR = Instant.parse("2026-12-31T23:30:00Z")
  private val MID_YEAR_BUILD         = Instant.parse("2026-06-15T00:00:00Z")
  private val ZONE_AHEAD_OF_UTC      = ZoneOffset.ofHours(11)

  private val MALFORMED_TIMESTAMPS = Table(
    "timestamp",
    "",
    "not-a-number",
    "2026-11-26T10:18:38Z",
    "1.795651806E9",
    Long.MaxValue.toString
  )

  private def buildProperties(timestamp: Option[Instant]): Properties =
    buildPropertiesWithRawTimestamp(timestamp.map(_.getEpochSecond.toString))

  private def buildPropertiesWithRawTimestamp(timestamp: Option[String]): Properties =
    new Properties().tap { p =>
      p.setProperty("version.display", DISPLAY_VERSION)
      p.setProperty("version.commit", COMMIT)
      timestamp.foreach(p.setProperty("version.timestamp", _))
    }

  private def currentUtcYear: Int = Instant.now().atZone(ZoneOffset.UTC).getYear

  describe("getBuildYear") {
    it("derives the year from the build timestamp") {
      Given("properties stamped mid-year")
      val properties = buildProperties(Some(MID_YEAR_BUILD))

      When("the version is loaded")
      val version = Version.load(properties)

      Then("the build year is that year")
      version.getBuildYear shouldBe BUILD_YEAR
    }

    it("uses UTC rather than the local time zone") {
      Given("a build stamped in the last half hour of the year UTC")
      val properties = buildProperties(Some(LAST_HALF_HOUR_OF_YEAR))
      LAST_HALF_HOUR_OF_YEAR.atZone(ZONE_AHEAD_OF_UTC).getYear should not be BUILD_YEAR

      When("the version is loaded")
      val version = Version.load(properties)

      Then("the build year is the UTC year")
      version.getBuildYear shouldBe BUILD_YEAR
    }

    it("treats a properties file without a timestamp as built now") {
      Given("properties with no timestamp")
      val properties = buildProperties(None)

      When("the version is loaded")
      val version = Version.load(properties)

      Then("the build year is the current year")
      version.getBuildYear shouldBe currentUtcYear
    }

    it("treats a malformed timestamp as built now rather than failing to load") {
      forAll(MALFORMED_TIMESTAMPS) { timestamp =>
        Given(s"properties with the timestamp '$timestamp'")
        val properties = buildPropertiesWithRawTimestamp(Some(timestamp))

        When("the version is loaded")
        val version = Version.load(properties)

        Then("the build year is the current year")
        version.getBuildYear shouldBe currentUtcYear
      }
    }

    it("treats a development version as built now") {
      When("a version is loaded without properties")
      val version = Version.load(null)

      Then("it is a development version built this year")
      version.isDevelopment shouldBe true
      version.getBuildYear shouldBe currentUtcYear
    }
  }
}
