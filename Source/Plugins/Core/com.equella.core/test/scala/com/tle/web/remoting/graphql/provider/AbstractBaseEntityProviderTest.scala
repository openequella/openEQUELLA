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

import com.tle.beans.entity.{BaseEntity, BaseEntityLabel}
import com.tle.common.EntityPack
import com.tle.common.beans.exception.NotFoundException
import com.tle.core.entity.service.AbstractEntityService
import com.tle.web.remoting.graphql.ErrorCode
import org.mockito.Mockito.{mock, when}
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

  private val EntityName = "TestEntity"
  private val EntityId   = 123L
  private val EntityUuid = "a1b2c3d4-0000-0000-0000-000000000000"

  // Just the ZIP signature ("PK\3\4") - the service is mocked, so it is never actually unzipped.
  private val ZipBytes = Array[Byte](0x50, 0x4b, 0x03, 0x04)

  private val EditableId     = 1L
  private val EditableUuid   = "uuid-1"
  private val UneditableId   = 2L
  private val UneditableUuid = "uuid-2"

  private val EditableLabel =
    new BaseEntityLabel(EditableId, EditableUuid, 10L, "owner")

  private val UneditableLabel =
    new BaseEntityLabel(UneditableId, UneditableUuid, 20L, "owner")

  /** Uses the entity UUID as its GraphQL representation so these tests only exercise the base
    * provider behaviour.
    */
  private class TestProvider(service: AbstractEntityService[_, BaseEntity])
      extends AbstractBaseEntityProvider[BaseEntity, String](EntityName, service, _.getUuid)

  private def providerFor(
      setup: AbstractEntityService[_, BaseEntity] => Unit = _ => ()
  ): TestProvider = {
    val service = mock(classOf[AbstractEntityService[_, BaseEntity]])
    setup(service)
    new TestProvider(service)
  }

  private def entity(id: Long = EntityId, uuid: String = EntityUuid): BaseEntity = {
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
    error.message should include(EntityName)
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
        EditableId -> EditableUuid
      )
    }
  }

  describe("AbstractBaseEntityProvider.byId") {

    it("returns the converted entity when it exists") {
      Given("a service which finds the entity")
      val provider =
        providerFor(service => when(service.get(EntityId)).thenReturn(entity()))

      When("the entity is retrieved by ID")
      val result = provider.byId(EntityId)

      Then("it is converted to its GraphQL representation")
      result.value shouldBe EntityUuid
    }

    it("returns NOT_FOUND when the entity does not exist") {
      Given("a service which throws NotFoundException")
      val provider = providerFor { service =>
        when(service.get(EntityId))
          .thenThrow(new NotFoundException("gone"))
      }

      When("the entity is retrieved by ID")
      val result = provider.byId(EntityId)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, EntityId.toString)
    }

    it("returns NOT_FOUND when the service returns null") {
      Given("a service which returns null")
      val provider =
        providerFor(service => when(service.get(EntityId)).thenReturn(null))

      When("the entity is retrieved by ID")
      val result = provider.byId(EntityId)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, EntityId.toString)
    }
  }

  describe("AbstractBaseEntityProvider.idForUuid") {

    it("returns the ID when an entity has the UUID") {
      Given("a service which identifies the entity")
      val provider = providerFor { service =>
        when(service.identifyByUuid(EntityUuid)).thenReturn(EntityId)
      }

      When("the ID is retrieved for the UUID")
      val result = provider.getIdForUuid(EntityUuid)

      Then("the ID is returned")
      result.value shouldBe EntityId
    }

    it("returns NOT_FOUND when no entity has the UUID") {
      Given("a service which returns zero for an unknown UUID")
      val provider = providerFor { service =>
        when(service.identifyByUuid(EntityUuid)).thenReturn(0L)
      }

      When("the ID is retrieved for the UUID")
      val result = provider.getIdForUuid(EntityUuid)

      Then("a NOT_FOUND error identifies the entity type and UUID")
      assertNotFound(result, EntityUuid)
    }
  }

  describe("AbstractBaseEntityProvider.export") {

    it("returns the exported zip encoded as base64") {
      Given("a service which exports the entity")
      val provider = providerFor { service =>
        when(service.exportEntity(EntityId, true)).thenReturn(ZipBytes)
      }

      When("the entity is exported")
      val result = provider.export(EntityId, withSecurity = true)

      Then("the zip is returned base64 encoded")
      Base64.getDecoder.decode(result.value) shouldBe ZipBytes
    }

    it("passes the security flag to the export service") {
      Given("a service that returns different data based on the security flag")
      val withSecurity    = Array[Byte](1)
      val withoutSecurity = Array[Byte](2)
      val provider        = providerFor { service =>
        when(service.exportEntity(EntityId, true)).thenReturn(withSecurity)
        when(service.exportEntity(EntityId, false)).thenReturn(withoutSecurity)
      }

      When("the entity is exported without security information")
      val result = provider.export(EntityId, withSecurity = false)

      Then("the export without security information is returned")
      Base64.getDecoder.decode(result.value) shouldBe withoutSecurity
    }

    it("returns NOT_FOUND when the entity does not exist") {
      Given("a service which throws NotFoundException")
      val provider = providerFor { service =>
        when(service.exportEntity(EntityId, true))
          .thenThrow(new NotFoundException("gone"))
      }

      When("the entity is exported")
      val result = provider.export(EntityId, withSecurity = true)

      Then("a NOT_FOUND error identifies the entity type and ID")
      assertNotFound(result, EntityId.toString)
    }
  }

  describe("AbstractBaseEntityProvider.importEntity") {

    val service  = mock(classOf[AbstractEntityService[_, BaseEntity]])
    val provider = new TestProvider(service)

    validatesBase64ZipInput(
      provider.importEntity,
      EntityName,
      testData => when(service.importEntity(testData)).thenReturn(entityPack("staging-id"))
    )

    it("returns the imported entity converted and ready for editing") {
      Given("a service which imports the zip into a staging area")
      val stagingId = "imported-staging-id"
      val provider  = providerFor { service =>
        when(service.importEntity(ZipBytes)).thenReturn(entityPack(stagingId))
      }

      When("the zip is imported")
      val result = provider.importEntity(Base64.getEncoder.encodeToString(ZipBytes))

      Then("the entity is converted to its GraphQL representation along with its staging area")
      val imported = result.value
      imported.entity shouldBe EntityUuid
      imported.stagingId shouldBe stagingId
    }
  }
}
