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

sealed trait WorkflowMoveLive extends scala.Product with scala.Serializable { def value: String }
object WorkflowMoveLive {
  case object ACCEPTED extends WorkflowMoveLive { val value: String = "ACCEPTED" }
  case object ARRIVAL  extends WorkflowMoveLive { val value: String = "ARRIVAL"  }
  case object NO       extends WorkflowMoveLive { val value: String = "NO"       }

  implicit val decoder: ScalarDecoder[WorkflowMoveLive] = {
    case __StringValue("ACCEPTED") => Right(WorkflowMoveLive.ACCEPTED)
    case __StringValue("ARRIVAL")  => Right(WorkflowMoveLive.ARRIVAL)
    case __StringValue("NO")       => Right(WorkflowMoveLive.NO)
    case other => Left(DecodingError(s"Can't build WorkflowMoveLive from input $other"))
  }
  implicit val encoder: ArgEncoder[WorkflowMoveLive] = {
    case WorkflowMoveLive.ACCEPTED => __EnumValue("ACCEPTED")
    case WorkflowMoveLive.ARRIVAL  => __EnumValue("ARRIVAL")
    case WorkflowMoveLive.NO       => __EnumValue("NO")
  }

  val values: scala.collection.immutable.Vector[WorkflowMoveLive] =
    scala.collection.immutable.Vector(ACCEPTED, ARRIVAL, NO)
}
