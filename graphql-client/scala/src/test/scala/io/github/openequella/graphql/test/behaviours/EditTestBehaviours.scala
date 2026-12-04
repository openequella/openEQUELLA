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
import io.github.openequella.graphql.api.views.BaseEntityReferenceView
import io.github.openequella.graphql.api.{ApiError, LockedError}
import io.github.openequella.graphql.test.BaseEntityApiTestHelper.isEntityLockedForEditing
import io.github.openequella.graphql.test.GraphQLApiSpec
import io.github.openequella.graphql.test.TestHelper.{
  CREDENTIALS_ADMIN,
  INVALID_ENTITY_ID,
  assertAccessDeniedError,
  assertNotFoundError,
  checkApiError,
  withUser
}

/** Configuration for the [[EditTestBehaviours]] shared tests.
  *
  * Every function taking a [[ClientConfiguration]] is called with the session to run it against:
  * the suite's own, another user's for the locking tests, or an unauthenticated one for the access
  * checks.
  *
  * @param entityName
  *   Human-readable entity name used in test descriptions (e.g. `"dynamic collection"`).
  * @param withEntityToEdit
  *   Loan function which provides an entity the test may edit and save, and cleans it up
  *   afterwards. Changes are saved to it, so it must not be one other suites rely on - a clone, or
  *   a newly created entity. The caller's implicit [[ClientConfiguration]] is captured at the call
  *   site.
  * @param stableEntityIdFn
  *   Returns the ID of an entity which the concurrently running suites will not delete, for the
  *   tests which only start and cancel an edit session.
  * @param startEditFn
  *   Starts an edit session for the entity with the given ID.
  * @param cancelEditFn
  *   Cancels an edit session without forcing the unlock.
  * @param cancelEditForcedFn
  *   Cancels an edit session, forcing the unlock.
  * @param stopEditFn
  *   Saves the edited entity, keeping it locked.
  * @param stopEditAndUnlockFn
  *   Saves the edited entity and unlocks it.
  * @param getByIdFn
  *   Looks up the entity by ID, to check that a saved change was persisted.
  * @param editedIdFn
  *   Extracts the entity ID from an edit view.
  * @param stagingIdFn
  *   Extracts the ID of the staging area from an edit view.
  * @param savedIdFn
  *   Extracts the entity ID from a saved entity.
  * @param copyWithIdFn
  *   Returns a copy of an edit view with the entity ID replaced, to build one which cannot be
  *   resolved.
  * @param changeFn
  *   Makes a change to an edit view, which the save test then expects to be persisted.
  * @param assertChanged
  *   Asserts that a saved entity, or one fetched afterwards, holds the change made by `changeFn`.
  * @tparam E
  *   The edit view type returned by `startEdit` and accepted by `stopEdit`.
  * @tparam V
  *   The view type of the saved entity.
  */
case class EditBehaviourConfig[E, V](
    entityName: String,
    withEntityToEdit: (BaseEntityReferenceView => Unit) => Unit,
    stableEntityIdFn: () => Long,
    startEditFn: (Long, ClientConfiguration) => Either[List[ApiError], E],
    cancelEditFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit],
    cancelEditForcedFn: (Long, ClientConfiguration) => Either[List[ApiError], Unit],
    stopEditFn: (E, ClientConfiguration) => Either[List[ApiError], V],
    stopEditAndUnlockFn: (E, ClientConfiguration) => Either[List[ApiError], V],
    getByIdFn: (Long, ClientConfiguration) => Either[List[ApiError], V],
    editedIdFn: E => Long,
    stagingIdFn: E => String,
    savedIdFn: V => Long,
    copyWithIdFn: (E, Long) => E,
    changeFn: E => E,
    assertChanged: V => Unit
)

/** ScalaTest shared behaviour mixin for the edit session of an entity - `startEdit`, `cancelEdit`
  * and `stopEdit`, along with their forced and unlocking variants.
  *
  * Mix this trait into a test class and call each behaviour inside its own `describe` block:
  *
  * {{{
  * describe("startEdit") { startEditBehaviour(editConfig) }
  * describe("cancelEdit/cancelEditForced") { cancelEditBehaviour(editConfig) }
  * describe("stopEdit/stopEditAndUnlock") { stopEditBehaviour(editConfig) }
  * }}}
  *
  * The locking tests hold the lock as [[CREDENTIALS_ADMIN]]. A lock held by the same user is taken
  * over by `startEdit` rather than refused, whichever session holds it, so only another user's lock
  * can be refused.
  */
