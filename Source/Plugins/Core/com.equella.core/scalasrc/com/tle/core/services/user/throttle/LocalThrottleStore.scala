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

import com.github.benmanes.caffeine.cache.{Cache, Caffeine, Ticker}

import java.time.Duration
import java.util.concurrent.{Executor, ForkJoinPool}

/** A [[ThrottleStore]] kept in memory on this node only. Its state is not shared across a cluster,
  * not persisted, and is lost on restart. Unlike [[ReplicatedThrottleStore]] it needs neither an
  * institution nor a database, so it serves throttles that run outside any institution, such as the
  * server administrator login.
  *
  * @param ttl
  *   how long a key's state is kept after it was last written; the throttle's decay
  * @param maxKeys
  *   how many keys the store holds at most, which bounds its memory. Once it is full, writing a key
  *   evicts one, and with it that key's failure count. The key evicted is chosen by Caffeine's
  *   eviction policy, Window TinyLFU, which can't be configured. It favours keys used often, so the
  *   key evicted is not necessarily the oldest and is often the one just written. Where callers can
  *   choose the keys, such as a username or an address, they could fill the store to reset someone
  *   else's count, so size it with that in mind.
  * @param ticker
  *   the clock entries expire by, which tests can replace
  * @param executor
  *   runs the cache's maintenance, including eviction. Caffeine's default runs it in the
  *   background; tests pass one that runs it on the calling thread, so eviction has happened by the
  *   time a write returns.
  */
class LocalThrottleStore(
    ttl: Duration,
    maxKeys: Long,
    ticker: Ticker = Ticker.systemTicker(),
    executor: Executor = ForkJoinPool.commonPool()
) extends ThrottleStore {

  private val cache: Cache[String, ThrottleState] = Caffeine
    .newBuilder()
    .maximumSize(maxKeys)
    .expireAfterWrite(ttl)
    .ticker(ticker)
    .executor(executor)
    .build[String, ThrottleState]()

  override def get(key: String): Option[ThrottleState] = Option(cache.getIfPresent(key))

  override def put(key: String, state: ThrottleState): Unit = cache.put(key, state)

  override def remove(key: String): Unit = cache.invalidate(key)
}
