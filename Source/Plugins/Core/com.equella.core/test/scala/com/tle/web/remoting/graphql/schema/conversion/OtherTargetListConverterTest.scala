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

package com.tle.web.remoting.graphql.schema.conversion

import com.tle.beans.entity.{BaseEntity, Schema}
import com.tle.beans.entity.itemdef.ItemDefinition
import com.tle.beans.item.ItemStatus
import com.tle.common.security.WorkflowTaskTarget
import com.tle.common.workflow.Workflow
import com.tle.web.remoting.graphql.SecurityTestFixtures._
import com.tle.web.remoting.graphql.schema.conversion.OtherTargetListConverter.toTargetListMap
import com.tle.web.remoting.graphql.schema.types.{
  OtherTargetList,
  OtherTargetListType,
  TargetListEntry
}
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class OtherTargetListConverterTest extends AnyFunSpec with Matchers with GivenWhenThen {

  private val COLLECTION_ID = 7L

  private val GRANT = TargetListEntry(
    granted = true,
    overridden = false,
    privilege = ViewItemPrivilege,
    who = TestUser
  )

  private def collection = new ItemDefinition(COLLECTION_ID)

  private def statusList(status: Option[String]) =
    OtherTargetList(OtherTargetListType.ITEM_STATUS, itemStatus = status, entries = List(GRANT))

  private def metadataList(ruleId: Option[String]) =
    OtherTargetList(
      OtherTargetListType.ITEM_METADATA,
      metadataRuleId = ruleId,
      entries = List(GRANT)
    )

  private def taskList(taskId: Option[String]) =
    OtherTargetList(OtherTargetListType.WORKFLOW_TASK, taskId = taskId, entries = List(GRANT))

  /** The message of the exception thrown when converting `list` for `entity`. */
  private def rejectionOf(list: OtherTargetList, entity: BaseEntity): String =
    the[IllegalArgumentException].thrownBy(toTargetListMap(List(list), entity)).getMessage

  describe("OtherTargetListConverter.toTargetListMap") {

    it("returns an empty map when there are no lists") {
      toTargetListMap(List.empty, collection) shouldBe empty
    }

    it("round-trips every item status and a metadata rule through OtherTargetList.fromMap") {
      Given("a list for each item status and one for a metadata rule")
      val lists =
        ItemStatus.values.toList.map(status => statusList(Some(status.exactString))) :+
          metadataList(Some(MetadataRuleId))

      When("converting them to the legacy map and back")
      val result = OtherTargetList.fromMap(toTargetListMap(lists, collection))

      Then("the same lists come back")
      result should contain theSameElementsAs lists
    }

    it("keys a workflow task list by the workflow's ID and the task ID") {
      Given("a workflow task list")
      val list = taskList(Some(WorkflowTaskId))

      When("converting it for a workflow")
      val result = toTargetListMap(List(list), new Workflow(WorkflowId))

      Then("its entries are found under the workflow task key")
      result should have size 1
      val key = new WorkflowTaskTarget(WorkflowId, WorkflowTaskId)
      TargetListEntry.fromTargetList(result.get(key)) shouldBe list.entries
    }

    it("rejects an item status list without an item status") {
      rejectionOf(statusList(None), collection) should include("missing its itemStatus")
    }

    it("rejects a metadata rule list without a rule ID") {
      rejectionOf(metadataList(None), collection) should include("missing its metadataRuleId")
    }

    it("rejects a workflow task list without a task ID") {
      rejectionOf(taskList(None), new Workflow(WorkflowId)) should include("missing its taskId")
    }

    it("rejects an unknown item status") {
      rejectionOf(statusList(Some("PUBLISHED")), collection) should include(
        "Unknown item status 'PUBLISHED'"
      )
    }

    it("rejects an item status list for an entity which is not a collection") {
      rejectionOf(statusList(Some(ItemStatus.LIVE.exactString)), new Schema(1L)) should include(
        "only apply to collections, not to Schema"
      )
    }

    it("rejects a metadata rule list for an entity which is not a collection") {
      rejectionOf(metadataList(Some(MetadataRuleId)), new Workflow(WorkflowId)) should include(
        "only apply to collections, not to Workflow"
      )
    }
  }
}
