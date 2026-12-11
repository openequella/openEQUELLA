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

import com.tle.core.replicatedcache.ReplicatedCacheService.ReplicatedCache

/** A [[ThrottleStore]] backed by a [[ReplicatedCache]], so its state is shared across a cluster and
  * partitioned by the current institution. Used for logins to an institution.
  *
  * @param cache
  *   the replicated cache, whose TTL must be the throttle's decay
  */
class ReplicatedThrottleStore(cache: ReplicatedCache[ThrottleState]) extends ThrottleStore {

  override def get(key: String): Option[ThrottleState] = Option(cache.get(key).orNull())

  override def put(key: String, state: ThrottleState): Unit = cache.put(key, state)

  override def remove(key: String): Unit = cache.invalidate(key)
}
