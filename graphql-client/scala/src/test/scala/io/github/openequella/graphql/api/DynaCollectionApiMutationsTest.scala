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
import io.github.openequella.graphql.api.DynaCollectionApiMutationsTestHelper._
import io.github.openequella.graphql.api.views.{
  BaseEntityReferenceView,
  DynaCollectionEditView,
  DynaCollectionView
}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.{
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

/** Tests for the mutation operations in the DynaCollectionApi.
  */
class DynaCollectionApiMutationsTest extends GraphQLApiSpec with BaseEntityMutationBehaviours {
  private implicit val cfg: ClientConfiguration = loginToRestInstitution()

  /** A dynamic collection imported with the institution, which the concurrently running suites will
    * not delete.
    */
  private def aDynaCollection: BaseEntityReferenceView =
    aStableEntity("dynamic collections")(DynaCollectionApi.listDynaCollections _)

  /** Clones a dynamic collection for the test body to work with, deleting the clone afterwards if
    * the test has not already done so.
    */
  private def withClonedDynaCollection(test: BaseEntityReferenceView => Unit): Unit =
    withClonedEntity(aDynaCollection.id, DynaCollectionApi.clone(_), DynaCollectionApi.delete(_))(
      test
    )

  private val RenamedDynaCollection = "Renamed by DynaCollectionApiMutationsTest"

  private val editConfig = EditBehaviourConfig[DynaCollectionEditView, DynaCollectionView](
    entityName = "dynamic collection",
    withEntityToEdit = withClonedDynaCollection,
    stableEntityIdFn = () => aDynaCollection.id,
    startEditFn = DynaCollectionApi.startEdit(_)(_),
    cancelEditFn = DynaCollectionApi.cancelEdit(_)(_),
    cancelEditForcedFn = DynaCollectionApi.cancelEditForced(_)(_),
    stopEditFn = DynaCollectionApi.stopEdit(_)(_),
    stopEditAndUnlockFn = DynaCollectionApi.stopEditAndUnlock(_)(_),
    getByIdFn = DynaCollectionApi.getById(_)(_),
    editedIdFn = _.dynaCollection.details.id,
    stagingIdFn = _.stagingId,
    savedIdFn = _.details.id,
    copyWithIdFn = (edit, id) =>
      edit.copy(dynaCollection =
        edit.dynaCollection.copy(details = edit.dynaCollection.details.copy(id = id))
      ),
    changeFn = edit =>
      edit.copy(dynaCollection =
        edit.dynaCollection
          .copy(details = copyWithName(edit.dynaCollection.details, RenamedDynaCollection))
      ),
    assertChanged = saved => getEntityName(saved.details).value shouldBe RenamedDynaCollection
  )

  private val createConfig = CreateBehaviourConfig[DynaCollectionEditView](
    entityName = "dynamic collection",
    startCreateFn = DynaCollectionApi.startCreate()(_),
    buildDetailsFn = buildNewDynaCollectionDetails(_),
    addFn = DynaCollectionApi.add(_)(_),
    addAndLockFn = DynaCollectionApi.addAndLock(_)(_),
    cancelEditForcedFn = DynaCollectionApi.cancelEditForced(_)(_),
    deleteFn = DynaCollectionApi.delete(_)(_),
    expectedName = "Test Dynamic Collection",
    nameByIdFn = (id, c) => getDynaCollectionName(DynaCollectionApi.getById(id)(c).value),
    isLockedFn = (id, c) => isDynaCollectionLockedForEditing(id)(c)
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

  describe("importDynaCollection") {
    importBehaviour(
      ImportBehaviourConfig[DynaCollectionEditView, DynaCollectionView](
        entityName = "dynamic collection",
        getFirstEntityFn = () => aDynaCollection,
        exportFn = DynaCollectionApi.exportDynaCollection(_)(_),
        importFn = DynaCollectionApi.importDynaCollection(_)(_),
        importedUuid = _.dynaCollection.details.uuid,
        importedStagingId = _.stagingId,
        stopEditAndUnlockFn = DynaCollectionApi.stopEditAndUnlock(_)(_),
        savedIdFn = _.details.id,
        deleteFn = DynaCollectionApi.delete(_)(_)
      )
    )
  }

  describe("delete/deleteWithReferenceCheck") {
    deleteBehaviour(
      DeleteBehaviourConfig(
        entityName = "dynamic collection",
        withEntityToDelete = withClonedDynaCollection,
        referencedEntityIdFn = () => None,
        getByIdFn = DynaCollectionApi.getById(_)(_),
        deleteFn = DynaCollectionApi.delete(_)(_),
        deleteWithReferenceCheckFn = DynaCollectionApi.deleteWithReferenceCheck(_)(_)
      )
    )
  }

  describe("clone") {
    cloneBehaviour(
      CloneBehaviourConfig(
        entityName = "dynamic collection",
        getFirstEntityFn = () => aDynaCollection,
        getDetailsFn = DynaCollectionApi.getById(_)(_).map(_.details),
        cloneFn = DynaCollectionApi.clone(_)(_),
        deleteFn = DynaCollectionApi.delete(_)(_)
      )
    )
  }
}
