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

package io.github.openequella.graphql.api

import io.github.openequella.graphql.ClientConfiguration
import io.github.openequella.graphql.api.views.{BaseEntityReferenceView, WorkflowView}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.aStableEntity
import io.github.openequella.graphql.test.TestHelper._
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks
import org.scalatest.{EitherValues, GivenWhenThen, OptionValues}

/** Tests for the query operations in the WorkflowApi.
  */
class WorkflowApiQueriesTest
    extends AnyFunSpec
    with ExportTestBehaviours
    with CrossInstitutionTestBehaviours
    with Matchers
    with GivenWhenThen
    with EitherValues
    with OptionValues
    with TableDrivenPropertyChecks {
  private implicit val cfg: ClientConfiguration = loginToRestInstitution()

  private def aWorkflow: BaseEntityReferenceView =
    aStableEntity("workflows")(WorkflowApi.listWorkflows _)

  describe("listWorkflows") {
    it("returns the workflows of the institution") {
      When("calling listWorkflows")
      val result = WorkflowApi.listWorkflows()

      Then("returns a list of BaseEntityReferenceView")
      val workflows = result.value
      workflows should not be empty
      all(workflows.map(_.id)) should be > 0L
      all(workflows.map(_.uuid)) should not be empty
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(WorkflowApi.listWorkflows()(_))
    }
  }

  describe("getIdByUuid") {
    it("returns the ID for a valid workflow UUID") {
      Given("a valid workflow UUID")
      val workflow = aWorkflow

      When("calling getIdByUuid with the workflow UUID")
      val result = WorkflowApi.getIdByUuid(workflow.uuid)

      Then("returns the workflow ID")
      result.value shouldBe workflow.id
    }

    it("returns a NotFoundError for an invalid workflow UUID") {
      Given("an invalid workflow UUID")
      val invalidUuid = INVALID_ENTITY_UUID

      When("calling getIdByUuid with the invalid UUID")
      val result = WorkflowApi.getIdByUuid(invalidUuid)

      Then("returns a NotFoundError")
      assertNotFoundError(result)
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(WorkflowApi.getIdByUuid("some-uuid")(_))
    }
  }

  describe("getById") {
    it("retrieves a workflow by its ID") {
      Given("a valid workflow ID")
      val workflow = aWorkflow

      When("calling getById with the workflow ID")
      val result = WorkflowApi.getById(workflow.id)

      Then("returns the workflow")
      val fetchedWorkflow = result.value
      fetchedWorkflow.details.id shouldBe workflow.id
      fetchedWorkflow.details.uuid shouldBe workflow.uuid
    }

    it("returns a NotFoundError for an invalid workflow ID") {
      Given("an invalid workflow ID")
      val invalidWorkflowId = INVALID_ENTITY_ID

      When("calling getById with the invalid workflow ID")
      val result = WorkflowApi.getById(invalidWorkflowId)

      Then("returns a NotFoundError")
      assertNotFoundError(result)
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(WorkflowApi.getById(1)(_))
    }

    crossInstitutionBehavior(
      CrossInstitutionBehaviorConfig[WorkflowView](
        entityName = "workflow",
        entityId = () => aWorkflow.id,
        lookup = (id, session) => WorkflowApi.getById(id)(session),
        assertFound = _.value.details.id should be > 0L,
        assertNotFound = assertNotFoundError
      )
    )
  }

  describe("exportWorkflow") {
    exportBehavior(
      ExportBehaviorConfig(
        entityName = "workflow",
        getFirstIdFn = () => aWorkflow.id,
        exportFn = WorkflowApi.exportWorkflow(_)(_),
        exportWithSecurityFn = WorkflowApi.exportWorkflowWithSecurity(_)(_),
        expectedEntityClass = "com.tle.common.workflow.Workflow"
      )
    )
  }
}
