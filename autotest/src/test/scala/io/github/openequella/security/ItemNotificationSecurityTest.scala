package io.github.openequella.security

import io.github.openequella.Asserts.assertForbidden
import io.github.openequella.AutoTestUsers
import io.github.openequella.rest.RestApiTestSuite
import io.github.openequella.security.LegacyContentHelper.postItemSummaryEvent
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.prop.TableDrivenPropertyChecks._

/** Regression test ensuring a user without SHARE_ITEM cannot change an item's notification list by
  * posting the legacy Sections events directly.
  */
class ItemNotificationSecurityTest extends AnyFunSpec with RestApiTestSuite {

  private val USER_TO_NOTIFY = AutoTestUsers.USER_UUID

  // Registered Sections id of ShareWithOthersContentSection within the item summary tree.
  private val SHARE_SECTION_ID = "swoc"

  // The notify service is only offered before an item goes live, so the draft is the realistic case.
  private val items = Table(
    ("item", "uuid", "version"),
    ("a live item", "cadcd296-a4d7-4024-bb5d-6c7507e6872a", 2),
    ("a draft item", "880d0b42-3170-45a6-a1bc-3fc819162001", 1)
  )

  // Every test here checks what an unprivileged user is refused.
  override protected def beforeAll(): Unit = {
    super.beforeAll()
    loginAsLowPrivilegeUser()
  }

  // Posts a ShareWithOthersContentSection event to the given item.
  private def postNotificationEvent(
      uuid: String,
      version: Int,
      event: String,
      param: String
  ): Int =
    postItemSummaryEvent(
      session = session,
      itemUuid = uuid,
      itemVersion = version,
      sectionId = SHARE_SECTION_ID,
      event = event,
      params = Map("eventp__0" -> Seq(param))
    )

  describe("A user without SHARE_ITEM") {
    it("cannot replace the notification list with addNotifications") {
      forEvery(items) { (_, uuid, version) =>
        assertForbidden(
          postNotificationEvent(
            uuid,
            version,
            "addNotifications",
            s"""[{"uuid":"$USER_TO_NOTIFY"}]"""
          )
        )
      }
    }

    it("cannot clear the notification list with addNotifications") {
      forEvery(items) { (_, uuid, version) =>
        assertForbidden(postNotificationEvent(uuid, version, "addNotifications", "[]"))
      }
    }

    it("cannot remove a user from the notification list with removeNotification") {
      forEvery(items) { (_, uuid, version) =>
        assertForbidden(postNotificationEvent(uuid, version, "removeNotification", USER_TO_NOTIFY))
      }
    }
  }
}
