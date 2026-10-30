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
import io.github.openequella.graphql.api.views.{BaseEntityReferenceView, WorkflowEditView}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.{
  aReferencedEntityId,
  aStableEntity,
  withClonedEntity
}
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.loginToRestInstitution
import io.github.openequella.graphql.test.behaviours.{
  BaseEntityMutationBehaviours,
  CloneBehaviourConfig,
  DeleteBehaviourConfig,
  ImportBehaviourConfig
}

/** Tests for the mutation operations in the WorkflowApi.
  */
class WorkflowApiMutationsTest extends GraphQLApiSpec with BaseEntityMutationBehaviours {
  private implicit val cfg: ClientConfiguration = loginToRestInstitution()

  /** A workflow imported with the institution, which the concurrently running suites will not
    * delete.
    */
  private def aWorkflow: BaseEntityReferenceView =
    aStableEntity("workflows")(WorkflowApi.listWorkflows _)

  /** The ID of a workflow which is referenced by a collection, if the institution has one. */
  private def aReferencedWorkflowId: Option[Long] =
    aReferencedEntityId("collection")(
      CollectionDefinitionApi.listCollections _,
      CollectionDefinitionApi.getById(_)
    )(_.workflowId)

  /** Clones a workflow for the test body to work with, deleting the clone afterwards if the test
    * has not already done so.
    */
  private def withClonedWorkflow(test: BaseEntityReferenceView => Unit): Unit =
    withClonedEntity(aWorkflow.id, WorkflowApi.clone(_), WorkflowApi.delete(_))(test)

  describe("importWorkflow") {
    importBehaviour(
      ImportBehaviourConfig[WorkflowEditView](
        entityName = "workflow",
        getFirstEntityFn = () => aWorkflow,
        exportFn = WorkflowApi.exportWorkflow(_)(_),
        importFn = WorkflowApi.importWorkflow(_)(_),
        importedUuid = _.workflow.details.uuid,
        importedStagingId = _.stagingId
      )
    )
  }

  describe("delete/deleteWithReferenceCheck") {
    deleteBehaviour(
      DeleteBehaviourConfig(
        entityName = "workflow",
        withEntityToDelete = withClonedWorkflow,
        referencedEntityIdFn = () => aReferencedWorkflowId,
        getByIdFn = WorkflowApi.getById(_)(_),
        deleteFn = WorkflowApi.delete(_)(_),
        deleteWithReferenceCheckFn = WorkflowApi.deleteWithReferenceCheck(_)(_)
      )
    )
  }

  describe("clone") {
    cloneBehaviour(
      CloneBehaviourConfig(
        entityName = "workflow",
        getFirstEntityFn = () => aWorkflow,
        getDetailsFn = WorkflowApi.getById(_)(_).map(_.details),
        cloneFn = WorkflowApi.clone(_)(_),
        deleteFn = WorkflowApi.delete(_)(_)
      )
    )
  }
}
