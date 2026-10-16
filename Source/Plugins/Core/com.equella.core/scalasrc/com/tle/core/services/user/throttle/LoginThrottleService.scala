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

import com.tle.core.guice.Bind
import com.tle.core.replicatedcache.ReplicatedCacheService
import com.tle.core.replicatedcache.ReplicatedCacheService.ReplicatedCache
import com.tle.exceptions.TooManyAttemptsException
import org.apache.commons.codec.digest.DigestUtils
import org.slf4j.{Logger, LoggerFactory}

import java.time.{Duration, Instant}
import java.util.concurrent.TimeUnit
import javax.inject.{Inject, Singleton}

/** The recent failed-authentication history for one throttle key.
  *
  * @param failures
  *   how many consecutive failures have been recorded
  * @param nextAllowedAt
  *   the earliest time another attempt will be accepted
  */
@SerialVersionUID(1)
final case class ThrottleState(failures: Int, nextAllowedAt: Instant) extends Serializable

/** Configuration of login throttle.
  *
  * @param maxFailures
  *   how many attempts are allowed; the last of them earns a delay, so the next is refused
  * @param initialDelay
  *   the delay imposed once `maxFailures` failures have been recorded, doubling for each further
  *   failure
  * @param maxDelay
  *   ceiling for the exponential backoff
  * @param decay
  *   how long users must wait before their failure counts reset
  */
final case class LoginThrottleConfig(
    maxFailures: Int,
    initialDelay: Duration,
    maxDelay: Duration,
    decay: Duration
)

object LoginThrottleConfig {

  /** Default login throttle configuration, including:
    *   - 5 login attempts allowed; the 5th failure earns a delay, so the 6th attempt is refused.
    *   - Starts with a 2-second delay before the next login attempt is allowed.
    *   - The maximum delay of 60 seconds which a user must wait for until next attempt of login is
    *     accepted.
    *   - 10 minutes of wait before the record of failures is reset.
    */
  val Default: LoginThrottleConfig = LoginThrottleConfig(
    maxFailures = 5,
    initialDelay = Duration.ofSeconds(2),
    maxDelay = Duration.ofSeconds(60),
    // The decay must stay above maxFailures * maxDelay because any shorter decay allows an attacker
    // to do more attempts. Given the above maximum failures and delays, a wait of 10 minutes is
    // considered to provide enough protection while not compromising user experience too much.
    decay = Duration.ofMinutes(10)
  )
}

object LoginThrottleService {

  private val cacheId = "login-throttle-username"

  /** Local cache size. Throttle state is small and only exists for usernames currently failing. */
  private val maxLocalCacheSize = 1000
}

/** Provide rate limits to password authentication so that repeated failures for the same username
  * are progressively delayed. The storage of failure management is backed by [[ReplicatedCache]].
  */
@Bind
@Singleton
class LoginThrottleService(
    stateCache: ReplicatedCache[ThrottleState],
    config: LoginThrottleConfig
) {

  private val logger: Logger = LoggerFactory.getLogger(classOf[LoginThrottleService])

  def this(rcs: ReplicatedCacheService, config: LoginThrottleConfig) =
    this(
      rcs.getCache[ThrottleState](
        LoginThrottleService.cacheId,
        LoginThrottleService.maxLocalCacheSize,
        config.decay.getSeconds,
        TimeUnit.SECONDS,
        true
      ),
      config
    )

  @Inject
  def this(rcs: ReplicatedCacheService) = this(rcs, LoginThrottleConfig.Default)

  /** Rejects the attempt if this username is currently within a backoff window.
    *
    * @throws TooManyAttemptsException
    *   if another attempt is not yet allowed
    */
  def checkNotThrottled(username: String): Either[TooManyAttemptsException, Unit] = {
    val state = buildCacheKeyForUsername(username).flatMap(currentState)

    state match {
      case Some(s) =>
        Either.cond(
          Instant.now.isAfter(s.nextAllowedAt),
          (),
          new TooManyAttemptsException("Too many recent failed login attempts")
        )
      case None => Right()
    }
  }

  /** Records a failed attempt and extends the backoff window for this username. */
  def recordFailure(username: String): Unit =
    for {
      key <- buildCacheKeyForUsername(username)
      failures = currentState(key).map(_.failures + 1).getOrElse(1)
      delay    = delayFor(failures)
      next     = Instant.now().plus(delay)
    } yield {
      // Log only on the transition into a throttled state, which is the failure that first earns
      // a delay - see `delayFor`.
      if (failures == config.maxFailures) {
        logger.warn(
          s"Throttling login attempts after $failures consecutive failures for a username ($username)"
        )
      }
      stateCache.put(key, ThrottleState(failures, next))
    }

  /** Clears the failure count for this username after a successful authentication. */
  def recordSuccess(username: String): Unit =
    for {
      key <- buildCacheKeyForUsername(username)
      _   <- currentState(key)
    } yield stateCache.invalidate(key)

  /** Calculates the backoff delay for the given number of failures.
    *
    * No delay is applied before `maxFailures` is reached. The failure that reaches the threshold
    * starts the initial delay, which then doubles after each subsequent failure, up to `maxDelay`.
    *
    * For example, with `maxFailures = 5` and `initialDelay = 2 seconds`:
    *   - failures 1-4: no delay
    *   - failure 5: 2-second delay
    *   - failure 6: 4-second delay
    *   - failure 7: 8-second delay
    *   - subsequent delays continue doubling up to `maxDelay`
    */
  private[throttle] def delayFor(failures: Int): Duration = {
    val failuresBeyondThreshold = failures - config.maxFailures

    if (failuresBeyondThreshold < 0) {
      Duration.ZERO
    } else {
      val delaySeconds = config.initialDelay.toSeconds * math.pow(2, failuresBeyondThreshold)
      Duration.ofSeconds(math.min(delaySeconds, config.maxDelay.toSeconds.toDouble).toLong)
    }
  }

  private def currentState(key: String): Option[ThrottleState] =
    Option(stateCache.get(key).orNull())

  private[throttle] def buildCacheKeyForUsername(username: String): Option[String] =
    Option(username)
      .map(name => DigestUtils.sha256Hex(name.trim.toLowerCase))
}
