package io.github.openequella.security

import io.github.openequella.Asserts.assertForbidden
import io.github.openequella.AutoTestUsers
import io.github.openequella.rest.RestApiTestSuite
import org.apache.commons.httpclient.methods.PostMethod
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

  // Posts a ChangeOwnershipContentSection event to the item's submit endpoint as the New UI does.
  private def postCollaboratorEvent(event: String, param: String): Int = {
    val endpoint =
      s"${session.institutionUrl}api/content/submit/items/$ITEM_UUID/$ITEM_VERSION/"

    val payload = session.mapper.createObjectNode()
    payload.putArray("event__").add(s"$CHANGE_OWNERSHIP_SECTION_ID.$event")
    payload.putArray("eventp__0").add(param)
    payload.putArray("is.summaryId").add(CHANGE_OWNERSHIP_SECTION_ID)

    post(new PostMethod(endpoint), payload).getStatusCode
  }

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
