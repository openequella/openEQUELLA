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
  aStableEntity
}
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.{
  INVALID_ENTITY_ID,
  CREDENTIALS_ADMIN,
  assertAccessDeniedError,
  checkApiError,
  loginToRestInstitution,
  withUser
}
import io.github.openequella.graphql.test.behaviours.{
  BaseEntityMutationBehaviours,
  CloneBehaviourConfig,
  DeleteBehaviourConfig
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

  describe("startEdit") {
    it("initiates an edit session for a valid schema") {
      Given("a valid metadata schema ID")
      val schemaId = getFirstSchemaId()

      When("calling startEdit with the schema ID")
      withEditSession(schemaId) { editView =>
        Then("returns a MetadataSchemaEditView")
        editView shouldBe a[MetadataSchemaEditView]
        editView.schema.details.id shouldBe schemaId
        editView.stagingId should not be empty
        editView.targetList shouldBe a[List[_]]
      }
    }

    it("returns a NotFoundError for an invalid schema ID") {
      Given("an invalid schema ID")
      val invalidSchemaId = INVALID_ENTITY_ID

      When("calling startEdit with the invalid schema ID")
      val result = MetadataSchemaApi.startEdit(invalidSchemaId)

      Then("returns a NotFoundError")
      checkApiError(result) shouldBe a[NotFoundError]
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(MetadataSchemaApi.startEdit(1)(_))
    }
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

  describe("cancelEdit/cancelEditForced") {
    it("cancels an edit session and releases the lock") {
      Given("a valid metadata schema ID in edit mode")
      val schemaId = getFirstSchemaId()

      When("calling cancelEdit after startEdit")
      val editResult = MetadataSchemaApi.startEdit(schemaId)
      editResult.isRight shouldBe true

      val cancelResult = MetadataSchemaApi.cancelEditForced(schemaId)

      Then("completes without errors")
      cancelResult.isRight shouldBe true

      And("the schema is no longer locked for editing")
      isSchemaLockedForEditing(schemaId) shouldBe false
    }

    it("returns a NotFoundError for an invalid schema ID") {
      Given("an invalid schema ID")
      val invalidSchemaId = INVALID_ENTITY_ID

      When("calling cancelEdit with the invalid schema ID")
      val result = MetadataSchemaApi.cancelEdit(invalidSchemaId)

      Then("returns a NotFoundError")
      checkApiError(result) shouldBe a[NotFoundError]
    }

    it("forcefully releases locks when cancelEditForced is used") {
      Given("a schema locked by another user")
      val schemaId = getFirstSchemaId()

      // Lock the schema as the ADMIN user
      withUser(CREDENTIALS_ADMIN) { implicit adminSession =>
        val adminEditResult = MetadataSchemaApi.startEdit(schemaId)(adminSession)
        adminEditResult.isRight shouldBe true
      }

      try {
        And("the current user cannot start an edit session due to the lock")
        val blockedEditResult = MetadataSchemaApi.startEdit(schemaId)
        blockedEditResult.isLeft shouldBe true
        blockedEditResult.swap.value.exists(_.isInstanceOf[LockedError]) shouldBe true

        When("calling cancelEditForced to release the other user's lock")
        val forceUnlockResult = MetadataSchemaApi.cancelEditForced(schemaId)

        Then("completes without errors")
        forceUnlockResult.isRight shouldBe true

        And("the current user can now start an edit session")
        val editResult = MetadataSchemaApi.startEdit(schemaId)
        editResult.isRight shouldBe true

        And("after cancelling the edit, the schema is no longer locked")
        val cancelResult = MetadataSchemaApi.cancelEditForced(schemaId)
        cancelResult.isRight shouldBe true
        isSchemaLockedForEditing(schemaId) shouldBe false
      } finally {
        // Best-effort cleanup: force-cancel any lingering lock
        MetadataSchemaApi.cancelEditForced(schemaId)
      }
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(MetadataSchemaApi.cancelEditForced(1)(_))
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

  describe("stopEdit") {
    it("saves changes to a metadata schema and unlocks") {
      Given("a metadata schema in edit mode")
      withTestSchemaLocked() { reference =>
        val schemaId = reference.id

        When("calling stopEditAndUnlock")
        val editView   = MetadataSchemaApi.startEdit(schemaId).value
        val stopResult = MetadataSchemaApi.stopEditAndUnlock(editView)

        Then("completes without errors and returns the schema")
        stopResult.isRight shouldBe true
        val savedSchema = stopResult.value
        savedSchema shouldBe a[MetadataSchemaView]
        savedSchema.details.id shouldBe schemaId

        And("the schema is no longer locked for editing")
        isSchemaLockedForEditing(schemaId) shouldBe false
      }
    }

    it("saves changes and keeps the schema locked") {
      Given("a metadata schema in edit mode")
      withTestSchemaLocked() { reference =>
        val schemaId = reference.id

        When("calling stopEdit (keeping locked)")
        val editView   = MetadataSchemaApi.startEdit(schemaId).value
        val stopResult = MetadataSchemaApi.stopEdit(editView)

        Then("completes without errors and returns the schema")
        stopResult.isRight shouldBe true
        val savedSchema = stopResult.value
        savedSchema shouldBe a[MetadataSchemaView]
        savedSchema.details.id shouldBe schemaId

        And("the schema remains locked for editing")
        isSchemaLockedForEditing(schemaId) shouldBe true

        And("cleanup: cancel the edit session to release the lock")
        MetadataSchemaApi.cancelEdit(schemaId)
      }
    }

    it("returns a NotFoundError for an invalid schema ID") {
      Given("an invalid schema ID")
      val invalidSchemaId = INVALID_ENTITY_ID

      And("a valid MetadataSchemaEditView")
      val skeleton = MetadataSchemaApi.startCreate().value
      val editView = buildNewSchemaDetails(skeleton)

      When("calling stopEdit with the invalid schema ID")
      // Create a view with the invalid ID to test the mutation error handling
      val editViewWithBadId = editView.copy(
        schema = editView.schema.copy(
          details = editView.schema.details.copy(id = invalidSchemaId)
        )
      )
      val result = MetadataSchemaApi.stopEditAndUnlock(editViewWithBadId)

      Then("returns a NotFoundError")
      checkApiError(result) shouldBe a[NotFoundError]
    }

    it("denies access when not authenticated") {
      Given("a valid metadata schema ID")
      val schemaId = getFirstSchemaId()

      And("a valid MetadataSchemaEditView")
      val editView = MetadataSchemaApi.startEdit(schemaId).value

      try {
        assertAccessDeniedError(MetadataSchemaApi.stopEditAndUnlock(editView)(_))
      } finally {
        // Best-effort cleanup: force-cancel to release any lingering lock.
        MetadataSchemaApi.cancelEditForced(schemaId)
      }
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
