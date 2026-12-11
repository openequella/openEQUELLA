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
import com.tle.exceptions.{BadCredentialsException, TooManyAttemptsException}

import javax.inject.{Inject, Singleton}
import scala.util.Try

object ServerAdminLoginThrottle {

  /** The throttle key. There is one server administrator password, so all failed attempts count
    * together, whichever address they come from. The key appears in the throttle's log message.
    */
  private[throttle] val KEY = "server administrator"

  /** The store only ever holds [[KEY]]. */
  private[throttle] val MAX_KEYS = 1L
}

/** Throttles failed server administrator logins to Server Administration, with the same policy as
  * logins to an institution.
  *
  * The server administrator login runs outside any institution, and possibly before the system
  * database exists, so its state is kept in a [[LocalThrottleStore]]. Failures are therefore
  * counted per node in a cluster and reset on restart.
  */
@Bind
@Singleton
class ServerAdminLoginThrottle(throttle: LoginThrottleService) {

  @Inject
  def this() =
    this(
      new LoginThrottleService(
        new LocalThrottleStore(
          LoginThrottleConfig.Default.decay,
          ServerAdminLoginThrottle.MAX_KEYS
        ),
        LoginThrottleConfig.Default
      )
    )

  // Held while an attempt runs. A private lock rather than this instance, which is a shared
  // singleton that other code could also lock on.
  private val lock = new Object

  /** Runs a login attempt under the throttle. The attempt is refused if the login is within a
    * backoff window; otherwise it runs, and its failure or success is recorded. A refused attempt
    * never reaches the password check, so guesses made during a backoff window reveal nothing.
    *
    * Attempts on this node run one at a time. Otherwise attempts made at the same moment would all
    * pass the check before any of their failures was recorded, and their failure counts would
    * overwrite each other, letting a burst of guesses through. Server administrator logins are rare
    * and quick, so making them wait their turn costs nothing.
    *
    * @param login
    *   checks the password and logs the server administrator in; it signals a wrong password by
    *   throwing [[BadCredentialsException]]
    * @throws TooManyAttemptsException
    *   if the login is within a backoff window, in which case `login` is not run
    * @throws BadCredentialsException
    *   if `login` throws it, after the failure is recorded
    */
  def attempt(login: Runnable): Unit = lock.synchronized {
    def runLogin() = Try(login.run()).toEither

    val result = for {
      _ <- throttle
        .checkNotThrottled(ServerAdminLoginThrottle.KEY)
      _ <- runLogin()
    } yield ()

    result match {
      case Left(e: BadCredentialsException) =>
        throttle.recordFailure(ServerAdminLoginThrottle.KEY)
        throw e
      case Left(other) => throw other // throttled, or says nothing about the password: not recorded
      case Right(_)    => throttle.recordSuccess(ServerAdminLoginThrottle.KEY)
    }
  }
}
