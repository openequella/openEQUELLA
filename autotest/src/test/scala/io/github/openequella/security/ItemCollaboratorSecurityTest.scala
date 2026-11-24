package io.github.openequella.security

import io.github.openequella.Asserts.assertForbidden
import io.github.openequella.AutoTestUsers
import io.github.openequella.rest.RestApiTestSuite
import io.github.openequella.security.LegacyContentHelper.postItemSummaryEvent
import org.scalatest.funspec.AnyFunSpec

/** Regression test ensuring a user without REASSIGN_OWNERSHIP_ITEM cannot change an item's
  * collaborators by posting the legacy Sections events directly.
  */
class ItemCollaboratorSecurityTest extends AnyFunSpec with RestApiTestSuite {

  // A live item in the `rest` institution.
  private val ITEM_UUID    = "cadcd296-a4d7-4024-bb5d-6c7507e6872a"
  private val ITEM_VERSION = 2

  // Registered Sections id of ChangeOwnershipContentSection within the item summary tree.
  private val CHANGE_OWNERSHIP_SECTION_ID = "coc"

  // Every test here checks what an unprivileged user is refused.
  override protected def beforeAll(): Unit = {
    super.beforeAll()
    loginAsLowPrivilegeUser()
  }

  // Posts a ChangeOwnershipContentSection event.
  private def postCollaboratorEvent(event: String, param: String): Int =
    postItemSummaryEvent(
      session = session,
      itemUuid = ITEM_UUID,
      itemVersion = ITEM_VERSION,
      sectionId = CHANGE_OWNERSHIP_SECTION_ID,
      event = event,
      params = Map("eventp__0" -> Seq(param))
    )

  describe("A user without REASSIGN_OWNERSHIP_ITEM") {
    it("cannot add a collaborator via the legacy content event") {
      assertForbidden(
        postCollaboratorEvent("addCollaborators", s"""[{"uuid":"${AutoTestUsers.USER_UUID}"}]""")
      )
    }

    it("cannot remove a collaborator via the legacy content event") {
      assertForbidden(postCollaboratorEvent("removeCollaborator", AutoTestUsers.USER_UUID))
    }
  }
}
