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

package com.tle.web.remoting.graphql.provider

import com.dytech.edge.common.LockedException
import com.dytech.edge.exceptions.InUseException
import com.tle.beans.entity.BaseEntity
import com.tle.common.EntityPack
import com.tle.common.beans.exception.NotFoundException
import com.tle.common.filesystem.handle.StagingFile
import com.tle.core.entity.service.AbstractEntityService
import com.tle.core.filesystem.staging.service.StagingService
import com.tle.web.remoting.graphql.ErrorCode
import com.tle.web.remoting.graphql.schema.types.EditableEntity
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, anyBoolean, eq => eqTo}
import org.mockito.Mockito.{doThrow, mock, verify, when}
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec

import java.util.Base64

/** Operations of [[AbstractBaseEntityProvider]] that create, modify or remove an entity: import,
  * the edit session lifecycle, delete, clone, start-create and add.
  */
class AbstractBaseEntityProviderMutationTest
    extends AnyFunSpec
    with GivenWhenThen
    with BaseEntityProviderTestFixture
    with ImportBase64ZipValidationTests {

  describe("AbstractBaseEntityProvider.importEntity") {

    val service  = mock(classOf[AbstractEntityService[_, BaseEntity]])
    val provider = new TestProvider(service)

    validatesBase64ZipInput(
      provider.importEntity,
      ENTITY_NAME,
      testData => when(service.importEntity(testData)).thenReturn(entityPack("staging-id"))
    )

    it("returns the imported entity converted and ready for editing") {
      Given("a service which imports the zip into a staging area")
      val stagingId = "imported-staging-id"
      val provider  = providerFor { service =>
        when(service.importEntity(ZIP_BYTES)).thenReturn(entityPack(stagingId))
      }

      When("the zip is imported")
      val result = provider.importEntity(Base64.getEncoder.encodeToString(ZIP_BYTES))

      Then("the entity is converted to its GraphQL representation along with its staging area")
      val imported = result.value
      imported.entity shouldBe ENTITY_UUID
      imported.stagingId shouldBe stagingId
    }
  }

  describe("AbstractBaseEntityProvider.startEdit") {

    it("returns the entity converted and ready for editing") {
      Given("a service which starts an edit session for the entity")
      val stagingId = "edit-staging-id"
      val provider  = providerFor { service =>
        when(service.startEdit(ENTITY_ID)).thenReturn(entityPack(stagingId))
      }

      When("editing of the entity is started")
      val result = provider.startEdit(ENTITY_ID)

      Then("the entity is converted to its GraphQL representation along with its staging area")
      val editable = result.value
      editable.entity shouldBe ENTITY_UUID
      editable.stagingId shouldBe stagingId
    }

    it("returns LOCKED when the entity is being edited in another session") {
      Given("a service which finds the entity locked by another session")
      val provider = providerFor { service =>
        when(service.startEdit(ENTITY_ID))
          .thenThrow(new LockedException("locked", "another-user", "another-session", ENTITY_ID))
      }

      When("editing of the entity is started")
      val result = provider.startEdit(ENTITY_ID)

      Then("a LOCKED error is returned")
      result.left.value.cause shouldBe ErrorCode.LOCKED.toString
    }

    it("returns NOT_FOUND when the entity does not exist") {
      Given("a service which throws NotFoundException")
      val provider = providerFor { service =>
        when(service.startEdit(ENTITY_ID)).thenThrow(new NotFoundException("gone"))
      }

      When("editing of the entity is started")
      val result = provider.startEdit(ENTITY_ID)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, ENTITY_ID.toString)
    }
  }

  describe("AbstractBaseEntityProvider.stopEdit") {

    val stagingId = "edit-staging-id"
    val details   = EditableEntity(
      entity = ENTITY_UUID,
      stagingId = stagingId,
      version = None,
      targetList = List.empty,
      otherTargetLists = List.empty
    )

    it("saves the converted entity, passing the unlock flag, and returns the saved entity") {
      Given("a service which saves the entity")
      val saved               = entity(uuid = "saved-uuid")
      val (provider, service) = providerWithService { service =>
        when(service.stopEdit(any[EntityPack[BaseEntity]](), anyBoolean())).thenReturn(saved)
      }

      When("editing of the entity is stopped and it is unlocked")
      val result = provider.stopEdit(details, unlock = true)

      Then("the service is given the converted entity along with its staging area")
      val captor = ArgumentCaptor.forClass(classOf[EntityPack[BaseEntity]])
      verify(service).stopEdit(captor.capture(), eqTo(true))
      captor.getValue.getEntity.getUuid shouldBe ENTITY_UUID
      captor.getValue.getStagingID shouldBe stagingId

      And("the saved entity is converted to its GraphQL representation")
      result.value shouldBe toTestGraphQL(saved)
    }

    it("keeps the entity locked when not asked to unlock it") {
      Given("a service which saves the entity")
      val (provider, service) = providerWithService { service =>
        when(service.stopEdit(any[EntityPack[BaseEntity]](), anyBoolean())).thenReturn(entity())
      }

      When("editing of the entity is stopped without unlocking it")
      provider.stopEdit(details, unlock = false)

      Then("the service is told not to unlock the entity")
      verify(service).stopEdit(any[EntityPack[BaseEntity]](), eqTo(false))
    }

    it("returns LOCKED when the entity is locked by another session") {
      Given("a service which finds the entity locked by another session")
      val provider = providerFor { service =>
        when(service.stopEdit(any[EntityPack[BaseEntity]](), anyBoolean()))
          .thenThrow(new LockedException("locked", "another-user", "another-session", ENTITY_ID))
      }

      When("editing of the entity is stopped")
      val result = provider.stopEdit(details, unlock = true)

      Then("a LOCKED error is returned")
      result.left.value.cause shouldBe ErrorCode.LOCKED.toString
    }
  }

  describe("AbstractBaseEntityProvider.cancelEdit") {

    it("cancels the edit session, passing the force flag to the service") {
      Given("a service which cancels the edit session")
      val (provider, service) = providerWithService()

      When("the edit session is cancelled with force")
      val result = provider.cancelEdit(ENTITY_ID, force = true)

      Then("the cancellation succeeds and the service is told to force the unlock")
      result shouldBe Right(())
      verify(service).cancelEdit(ENTITY_ID, true)
    }

    it("does not force the unlock by default") {
      Given("a service which cancels the edit session")
      val (provider, service) = providerWithService()

      When("the edit session is cancelled without specifying force")
      provider.cancelEdit(ENTITY_ID)

      Then("the service is told not to force the unlock")
      verify(service).cancelEdit(ENTITY_ID, false)
    }

    it("returns NOT_FOUND when the entity does not exist") {
      Given("a service which throws NotFoundException")
      val provider = providerFor { service =>
        doThrow(new NotFoundException("gone")).when(service).cancelEdit(ENTITY_ID, false)
      }

      When("the edit session is cancelled")
      val result = provider.cancelEdit(ENTITY_ID)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, ENTITY_ID.toString)
    }
  }

  describe("AbstractBaseEntityProvider.delete") {

    it("deletes the entity, passing the reference check flag to the service") {
      Given("a service which deletes the entity")
      val (provider, service) = providerWithService()

      When("the entity is deleted without checking references")
      val result = provider.delete(ENTITY_ID, checkReferences = false)

      Then("the deletion succeeds and the service is told not to check references")
      result shouldBe Right(())
      verify(service).delete(ENTITY_ID, false)
    }

    it("returns IN_USE when the entity is referenced") {
      Given("a service which refuses to delete a referenced entity")
      val provider = providerFor { service =>
        doThrow(new InUseException("Collection")).when(service).delete(ENTITY_ID, true)
      }

      When("the entity is deleted with references checked")
      val result = provider.delete(ENTITY_ID)

      Then("an IN_USE error is returned")
      result.left.value.cause shouldBe ErrorCode.IN_USE.toString
    }

    it("returns NOT_FOUND when the entity does not exist") {
      Given("a service which throws NotFoundException")
      val provider = providerFor { service =>
        doThrow(new NotFoundException("gone")).when(service).delete(ENTITY_ID, true)
      }

      When("the entity is deleted")
      val result = provider.delete(ENTITY_ID)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, ENTITY_ID.toString)
    }
  }

  describe("AbstractBaseEntityProvider.clone") {

    it("returns a reference to the cloned entity") {
      Given("a service which clones the entity")
      val provider = providerFor { service =>
        when(service.clone(ENTITY_ID)).thenReturn(EditableLabel)
      }

      When("the entity is cloned")
      val result = provider.clone(ENTITY_ID)

      Then("a reference to the clone is returned")
      val clone = result.value
      clone.id shouldBe EDITABLE_ID
      clone.uuid shouldBe EDITABLE_UUID
    }

    it("returns NOT_FOUND when the entity does not exist") {
      Given("a service which throws NotFoundException")
      val provider = providerFor { service =>
        when(service.clone(ENTITY_ID)).thenThrow(new NotFoundException("gone"))
      }

      When("the entity is cloned")
      val result = provider.clone(ENTITY_ID)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, ENTITY_ID.toString)
    }
  }

  describe("AbstractBaseEntityProvider.startCreate") {

    it("returns a skeleton carrying the current user, a fresh staging area and a new UUID") {
      Given("a logged-in user and a staging service which creates a staging area")
      val stagingService = mock(classOf[StagingService])
      when(stagingService.createStagingArea()).thenReturn(new StagingFile(STAGING_ID))
      val provider =
        new TestProvider(mock(classOf[AbstractEntityService[_, BaseEntity]]), stagingService)

      withCurrentUser(CURRENT_USER) {
        When("creating a new entity is started")
        val skeleton = provider.startCreate()

        Then("the skeleton carries the owner, the staging area and a fresh UUID")
        skeleton.owner shouldBe CURRENT_USER
        skeleton.stagingId shouldBe STAGING_ID
        skeleton.uuid should not be empty
      }
    }
  }

  describe("AbstractBaseEntityProvider.add") {

    val stagingId = STAGING_ID
    val details   = EditableEntity(
      entity = ENTITY_UUID,
      stagingId = stagingId,
      version = None,
      targetList = List.empty,
      otherTargetLists = List.empty
    )

    it("saves the new entity, passing the lock flag, and returns a reference to it") {
      Given("a service which adds the entity")
      val (provider, service) = providerWithService { service =>
        when(service.add(any[EntityPack[BaseEntity]](), anyBoolean())).thenReturn(EditableLabel)
      }

      When("the entity is added and locked afterwards")
      val result = provider.add(details, lockAfterwards = true)

      Then("the service is given the converted entity along with its staging area and lock flag")
      val captor = ArgumentCaptor.forClass(classOf[EntityPack[BaseEntity]])
      verify(service).add(captor.capture(), eqTo(true))
      captor.getValue.getEntity.getUuid shouldBe ENTITY_UUID
      captor.getValue.getStagingID shouldBe stagingId

      And("a reference to the new entity is returned")
      result.value.id shouldBe EDITABLE_ID
      result.value.uuid shouldBe EDITABLE_UUID
    }

    it("does not lock the entity when not asked to") {
      Given("a service which adds the entity")
      val (provider, service) = providerWithService { service =>
        when(service.add(any[EntityPack[BaseEntity]](), anyBoolean())).thenReturn(EditableLabel)
      }

      When("the entity is added without locking it")
      provider.add(details, lockAfterwards = false)

      Then("the service is told not to lock the entity")
      verify(service).add(any[EntityPack[BaseEntity]](), eqTo(false))
    }
  }
}
