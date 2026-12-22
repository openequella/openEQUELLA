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

import com.tle.beans.user.TLEGroup
import com.tle.common.beans.exception.NotFoundException
import com.tle.core.usermanagement.standard.service.TLEGroupService
import com.tle.web.remoting.graphql.ErrorCode
import org.mockito.Mockito.{mock, when}
import org.scalatest.{EitherValues, GivenWhenThen}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class TLEGroupProviderTest extends AnyFunSpec with Matchers with GivenWhenThen with EitherValues {

  private val GroupId   = "a-group-id"
  private val GroupName = "A Group"

  private def aGroup: TLEGroup = {
    val g = new TLEGroup
    g.setUuid(GroupId)
    g.setName(GroupName)
    g
  }

  /** A provider over a service which answers both lookups with `group` - which may be null, or may
    * throw. The answer is by-name so that a throwing lookup throws from the call rather than from
    * the stub setup. The child and user counts back `toGroup`'s `hasGroups` / `hasUsers` flags.
    */
  private def providerReturning(group: => TLEGroup): TLEGroupProvider = {
    val mockService = mock(classOf[TLEGroupService])
    when(mockService.get(GroupId)).thenAnswer(_ => group)
    when(mockService.getByName(GroupName)).thenAnswer(_ => group)
    when(mockService.countGroupsInGroupById(GroupId)).thenReturn(0L)
    when(mockService.countUsersInGroup(GroupId)).thenReturn(0L)
    new TLEGroupProvider(mockService)
  }

  describe("TLEGroupProvider.groupById") {

    it("returns the group when one has that ID") {
      Given("a service which returns a group")
      val provider = providerReturning(aGroup)

      When("retrieving the group by ID")
      val result = provider.groupById(GroupId)

      Then("the group is returned")
      result.value.uniqueId shouldBe GroupId
      result.value.name shouldBe GroupName
    }

    it("returns a NOT_FOUND error when no group has that ID") {
      Given("a service which returns null")
      val provider = providerReturning(null)

      When("retrieving the group by ID")
      val result = provider.groupById(GroupId)

      Then("a NOT_FOUND error naming the ID is returned")
      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
      result.left.value.message should include(GroupId)
    }

    it("returns a NOT_FOUND error when the group vanishes mid-lookup") {
      Given("a service which throws NotFoundException")
      val provider = providerReturning(throw new NotFoundException("gone"))

      When("retrieving the group by ID")
      val result = provider.groupById(GroupId)

      Then("a NOT_FOUND error is returned")
      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
    }
  }

  describe("TLEGroupProvider.groupByName") {

    it("returns the group when one has that name") {
      Given("a service which returns a group")
      val provider = providerReturning(aGroup)

      When("retrieving the group by name")
      val result = provider.groupByName(GroupName)

      Then("the group is returned")
      result.value.name shouldBe GroupName
      result.value.uniqueId shouldBe GroupId
    }

    it("returns a NOT_FOUND error when no group has that name") {
      Given("a service which returns null")
      val provider = providerReturning(null)

      When("retrieving the group by name")
      val result = provider.groupByName(GroupName)

      Then("a NOT_FOUND error naming the group is returned")
      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
      result.left.value.message should include(GroupName)
    }

    it("returns a NOT_FOUND error when the group vanishes mid-lookup") {
      Given("a service which throws NotFoundException")
      val provider = providerReturning(throw new NotFoundException("gone"))

      When("retrieving the group by name")
      val result = provider.groupByName(GroupName)

      Then("a NOT_FOUND error is returned")
      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
    }
  }
}
