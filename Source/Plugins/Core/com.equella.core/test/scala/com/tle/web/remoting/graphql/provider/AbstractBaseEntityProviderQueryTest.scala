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

import com.tle.common.beans.exception.NotFoundException
import org.mockito.Mockito.when
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec

import java.util.Base64
import scala.jdk.CollectionConverters._

/** Read-only query operations of [[AbstractBaseEntityProvider]]: listing, lookups and export. */
class AbstractBaseEntityProviderQueryTest
    extends AnyFunSpec
    with GivenWhenThen
    with BaseEntityProviderTestFixture {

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

    it("includes system entities only when asked to") {
      Given("a service with one ordinary and one system entity, both editable")
      val provider = providerFor { service =>
        when(service.listEditable()).thenReturn(List(EditableLabel).asJava)
        when(service.listEditableIncludingSystem())
          .thenReturn(List(EditableLabel, UneditableLabel).asJava)
      }

      When("the entities are listed with and without system entities")
      val withoutSystem = provider.list()
      val withSystem    = provider.list(includeSystem = true)

      Then("the system entity is only in the listing which asked for it")
      withoutSystem.map(_.id) shouldBe List(EDITABLE_ID)
      withSystem.map(_.id) shouldBe List(EDITABLE_ID, UNEDITABLE_ID)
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
}
