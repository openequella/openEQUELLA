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
import io.github.openequella.graphql.api.CollectionDefinitionApiMutationsTestHelper._
import io.github.openequella.graphql.api.views.{
  BaseEntityReferenceView,
  CollectionDefinitionEditView,
  CollectionDefinitionView,
  EntitySkeletonView
}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.{aStableEntity, copyWithName}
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

/** Tests for the mutation operations in the CollectionDefinitionApi.
  *
  * These tests cover state-changing operations for collections, including creating, importing,
  * cloning, deleting, and cancelling edits. They also verify proper error handling and
  * unauthenticated access denial.
  *
  * Shared, entity-agnostic test utilities live in
  * [[io.github.openequella.graphql.test.BaseEntityApiTestHelper]]; the collection-specific wrappers
  * are in [[CollectionDefinitionApiMutationsTestHelper]].
  */
class CollectionDefinitionApiMutationsTest
    extends GraphQLApiSpec
    with BaseEntityMutationBehaviours {
  private implicit val cfg: ClientConfiguration = loginToRestInstitution()

  private val RenamedCollection = "Renamed by CollectionDefinitionApiMutationsTest"

  private val editConfig =
    EditBehaviourConfig[CollectionDefinitionEditView, CollectionDefinitionView](
      entityName = "collection",
      withEntityToEdit = withTestCollection(),
      stableEntityIdFn =
        () => aStableEntity("collections")(CollectionDefinitionApi.listCollections _).id,
      startEditFn = CollectionDefinitionApi.startEdit(_)(_),
      cancelEditFn = CollectionDefinitionApi.cancelEdit(_)(_),
      cancelEditForcedFn = CollectionDefinitionApi.cancelEditForced(_)(_),
      stopEditFn = CollectionDefinitionApi.stopEdit(_)(_),
      stopEditAndUnlockFn = CollectionDefinitionApi.stopEditAndUnlock(_)(_),
      getByIdFn = CollectionDefinitionApi.getById(_)(_),
      editedIdFn = _.collection.details.id,
      stagingIdFn = _.stagingId,
      savedIdFn = _.details.id,
      copyWithIdFn = (edit, id) =>
        edit.copy(collection =
          edit.collection.copy(details = edit.collection.details.copy(id = id))
        ),
      changeFn = edit =>
        edit.copy(collection =
          edit.collection.copy(details = copyWithName(edit.collection.details, RenamedCollection))
        ),
      assertChanged = getCollectionName(_).value shouldBe RenamedCollection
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
    it("initiates creation of a new collection") {
      When("calling startCreate")
      val result = CollectionDefinitionApi.startCreate()

      Then("returns an EntitySkeletonView")
      result.isRight shouldBe true
      val skeleton = result.value
      skeleton shouldBe a[EntitySkeletonView]
      skeleton.uuid should not be empty
      skeleton.owner should not be empty
      skeleton.stagingId should not be empty
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(CollectionDefinitionApi.startCreate()(_))
    }
  }

  describe("add") {
    it("creates a new collection") {
      When("creating a new collection with valid details")
      withTestCollection() { reference =>
        Then("the add result returns a valid BaseEntityReferenceView")
        reference shouldBe a[BaseEntityReferenceView]
        reference.id should be > 0L
        reference.uuid should not be empty
        reference.owner should not be empty
        reference.forCollection shouldBe true

        And("the collection can be resolved by its UUID")
        CollectionDefinitionApi.getIdByUuid(reference.uuid).value shouldBe reference.id

        And("the collection appears in the collection listing")
        CollectionDefinitionApi.listCollections().value.map(_.id) should contain(reference.id)

        And("the collection has the expected name")
        withEditSession(reference.id) { editView =>
          getCollectionName(editView.collection).value shouldBe "Test Collection"
        }

        And("the collection is not locked for editing")
        isCollectionLockedForEditing(reference.id) shouldBe false
      }
    }

    it("can keep the collection locked after creation with addAndLock") {
      When("creating a new collection with addAndLock")
      withTestCollectionLocked() { ref =>
        Then("the collection is locked for editing")
        isCollectionLockedForEditing(ref.id) shouldBe true
      }
    }

    it("denies access when not authenticated") {
      Given("a skeleton from startCreate (authenticated)")
      val skeleton = CollectionDefinitionApi.startCreate().value

      And("a fully populated CollectionDefinitionEditView")
      val newCollectionDetails = buildNewCollectionDetails(skeleton)
      assertAccessDeniedError(CollectionDefinitionApi.add(newCollectionDetails)(_))
    }

    it("round trips wizard pages written in the legacy singleton-map format") {
      Given("a collection whose wizard pages hold a language bundle as an immutable singleton map")
      withTestCollection(
        name = LEGACY_WIZARD_COLLECTION_NAME,
        wizard = Some(legacyWizard)
      ) { reference =>
        When("reading the collection back")
        val wizard = CollectionDefinitionApi.getById(reference.id).value.wizard.value

        Then("the pages blob is returned in the same legacy format it was sent in")
        val pages = wizard.pages.value
        pages should include(LEGACY_SINGLETON_MAP_ELEMENT)
        pages should include(LEGACY_CONTROL_TEXT)

        And("the rest of the wizard survived the round trip")
        wizard.name.value shouldBe LEGACY_WIZARD_NAME
      }
    }
  }

  describe("importCollection") {
    it(
      "imports a collection from a zip file, returning an editable entity ready for stopEdit"
    ) {
      Given("a valid collection export")
      val collectionId = getFirstCollectionId()
      val exportBytes  = CollectionDefinitionApi.exportCollection(collectionId).value

      When("calling importCollection with the exported bytes")
      val importResult = CollectionDefinitionApi.importCollection(exportBytes)

      Then("returns a CollectionDefinitionEditView ready for editing")
      importResult.isRight shouldBe true
      val editView = importResult.value
      editView shouldBe a[CollectionDefinitionEditView]
      editView.stagingId should not be empty

      var persistedId: Option[Long] = None
      try {
        And("calling stopEditAndUnlock completes the import and persists the collection")
        val savedResult = CollectionDefinitionApi.stopEditAndUnlock(editView)
        savedResult.isRight shouldBe true
        val savedCollection = savedResult.value
        savedCollection shouldBe a[CollectionDefinitionView]
        savedCollection.details.id should be > 0L
        persistedId = Some(savedCollection.details.id)
      } finally {
        persistedId.foreach(id => CollectionDefinitionApi.delete(id))
      }
    }

    it("returns an error for invalid (non-zip) bytes") {
      Given("invalid bytes that are not a zip file")
      val invalidBytes = "this is not a zip file".getBytes("UTF-8")

      When("calling importCollection with the invalid bytes")
      val result = CollectionDefinitionApi.importCollection(invalidBytes)

      Then("returns an InternalError indicating the import failed")
      checkApiError(result) shouldBe a[InternalError]
    }

    it("denies access when not authenticated") {
      val dummyBytes = Array[Byte](0, 1, 2, 3)
      assertAccessDeniedError(CollectionDefinitionApi.importCollection(dummyBytes)(_))
    }
  }

  describe("clone") {
    cloneBehaviour(
      CloneBehaviourConfig(
        entityName = "collection",
        getFirstEntityFn =
          () => aStableEntity("collections")(CollectionDefinitionApi.listCollections _),
        getDetailsFn = CollectionDefinitionApi.getById(_)(_).map(_.details),
        cloneFn = CollectionDefinitionApi.clone(_)(_),
        deleteFn = CollectionDefinitionApi.delete(_)(_)
      )
    )
  }

  describe("delete/deleteWithReferenceCheck") {
    deleteBehaviour(
      DeleteBehaviourConfig(
        entityName = "collection",
        withEntityToDelete = withTestCollection(name = "Collection to Delete"),
        referencedEntityIdFn = () => None,
        getByIdFn = CollectionDefinitionApi.getById(_)(_),
        deleteFn = CollectionDefinitionApi.delete(_)(_),
        deleteWithReferenceCheckFn = CollectionDefinitionApi.deleteWithReferenceCheck(_)(_)
      )
    )
  }
}
