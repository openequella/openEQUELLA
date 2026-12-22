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

final case class WorkflowNodeInput(
    id: Long,
    uuid: String,
    nodeType: WorkflowNodeType,
    name: scala.Option[LanguageBundleInput] = None,
    rejectPoint: Boolean,
    childIndex: Int,
    parentUuid: scala.Option[String] = None,
    task: scala.Option[WorkflowTaskInput] = None,
    script: scala.Option[WorkflowScriptInput] = None,
    decision: scala.Option[WorkflowDecisionInput] = None
)
object WorkflowNodeInput {
  implicit val encoder: ArgEncoder[WorkflowNodeInput] = new ArgEncoder[WorkflowNodeInput] {
    override def encode(value: WorkflowNodeInput): __Value =
      __ObjectValue(
        List(
          "id"       -> implicitly[ArgEncoder[Long]].encode(value.id),
          "uuid"     -> implicitly[ArgEncoder[String]].encode(value.uuid),
          "nodeType" -> implicitly[ArgEncoder[WorkflowNodeType]].encode(value.nodeType),
          "name"     -> value.name.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[LanguageBundleInput]].encode(value)
          ),
          "rejectPoint" -> implicitly[ArgEncoder[Boolean]].encode(value.rejectPoint),
          "childIndex"  -> implicitly[ArgEncoder[Int]].encode(value.childIndex),
          "parentUuid"  -> value.parentUuid.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "task" -> value.task.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[WorkflowTaskInput]].encode(value)
          ),
          "script" -> value.script.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[WorkflowScriptInput]].encode(value)
          ),
          "decision" -> value.decision.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[WorkflowDecisionInput]].encode(value)
          )
        )
      )
  }
}
