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

package com.tle.core.services.user.throttle

import com.tle.common.usermanagement.user.{DefaultUserState, UserState}
import com.tle.core.replicatedcache.ReplicatedCacheService.ReplicatedCache
import com.tle.core.replicatedcache.{ReplicatedCacheService, TrieMapCache}
import com.tle.exceptions.TooManyAttemptsException
import org.mockito.ArgumentMatchers.{anyLong, anyString, eq => eqTo}
import org.mockito.Mockito.{mock, verify, when}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks.forAll
import org.scalatest.prop.Tables.Table
import org.scalatest.{BeforeAndAfterEach, GivenWhenThen, OptionValues}

import java.time.{Duration, Instant}
import java.util.concurrent.TimeUnit

class LoginThrottleServiceTest
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with BeforeAndAfterEach
    with OptionValues {

  private val cache = new TrieMapCache[ThrottleState]

  private val service =
    new LoginThrottleService(new ReplicatedThrottleStore(cache), LoginThrottleConfig.Default)

  private val TESTING_USER = "Test"

  override def beforeEach(): Unit = {
    cache.clear()
  }

  describe("recordFailure") {
    val maxFailures = LoginThrottleConfig.Default.maxFailures

    // Mock of login
    def login(username: String = TESTING_USER): UserState = {
      service.checkNotThrottled(username) match {
        case Left(e)  => throw e
        case Right(_) =>
      }
      new DefaultUserState
    }

    def recordFailures(times: Int, username: String = TESTING_USER): Unit =
      (1 to times).foreach(_ => service.recordFailure(username))

    it("allows attempts while the failure count is within the threshold") {
      When("the number of failed login stays below the maximum allowed failed attempts")
      recordFailures(times = maxFailures - 1)

      Then("No exception should be thrown from another login")
      noException should be thrownBy login()
    }

    it("blocks the attempt once the failure count passes the threshold") {
      When("the number of failed login reaches the maximum allowed failed attempts")
      recordFailures(maxFailures)

      Then("'TooManyAttemptsException' should be thrown for another attempt")
      assertThrows[TooManyAttemptsException] {
        login()
      }
    }

    it("allows attempts again once the delay has passed") {
      Given("a user who has failed to login multiple times")
      val failures = maxFailures + 1
      recordFailures(failures)

      And("the delay they earned has since elapsed")
      // Mutate the cache value to mock the wait.
      val key = service.buildCacheKeyForUsername(TESTING_USER).value
      cache.put(
        key,
        ThrottleState(failures = failures, nextAllowedAt = Instant.now().minusSeconds(1))
      )

      Then("No exception should be thrown from another login")
      noException should be thrownBy login()
    }

    it("never blocks a username with no recorded failures") {
      Given("a user who has failed to login multiple times")
      recordFailures(maxFailures + 1)

      Then("No exception should be thrown from the login performed by another user")
      noException should be thrownBy login("ANOTHER USER")
    }

    it("counts attempts for one username regardless of case or surrounding whitespace") {
      When(
        "the number of failed logins captured from attempts using variations of the target username more than the maximum allowed failed attempts"
      )
      // The number of maximum failure is 5 so run each username variation twice.
      recordFailures(2, TESTING_USER.toUpperCase())
      recordFailures(2, TESTING_USER.toLowerCase())
      recordFailures(2, s" $TESTING_USER ")

      Then("'TooManyAttemptsException' should be thrown for another login of the original username")
      assertThrows[TooManyAttemptsException] {
        login()
      }
    }
  }

  describe("recordSuccess") {
    it("clears the failure count so the next attempts are not blocked") {
      Given("a user who has failed multiple times")
      service.recordFailure(TESTING_USER)

      When("the user finally succeeds to login")
      service.recordSuccess(TESTING_USER)

      Then("the failure record is reset")
      val isRecordReset = service
        .buildCacheKeyForUsername(TESTING_USER)
        .map(cache.get)
        .exists(_.toJavaUtil.isEmpty)

      isRecordReset shouldBe true
    }
  }

  describe("delayFor") {
    it("imposes no delay until the threshold is passed, then doubles up to the ceiling") {
      val cases = Table(
        ("consecutive failures", "expected delay in seconds"),
        (1, 0L),
        (4, 0L), // the last failure that earns no delay at all
        (5, 2L), // the maxFailures'th failure earns `initialDelay`, refusing the next attempt
        (6, 4L),
        (7, 8L),
        (8, 16L),
        (9, 32L),
        (10, 60L), // 64s would exceed `maxDelay`, so it is capped
        (100, 60L) // stays at the cap however many failures accumulate
      )

      forAll(cases) { (failures, expectedSeconds) =>
        service.delayFor(failures) shouldBe Duration.ofSeconds(expectedSeconds)
      }
    }
  }

  describe("cache configuration") {
    it("builds the cache with the throttle decay as its TTL") {
      val rcs = mock(classOf[ReplicatedCacheService])
      when(
        rcs.getCache[ThrottleState](anyString(), anyLong(), anyLong(), eqTo(TimeUnit.SECONDS))
      ).thenReturn(cache)

      new LoginThrottleService(rcs, LoginThrottleConfig.Default)

      verify(rcs).getCache[ThrottleState](
        anyString(),
        anyLong(),
        eqTo(LoginThrottleConfig.Default.decay.getSeconds),
        eqTo(TimeUnit.SECONDS),
        eqTo(true)
      )
    }
  }
}
