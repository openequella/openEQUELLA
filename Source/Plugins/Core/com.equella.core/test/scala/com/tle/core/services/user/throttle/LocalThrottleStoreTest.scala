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

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{BeforeAndAfterEach, GivenWhenThen}

import java.time.{Duration, Instant}

class LocalThrottleStoreTest
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with BeforeAndAfterEach {

  private val TTL      = Duration.ofMinutes(10)
  private val MAX_KEYS = 2L
  private val KEY      = "key"
  private val STATE    = ThrottleState(failures = 1, nextAllowedAt = Instant.EPOCH)

  private var ticker: ManualTicker      = _
  private var store: LocalThrottleStore = _

  override def beforeEach(): Unit = {
    ticker = new ManualTicker
    store = new LocalThrottleStore(TTL, MAX_KEYS, ticker)
  }

  it("has no state for a key that was never written") {
    store.get(KEY) shouldBe None
  }

  it("returns the state last written for a key") {
    Given("a key written twice")
    store.put(KEY, STATE)
    val latest = STATE.copy(failures = 2)
    store.put(KEY, latest)

    Then("the latest state is returned")
    store.get(KEY) shouldBe Some(latest)
  }

  it("forgets a removed key") {
    Given("a key with state")
    store.put(KEY, STATE)

    When("the key is removed")
    store.remove(KEY)

    Then("it has no state")
    store.get(KEY) shouldBe None
  }

  it("keeps a key's state until the TTL has passed since it was last written") {
    Given("a key with state")
    store.put(KEY, STATE)

    When("one second less than the TTL passes")
    ticker.advance(TTL.minusSeconds(1))

    Then("the state is still there")
    store.get(KEY) shouldBe Some(STATE)

    When("the last second of the TTL passes")
    ticker.advance(Duration.ofSeconds(1))

    Then("the state is gone")
    store.get(KEY) shouldBe None
  }

  it("restarts the TTL when a key is written again") {
    Given("a key written, and written again one second before its TTL passes")
    store.put(KEY, STATE)
    ticker.advance(TTL.minusSeconds(1))
    store.put(KEY, STATE)

    When("the TTL of the first write passes")
    ticker.advance(Duration.ofSeconds(1))

    Then("the state of the second write is still there")
    store.get(KEY) shouldBe Some(STATE)
  }

  it("evicts the least recently used key once it holds its maximum number of keys") {
    Given("a store holding as many keys as it can")
    store.put("first", STATE)
    store.put("second", STATE)

    And("the first key used more recently than the second")
    store.get("first")

    When("another key is written")
    store.put("third", STATE)

    Then("the least recently used key is gone and the others remain")
    store.get("second") shouldBe None
    store.get("first") shouldBe Some(STATE)
    store.get("third") shouldBe Some(STATE)
  }
}
