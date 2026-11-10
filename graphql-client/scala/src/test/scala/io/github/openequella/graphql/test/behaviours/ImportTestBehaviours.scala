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

package io.github.openequella.graphql.test.behaviours

import io.github.openequella.graphql.ClientConfiguration
import io.github.openequella.graphql.api.{ApiError, InternalError}
import io.github.openequella.graphql.api.views.BaseEntityReferenceView
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.{assertAccessDeniedError, checkApiError}

/** Configuration for the [[ImportTestBehaviours#importBehaviour]] shared test.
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
  * @param stopEditAndUnlockFn
  *   Save function, taking the import result and the session to run it against, used to complete
  *   the import by persisting the entity.
  * @param savedIdFn
  *   Extracts the ID of the persisted entity from the save result.
  * @param deleteFn
  *   Delete function, taking the ID and the session to run it against, used to clean up the
  *   persisted entity.
  * @tparam A
  *   The edit view returned by the import.
  * @tparam V
  *   The view type of the saved entity.
  */
case class ImportBehaviourConfig[A, V](
    entityName: String,
    getFirstEntityFn: () => BaseEntityReferenceView,
    exportFn: (Long, ClientConfiguration) => Either[List[ApiError], Array[Byte]],
    importFn: (Array[Byte], ClientConfiguration) => Either[List[ApiError], A],
    importedUuid: A => String,
    importedStagingId: A => String,
    stopEditAndUnlockFn: (A, ClientConfiguration) => Either[List[ApiError], V],
    savedIdFn: V => Long,
    deleteFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit]
)

/** ScalaTest shared behaviour mixin for entity import tests.
  *
  * Mix this trait into a [[GraphQLApiSpec]]-based test class and call [[importBehaviour]] inside a
  * `describe` block to get the standard import test cases.
  */
trait ImportTestBehaviours {
  self: GraphQLApiSpec =>

  /** Registers three `it` blocks covering the standard import scenarios.
    *
    * @param config
    *   Entity-specific configuration for the import tests.
    * @param cfg
    *   Authenticated [[ClientConfiguration]] for the happy-path tests.
    */
  def importBehaviour[A, V](
      config: ImportBehaviourConfig[A, V]
  )(implicit cfg: ClientConfiguration): Unit = {
    it(
      s"imports a ${config.entityName} from a zip file, returning an editable entity ready for stopEdit"
    ) {
      Given(s"a valid ${config.entityName} export")
      val entity      = config.getFirstEntityFn()
      val exportBytes = config.exportFn(entity.id, cfg).value

      When(s"importing the ${config.entityName} from the exported bytes")
      val result = config.importFn(exportBytes, cfg)

      Then(s"returns the exported ${config.entityName} ready for editing in a staging area")
      val editView = result.value
      config.importedUuid(editView) shouldBe entity.uuid
      config.importedStagingId(editView) should not be empty

      var persistedId: Option[Long] = None
      try {
        And(s"calling stopEditAndUnlock completes the import and persists the ${config.entityName}")
        val savedResult = config.stopEditAndUnlockFn(editView, cfg)
        savedResult.isRight shouldBe true
        val savedEntity = savedResult.value
        persistedId = Some(config.savedIdFn(savedEntity))
        persistedId.value should be > 0L
      } finally {
        persistedId.foreach(config.deleteFn(_, cfg))
      }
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
