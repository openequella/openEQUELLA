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

package com.tle.web.hierarchy.addkey

import com.tle.beans.item.{Item, ItemId}
import com.tle.core.hierarchy.HierarchyService
import com.tle.core.plugins.{AbstractPluginService, PluginService}
import com.tle.exceptions.PrivilegeRequiredException
import com.tle.web.api.browsehierarchy.HierarchyCompoundUuid
import com.tle.web.sections.SectionInfo
import com.tle.web.sections.equella.receipt.ReceiptService
import com.tle.web.sections.standard.MappedBooleans
import com.tle.web.viewurl.ItemSectionInfo
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{RETURNS_DEEP_STUBS, mock, never, verify, when}
import org.scalatest.BeforeAndAfterAll
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import java.util
import scala.jdk.CollectionConverters._

/** Regression tests for the MODIFY_KEY_RESOURCE check in [[HierarchyTreeSection]] (OEQ-3181). */
class HierarchyTreeSectionTest extends AnyFunSpec with Matchers with BeforeAndAfterAll {

  private val TopicUuid      = "ec053096-1957-43aa-89f4-2494edf09888"
  private val OtherTopicUuid = "3e5c0f43-8c7a-4d0b-9a8e-2f1b6c4d7e90"
  private val ItemIdValue    = new ItemId("9168dc37-e536-e888-a29f-a153409f9031", 1)

  // HierarchyTreeSection's static initialiser resolves a plugin resource, which needs a plugin
  // service. Provide a stub one so the class can load in a plain unit test.
  override def beforeAll(): Unit =
    AbstractPluginService.thisService = mock(classOf[PluginService], RETURNS_DEEP_STUBS)

  // HierarchyTreeSection's dependencies are Guice field-injected with no constructor or setter, so
  // the mocks are injected by reflection.
  private def setField(target: AnyRef, name: String, value: AnyRef): Unit = {
    val field = classOf[HierarchyTreeSection].getDeclaredField(name)
    field.setAccessible(true)
    field.set(target, value)
  }

  /** A fixture holding the section under test and the mocks driving it. */
  private class Fixture(checkedTopics: Set[String], existingTopics: Set[String]) {
    val hierarchyService: HierarchyService = mock(classOf[HierarchyService])
    val topicSelections: MappedBooleans    = mock(classOf[MappedBooleans])
    val info: SectionInfo                  = mock(classOf[SectionInfo])
    val item: Item                         = new Item()
    item.setUuid(ItemIdValue.getUuid)
    item.setVersion(ItemIdValue.getVersion)

    // ParentViewItemSectionUtils.getItemInfo(info) returns info.getAttribute(ItemSectionInfo.class)
    // when present, so stubbing that attribute drives the handler without a live section tree.
    private val itemInfo = mock(classOf[ItemSectionInfo])
    when(itemInfo.getItem).thenReturn(item)
    when(itemInfo.getItemId).thenReturn(ItemIdValue)
    when(info.getAttribute(classOf[ItemSectionInfo])).thenReturn(itemInfo)
    when(topicSelections.getCheckedSet(info)).thenReturn(checkedTopics.asJava)
    when(hierarchyService.getTopicIdsWithKeyResource(item))
      .thenReturn(existingTopics.asJava)

    val section: HierarchyTreeSection = new HierarchyTreeSection()
    setField(section, "hierarchyService", hierarchyService)
    setField(section, "topicSelections", topicSelections)
    setField(section, "receiptService", mock(classOf[ReceiptService]))

    def grantHierarchyPermission(topicUuid: String, permission: Boolean): Unit =
      when(hierarchyService.hasModifyKeyResourceAccess(topicUuid))
        .thenReturn(java.lang.Boolean.valueOf(permission))

    def verifyKeyResourcesUnchanged(): Unit = {
      verify(hierarchyService, never()).deleteKeyResources(any(classOf[Item]))
      verify(hierarchyService, never())
        .deleteKeyResources(any(classOf[HierarchyCompoundUuid]), any())
      verify(hierarchyService, never()).addKeyResource(any(), any())
    }
  }

  describe("addToHierarchy") {
    it("removes the item from unchecked topics") {
      val f = new Fixture(Set.empty, Set(TopicUuid))
      f.grantHierarchyPermission(TopicUuid, permission = true)

      f.section.addToHierarchy(f.info)

      verify(f.hierarchyService).deleteKeyResources(
        HierarchyCompoundUuid.applyWithLegacyFormat(TopicUuid),
        f.item.getItemId
      )
      verify(f.hierarchyService, never()).deleteKeyResources(any(classOf[Item]))
      verify(f.hierarchyService, never()).addKeyResource(any(), any())
    }

    it("adds the item to a newly checked topic") {
      val f = new Fixture(Set(TopicUuid), Set.empty)
      f.grantHierarchyPermission(TopicUuid, permission = true)

      f.section.addToHierarchy(f.info)

      verify(f.hierarchyService)
        .addKeyResource(HierarchyCompoundUuid.applyWithLegacyFormat(TopicUuid), ItemIdValue)
      verify(f.hierarchyService, never()).deleteKeyResources(any(classOf[Item]))
      verify(f.hierarchyService, never())
        .deleteKeyResources(any(classOf[HierarchyCompoundUuid]), any())
    }

    it("rejects adding to a topic without MODIFY_KEY_RESOURCE permission") {
      val f = new Fixture(Set(TopicUuid), Set.empty)
      f.grantHierarchyPermission(TopicUuid, permission = false)

      assertThrows[PrivilegeRequiredException](f.section.addToHierarchy(f.info))
      f.verifyKeyResourcesUnchanged()
    }

    it("skips unauthorized removals without blocking authorized additions") {
      val f = new Fixture(Set(OtherTopicUuid), Set(TopicUuid))
      f.grantHierarchyPermission(TopicUuid, permission = false)
      f.grantHierarchyPermission(OtherTopicUuid, permission = true)

      f.section.addToHierarchy(f.info)

      verify(f.hierarchyService, never()).deleteKeyResources(any(classOf[Item]))
      verify(f.hierarchyService, never())
        .deleteKeyResources(any(classOf[HierarchyCompoundUuid]), any())
      verify(f.hierarchyService)
        .addKeyResource(HierarchyCompoundUuid.applyWithLegacyFormat(OtherTopicUuid), ItemIdValue)
    }

    it("leaves existing key resources unchanged when still checked") {
      val f = new Fixture(Set(TopicUuid), Set(TopicUuid))
      f.grantHierarchyPermission(TopicUuid, permission = true)

      f.section.addToHierarchy(f.info)

      f.verifyKeyResourcesUnchanged()
    }
  }
}
