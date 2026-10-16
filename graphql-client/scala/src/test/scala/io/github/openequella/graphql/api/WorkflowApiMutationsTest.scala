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
import io.github.openequella.graphql.test.TestHelper.{
  assertAccessDeniedError,
  checkApiError,
  loginToRestInstitution
}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{EitherValues, GivenWhenThen}

/** Tests for the mutation operations in the WorkflowApi.
  */
class WorkflowApiMutationsTest
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with EitherValues {
  private implicit val cfg: ClientConfiguration = loginToRestInstitution()

  describe("importWorkflow") {
    it("imports a workflow from a zip file, returning an editable entity") {
      Given("a valid workflow export")
      val workflow = WorkflowApi
        .listWorkflows()
        .value
        .minByOption(_.id)
        .getOrElse(fail("This institution has no workflows"))
      val exportBytes = WorkflowApi.exportWorkflow(workflow.id).value

      When("calling importWorkflow with the exported bytes")
      val result = WorkflowApi.importWorkflow(exportBytes)

      Then("returns the exported workflow ready for editing in a staging area")
      val editView = result.value
      editView.workflow.details.uuid shouldBe workflow.uuid
      editView.workflow.nodes should not be empty
      editView.stagingId should not be empty

      // TODO: Once workflows support stopEdit, complete the import by persisting it and then
      // deleting it, as the import tests for the other entity types do.
    }

    it("returns an error for invalid (non-zip) bytes") {
      Given("invalid bytes that are not a zip file")
      val invalidBytes = "this is not a zip file".getBytes("UTF-8")

      When("calling importWorkflow with the invalid bytes")
      val result = WorkflowApi.importWorkflow(invalidBytes)

      Then("returns an InternalError indicating the import failed")
      checkApiError(result) shouldBe a[InternalError]
    }

    it("denies access when not authenticated") {
      val dummyBytes = Array[Byte](0, 1, 2, 3)
      assertAccessDeniedError(WorkflowApi.importWorkflow(dummyBytes)(_))
    }
  }
}
