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
import io.github.openequella.graphql.api.WorkflowApiMutationsTestHelper._
import io.github.openequella.graphql.api.views.{
  BaseEntityReferenceView,
  WorkflowEditView,
  WorkflowView
}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.{
  aReferencedEntityId,
  aStableEntity,
  copyWithName,
  getEntityName,
  withClonedEntity
}
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.loginToRestInstitution
import io.github.openequella.graphql.test.behaviours.{
  BaseEntityMutationBehaviours,
  CloneBehaviourConfig,
  CreateBehaviourConfig,
  DeleteBehaviourConfig,
  EditBehaviourConfig,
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

  private val RenamedWorkflow = "Renamed by WorkflowApiMutationsTest"

  // The workflow edited is a clone of one imported with the institution, so saving it also round
  // trips that workflow's tree of nodes.
  private val editConfig = EditBehaviourConfig[WorkflowEditView, WorkflowView](
    entityName = "workflow",
    withEntityToEdit = withClonedWorkflow,
    stableEntityIdFn = () => aWorkflow.id,
    startEditFn = WorkflowApi.startEdit(_)(_),
    cancelEditFn = WorkflowApi.cancelEdit(_)(_),
    cancelEditForcedFn = WorkflowApi.cancelEditForced(_)(_),
    stopEditFn = WorkflowApi.stopEdit(_)(_),
    stopEditAndUnlockFn = WorkflowApi.stopEditAndUnlock(_)(_),
    getByIdFn = WorkflowApi.getById(_)(_),
    editedIdFn = _.workflow.details.id,
    stagingIdFn = _.stagingId,
    savedIdFn = _.details.id,
    copyWithIdFn = (edit, id) =>
      edit.copy(workflow = edit.workflow.copy(details = edit.workflow.details.copy(id = id))),
    changeFn = edit =>
      edit.copy(workflow =
        edit.workflow.copy(details = copyWithName(edit.workflow.details, RenamedWorkflow))
      ),
    assertChanged = saved => getEntityName(saved.details).value shouldBe RenamedWorkflow
  )

  private val createConfig = CreateBehaviourConfig[WorkflowEditView](
    entityName = "workflow",
    startCreateFn = WorkflowApi.startCreate()(_),
    buildDetailsFn = buildNewWorkflowDetails(_),
    addFn = WorkflowApi.add(_)(_),
    addAndLockFn = WorkflowApi.addAndLock(_)(_),
    cancelEditForcedFn = WorkflowApi.cancelEditForced(_)(_),
    deleteFn = WorkflowApi.delete(_)(_),
    expectedName = "Test Workflow",
    nameByIdFn = (id, c) => getWorkflowName(WorkflowApi.getById(id)(c).value),
    isLockedFn = (id, c) => isWorkflowLockedForEditing(id)(c)
  )

  describe("startEdit") {
    startEditBehaviour(editConfig)
  }

  describe("cancelEdit/cancelEditForced") {
    cancelEditBehaviour(editConfig)
  }

  describe("stopEdit/stopEditAndUnlock") {
    stopEditBehaviour(editConfig)
  }

  describe("startCreate") {
    startCreateBehaviour(createConfig)
  }

  describe("add") {
    addBehaviour(createConfig)
  }

  describe("importWorkflow") {
    importBehaviour(
      ImportBehaviourConfig[WorkflowEditView, WorkflowView](
        entityName = "workflow",
        getFirstEntityFn = () => aWorkflow,
        exportFn = WorkflowApi.exportWorkflow(_)(_),
        importFn = WorkflowApi.importWorkflow(_)(_),
        importedUuid = _.workflow.details.uuid,
        importedStagingId = _.stagingId,
        stopEditAndUnlockFn = WorkflowApi.stopEditAndUnlock(_)(_),
        savedIdFn = _.details.id,
        deleteFn = WorkflowApi.delete(_)(_)
      )
    )
  }

  describe("delete/deleteWithReferenceCheck") {
    deleteBehaviour(
      DeleteBehaviourConfig(
        entityName = "workflow",
        withEntityToDelete = withClonedWorkflow,
        getByIdFn = WorkflowApi.getById(_)(_),
        deleteFn = WorkflowApi.delete(_)(_),
        deleteWithReferenceCheckFn = WorkflowApi.deleteWithReferenceCheck(_)(_),
        referencedEntityIdFn = Some(() => aReferencedWorkflowId)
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
