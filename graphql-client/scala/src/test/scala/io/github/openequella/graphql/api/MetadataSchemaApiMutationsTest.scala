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
import io.github.openequella.graphql.api.MetadataSchemaApiMutationsTestHelper._
import io.github.openequella.graphql.api.views.{MetadataSchemaEditView, MetadataSchemaView}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.{
  aReferencedEntityId,
  aStableEntity,
  copyWithName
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

/** Tests for the mutation operations in the MetadataSchemaApi.
  *
  * These tests cover state-changing operations for metadata schemas, including starting edit
  * sessions, creating new schemas, and cancelling edits.
  */
class MetadataSchemaApiMutationsTest extends GraphQLApiSpec with BaseEntityMutationBehaviours {
  private implicit val cfg: ClientConfiguration = loginToRestInstitution()

  /** The ID of a metadata schema which is referenced by a collection, if the institution has one.
    */
  private def aReferencedSchemaId: Option[Long] =
    aReferencedEntityId("collection")(
      CollectionDefinitionApi.listCollections _,
      CollectionDefinitionApi.getById(_)
    )(_.schemaId)

  private val RenamedSchema = "Renamed by MetadataSchemaApiMutationsTest"

  private val editConfig = EditBehaviourConfig[MetadataSchemaEditView, MetadataSchemaView](
    entityName = "metadata schema",
    withEntityToEdit = withTestSchema(),
    stableEntityIdFn = () => aStableEntity("metadata schemas")(MetadataSchemaApi.listSchemas _).id,
    startEditFn = MetadataSchemaApi.startEdit(_)(_),
    cancelEditFn = MetadataSchemaApi.cancelEdit(_)(_),
    cancelEditForcedFn = MetadataSchemaApi.cancelEditForced(_)(_),
    stopEditFn = MetadataSchemaApi.stopEdit(_)(_),
    stopEditAndUnlockFn = MetadataSchemaApi.stopEditAndUnlock(_)(_),
    getByIdFn = MetadataSchemaApi.getById(_)(_),
    editedIdFn = _.schema.details.id,
    stagingIdFn = _.stagingId,
    savedIdFn = _.details.id,
    copyWithIdFn = (edit, id) =>
      edit.copy(schema = edit.schema.copy(details = edit.schema.details.copy(id = id))),
    changeFn = edit =>
      edit.copy(schema =
        edit.schema.copy(details = copyWithName(edit.schema.details, RenamedSchema))
      ),
    assertChanged = getSchemaName(_).value shouldBe RenamedSchema
  )

  private val createConfig = CreateBehaviourConfig[MetadataSchemaEditView](
    entityName = "metadata schema",
    startCreateFn = MetadataSchemaApi.startCreate()(_),
    buildDetailsFn = buildNewSchemaDetails(_),
    addFn = MetadataSchemaApi.add(_)(_),
    addAndLockFn = MetadataSchemaApi.addAndLock(_)(_),
    cancelEditForcedFn = MetadataSchemaApi.cancelEditForced(_)(_),
    deleteFn = MetadataSchemaApi.delete(_)(_),
    expectedName = "Test Schema",
    nameByIdFn = (id, c) => getSchemaName(MetadataSchemaApi.getById(id)(c).value),
    isLockedFn = (id, c) => isSchemaLockedForEditing(id)(c)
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

  describe("delete/deleteWithReferenceCheck") {
    deleteBehaviour(
      DeleteBehaviourConfig(
        entityName = "metadata schema",
        withEntityToDelete = withTestSchema(name = "Schema to Delete"),
        getByIdFn = MetadataSchemaApi.getById(_)(_),
        deleteFn = MetadataSchemaApi.delete(_)(_),
        deleteWithReferenceCheckFn = MetadataSchemaApi.deleteWithReferenceCheck(_)(_),
        referencedEntityIdFn = Some(() => aReferencedSchemaId)
      )
    )
  }

  describe("clone") {
    cloneBehaviour(
      CloneBehaviourConfig(
        entityName = "metadata schema",
        getFirstEntityFn = () => aStableEntity("metadata schemas")(MetadataSchemaApi.listSchemas _),
        getDetailsFn = MetadataSchemaApi.getById(_)(_).map(_.details),
        cloneFn = MetadataSchemaApi.clone(_)(_),
        deleteFn = MetadataSchemaApi.delete(_)(_)
      )
    )
  }

  describe("importSchema") {
    importBehaviour(
      ImportBehaviourConfig[MetadataSchemaEditView, MetadataSchemaView](
        entityName = "metadata schema",
        getFirstEntityFn = () => aStableEntity("metadata schemas")(MetadataSchemaApi.listSchemas _),
        exportFn = MetadataSchemaApi.exportSchema(_)(_),
        importFn = MetadataSchemaApi.importSchema(_)(_),
        importedUuid = _.schema.details.uuid,
        importedStagingId = _.stagingId,
        stopEditAndUnlockFn = MetadataSchemaApi.stopEditAndUnlock(_)(_),
        savedIdFn = _.details.id,
        deleteFn = MetadataSchemaApi.delete(_)(_)
      )
    )
  }
}
