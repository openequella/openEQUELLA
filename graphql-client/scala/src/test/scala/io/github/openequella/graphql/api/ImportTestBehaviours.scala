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
import io.github.openequella.graphql.api.views.BaseEntityReferenceView
import io.github.openequella.graphql.test.TestHelper.{assertAccessDeniedError, checkApiError}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{EitherValues, GivenWhenThen}

/** Configuration for the [[ImportTestBehaviours#importBehavior]] shared test.
  *
  * @param entityName
  *   Human-readable entity name used in test descriptions (e.g. `"workflow"`).
  * @param getFirstEntityFn
  *   Returns a reference to the first available entity, to be exported and then imported; the
  *   caller's implicit [[ClientConfiguration]] is captured at the call site.
  * @param exportFn
  *   Export function, taking the ID and the session to run it against.
  * @param importFn
  *   Import function, taking the ZIP bytes and the session to run it against. Called both as the
  *   authenticated user and, for the access check, as an unauthenticated one.
  * @param importedUuid
  *   Extracts the UUID of the imported entity from the import result.
  * @param importedStagingId
  *   Extracts the staging area ID from the import result.
  * @tparam A
  *   The edit view returned by the import.
  */
case class ImportBehaviorConfig[A](
    entityName: String,
    getFirstEntityFn: () => BaseEntityReferenceView,
    exportFn: (Long, ClientConfiguration) => Either[List[ApiError], Array[Byte]],
    importFn: (Array[Byte], ClientConfiguration) => Either[List[ApiError], A],
    importedUuid: A => String,
    importedStagingId: A => String
)

/** ScalaTest shared behaviour mixin for entity import tests.
  *
  * Mix this trait into a [[AnyFunSpec]]-based test class and call [[importBehavior]] inside a
  * `describe` block to get the standard import test cases.
  *
  * The successful import is only checked as far as the staging area, so this suits entity types
  * whose API does not yet support `stopEdit`.
  */
trait ImportTestBehaviours {
  self: AnyFunSpec with Matchers with GivenWhenThen with EitherValues =>

  /** Registers three `it` blocks covering the standard import scenarios.
    *
    * @param config
    *   Entity-specific configuration for the import tests.
    * @param cfg
    *   Authenticated [[ClientConfiguration]] for the happy-path tests.
    */
  def importBehavior[A](
      config: ImportBehaviorConfig[A]
  )(implicit cfg: ClientConfiguration): Unit = {
    it(s"imports a ${config.entityName} from a zip file, returning an editable entity") {
      Given(s"a valid ${config.entityName} export")
      val entity      = config.getFirstEntityFn()
      val exportBytes = config.exportFn(entity.id, cfg).value

      When(s"importing the ${config.entityName} from the exported bytes")
      val result = config.importFn(exportBytes, cfg)

      Then(s"returns the exported ${config.entityName} ready for editing in a staging area")
      val editView = result.value
      config.importedUuid(editView) shouldBe entity.uuid
      config.importedStagingId(editView) should not be empty

      // TODO: Once these entity types support stopEdit, complete the import by persisting it and
      // then deleting it, as the import tests for the other entity types do.
    }

    it("returns an error for invalid (non-zip) bytes") {
      Given("invalid bytes that are not a zip file")
      val invalidBytes = "this is not a zip file".getBytes("UTF-8")

      When(s"importing the ${config.entityName} from the invalid bytes")
      val result = config.importFn(invalidBytes, cfg)

      Then("returns an InternalError indicating the import failed")
      checkApiError(result) shouldBe a[InternalError]
    }

    it("denies access when not authenticated") {
      val dummyBytes = Array[Byte](0, 1, 2, 3)
      assertAccessDeniedError(config.importFn(dummyBytes, _))
    }
  }
}
