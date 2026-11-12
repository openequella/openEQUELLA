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
import io.github.openequella.graphql.api.views.{BaseEntityReferenceView, EntitySkeletonView}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.assertAccessDeniedError

/** Configuration for the [[CreateTestBehaviours]] shared tests.
  *
  * The behaviour builds the create-and-clean-up flow itself from these primitive operations, so a
  * caller only supplies the API functions, not a ready-made loan.
  *
  * @param entityName
  *   Human-readable entity name used in test descriptions (e.g. `"workflow"`).
  * @param startCreateFn
  *   Starts creating a new entity, taking the session to run it against.
  * @param buildDetailsFn
  *   Builds a fully populated edit view for a new entity from a `startCreate` skeleton.
  * @param addFn
  *   Adds a new entity without locking it, taking its details and the session.
  * @param addAndLockFn
  *   Adds a new entity and keeps it locked, taking its details and the session.
  * @param cancelEditForcedFn
  *   Force-cancels an edit session, taking the ID and the session; used to clean up locked
  *   entities.
  * @param deleteFn
  *   Deletes an entity, taking the ID and the session; used to clean up created entities.
  * @param expectedName
  *   The name the entity built by [[buildDetailsFn]] is expected to have once created.
  * @param nameByIdFn
  *   Looks up the name of a created entity by ID, taking the ID and the session.
  * @param isLockedFn
  *   Whether the entity with the given ID is locked for editing, taking the ID and the session.
  * @tparam D
  *   The entity's edit view type, as passed to `add`.
  */
case class CreateBehaviourConfig[D](
    entityName: String,
    startCreateFn: ClientConfiguration => Either[List[ApiError], EntitySkeletonView],
    buildDetailsFn: EntitySkeletonView => D,
    addFn: (D, ClientConfiguration) => Either[List[ApiError], BaseEntityReferenceView],
    addAndLockFn: (D, ClientConfiguration) => Either[List[ApiError], BaseEntityReferenceView],
    cancelEditForcedFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit],
    deleteFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit],
    expectedName: String,
    nameByIdFn: (Long, ClientConfiguration) => Option[String],
    isLockedFn: (Long, ClientConfiguration) => Boolean
)

/** ScalaTest shared behaviour mixin for entity creation tests - the `startCreate` and `add`
  * operations that together create a new entity.
  *
  * Mix this trait into a [[GraphQLApiSpec]]-based test class and call [[startCreateBehaviour]] and
  * [[addBehaviour]] inside their own `describe` blocks.
  */
trait CreateTestBehaviours {
  self: GraphQLApiSpec =>

  /** Registers the standard `startCreate` scenarios. */
  def startCreateBehaviour[D](
      config: CreateBehaviourConfig[D]
  )(implicit cfg: ClientConfiguration): Unit = {
    it(s"initiates creation of a new ${config.entityName}") {
      When("calling startCreate")
      val result = config.startCreateFn(cfg)

      Then("returns an EntitySkeletonView with an owner and a staging area")
      result.isRight shouldBe true
      val skeleton = result.value
      skeleton.uuid should not be empty
      skeleton.owner should not be empty
      skeleton.stagingId should not be empty
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(config.startCreateFn)
    }
  }

  /** Registers the standard `add` / `addAndLock` scenarios. */
  def addBehaviour[D](
      config: CreateBehaviourConfig[D]
  )(implicit cfg: ClientConfiguration): Unit = {
    it(s"creates a new ${config.entityName}") {
      When(s"creating a new ${config.entityName} with valid details")
      withNewEntity(config, config.addFn) { reference =>
        Then("the add result returns a valid BaseEntityReferenceView")
        reference.id should be > 0L
        reference.uuid should not be empty
        reference.owner should not be empty

        And(s"the ${config.entityName} can be retrieved by its ID")
        config.nameByIdFn(reference.id, cfg).value shouldBe config.expectedName

        And(s"the ${config.entityName} is not locked for editing")
        config.isLockedFn(reference.id, cfg) shouldBe false
      }
    }

    it(s"can keep the ${config.entityName} locked after creation with addAndLock") {
      When(s"creating a new ${config.entityName} with addAndLock")
      withNewEntity(config, config.addAndLockFn) { reference =>
        Then(s"the ${config.entityName} is locked for editing")
        config.isLockedFn(reference.id, cfg) shouldBe true
      }
    }

    it("denies access when not authenticated") {
      Given("a skeleton from startCreate (authenticated)")
      val skeleton = config.startCreateFn(cfg).value

      And(s"a fully populated ${config.entityName} edit view")
      val details = config.buildDetailsFn(skeleton)
      assertAccessDeniedError(config.addFn(details, _))
    }
  }

  /** Creates a new entity with `addFn`, runs the test body against it, and guarantees cleanup -
    * force-cancelling any edit lock and deleting the entity even if an assertion fails.
    */
  private def withNewEntity[D](
      config: CreateBehaviourConfig[D],
      addFn: (D, ClientConfiguration) => Either[List[ApiError], BaseEntityReferenceView]
  )(test: BaseEntityReferenceView => Unit)(implicit cfg: ClientConfiguration): Unit =
    BaseEntityApiTestHelper.withTestEntity(
      () => config.startCreateFn(cfg),
      config.buildDetailsFn,
      details => addFn(details, cfg),
      id => config.cancelEditForcedFn(id, cfg),
      id => config.deleteFn(id, cfg)
    )(test)
}
