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

import com.tle.exceptions.{BadCredentialsException, TooManyAttemptsException}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{BeforeAndAfterEach, GivenWhenThen}

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.{CountDownLatch, Executors, TimeUnit}
import scala.util.Try

class ServerAdminLoginThrottleTest
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with BeforeAndAfterEach {

  private val config = LoginThrottleConfig.Default

  private var ticker: ManualTicker               = _
  private var store: LocalThrottleStore          = _
  private var service: LoginThrottleService      = _
  private var throttle: ServerAdminLoginThrottle = _

  override def beforeEach(): Unit = {
    ticker = new ManualTicker
    store = new LocalThrottleStore(config.decay, ServerAdminLoginThrottle.MAX_KEYS, ticker)
    service = new LoginThrottleService(store, config)
    throttle = new ServerAdminLoginThrottle(service)
  }

  // The failure record the throttle keeps for the server administrator login, if any.
  private def failureRecord: Option[ThrottleState] =
    service.buildCacheKeyForUsername(ServerAdminLoginThrottle.KEY).flatMap(store.get)

  // A login with the wrong password.
  private val wrongPassword: Runnable = () => throw new BadCredentialsException("Wrong password")

  // A login with the right password.
  private val rightPassword: Runnable = () => ()

  private def failLogins(times: Int): Unit =
    (1 to times).foreach { _ =>
      assertThrows[BadCredentialsException](throttle.attempt(wrongPassword))
    }

  // Makes `attempts` login attempts through the throttle at the same moment, each from its own
  // thread, and waits for them all to finish.
  private def attemptParallelAuth(attempts: Int)(login: => Unit): Unit = {
    val start = new CountDownLatch(1)
    val pool  = Executors.newFixedThreadPool(attempts)
    try {
      (1 to attempts).foreach { _ =>
        pool.submit(new Runnable {
          override def run(): Unit = {
            start.await()
            Try(throttle.attempt(() => login))
          }
        })
      }
      start.countDown()
    } finally {
      pool.shutdown()
      pool.awaitTermination(10, TimeUnit.SECONDS) shouldBe true
    }
  }

  it("lets attempts through while the failure count is below the threshold") {
    When("one failure fewer than the threshold is recorded")
    failLogins(config.maxFailures - 1)

    Then("another wrong password is still checked")
    assertThrows[BadCredentialsException](throttle.attempt(wrongPassword))
  }

  it("refuses the next attempt once the threshold is reached, without running it") {
    Given("as many failures as the threshold")
    failLogins(config.maxFailures)

    When("the right password is tried")
    val ran    = new AtomicInteger
    val result = Try(throttle.attempt(() => {
      ran.incrementAndGet()
      ()
    }))

    Then("the attempt is refused")
    result.failed.get shouldBe a[TooManyAttemptsException]

    And("the password is not checked")
    ran.get shouldBe 0
  }

  it("clears the failure count after a successful login") {
    Given("one failure fewer than the threshold, which is recorded")
    failLogins(config.maxFailures - 1)
    failureRecord.map(_.failures) shouldBe Some(config.maxFailures - 1)

    When("a login succeeds")
    throttle.attempt(rightPassword)

    Then("the failure record is removed")
    failureRecord shouldBe None
  }

  it("forgets the failures once the decay has passed") {
    Given("failures up to the threshold, which are recorded")
    failLogins(config.maxFailures)
    failureRecord.map(_.failures) shouldBe Some(config.maxFailures)

    When("the decay passes with no further failure")
    ticker.advance(config.decay)

    Then("the failure record is gone")
    failureRecord shouldBe None

    And("the next attempt is no longer refused")
    assertThrows[BadCredentialsException](throttle.attempt(wrongPassword))
  }

  it("lets no more wrong passwords through than the threshold when attempts arrive together") {
    val checked = new AtomicInteger

    When("many wrong passwords are tried at the same moment")
    attemptParallelAuth(config.maxFailures * 4) {
      checked.incrementAndGet()
      throw new BadCredentialsException("Wrong password")
    }

    Then("only as many passwords are checked as the threshold allows")
    checked.get shouldBe config.maxFailures
  }
}
