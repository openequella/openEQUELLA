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

import com.github.benmanes.caffeine.cache.Ticker

import java.time.Duration

/** A [[Ticker]] that only moves when a test advances it, so cache expiry can be tested without
  * waiting.
  */
class ManualTicker extends Ticker {
  @volatile private var nanos = 0L

  override def read(): Long = nanos

  def advance(duration: Duration): Unit = nanos += duration.toNanos
}
