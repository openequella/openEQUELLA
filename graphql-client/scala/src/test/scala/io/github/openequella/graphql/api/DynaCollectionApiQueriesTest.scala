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
import io.github.openequella.graphql.api.views.{BaseEntityReferenceView, DynaCollectionView}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.aStableEntity
import io.github.openequella.graphql.test.TestHelper._
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks
import org.scalatest.{EitherValues, GivenWhenThen, OptionValues}

/** Tests for the query operations in the DynaCollectionApi.
  */
class DynaCollectionApiQueriesTest
    extends AnyFunSpec
    with ExportTestBehaviours
    with CrossInstitutionTestBehaviours
    with Matchers
    with GivenWhenThen
    with EitherValues
    with OptionValues
    with TableDrivenPropertyChecks {
  private implicit val cfg: ClientConfiguration = loginToRestInstitution()

  // 'SearchApiTestClientDynamic' in the rest institution, virtualised by a manual list.
  private val VIRTUALISED_DYNA_COLLECTION_UUID = "637314db-75b6-4d8e-81ea-41a1c64a9e9a"
  private val MANUAL_LIST_VIRTUALISER_ID       = "manualListVirtualiser"

  private def aDynaCollection: BaseEntityReferenceView =
    aStableEntity("dynamic collections")(DynaCollectionApi.listDynaCollections _)

  describe("listDynaCollections") {
    it("returns the dynamic collections of the institution") {
      When("calling listDynaCollections")
      val result = DynaCollectionApi.listDynaCollections()

      Then("returns a list of BaseEntityReferenceView")
      val dynaCollections = result.value
      dynaCollections should not be empty
      all(dynaCollections.map(_.id)) should be > 0L
      all(dynaCollections.map(_.uuid)) should not be empty
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(DynaCollectionApi.listDynaCollections()(_))
    }
  }

  describe("getIdByUuid") {
    it("returns the ID for a valid dynamic collection UUID") {
      Given("a valid dynamic collection UUID")
      val dynaCollection = aDynaCollection

      When("calling getIdByUuid with the dynamic collection UUID")
      val result = DynaCollectionApi.getIdByUuid(dynaCollection.uuid)

      Then("returns the dynamic collection ID")
      result.value shouldBe dynaCollection.id
    }

    it("returns a NotFoundError for an invalid dynamic collection UUID") {
      Given("an invalid dynamic collection UUID")
      val invalidUuid = INVALID_ENTITY_UUID

      When("calling getIdByUuid with the invalid UUID")
      val result = DynaCollectionApi.getIdByUuid(invalidUuid)

      Then("returns a NotFoundError")
      assertNotFoundError(result)
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(DynaCollectionApi.getIdByUuid("some-uuid")(_))
    }
  }

  describe("getById") {
    it("retrieves a dynamic collection by its ID") {
      Given("a valid dynamic collection ID")
      val dynaCollection = aDynaCollection

      When("calling getById with the dynamic collection ID")
      val result = DynaCollectionApi.getById(dynaCollection.id)

      Then("returns the dynamic collection")
      val fetchedDynaCollection = result.value
      fetchedDynaCollection.details.id shouldBe dynaCollection.id
      fetchedDynaCollection.details.uuid shouldBe dynaCollection.uuid
    }

    it("retrieves the search definition and virtualisation of a dynamic collection") {
      Given("the ID of a virtualised dynamic collection")
      val id = DynaCollectionApi.getIdByUuid(VIRTUALISED_DYNA_COLLECTION_UUID).value

      When("calling getById with the dynamic collection ID")
      val result = DynaCollectionApi.getById(id)

      Then("returns its usages, free text query and virtualisation")
      val dynaCollection = result.value
      dynaCollection.usageIds shouldBe List("searchUsage")
      dynaCollection.freetextQuery shouldBe Some("size")
      dynaCollection.collectionScripts shouldBe empty
      dynaCollection.schemaScripts shouldBe empty
      dynaCollection.virtualisationId shouldBe Some(MANUAL_LIST_VIRTUALISER_ID)
      dynaCollection.virtualisationPath shouldBe Some("/item/itembody/description")

      And("the virtualiser configuration is in the details attributes, keyed by its ID")
      dynaCollection.details.attributes.get(MANUAL_LIST_VIRTUALISER_ID).value should not be empty
    }

    it("returns a NotFoundError for an invalid dynamic collection ID") {
      Given("an invalid dynamic collection ID")
      val invalidDynaCollectionId = INVALID_ENTITY_ID

      When("calling getById with the invalid dynamic collection ID")
      val result = DynaCollectionApi.getById(invalidDynaCollectionId)

      Then("returns a NotFoundError")
      assertNotFoundError(result)
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(DynaCollectionApi.getById(1)(_))
    }

    crossInstitutionBehavior(
      CrossInstitutionBehaviorConfig[DynaCollectionView](
        entityName = "dynamic collection",
        entityId = () => aDynaCollection.id,
        lookup = (id, session) => DynaCollectionApi.getById(id)(session),
        assertFound = _.value.details.id should be > 0L,
        assertNotFound = assertNotFoundError
      )
    )
  }

  describe("exportDynaCollection") {
    exportBehavior(
      ExportBehaviorConfig(
        entityName = "dynamic collection",
        getFirstIdFn = () => aDynaCollection.id,
        exportFn = DynaCollectionApi.exportDynaCollection(_)(_),
        exportWithSecurityFn = DynaCollectionApi.exportDynaCollectionWithSecurity(_)(_),
        expectedEntityClass = "com.tle.beans.entity.DynaCollection"
      )
    )
  }
}
