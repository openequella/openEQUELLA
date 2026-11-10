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

package com.tle.web.hierarchy.itemlist

import com.tle.beans.item.ItemId
import com.tle.core.hierarchy.HierarchyService
import com.tle.exceptions.PrivilegeRequiredException
import com.tle.web.api.browsehierarchy.HierarchyCompoundUuid
import com.tle.web.sections.SectionInfo
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{mock, never, verify, when}
import org.scalatest.funspec.AnyFunSpec

/** Tests for the MODIFY_KEY_RESOURCE check in the [[AddOrDeleteKeyResourceLink]] event handlers.
  */
class AddOrDeleteKeyResourceLinkTest extends AnyFunSpec {

  private val TopicUuid   = "ec053096-1957-43aa-89f4-2494edf09888"
  private val ItemIdValue = new ItemId("9168dc37-e536-e888-a29f-a153409f9031", 1)

  private def mockSection(hierarchyService: HierarchyService): AddOrDeleteKeyResourceLink = {
    val section               = new AddOrDeleteKeyResourceLink()
    val hierarchyServiceField =
      classOf[AddOrDeleteKeyResourceLink].getDeclaredField("hierarchyService")
    hierarchyServiceField.setAccessible(true)
    hierarchyServiceField.set(section, hierarchyService)
    section
  }

  private def mockHierarchyService(hasPermission: Boolean): HierarchyService = {
    val hierarchyService = mock(classOf[HierarchyService])
    when(hierarchyService.hasModifyKeyResourceAccess(TopicUuid))
      .thenReturn(java.lang.Boolean.valueOf(hasPermission))
    hierarchyService
  }

  describe("removeKeyResource") {
    it("rejects removal without MODIFY_KEY_RESOURCE permission") {
      val hierarchyService = mockHierarchyService(hasPermission = false)
      val section          = mockSection(hierarchyService)

      assertThrows[PrivilegeRequiredException](
        section.removeKeyResource(mock(classOf[SectionInfo]), ItemIdValue, TopicUuid)
      )

      verify(hierarchyService, never()).deleteKeyResources(any(), any())
    }

    it("removes the key resource when permission is granted") {
      val hierarchyService = mockHierarchyService(hasPermission = true)
      val section          = mockSection(hierarchyService)

      section.removeKeyResource(mock(classOf[SectionInfo]), ItemIdValue, TopicUuid)

      verify(hierarchyService).deleteKeyResources(
        HierarchyCompoundUuid.applyWithLegacyFormat(TopicUuid),
        ItemIdValue
      )
    }
  }

  describe("addAsKeyResource") {
    it("rejects addition without MODIFY_KEY_RESOURCE permission") {
      val hierarchyService = mockHierarchyService(hasPermission = false)
      val section          = mockSection(hierarchyService)

      assertThrows[PrivilegeRequiredException](
        section.addAsKeyResource(mock(classOf[SectionInfo]), ItemIdValue, TopicUuid)
      )

      verify(hierarchyService, never()).addKeyResource(any(), any())
    }

    it("adds the key resource when permission is granted") {
      val hierarchyService = mockHierarchyService(hasPermission = true)
      when(hierarchyService.hasKeyResource(any(), any())).thenReturn(false)
      val section = mockSection(hierarchyService)

      section.addAsKeyResource(mock(classOf[SectionInfo]), ItemIdValue, TopicUuid)

      verify(hierarchyService).addKeyResource(
        HierarchyCompoundUuid.applyWithLegacyFormat(TopicUuid),
        ItemIdValue
      )
    }
  }
}
