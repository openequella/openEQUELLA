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

package com.tle.web.remoting.graphql.provider

import com.tle.beans.user.TLEUser
import com.tle.common.beans.exception.NotFoundException
import com.tle.core.usermanagement.standard.service.TLEUserService
import com.tle.web.remoting.graphql.ErrorCode
import org.mockito.Mockito.{mock, when}
import org.scalatest.{EitherValues, GivenWhenThen}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class TLEUserProviderTest extends AnyFunSpec with Matchers with GivenWhenThen with EitherValues {

  private val UserId   = "a-user-id"
  private val Username = "auser"

  private def aUser: TLEUser = {
    val u = new TLEUser
    u.setUuid(UserId)
    u.setUsername(Username)
    u.setFirstName("A")
    u.setLastName("User")
    u
  }

  /** A provider over a service which answers both lookups with `user` - which may be null, or may
    * throw. The answer is by-name so that a throwing lookup throws from the call rather than from
    * the stub setup.
    */
  private def providerReturning(user: => TLEUser): TLEUserProvider = {
    val mockService = mock(classOf[TLEUserService])
    when(mockService.get(UserId)).thenAnswer(_ => user)
    when(mockService.getByUsername(Username)).thenAnswer(_ => user)
    new TLEUserProvider(mockService)
  }

  describe("TLEUserProvider.userById") {

    it("returns the user when one has that ID") {
      Given("a service which returns a user")
      val provider = providerReturning(aUser)

      When("retrieving the user by ID")
      val result = provider.userById(UserId)

      Then("the user is returned")
      result.value.uniqueId shouldBe UserId
      result.value.username shouldBe Username
    }

    it("returns a NOT_FOUND error when no user has that ID") {
      Given("a service which returns null")
      val provider = providerReturning(null)

      When("retrieving the user by ID")
      val result = provider.userById(UserId)

      Then("a NOT_FOUND error naming the ID is returned")
      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
      result.left.value.message should include(UserId)
    }

    it("returns a NOT_FOUND error when the user vanishes mid-lookup") {
      Given("a service which throws NotFoundException")
      val provider = providerReturning(throw new NotFoundException("gone"))

      When("retrieving the user by ID")
      val result = provider.userById(UserId)

      Then("a NOT_FOUND error is returned")
      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
    }
  }

  describe("TLEUserProvider.userByUsername") {

    it("returns the user when one has that username") {
      Given("a service which returns a user")
      val provider = providerReturning(aUser)

      When("retrieving the user by username")
      val result = provider.userByUsername(Username)

      Then("the user is returned")
      result.value.username shouldBe Username
      result.value.uniqueId shouldBe UserId
    }

    it("returns a NOT_FOUND error when no user has that username") {
      Given("a service which returns null")
      val provider = providerReturning(null)

      When("retrieving the user by username")
      val result = provider.userByUsername(Username)

      Then("a NOT_FOUND error naming the username is returned")
      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
      result.left.value.message should include(Username)
    }

    it("returns a NOT_FOUND error when the user vanishes mid-lookup") {
      Given("a service which throws NotFoundException")
      val provider = providerReturning(throw new NotFoundException("gone"))

      When("retrieving the user by username")
      val result = provider.userByUsername(Username)

      Then("a NOT_FOUND error is returned")
      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
    }
  }
}
