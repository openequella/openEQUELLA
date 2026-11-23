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
import com.tle.web.sections.js.generic.Js
import com.tle.web.sections.render.TagState
import com.tle.web.sections.standard.renderers.DivRenderer

import java.net.URI
import java.util.Optional
import scala.util.Try

/** Where to post a selection back to an LMS that embeds oEQ, and the return state it expects. */
@SerialVersionUID(1L)
final class SelectionMessageReturn private (val origin: String, val state: String)
    extends Serializable {
  import SelectionMessageReturn.{MESSAGE_TYPE, MESSAGE_VERSION}

  /** Render a script that posts the selection to the LMS page once the page is ready. */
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

  /** Read the return settings from a launch. Empty when no returnmethod is sent, which keeps the
    * legacy form POST. Takes the raw callback URL, not the legacy copy that gets "http://" prefixed
    * to anything that doesn't parse.
    */
  def fromLaunch(
      method: String,
      state: String,
      callback: String
  ): Optional[SelectionMessageReturn] =
    method match {
      case null            => Optional.empty()
      case POST_MESSAGE_V1 =>
        require(
          state != null && state.matches(RETURN_STATE_PATTERN),
          "Invalid selection returnstate"
        )
        Optional.of(new SelectionMessageReturn(parseOrigin(callback), state))
      case _ => throw new IllegalArgumentException("Unsupported selection returnmethod")
    }

  /** The origin to post the selection to. postMessage parses the target origin as a URL and
    * compares origins itself, so case and default ports need no normalising here.
    */
  private def parseOrigin(callback: String): String =
    Try(new URI(callback)).toOption
      .filter(isAllowedCallbackUri)
      .map(uri => s"${uri.getScheme}://${uri.getRawAuthority}")
      .getOrElse(
        throw new IllegalArgumentException(
          "Invalid selection returnurl: expected an absolute HTTP(S) URL without credentials"
        )
      )

  private def isAllowedCallbackUri(uri: URI): Boolean =
    uri.getHost != null && uri.getRawUserInfo == null &&
      Seq("http", "https").exists(_.equalsIgnoreCase(uri.getScheme))
}
