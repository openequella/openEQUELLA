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
import io.github.openequella.graphql.api.views.{
  BaseEntityReferenceView,
  EntitySkeletonView,
  MetadataSchemaEditView,
  MetadataSchemaView
}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.{
  aReferencedEntityId,
  aStableEntity,
  copyWithName
}
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.{
  assertAccessDeniedError,
  checkApiError,
  loginToRestInstitution
}
import io.github.openequella.graphql.test.behaviours.{
  BaseEntityMutationBehaviours,
  CloneBehaviourConfig,
  DeleteBehaviourConfig,
  EditBehaviourConfig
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
    it("initiates creation of a new metadata schema") {
      When("calling startCreate")
      val result = MetadataSchemaApi.startCreate()

      Then("returns an EntitySkeletonView")
      result.isRight shouldBe true
      val skeleton = result.value
      skeleton shouldBe a[EntitySkeletonView]
      skeleton.uuid should not be empty
      skeleton.owner should not be empty
      skeleton.stagingId should not be empty
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(MetadataSchemaApi.startCreate()(_))
    }
  }

  describe("add") {
    it("creates a new metadata schema") {
      When("creating a new metadata schema with valid details")
      withTestSchema() { reference =>
        Then("the add result returns a valid BaseEntityReferenceView")
        reference shouldBe a[BaseEntityReferenceView]
        reference.id should be > 0L
        reference.uuid should not be empty
        reference.owner should not be empty

        And("the schema can be retrieved by its ID")
        val schema = MetadataSchemaApi.getById(reference.id).value
        getSchemaName(schema).value shouldBe "Test Schema"

        And("the schema is not locked for editing")
        isSchemaLockedForEditing(reference.id) shouldBe false
      }
    }

    it("can keep the schema locked after creation with addAndLock") {
      When("creating a new metadata schema with addAndLock")
      withTestSchemaLocked() { ref =>
        Then("the schema is locked for editing")
        isSchemaLockedForEditing(ref.id) shouldBe true
      }
    }

    it("denies access when not authenticated") {
      Given("a skeleton from startCreate (authenticated)")
      val skeleton = MetadataSchemaApi.startCreate().value

      And("a fully populated MetadataSchemaEditView")
      val newSchemaDetails = buildNewSchemaDetails(skeleton)
      assertAccessDeniedError(MetadataSchemaApi.add(newSchemaDetails)(_))
    }
  }

  describe("delete/deleteWithReferenceCheck") {
    deleteBehaviour(
      DeleteBehaviourConfig(
        entityName = "metadata schema",
        withEntityToDelete = withTestSchema(name = "Schema to Delete"),
        referencedEntityIdFn = () => aReferencedSchemaId,
        getByIdFn = MetadataSchemaApi.getById(_)(_),
        deleteFn = MetadataSchemaApi.delete(_)(_),
        deleteWithReferenceCheckFn = MetadataSchemaApi.deleteWithReferenceCheck(_)(_)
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
    it(
      "imports a metadata schema from a zip file, returning an editable entity ready for stopEdit"
    ) {
      Given("a valid metadata schema export")
      val schemaId    = getFirstSchemaId()
      val exportBytes = MetadataSchemaApi.exportSchema(schemaId).value

      When("calling importSchema with the exported bytes")
      val importResult = MetadataSchemaApi.importSchema(exportBytes)

      Then("returns a MetadataSchemaEditView ready for editing")
      importResult.isRight shouldBe true
      val editView = importResult.value
      editView shouldBe a[MetadataSchemaEditView]
      editView.stagingId should not be empty

      var persistedId: Option[Long] = None
      try {
        And("calling stopEdit completes the import and persists the schema")
        val savedResult = MetadataSchemaApi.stopEditAndUnlock(editView)
        savedResult.isRight shouldBe true
        val savedSchema = savedResult.value
        savedSchema shouldBe a[MetadataSchemaView]
        savedSchema.details.id should be > 0L
        persistedId = Some(savedSchema.details.id)
      } finally {
        // If stopEdit succeeded, clean up the persisted schema. If it failed, the
        // staging area is left for server-side garbage collection — there is no
        // client-accessible cleanup path for unpersisted imports.
        persistedId.foreach(id => MetadataSchemaApi.delete(id))
      }
    }

    it("returns an error for invalid (non-zip) bytes") {
      Given("invalid bytes that are not a zip file")
      val invalidBytes = "this is not a zip file".getBytes("UTF-8")

      When("calling importSchema with the invalid bytes")
      val result = MetadataSchemaApi.importSchema(invalidBytes)

      Then("returns an InternalError indicating the import failed")
      checkApiError(result) shouldBe a[InternalError]
    }

    it("denies access when not authenticated") {
      val dummyBytes = Array[Byte](0, 1, 2, 3)
      assertAccessDeniedError(MetadataSchemaApi.importSchema(dummyBytes)(_))
    }
  }
}
