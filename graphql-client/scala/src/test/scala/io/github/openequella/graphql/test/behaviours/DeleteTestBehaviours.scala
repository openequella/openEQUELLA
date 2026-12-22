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
import io.github.openequella.graphql.api.{ApiError, InUseError}
import io.github.openequella.graphql.api.views.BaseEntityReferenceView
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.{
  INVALID_ENTITY_ID,
  assertAccessDeniedError,
  assertNotFoundError,
  checkApiError
}

/** Configuration for the [[DeleteTestBehaviours#deleteBehaviour]] shared test.
  *
  * @param entityName
  *   Human-readable entity name used in test descriptions (e.g. `"workflow"`).
  * @param withEntityToDelete
  *   Loan function which provides an entity the test may delete, and cleans it up afterwards if the
  *   test has not. The caller's implicit [[ClientConfiguration]] is captured at the call site.
  * @param getByIdFn
  *   Lookup by ID, taking the ID and the session to run it against, used to check whether the
  *   entity still exists.
  * @param deleteFn
  *   Delete function without the reference check, taking the ID and the session to run it against.
  *   Called both as the authenticated user and, for the access check, as an unauthenticated one.
  * @param deleteWithReferenceCheckFn
  *   Delete function with the reference check, taking the ID and the session to run it against.
  * @param referencedEntityIdFn
  *   For entity types that can be referenced by other entities, returns the ID of an entity known
  *   to be referenced in the test institution. The reference check test fails if this returns None.
  *   Leave it as None for entity types that cannot be referenced, in which case the test is not
  *   registered.
  */
case class DeleteBehaviourConfig(
    entityName: String,
    withEntityToDelete: (BaseEntityReferenceView => Unit) => Unit,
    getByIdFn: (Long, ClientConfiguration) => Either[List[ApiError], _],
    deleteFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit],
    deleteWithReferenceCheckFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit],
    referencedEntityIdFn: Option[() => Option[Long]] = None
)

/** ScalaTest shared behaviour mixin for entity delete tests.
  *
  * Mix this trait into a [[GraphQLApiSpec]]-based test class and call [[deleteBehaviour]] inside a
  * `describe` block to get the standard delete test cases.
  */
trait DeleteTestBehaviours {
  self: GraphQLApiSpec =>

  /** Registers the `it` blocks covering the standard delete scenarios.
    *
    * @param config
    *   Entity-specific configuration for the delete tests.
    * @param cfg
    *   Authenticated [[ClientConfiguration]] for the happy-path tests.
    */
  def deleteBehaviour(config: DeleteBehaviourConfig)(implicit cfg: ClientConfiguration): Unit = {
    def deletesUsing(
        deleteFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit]
    ): Unit =
      config.withEntityToDelete { entity =>
        When(s"deleting the ${config.entityName}")
        val result = deleteFn(entity.id, cfg)

        Then("completes without errors")
        result.isRight shouldBe true

        And(s"the ${config.entityName} no longer exists")
        assertNotFoundError(config.getByIdFn(entity.id, cfg))
      }

    it(s"deletes an existing ${config.entityName}") {
      Given(s"a ${config.entityName}")
      deletesUsing(config.deleteFn)
    }

    it(s"deletes an unreferenced ${config.entityName} when references are checked") {
      Given(s"a ${config.entityName} nothing references")
      deletesUsing(config.deleteWithReferenceCheckFn)
    }

    config.referencedEntityIdFn.foreach { referencedIdFn =>
      it(s"refuses to delete a referenced ${config.entityName} when references are checked") {
        Given(s"a ${config.entityName} which another entity references")
        val entityId = referencedIdFn().getOrElse(
          fail(s"Test institution has no referenced ${config.entityName}")
        )

        When(s"deleting the ${config.entityName} with references checked")
        val result = config.deleteWithReferenceCheckFn(entityId, cfg)

        Then("returns an InUseError indicating references exist")
        checkApiError(result) shouldBe a[InUseError]

        And(s"the ${config.entityName} still exists")
        config.getByIdFn(entityId, cfg).isRight shouldBe true
      }
    }

    it(s"returns a NotFoundError for an invalid ${config.entityName} ID") {
      Given(s"an invalid ${config.entityName} ID")
      val result = config.deleteFn(INVALID_ENTITY_ID, cfg)

      Then("returns a NotFoundError")
      assertNotFoundError(result)
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(config.deleteFn(INVALID_ENTITY_ID, _))
    }
  }
}