trait EditTestBehaviours extends CrossInstitutionTestBehaviours {
  self: GraphQLApiSpec =>

  /** Registers the `it` blocks covering `startEdit`.
    *
    * @param config
    *   Entity-specific configuration for the edit tests.
    * @param cfg
    *   Authenticated [[ClientConfiguration]] for the happy-path tests.
    */
  def startEditBehaviour[E, V](
      config: EditBehaviourConfig[E, V]
  )(implicit cfg: ClientConfiguration): Unit = {
    it(s"initiates an edit session for a ${config.entityName}") {
      Given(s"a ${config.entityName}")
      config.withEntityToEdit { entity =>
        When("calling startEdit with its ID")
        withEditSession(config, entity.id) { editView =>
          Then(s"the ${config.entityName} is returned ready for editing")
          config.editedIdFn(editView) shouldBe entity.id

          And("a staging area has been created for it")
          config.stagingIdFn(editView) should not be empty

          And("it is locked against editing by another user")
          isLocked(config, entity.id) shouldBe true
        }
      }
    }

    it(s"returns a NotFoundError for an invalid ${config.entityName} ID") {
      assertNotFoundError(config.startEditFn(INVALID_ENTITY_ID, cfg))
    }

    it(s"returns a LockedError when another user is editing the ${config.entityName}") {
      Given(s"a ${config.entityName} being edited by another user")
      config.withEntityToEdit { entity =>
        withLockHeldByAnotherUser(config, entity.id) {
          When("calling startEdit")
          val result = config.startEditFn(entity.id, cfg)

          Then("returns a LockedError")
          checkApiError(result) shouldBe a[LockedError]
        }
      }
    }

    crossInstitutionBehaviour(
      CrossInstitutionBehaviourConfig[E](
        entityName = config.entityName,
        entityId = config.stableEntityIdFn,
        lookup = config.startEditFn,
        assertFound = result =>
          try config.editedIdFn(result.value) should be > 0L
          finally result.foreach(edit => config.cancelEditFn(config.editedIdFn(edit), cfg)),
        assertNotFound = assertNotFoundError
      )
    )

    it("denies access when not authenticated") {
      assertAccessDeniedError(config.startEditFn(config.stableEntityIdFn(), _))
    }
  }

  /** Registers the `it` blocks covering `cancelEdit` and `cancelEditForced`.
    *
    * @param config
    *   Entity-specific configuration for the edit tests.
    * @param cfg
    *   Authenticated [[ClientConfiguration]] for the happy-path tests.
    */
  def cancelEditBehaviour[E, V](
      config: EditBehaviourConfig[E, V]
  )(implicit cfg: ClientConfiguration): Unit = {
    it("cancels an edit session and releases the lock") {
      Given(s"a ${config.entityName} being edited")
      config.withEntityToEdit { entity =>
        config.startEditFn(entity.id, cfg).value

        When("calling cancelEdit")
        val result = config.cancelEditFn(entity.id, cfg)

        Then("completes without errors")
        result.isRight shouldBe true

        And(s"the ${config.entityName} is no longer locked for editing")
        isLocked(config, entity.id) shouldBe false
      }
    }

    it(s"returns a NotFoundError for an invalid ${config.entityName} ID") {
      assertNotFoundError(config.cancelEditFn(INVALID_ENTITY_ID, cfg))
    }

    it("returns a LockedError when cancelling another user's edit without forcing") {
      Given(s"a ${config.entityName} being edited by another user")
      config.withEntityToEdit { entity =>
        withLockHeldByAnotherUser(config, entity.id) {
          When("calling cancelEdit")
          val result = config.cancelEditFn(entity.id, cfg)

          Then("returns a LockedError")
          checkApiError(result) shouldBe a[LockedError]

          And("the lock remains")
          checkApiError(config.startEditFn(entity.id, cfg)) shouldBe a[LockedError]
        }
      }
    }

    it("forcefully releases another user's lock with cancelEditForced") {
      Given(s"a ${config.entityName} being edited by another user")
      config.withEntityToEdit { entity =>
        withLockHeldByAnotherUser(config, entity.id) {
          When("calling cancelEditForced")
          val result = config.cancelEditForcedFn(entity.id, cfg)

          Then("completes without errors and the lock is released")
          result.isRight shouldBe true
          isLocked(config, entity.id) shouldBe false
        }
      }
    }

    it("denies access when not authenticated") {
      assertAccessDeniedError(config.cancelEditForcedFn(config.stableEntityIdFn(), _))
    }
  }

