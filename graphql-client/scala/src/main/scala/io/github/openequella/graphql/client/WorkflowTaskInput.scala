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

final case class WorkflowTaskInput(
    users: List[String] = Nil,
    groups: List[String] = Nil,
    roles: List[String] = Nil,
    description: scala.Option[LanguageBundleInput] = None,
    unanimousAcceptance: Boolean,
    escalate: Boolean,
    escalationDays: Int,
    allowEditing: Boolean,
    moveLive: WorkflowMoveLive,
    priority: Int,
    autoAction: WorkflowAutoAction,
    actionDays: Int,
    autoAssigns: List[String] = Nil,
    autoAssignNode: scala.Option[String] = None,
    autoAssignSchemaUuid: scala.Option[String] = None,
    userPath: scala.Option[String] = None,
    userSchemaUuid: scala.Option[String] = None,
    dueDatePath: scala.Option[String] = None,
    dueDateSchemaUuid: scala.Option[String] = None
)
object WorkflowTaskInput {
  implicit val encoder: ArgEncoder[WorkflowTaskInput] = new ArgEncoder[WorkflowTaskInput] {
    override def encode(value: WorkflowTaskInput): __Value =
      __ObjectValue(
        List(
          "users" -> __ListValue(
            value.users.map(value => implicitly[ArgEncoder[String]].encode(value))
          ),
          "groups" -> __ListValue(
            value.groups.map(value => implicitly[ArgEncoder[String]].encode(value))
          ),
          "roles" -> __ListValue(
            value.roles.map(value => implicitly[ArgEncoder[String]].encode(value))
          ),
          "description" -> value.description.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[LanguageBundleInput]].encode(value)
          ),
          "unanimousAcceptance" -> implicitly[ArgEncoder[Boolean]]
            .encode(value.unanimousAcceptance),
          "escalate"       -> implicitly[ArgEncoder[Boolean]].encode(value.escalate),
          "escalationDays" -> implicitly[ArgEncoder[Int]].encode(value.escalationDays),
          "allowEditing"   -> implicitly[ArgEncoder[Boolean]].encode(value.allowEditing),
          "moveLive"       -> implicitly[ArgEncoder[WorkflowMoveLive]].encode(value.moveLive),
          "priority"       -> implicitly[ArgEncoder[Int]].encode(value.priority),
          "autoAction"     -> implicitly[ArgEncoder[WorkflowAutoAction]].encode(value.autoAction),
          "actionDays"     -> implicitly[ArgEncoder[Int]].encode(value.actionDays),
          "autoAssigns"    -> __ListValue(
            value.autoAssigns.map(value => implicitly[ArgEncoder[String]].encode(value))
          ),
          "autoAssignNode" -> value.autoAssignNode.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "autoAssignSchemaUuid" -> value.autoAssignSchemaUuid.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "userPath" -> value.userPath.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "userSchemaUuid" -> value.userSchemaUuid.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "dueDatePath" -> value.dueDatePath.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "dueDateSchemaUuid" -> value.dueDateSchemaUuid.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          )
        )
      )
  }
}
