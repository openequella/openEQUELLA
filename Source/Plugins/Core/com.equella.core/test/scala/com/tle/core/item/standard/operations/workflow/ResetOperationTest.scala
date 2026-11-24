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

package com.tle.core.item.standard.operations.workflow

import com.tle.beans.item.{HistoryEvent, Item, ItemStatus}
import com.tle.common.i18n.CurrentLocale
import com.tle.common.security.Privilege
import com.tle.common.workflow.Workflow
import com.tle.common.workflow.node.SerialNode
import com.tle.core.item.standard.operations.CurrentUserFixture
import com.tle.core.item.standard.operations.ItemOperationFixtures._
import com.tle.core.notification.NotificationService
import com.tle.core.security.TLEAclManager
import com.tle.core.workflow.service.{TaskStatisticsService, WorkflowService}
import com.tle.exceptions.AccessDeniedException
import com.tle.web.resources.{PluginResourceHelper, ResourcesService}
import org.mockito.ArgumentMatchers.any
import org.mockito.MockedStatic
import org.mockito.Mockito.{mock, mockStatic, RETURNS_SMART_NULLS}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import scala.jdk.CollectionConverters._
import scala.util.chaining.scalaUtilChainingOps

class ResetOperationTest extends AnyFunSpec with Matchers with CurrentUserFixture {
  private var stubbedLocale: MockedStatic[CurrentLocale]       = _
  private var stubbedResources: MockedStatic[ResourcesService] = _

  override def beforeEach(): Unit = {
    super.beforeEach()
    stubMessageLookups()
  }

  override def afterEach(): Unit =
    try {
      stubbedLocale.close()
      stubbedResources.close()
    } finally super.afterEach()

  /** Message text is irrelevant here, but building it needs the plugin framework. Smart nulls make
    * the lookups return empty strings rather than null, as real messages are never null.
    */
  private def stubMessageLookups(): Unit = {
    stubbedLocale = mockStatic(classOf[CurrentLocale], RETURNS_SMART_NULLS)
    stubbedResources = mockStatic(classOf[ResourcesService])
    stubbedResources
      .when(() => ResourcesService.getResourceHelper(any[Object]()))
      .thenReturn(mock(classOf[PluginResourceHelper], RETURNS_SMART_NULLS))
  }

  describe("a reset of an item whose collection has a workflow") {
    it("is refused when the user lacks MANAGE_WORKFLOW on that workflow") {
      asOrdinaryUser()
      val item = itemInCollectionWithWorkflow(ItemStatus.LIVE)

      an[AccessDeniedException] should be thrownBy resetOf(item, aclGranting()).execute()
      item.getStatus shouldBe ItemStatus.LIVE
    }

    it("restarts the workflow when the user holds MANAGE_WORKFLOW on that workflow") {
      asOrdinaryUser()
      val item = itemInCollectionWithWorkflow(ItemStatus.LIVE)

      resetOf(item, aclGranting(Privilege.MANAGE_WORKFLOW)).execute()

      item.getHistory.asScala.map(_.getType) should contain(HistoryEvent.Type.resetworkflow)
    }
  }

  describe("a reset of an item whose collection has no workflow") {
    it("is refused for a user, whatever their privileges") {
      asOrdinaryUser()
      val item = itemInCollectionWithoutWorkflow(ItemStatus.LIVE)

      an[AccessDeniedException] should be thrownBy resetOf(item, aclGrantingEverything).execute()
      item.getStatus shouldBe ItemStatus.LIVE
    }

    it("lets the system user release an item stranded in moderation") {
      asSystemUser()
      val item = itemInCollectionWithoutWorkflow(ItemStatus.MODERATING)

      resetOf(item, aclGrantingEverything).execute()

      item.getStatus shouldBe ItemStatus.LIVE
      item.isModerating shouldBe false
    }
  }

  private def itemInCollectionWithWorkflow(status: ItemStatus): Item =
    itemIn(collection(Some(workflowWithEmptyRoot)), status)

  private def itemInCollectionWithoutWorkflow(status: ItemStatus): Item =
    itemIn(collection(None), status)

  /** An empty root completes at once, so the item goes straight back to live. */
  private def workflowWithEmptyRoot: Workflow =
    new Workflow().tap(_.setRoot(new SerialNode))

  private def resetOf(item: Item, acl: TLEAclManager): ResetOperation =
    runningOn(item)(new ResetOperationWithMockedServices(acl))

  /** Fills the field-injected collaborators the reset touches with inert mocks. */
  private final class ResetOperationWithMockedServices(acl: TLEAclManager)
      extends ResetOperation(acl) {
    workflowService = mock(classOf[WorkflowService])
    taskStatsService = mock(classOf[TaskStatisticsService])
    notificationService = mock(classOf[NotificationService])
  }
}
