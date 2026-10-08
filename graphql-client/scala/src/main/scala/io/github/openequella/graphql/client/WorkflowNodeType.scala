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

sealed trait WorkflowNodeType extends scala.Product with scala.Serializable { def value: String }
object WorkflowNodeType {
  case object DECISION extends WorkflowNodeType { val value: String = "DECISION" }
  case object PARALLEL extends WorkflowNodeType { val value: String = "PARALLEL" }
  case object SCRIPT   extends WorkflowNodeType { val value: String = "SCRIPT"   }
  case object SERIAL   extends WorkflowNodeType { val value: String = "SERIAL"   }
  case object TASK     extends WorkflowNodeType { val value: String = "TASK"     }

  implicit val decoder: ScalarDecoder[WorkflowNodeType] = {
    case __StringValue("DECISION") => Right(WorkflowNodeType.DECISION)
    case __StringValue("PARALLEL") => Right(WorkflowNodeType.PARALLEL)
    case __StringValue("SCRIPT")   => Right(WorkflowNodeType.SCRIPT)
    case __StringValue("SERIAL")   => Right(WorkflowNodeType.SERIAL)
    case __StringValue("TASK")     => Right(WorkflowNodeType.TASK)
    case other => Left(DecodingError(s"Can't build WorkflowNodeType from input $other"))
  }
  implicit val encoder: ArgEncoder[WorkflowNodeType] = {
    case WorkflowNodeType.DECISION => __EnumValue("DECISION")
    case WorkflowNodeType.PARALLEL => __EnumValue("PARALLEL")
    case WorkflowNodeType.SCRIPT   => __EnumValue("SCRIPT")
    case WorkflowNodeType.SERIAL   => __EnumValue("SERIAL")
    case WorkflowNodeType.TASK     => __EnumValue("TASK")
  }

  val values: scala.collection.immutable.Vector[WorkflowNodeType] =
    scala.collection.immutable.Vector(DECISION, PARALLEL, SCRIPT, SERIAL, TASK)
}
