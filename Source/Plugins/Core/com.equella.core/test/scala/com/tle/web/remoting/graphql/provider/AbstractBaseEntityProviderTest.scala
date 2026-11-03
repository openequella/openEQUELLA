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
import com.tle.beans.entity.{BaseEntity, BaseEntityLabel}
import com.tle.common.EntityPack
import com.tle.common.beans.exception.NotFoundException
import com.tle.core.entity.service.AbstractEntityService
import com.tle.web.remoting.graphql.ErrorCode
import com.tle.web.remoting.graphql.schema.types.EditableEntity
import org.mockito.ArgumentCaptor
import org.mockito.ArgumentMatchers.{any, anyBoolean, eq => eqTo}
import org.mockito.Mockito.{doThrow, mock, verify, when}
import org.scalatest.EitherValues
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import java.util.Base64
import scala.jdk.CollectionConverters._

/** Covers the behaviour of [[AbstractBaseEntityProvider]] through a minimal subclass, keeping the
  * tests independent of any particular entity type or GraphQL conversion.
  */
class AbstractBaseEntityProviderTest
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with EitherValues
    with ImportBase64ZipValidationTests {

  private val ENTITY_NAME = "TestEntity"
  private val ENTITY_ID   = 123L
  private val ENTITY_UUID = "a1b2c3d4-0000-0000-0000-000000000000"

  // Just the ZIP signature ("PK\3\4") - the service is mocked, so it is never actually unzipped.
  private val ZIP_BYTES = Array[Byte](0x50, 0x4b, 0x03, 0x04)

  private val EDITABLE_ID     = 1L
  private val EDITABLE_UUID   = "uuid-1"
  private val UNEDITABLE_ID   = 2L
  private val UNEDITABLE_UUID = "uuid-2"

  private val EditableLabel =
    new BaseEntityLabel(EDITABLE_ID, EDITABLE_UUID, 10L, "owner")

  private val UneditableLabel =
    new BaseEntityLabel(UNEDITABLE_ID, UNEDITABLE_UUID, 20L, "owner")

  /** The GraphQL representation used by [[TestProvider]] - simply the entity UUID, so these tests
    * only exercise the base provider behaviour.
    */
  private val toTestGraphQL: BaseEntity => String = _.getUuid

  private class TestProvider(service: AbstractEntityService[_, BaseEntity])
      extends AbstractBaseEntityProvider[BaseEntity, String](
        ENTITY_NAME,
        service,
        toTestGraphQL,
        uuid => entity(uuid = uuid)
      )

  private def providerFor(
      setup: AbstractEntityService[_, BaseEntity] => Unit = _ => ()
  ): TestProvider = providerWithService(setup)._1

  /** Like [[providerFor]], but also returns the mock service, for tests which verify the calls made
    * to it.
    */
  private def providerWithService(
      setup: AbstractEntityService[_, BaseEntity] => Unit = _ => ()
  ): (TestProvider, AbstractEntityService[_, BaseEntity]) = {
    val service = mock(classOf[AbstractEntityService[_, BaseEntity]])
    setup(service)
    (new TestProvider(service), service)
  }

  private def entity(id: Long = ENTITY_ID, uuid: String = ENTITY_UUID): BaseEntity = {
    val entity = new BaseEntity()
    entity.setId(id)
    entity.setUuid(uuid)
    entity
  }

  private def assertNotFound(
      result: Either[ProviderError, _],
      expectedValue: String
  ): Unit = {
    val error = result.left.value

    error.cause shouldBe ErrorCode.NOT_FOUND.toString
    error.message should include(ENTITY_NAME)
    error.message should include(expectedValue)
  }

  private def entityPack(stagingId: String): EntityPack[BaseEntity] =
    new EntityPack(entity(), stagingId)

  private lazy val providerWithOneOfTwoEditable =
    providerFor { service =>
      when(service.listEditable()).thenReturn(List(EditableLabel).asJava)
      when(service.listAll()).thenReturn(List(EditableLabel, UneditableLabel).asJava)
    }

  describe("AbstractBaseEntityProvider.list") {

    it("returns only entities the current user can edit") {
      Given("a service where only one of two entities is editable")

      When("the entities are listed")
      val result = providerWithOneOfTwoEditable.list()

      Then("only the editable entity is returned")
      result.map(ref => ref.id -> ref.uuid) shouldBe List(
        EDITABLE_ID -> EDITABLE_UUID
      )
    }
  }

  describe("AbstractBaseEntityProvider.byId") {

    it("returns the converted entity when it exists") {
      Given("a service which finds the entity")
      val provider =
        providerFor(service => when(service.get(ENTITY_ID)).thenReturn(entity()))

      When("the entity is retrieved by ID")
      val result = provider.byId(ENTITY_ID)

      Then("it is converted to its GraphQL representation")
      result.value shouldBe ENTITY_UUID
    }

    it("returns NOT_FOUND when the entity does not exist") {
      Given("a service which throws NotFoundException")
      val provider = providerFor { service =>
        when(service.get(ENTITY_ID))
          .thenThrow(new NotFoundException("gone"))
      }

      When("the entity is retrieved by ID")
      val result = provider.byId(ENTITY_ID)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, ENTITY_ID.toString)
    }

    it("returns NOT_FOUND when the service returns null") {
      Given("a service which returns null")
      val provider =
        providerFor(service => when(service.get(ENTITY_ID)).thenReturn(null))

      When("the entity is retrieved by ID")
      val result = provider.byId(ENTITY_ID)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, ENTITY_ID.toString)
    }
  }

  describe("AbstractBaseEntityProvider.idForUuid") {

    it("returns the ID when an entity has the UUID") {
      Given("a service which identifies the entity")
      val provider = providerFor { service =>
        when(service.identifyByUuid(ENTITY_UUID)).thenReturn(ENTITY_ID)
      }

      When("the ID is retrieved for the UUID")
      val result = provider.getIdForUuid(ENTITY_UUID)

      Then("the ID is returned")
      result.value shouldBe ENTITY_ID
    }

    it("returns NOT_FOUND when no entity has the UUID") {
      Given("a service which returns zero for an unknown UUID")
      val provider = providerFor { service =>
        when(service.identifyByUuid(ENTITY_UUID)).thenReturn(0L)
      }

      When("the ID is retrieved for the UUID")
      val result = provider.getIdForUuid(ENTITY_UUID)

      Then("a NOT_FOUND error identifies the entity type and UUID")
      assertNotFound(result, ENTITY_UUID)
    }
  }

  describe("AbstractBaseEntityProvider.export") {

    it("returns the exported zip encoded as base64") {
      Given("a service which exports the entity")
      val provider = providerFor { service =>
        when(service.exportEntity(ENTITY_ID, true)).thenReturn(ZIP_BYTES)
      }

      When("the entity is exported")
      val result = provider.export(ENTITY_ID, withSecurity = true)

      Then("the zip is returned base64 encoded")
      Base64.getDecoder.decode(result.value) shouldBe ZIP_BYTES
    }

    it("passes the security flag to the export service") {
      Given("a service that returns different data based on the security flag")
      val withSecurity    = Array[Byte](1)
      val withoutSecurity = Array[Byte](2)
      val provider        = providerFor { service =>
        when(service.exportEntity(ENTITY_ID, true)).thenReturn(withSecurity)
        when(service.exportEntity(ENTITY_ID, false)).thenReturn(withoutSecurity)
      }

      When("the entity is exported without security information")
      val result = provider.export(ENTITY_ID, withSecurity = false)

      Then("the export without security information is returned")
      Base64.getDecoder.decode(result.value) shouldBe withoutSecurity
    }

    it("returns NOT_FOUND when the entity does not exist") {
      Given("a service which throws NotFoundException")
      val provider = providerFor { service =>
        when(service.exportEntity(ENTITY_ID, true))
          .thenThrow(new NotFoundException("gone"))
      }

      When("the entity is exported")
      val result = provider.export(ENTITY_ID, withSecurity = true)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, ENTITY_ID.toString)
    }
  }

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
}
