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

package com.tle.core.hierarchy.impl

import com.tle.beans.hierarchy.{HierarchyTopic, HierarchyTopicKeyResource}
import com.tle.beans.item.ItemId
import com.tle.common.security.Privilege
import com.tle.core.entity.registry.EntityRegistry
import com.tle.core.freetext.service.FreeTextService
import com.tle.core.hierarchy.HierarchyDao
import com.tle.core.item.service.ItemService
import com.tle.core.search.searchset.SearchSetService
import com.tle.core.security.TLEAclManager
import com.tle.core.services.TaskService
import com.tle.core.xml.service.XmlService
import org.mockito.ArgumentMatchers.{any, eq => eqTo}
import org.mockito.Mockito.{mock, when}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import scala.jdk.CollectionConverters._
import scala.util.chaining.scalaUtilChainingOps

class HierarchyServiceImplTest extends AnyFunSpec with Matchers {

  private val TOPIC_UUID       = "ec053096-1957-43aa-89f4-2494edf09888"
  private val OTHER_TOPIC_UUID = "3e5c0f43-8c7a-4d0b-9a8e-2f1b6c4d7e90"
  private val ITEM_ID          = new ItemId("9168dc37-e536-e888-a29f-a153409f9031", 1)

  /** The service under test over a mock DAO and ACL manager.
    *
    * @param existingTopics
    *   The topics the item is already a key resource of.
    * @param permissions
    *   Whether the user has MODIFY_KEY_RESOURCE on each topic.
    */
  private class Fixture(existingTopics: Set[String], permissions: Map[String, Boolean]) {
    val dao: HierarchyDao             = mock(classOf[HierarchyDao])
    val aclManager: TLEAclManager     = mock(classOf[TLEAclManager])
    val service: HierarchyServiceImpl = new HierarchyServiceImpl(
      dao,
      mock(classOf[EntityRegistry]),
      aclManager,
      mock(classOf[FreeTextService]),
      mock(classOf[ItemService]),
      mock(classOf[SearchSetService]),
      mock(classOf[TaskService]),
      mock(classOf[XmlService])
    )

    when(dao.getKeyResources(eqTo(ITEM_ID.getUuid), eqTo(ITEM_ID.getVersion), any()))
      .thenReturn(
        existingTopics.toList
          .map(topicUuid =>
            new HierarchyTopicKeyResource().tap(_.setHierarchyCompoundUuid(topicUuid))
          )
          .asJava
      )

    // HierarchyTopic equality is by ID, so each topic needs a distinct one for the ACL stubs to
    // tell them apart.
    permissions.zipWithIndex.foreach { case ((topicUuid, granted), index) =>
      val topic = new HierarchyTopic().tap { t =>
        t.setId(index + 1L)
        t.setUuid(topicUuid)
      }
      when(dao.findByUuid(eqTo(topicUuid), any())).thenReturn(topic)
      when(aclManager.hasPrivilege(topic, Privilege.MODIFY_KEY_RESOURCE)).thenReturn(granted)
    }

    /** The topics to add and to remove, as calculated for the given topics. */
    def changesFor(topics: Set[String]): (Set[String], Set[String]) = {
      val changes = service.calculateTopicKeyResourceChangesForItem(topics.asJava, ITEM_ID)
      (changes.toAdd.asScala.toSet, changes.toRemove.asScala.toSet)
    }
  }

  describe("calculateTopicKeyResourceChangesForItem") {
    it("adds topics the item is not yet a key resource of") {
      val f = new Fixture(existingTopics = Set.empty, permissions = Map(TOPIC_UUID -> true))

      f.changesFor(Set(TOPIC_UUID)) shouldBe (Set(TOPIC_UUID), Set.empty)
    }

    it("removes absent topics the user can modify") {
      val f = new Fixture(existingTopics = Set(TOPIC_UUID), permissions = Map(TOPIC_UUID -> true))

      f.changesFor(Set.empty) shouldBe (Set.empty, Set(TOPIC_UUID))
    }

    it("keeps absent topics the user cannot modify") {
      val f = new Fixture(existingTopics = Set(TOPIC_UUID), permissions = Map(TOPIC_UUID -> false))

      f.changesFor(Set.empty) shouldBe (Set.empty, Set.empty)
    }

    it("changes nothing for topics the item is already a key resource of") {
      val f = new Fixture(existingTopics = Set(TOPIC_UUID), permissions = Map(TOPIC_UUID -> true))

      f.changesFor(Set(TOPIC_UUID)) shouldBe (Set.empty, Set.empty)
    }

    it("adds topics regardless of permission, leaving that to the check") {
      val f = new Fixture(existingTopics = Set.empty, permissions = Map(TOPIC_UUID -> false))

      f.changesFor(Set(TOPIC_UUID)) shouldBe (Set(TOPIC_UUID), Set.empty)
    }

    it("works out additions and removals together") {
      val f = new Fixture(
        existingTopics = Set(TOPIC_UUID),
        permissions = Map(TOPIC_UUID -> true, OTHER_TOPIC_UUID -> true)
      )

      f.changesFor(Set(OTHER_TOPIC_UUID)) shouldBe (Set(OTHER_TOPIC_UUID), Set(TOPIC_UUID))
    }
  }
}
