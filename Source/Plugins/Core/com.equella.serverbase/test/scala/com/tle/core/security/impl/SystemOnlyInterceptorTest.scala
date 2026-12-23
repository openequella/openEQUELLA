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

package com.tle.core.security.impl

import com.google.inject.Guice
import com.tle.common.usermanagement.user._
import com.tle.core.security.guice.SystemOnlySecurityModule
import com.tle.exceptions.AccessDeniedException
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks._

import scala.util.chaining._

class SystemOnlyTestService {
  var securedCalls   = 0
  var unsecuredCalls = 0

  @SecureOnCallSystem
  def secured(): Unit = securedCalls += 1

  def unsecured(): Unit = unsecuredCalls += 1
}

class SystemOnlyInterceptorTest extends AnyFunSpec with Matchers {
  private val injector = Guice.createInjector(new SystemOnlySecurityModule)

  private def newService: SystemOnlyTestService =
    injector.getInstance(classOf[SystemOnlyTestService])

  private def withUserState(state: UserState)(test: => Unit): Unit = {
    val previous = CurrentUser.getUserState
    CurrentUser.setUserState(state)
    try test
    finally CurrentUser.setUserState(previous)
  }

  describe("a method annotated with @SecureOnCallSystem") {
    it("refuses callers that are not an authenticated system user") {
      val nonSystemCallers = Table(
        ("caller", "state"),
        ("no user state", null),
        ("anonymous user", new AnonymousUserState),
        ("authenticated ordinary user", new DefaultUserState().tap(_.setAuthenticated(true))),
        ("unauthenticated system user", new SystemUserState(null).tap(_.setAuthenticated(false)))
      )

      forAll(nonSystemCallers) { (caller, state) =>
        withClue(s"caller=$caller: ") {
          val service = newService
          withUserState(state) {
            an[AccessDeniedException] should be thrownBy service.secured()
            service.securedCalls shouldBe 0
          }
        }
      }
    }

    it("runs for the authenticated system user") {
      val service = newService
      withUserState(new SystemUserState(null)) {
        service.secured()
        service.securedCalls shouldBe 1
      }
    }
  }

  describe("a method without the annotation") {
    it("runs for any caller") {
      val service = newService
      withUserState(null) {
        service.unsecured()
        service.unsecuredCalls shouldBe 1
      }
    }
  }
}
