package io.github.openequella.security

import io.github.openequella.Asserts.{assertForbidden, assertOk}
import io.github.openequella.rest.RestApiTestSuite
import io.github.openequella.security.LegacyContentHelper.{postEvent, postItemSummaryEvent}
import org.apache.commons.httpclient.methods.GetMethod
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import scala.jdk.CollectionConverters._

/** Regression test ensuring a user without MODIFY_KEY_RESOURCE cannot change an item's key resource
  * topics by posting the legacy Sections events directly.
  */
class HierarchyKeyResourceSecurityTest extends AnyFunSpec with Matchers with RestApiTestSuite {

  // A live item.
  private val ITEM_UUID    = "cadcd296-a4d7-4024-bb5d-6c7507e6872a"
  private val ITEM_VERSION = 2

  // A topic the item is not a key resource of. Not virtual, so the same in either format.
  private val NEW_TOPIC_ID = "91a08805-d5f9-478d-aaaf-eff61a266667"

  // The virtual topic 'A James', which the item is already a key resource of, in the legacy format
  // the events take and in the new format the REST API returns.
  private val EXISTING_TOPIC_LEGACY_ID = "886aa61d-f8df-4e82-8984-c487849f80ff:A+James"
  private val EXISTING_TOPIC_ID        = "886aa61d-f8df-4e82-8984-c487849f80ff:QSBKYW1lcw"

  // Registered Sections id of HierarchyTreeSection within the item summary tree, and the parameter
  // of its topic checkboxes.
  private val HIERARCHY_TREE_SECTION_ID = "ht"
  private val TOPIC_SELECTIONS_ID       = "ht_krs"

  // Registered Sections id of AddOrDeleteKeyResourceLink within the hierarchy page.
  private val KEY_RESOURCE_LINK_SECTION_ID = "aodkrl"

  /** Posts the HierarchyTreeSection 'add' event with the given topics checked. */
  private def postAddToHierarchy(checkedTopicIds: Seq[String]): Int =
    postItemSummaryEvent(
      session = session,
      itemUuid = ITEM_UUID,
      itemVersion = ITEM_VERSION,
      sectionId = HIERARCHY_TREE_SECTION_ID,
      event = "addToHierarchy",
      params = Map(TOPIC_SELECTIONS_ID -> checkedTopicIds)
    )

  /** Posts an AddOrDeleteKeyResourceLink event for the item and the given topic. */
  private def postKeyResourceLinkEvent(event: String, topicId: String): Int =
    postEvent(
      session = session,
      path = "hierarchy.do",
      event = s"$KEY_RESOURCE_LINK_SECTION_ID.$event",
      params = Map(
        "eventp__0" -> Seq(s"$ITEM_UUID/$ITEM_VERSION"),
        "eventp__1" -> Seq(topicId)
      )
    )

  /** The topics the item is a key resource of, read as the default test user. */
  private def keyResourceTopics: Set[String] = {
    val method = get(
      new GetMethod(
        s"${session.institutionUrl}api/browsehierarchy2/key-resource/$ITEM_UUID/$ITEM_VERSION"
      )
    )
    assertOk(method.getStatusCode)
    toJsonNode(method).elements().asScala.map(_.asText()).toSet
  }

  describe("A user without MODIFY_KEY_RESOURCE posting HierarchyTreeSection.addToHierarchy") {
    it("cannot add an item to a topic") {
      withLowPrivilegeUser {
        assertForbidden(postAddToHierarchy(Seq(NEW_TOPIC_ID)))
      }

      keyResourceTopics should not contain NEW_TOPIC_ID
    }

    it("cannot remove an item from a topic by leaving it unchecked") {
      // Topics the user cannot modify are never offered for selection, so leaving one unchecked
      // is not a request to remove it: the update succeeds, but the key resource is kept.
      withLowPrivilegeUser {
        assertOk(postAddToHierarchy(Seq.empty))
      }

      keyResourceTopics should contain(EXISTING_TOPIC_ID)
    }
  }

  describe("A user without MODIFY_KEY_RESOURCE posting AddOrDeleteKeyResourceLink events") {
    it("cannot add an item to a topic with addAsKeyResource") {
      withLowPrivilegeUser {
        assertForbidden(postKeyResourceLinkEvent("addAsKeyResource", NEW_TOPIC_ID))
      }

      keyResourceTopics should not contain NEW_TOPIC_ID
    }

    it("cannot remove an item from a topic with removeKeyResource") {
      withLowPrivilegeUser {
        assertForbidden(postKeyResourceLinkEvent("removeKeyResource", EXISTING_TOPIC_LEGACY_ID))
      }

      keyResourceTopics should contain(EXISTING_TOPIC_ID)
    }
  }
}
