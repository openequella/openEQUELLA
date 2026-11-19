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

package com.tle.core.item.standard.operations

import com.tle.beans.entity.itemdef.ItemDefinition
import com.tle.beans.item.{Item, ItemStatus}
import com.tle.common.security.Privilege
import com.tle.common.workflow.Workflow
import com.tle.core.collection.service.ItemDefinitionService
import com.tle.core.item.operations.ItemOperationParams
import com.tle.core.item.standard.ItemOperationFactory
import com.tle.core.item.standard.operations.ItemOperationFixtures._
import com.tle.core.item.standard.operations.workflow.InsecureResetOperation
import com.tle.core.security.TLEAclManager
import com.tle.exceptions.AccessDeniedException
import org.mockito.Mockito.{mock, when}
import org.scalatest.LoneElement
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import scala.jdk.CollectionConverters._
import scala.util.chaining.scalaUtilChainingOps

class MoveDirectOperationTest
    extends AnyFunSpec
    with Matchers
    with LoneElement
    with CurrentUserFixture {
  private val sourceWorkflowId = 1L
  private val targetWorkflowId = 2L

  describe("moving an item in moderation to a collection with a different workflow") {
    it("is refused when the user lacks CREATE_ITEM on the target collection") {
      asOrdinaryUser()
      val source    = collectionWithWorkflow(sourceWorkflowId)
      val item      = itemIn(source, ItemStatus.MODERATING)
      val operation = moveOf(item, collectionWithWorkflow(targetWorkflowId), aclGranting())

      an[AccessDeniedException] should be thrownBy operation.execute()
      item.getItemDefinition shouldBe source
      queuedOperations(operation) shouldBe empty
    }

    it("queues an insecure reset of the workflow, granted only CREATE_ITEM") {
      asOrdinaryUser()
      val item      = itemIn(collectionWithWorkflow(sourceWorkflowId), ItemStatus.MODERATING)
      val target    = collectionWithWorkflow(targetWorkflowId)
      val operation = moveOf(item, target, aclGranting(Privilege.CREATE_ITEM))

      operation.execute()

      item.getItemDefinition shouldBe target
      queuedOperations(operation).loneElement shouldBe an[InsecureResetOperation]
    }
  }

  /** Move only resets when the workflows differ, which it judges by id. */
  private def collectionWithWorkflow(workflowId: Long): ItemDefinition =
    collection(Some(new Workflow().tap(_.setId(workflowId))))

  /** The params only create their operation list when the first operation is queued. */
  private def queuedOperations(operation: MoveDirectOperationWithMockedServices) =
    Option(operation.getParams.getOperations).map(_.asScala.toList).getOrElse(Nil)

  private def moveOf(
      item: Item,
      target: ItemDefinition,
      acl: TLEAclManager
  ): MoveDirectOperationWithMockedServices =
    runningOn(item)(new MoveDirectOperationWithMockedServices(acl, target))

  /** Resolves the target collection and queues inert resets, in place of the injected services. */
  private final class MoveDirectOperationWithMockedServices(
      acl: TLEAclManager,
      target: ItemDefinition
  ) extends MoveDirectOperation(acl, resetFactory, target.getUuid, false) {
    itemdefService = mock(classOf[ItemDefinitionService])
    when(itemdefService.getByUuid(target.getUuid)).thenReturn(target)

    override def getParams: ItemOperationParams = super.getParams
  }

  private def resetFactory: ItemOperationFactory =
    mock(classOf[ItemOperationFactory]).tap { factory =>
      when(factory.insecureReset()).thenReturn(mock(classOf[InsecureResetOperation]))
    }
}