  /** Registers the `it` blocks covering `stopEdit` and `stopEditAndUnlock`.
    *
    * @param config
    *   Entity-specific configuration for the edit tests.
    * @param cfg
    *   Authenticated [[ClientConfiguration]] for the happy-path tests.
    */
  def stopEditBehaviour[E, V](
      config: EditBehaviourConfig[E, V]
  )(implicit cfg: ClientConfiguration): Unit = {
    it(s"saves changes to a ${config.entityName} and unlocks it") {
      Given(s"a ${config.entityName} being edited")
      config.withEntityToEdit { entity =>
        withEditSession(config, entity.id) { editView =>
          When("calling stopEditAndUnlock with a change")
          val result = config.stopEditAndUnlockFn(config.changeFn(editView), cfg)

          Then(s"the saved ${config.entityName} is returned with the change")
          val saved = result.value
          config.savedIdFn(saved) shouldBe entity.id
          config.assertChanged(saved)

          And("the change is persisted")
          config.assertChanged(config.getByIdFn(entity.id, cfg).value)

          And(s"the ${config.entityName} is no longer locked for editing")
          isLocked(config, entity.id) shouldBe false
        }
      }
    }

    it(s"saves changes and keeps the ${config.entityName} locked with stopEdit") {
      Given(s"a ${config.entityName} being edited")
      config.withEntityToEdit { entity =>
        withEditSession(config, entity.id) { editView =>
          When("calling stopEdit")
          val result = config.stopEditFn(editView, cfg)

          Then(s"the saved ${config.entityName} is returned")
          config.savedIdFn(result.value) shouldBe entity.id

          And(s"the ${config.entityName} remains locked for editing")
          isLocked(config, entity.id) shouldBe true
        }
      }
    }

    it(s"returns a NotFoundError for an invalid ${config.entityName} ID") {
      Given("an edit view whose ID does not resolve")
      config.withEntityToEdit { entity =>
        withEditSession(config, entity.id) { editView =>
          When("calling stopEditAndUnlock")
          val result =
            config.stopEditAndUnlockFn(config.copyWithIdFn(editView, INVALID_ENTITY_ID), cfg)

          Then("returns a NotFoundError")
          assertNotFoundError(result)
        }
      }
    }

    it("denies access when not authenticated") {
      Given(s"a ${config.entityName} being edited")
      config.withEntityToEdit { entity =>
        withEditSession(config, entity.id) { editView =>
          assertAccessDeniedError(config.stopEditAndUnlockFn(editView, _))
        }
      }
    }
  }

  /** Starts an edit session for the test body, force-cancelling it afterwards so that no lock is
    * left behind.
    */
  private def withEditSession[E, V](config: EditBehaviourConfig[E, V], id: Long)(
      test: E => Unit
  )(implicit cfg: ClientConfiguration): Unit = {
    val editView = config.startEditFn(id, cfg).value
    try test(editView)
    finally config.cancelEditForcedFn(id, cfg)
  }

  /** Locks the entity as another user for the test body, force-cancelling the lock afterwards. */
  private def withLockHeldByAnotherUser[E, V](config: EditBehaviourConfig[E, V], id: Long)(
      test: => Unit
  )(implicit cfg: ClientConfiguration): Unit = {
    withUser(CREDENTIALS_ADMIN)(config.startEditFn(id, _).value)
    try test
    finally config.cancelEditForcedFn(id, cfg)
  }

  /** Whether another user is prevented from editing the entity by a lock. */
  private def isLocked[E, V](config: EditBehaviourConfig[E, V], id: Long)(implicit
      cfg: ClientConfiguration
  ): Boolean =
    isEntityLockedForEditing(id, config.startEditFn, config.cancelEditForcedFn)
}
