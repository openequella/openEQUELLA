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

package com.tle.web.remoting.graphql.schema.conversion

import com.tle.beans.entity.{BaseEntity, DynaCollection => DynaCollectionEntity}
import com.tle.beans.{EntityScript => EntityScriptEntity}
import com.tle.web.remoting.graphql.schema.types.{DynaCollection, EntityScript}
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.Matcher
import org.scalatest.matchers.should.Matchers

import scala.jdk.CollectionConverters._

/** Tests conversion from the GraphQL dynamic collection model to the dynamic collection entity. */
class DynaCollectionConverterTest
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with BaseEntityMatchers {

  // The entity details are not dynamic collection specific, so the workflow fixture is reused.
  import WorkflowTestFixtures.entityDetails

  private val collectionScript = EntityScript(
    entityId = 11L,
    entityUuid = "collection-uuid",
    script = Some("/xml/item/a = 'b'")
  )

  private val schemaScript = EntityScript(
    entityId = 22L,
    entityUuid = "schema-uuid",
    script = None
  )

  private val dynaCollection = DynaCollection(
    details = entityDetails,
    usageIds = List("searching", "wizard"),
    freetextQuery = Some("cats"),
    collectionScripts = List(collectionScript),
    schemaScripts = List(schemaScript),
    virtualisationId = Some("manualList"),
    virtualisationPath = Some("/xml/item/keyword")
  )

  describe("DynaCollectionConverter.toDynaCollection") {

    it("maps the dynamic collection fields") {
      Given("a dynamic collection with all fields populated")

      When("it is converted to a dynamic collection entity")
      val result = DynaCollectionConverter.toDynaCollection(dynaCollection)

      Then("the Base Entity fields are mapped")
      result should matchBaseEntityDetails(entityDetails)

      And("the dynamic collection specific fields are mapped")
      result should matchDynaCollection(dynaCollection)
    }

    it("round trips through the GraphQL representation") {
      Given("a dynamic collection")

      When("it is converted to an entity and back")
      val result = DynaCollection(DynaCollectionConverter.toDynaCollection(dynaCollection))

      Then("the dynamic collection specific fields are unchanged")
      // The usage IDs are held as a set by the entity, so their order is not preserved. The entity
      // details do not survive the round trip either: `EntityDetailsConverter` does not set the
      // dates, as the system manages them, and the language strings are held in a map keyed by
      // locale.
      result.usageIds should contain theSameElementsAs dynaCollection.usageIds
      result.copy(
        details = dynaCollection.details,
        usageIds = dynaCollection.usageIds
      ) shouldBe dynaCollection
    }
  }

  // Matches every field a dynamic collection adds to a Base Entity. The Base Entity fields are
  // left to `matchBaseEntityDetails`.
  private def matchDynaCollection(expected: DynaCollection): Matcher[DynaCollectionEntity] =
    fieldsMatcher[DynaCollectionEntity]("Dynamic collection") { actual =>
      List(
        unorderedMismatch("usageIds", actual.getUsageIds, expected.usageIds),
        nullableMismatch("freetextQuery", actual.getFreetextQuery, expected.freetextQuery),
        nullableMismatch("virtualisationId", actual.getVirtualisationId, expected.virtualisationId),
        nullableMismatch(
          "virtualisationPath",
          actual.getVirtualisationPath,
          expected.virtualisationPath
        )
      ).flatten ++
        mismatchWithFieldPrefix(
          "collectionScripts",
          entityScriptsMismatches(actual.getItemDefs, expected.collectionScripts)
        ) ++
        mismatchWithFieldPrefix(
          "schemaScripts",
          entityScriptsMismatches(actual.getSchemas, expected.schemaScripts)
        )
    }

  // Compares entity scripts in order, each referencing its entity by ID and UUID.
  private def entityScriptsMismatches(
      actual: java.util.List[_ <: EntityScriptEntity[_ <: BaseEntity]],
      expected: List[EntityScript]
  ): List[String] =
    mismatch("size", actual.size, expected.size).toList ++
      actual.asScala.zip(expected).zipWithIndex.flatMap {
        case ((actualScript, expectedScript), index) =>
          mismatchWithFieldPrefix(s"[$index]", entityScriptMismatches(actualScript, expectedScript))
      }

  private def entityScriptMismatches(
      actual: EntityScriptEntity[_ <: BaseEntity],
      expected: EntityScript
  ): List[String] =
    List(
      mismatch("entityId", actual.getEntity.getId, expected.entityId),
      mismatch("entityUuid", actual.getEntity.getUuid, expected.entityUuid),
      nullableMismatch("script", actual.getScript, expected.script)
    ).flatten
}
