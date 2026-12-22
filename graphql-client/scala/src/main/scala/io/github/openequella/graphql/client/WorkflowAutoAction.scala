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

import caliban.client.CalibanClientError.DecodingError
import caliban.client._
import caliban.client.__Value._

sealed trait WorkflowAutoAction extends scala.Product with scala.Serializable { def value: String }
object WorkflowAutoAction {
  case object ACCEPT extends WorkflowAutoAction { val value: String = "ACCEPT" }
  case object NONE   extends WorkflowAutoAction { val value: String = "NONE"   }
  case object REJECT extends WorkflowAutoAction { val value: String = "REJECT" }

  implicit val decoder: ScalarDecoder[WorkflowAutoAction] = {
    case __StringValue("ACCEPT") => Right(WorkflowAutoAction.ACCEPT)
    case __StringValue("NONE")   => Right(WorkflowAutoAction.NONE)
    case __StringValue("REJECT") => Right(WorkflowAutoAction.REJECT)
    case other => Left(DecodingError(s"Can't build WorkflowAutoAction from input $other"))
  }
  implicit val encoder: ArgEncoder[WorkflowAutoAction] = {
    case WorkflowAutoAction.ACCEPT => __EnumValue("ACCEPT")
    case WorkflowAutoAction.NONE   => __EnumValue("NONE")
    case WorkflowAutoAction.REJECT => __EnumValue("REJECT")
  }

  val values: scala.collection.immutable.Vector[WorkflowAutoAction] =
    scala.collection.immutable.Vector(ACCEPT, NONE, REJECT)
}
