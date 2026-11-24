package io.github.openequella.security

import io.github.openequella.rest.RestApiSession
import org.apache.commons.httpclient.methods.PostMethod

/** Helpers for invoking legacy Sections event handlers. */
object LegacyContentHelper {

  /** Posts a legacy Sections event to a page through the content submit API.
    *
    * @param session
    *   The REST session to post as.
    * @param path
    *   Path of the legacy page, relative to the submit endpoint, e.g. `hierarchy.do`.
    * @param event
    *   The event, as the section id and its event handler method, e.g. `aodkrl.addAsKeyResource`.
    * @param params
    *   Any further request parameters, by name, such as event arguments (`eventp__0`) or component
    *   values.
    * @return
    *   The HTTP status of the response.
    */
  def postEvent(
      session: RestApiSession,
      path: String,
      event: String,
      params: Map[String, Seq[String]] = Map.empty
  ): Int = {
    val endpoint = s"${session.institutionUrl}api/content/submit/$path"

    val payload = session.mapper.createObjectNode()
    payload.putArray("event__").add(event)
    params.foreach { case (name, values) =>
      values.foldLeft(payload.putArray(name))(_.add(_))
    }

    session.executeWithEntity(new PostMethod(endpoint), payload)
  }

  /** Posts a legacy Sections event to a section of an item's summary page through the content
    * submit API.
    *
    * @param session
    *   The REST session to post as.
    * @param itemUuid
    *   UUID of the item whose summary page hosts the section.
    * @param itemVersion
    *   Version of that item.
    * @param sectionId
    *   Registered Sections id of the section within the item summary tree.
    * @param event
    *   Name of the section's event handler method.
    * @param params
    *   Any further request parameters.
    * @return
    *   The HTTP status of the response.
    */
  def postItemSummaryEvent(
      session: RestApiSession,
      itemUuid: String,
      itemVersion: Int,
      sectionId: String,
      event: String,
      params: Map[String, Seq[String]] = Map.empty
  ): Int =
    postEvent(
      session = session,
      path = s"items/$itemUuid/$itemVersion/",
      event = s"$sectionId.$event",
      params = params + ("is.summaryId" -> Seq(sectionId))
    )
}
