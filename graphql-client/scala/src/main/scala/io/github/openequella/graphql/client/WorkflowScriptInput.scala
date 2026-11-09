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

package io.github.openequella.graphql.client

import caliban.client._
import caliban.client.__Value._

final case class WorkflowScriptInput(
    description: scala.Option[LanguageBundleInput] = None,
    script: scala.Option[String] = None,
    moveLive: WorkflowMoveLive,
    proceedNext: Boolean,
    notifyOnCompletion: Boolean,
    usersNotifyOnCompletion: List[String] = Nil,
    groupsNotifyOnCompletion: List[String] = Nil,
    usersNotifyOnError: List[String] = Nil,
    groupsNotifyOnError: List[String] = Nil
)
object WorkflowScriptInput {
  implicit val encoder: ArgEncoder[WorkflowScriptInput] = new ArgEncoder[WorkflowScriptInput] {
    override def encode(value: WorkflowScriptInput): __Value =
      __ObjectValue(
        List(
          "description" -> value.description.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[LanguageBundleInput]].encode(value)
          ),
          "script" -> value.script.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "moveLive"           -> implicitly[ArgEncoder[WorkflowMoveLive]].encode(value.moveLive),
          "proceedNext"        -> implicitly[ArgEncoder[Boolean]].encode(value.proceedNext),
          "notifyOnCompletion" -> implicitly[ArgEncoder[Boolean]].encode(value.notifyOnCompletion),
          "usersNotifyOnCompletion" -> __ListValue(
            value.usersNotifyOnCompletion.map(value => implicitly[ArgEncoder[String]].encode(value))
          ),
          "groupsNotifyOnCompletion" -> __ListValue(
            value.groupsNotifyOnCompletion.map(value =>
              implicitly[ArgEncoder[String]].encode(value)
            )
          ),
          "usersNotifyOnError" -> __ListValue(
            value.usersNotifyOnError.map(value => implicitly[ArgEncoder[String]].encode(value))
          ),
          "groupsNotifyOnError" -> __ListValue(
            value.groupsNotifyOnError.map(value => implicitly[ArgEncoder[String]].encode(value))
          )
        )
      )
  }
}
