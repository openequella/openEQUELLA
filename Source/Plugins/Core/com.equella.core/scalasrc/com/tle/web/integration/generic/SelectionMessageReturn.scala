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

package com.tle.web.integration.generic

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.{ArrayNode, ObjectNode}
import com.tle.common.util.UriUtils
import com.tle.web.sections.js.generic.Js
import com.tle.web.sections.render.TagState
import com.tle.web.sections.standard.renderers.DivRenderer

import java.util.Optional

/** Where to post a selection back to an LMS that embeds oEQ, and the return state it expects. */
@SerialVersionUID(1L)
final class SelectionMessageReturn private (val origin: String, val state: String)
    extends Serializable {
  import SelectionMessageReturn.{MESSAGE_TYPE, MESSAGE_VERSION}

  /** Render a script that posts the selection to the LMS page once the page is ready.
    *
    * @param mapper
    *   Serializes the message to JSON.
    * @param links
    *   The selected resources, in the same JSON form the legacy form POST sends.
    * @return
    *   The page body that replaces the auto-submitting form.
    */
  def render(mapper: ObjectMapper, links: ArrayNode): DivRenderer = {
    val payload = Js.call(Js.function("JSON.parse"), Js.str(messageJson(mapper, links)))
    val tag     = new TagState()
    tag.addReadyStatements(Js.function("window.parent.postMessage"), payload, Js.str(origin))
    new DivRenderer(tag)
  }

  /** The message that the LMS page listens for. */
  private def messageJson(mapper: ObjectMapper, links: ArrayNode): String = {
    val message = mapper
      .createObjectNode()
      .put("type", MESSAGE_TYPE)
      .put("version", MESSAGE_VERSION)
      .put("state", state)
    mapper.writeValueAsString(message.set[ObjectNode]("links", links))
  }
}

object SelectionMessageReturn {

  // Values shared with the LMS integration, so they must match what it sends and expects.
  private val POST_MESSAGE_V1      = "postmessage-v1"
  private val RETURN_STATE_PATTERN = "[0-9a-f]{32}"
  private val MESSAGE_TYPE         = "oeq.selection"
  private val MESSAGE_VERSION      = 1

  /** Read the return settings from a launch.
    *
    * @param method
    *   The launch's `returnmethod`; null keeps the legacy form POST.
    * @param state
    *   The launch's `returnstate`, which is echoed back with the selection.
    * @param callback
    *   The launch's raw `returnurl`, not the legacy copy that gets "http://" prefixed to anything
    *   that doesn't parse. The selection is posted to its origin.
    * @return
    *   The postMessage return settings, or empty for the legacy form POST.
    * @throws IllegalArgumentException
    *   If the return method is unknown, or the state or return URL is invalid.
    */
  def fromLaunch(
      method: String,
      state: String,
      callback: String
  ): Optional[SelectionMessageReturn] =
    method match {
      case null            => Optional.empty()
      case POST_MESSAGE_V1 => Optional.of(fromPostMessageV1Launch(state, callback))
      case _ => throw new IllegalArgumentException("Unsupported selection returnmethod")
    }

  /** Validate a postmessage-v1 launch: a well-formed return state and an http(s) callback origin.
    */
  private def fromPostMessageV1Launch(state: String, callback: String): SelectionMessageReturn = {
    require(
      state != null && state.matches(RETURN_STATE_PATTERN),
      "Invalid selection returnstate"
    )
    val origin = UriUtils
      .parseHttpOrigin(callback)
      .getOrElse(throw new IllegalArgumentException("Invalid selection returnurl"))
    new SelectionMessageReturn(origin, state)
  }
}
