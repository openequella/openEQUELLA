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
import io.github.openequella.graphql.api.views.WorkflowEditView
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.aStableEntity
import io.github.openequella.graphql.test.TestHelper.loginToRestInstitution
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{EitherValues, GivenWhenThen}

/** Tests for the mutation operations in the WorkflowApi.
  */
class WorkflowApiMutationsTest
    extends AnyFunSpec
    with ImportTestBehaviours
    with Matchers
    with GivenWhenThen
    with EitherValues {
  private implicit val cfg: ClientConfiguration = loginToRestInstitution()

  describe("importWorkflow") {
    importBehavior(
      ImportBehaviorConfig[WorkflowEditView](
        entityName = "workflow",
        getFirstEntityFn = () => aStableEntity("workflows")(WorkflowApi.listWorkflows _),
        exportFn = WorkflowApi.exportWorkflow(_)(_),
        importFn = WorkflowApi.importWorkflow(_)(_),
        importedUuid = _.workflow.details.uuid,
        importedStagingId = _.stagingId
      )
    )
  }
}
