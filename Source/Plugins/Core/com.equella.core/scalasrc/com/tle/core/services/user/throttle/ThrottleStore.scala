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

/** Where [[LoginThrottleService]] keeps the failed-authentication history of each throttle key.
  *
  * A store is expected to drop a key's state once the throttle's decay has passed since it was last
  * written, as that is how a failure count resets.
  */
trait ThrottleStore {

  /** The state recorded for this key, if any. */
  def get(key: String): Option[ThrottleState]

  /** Records the state for this key, replacing any earlier state. */
  def put(key: String, state: ThrottleState): Unit

  /** Removes any state recorded for this key. */
  def remove(key: String): Unit
}
