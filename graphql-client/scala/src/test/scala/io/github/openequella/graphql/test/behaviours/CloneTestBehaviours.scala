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
import io.github.openequella.graphql.api.ApiError
import io.github.openequella.graphql.api.views.{BaseEntityReferenceView, EntityDetailsView}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.{getEntityName, withClonedEntity}
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.{
  INVALID_ENTITY_ID,
  assertAccessDeniedError,
  assertNotFoundError
}

/** Configuration for the [[CloneTestBehaviours#cloneBehaviour]] shared test.
  *
  * @param entityName
  *   Human-readable entity name used in test descriptions (e.g. `"workflow"`).
  * @param getFirstEntityFn
  *   Returns a reference to an entity to clone; the caller's implicit [[ClientConfiguration]] is
  *   captured at the call site.
  * @param getDetailsFn
  *   Looks up the details of an entity by ID, taking the ID and the session to run it against.
  * @param cloneFn
  *   Clone function, taking the ID and the session to run it against. Called both as the
  *   authenticated user and, for the access check, as an unauthenticated one.
  * @param deleteFn
  *   Delete function, taking the ID and the session to run it against, used to clean up the clone.
  */
case class CloneBehaviourConfig(
    entityName: String,
    getFirstEntityFn: () => BaseEntityReferenceView,
    getDetailsFn: (Long, ClientConfiguration) => Either[List[ApiError], EntityDetailsView],
    cloneFn: (Long, ClientConfiguration) => Either[List[ApiError], BaseEntityReferenceView],
    deleteFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit]
)

/** ScalaTest shared behaviour mixin for entity clone tests.
  *
  * Mix this trait into a [[GraphQLApiSpec]]-based test class and call [[cloneBehaviour]] inside a
  * `describe` block to get the standard clone test cases.
  */
trait CloneTestBehaviours {
  self: GraphQLApiSpec =>

  /** Registers three `it` blocks covering the standard clone scenarios.
    *
    * @param config
    *   Entity-specific configuration for the clone tests.
    * @param cfg
    *   Authenticated [[ClientConfiguration]] for the happy-path tests.
    */
  def cloneBehaviour(config: CloneBehaviourConfig)(implicit cfg: ClientConfiguration): Unit = {
    def nameOf(id: Long): String = getEntityName(config.getDetailsFn(id, cfg).value).value

    it(s"creates a copy of an existing ${config.entityName}") {
      Given(s"an existing ${config.entityName}")
      val original = config.getFirstEntityFn()

      When(s"cloning the ${config.entityName}")
      withClonedEntity(original.id, config.cloneFn(_, cfg), config.deleteFn(_, cfg)) { cloneRef =>
        Then("returns a reference to a new entity")
        cloneRef.id should not be original.id
        cloneRef.uuid should not be original.uuid

        And(s"the clone can be retrieved by its new ID, named as a copy of the original")
        val cloneName = nameOf(cloneRef.id)
        cloneName should startWith("Copy of ")
        cloneName should include(nameOf(original.id))
      }
    }

    it(s"returns a NotFoundError for an invalid ${config.entityName} ID") {
      Given(s"an invalid ${config.entityName} ID")
      val result = config.cloneFn(INVALID_ENTITY_ID, cfg)

      Then("returns a NotFoundError")
      assertNotFoundError(result)
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(config.cloneFn(INVALID_ENTITY_ID, _))
    }
  }
}
