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

package com.tle.web.remoting.graphql.schema.types

import caliban.schema.Annotations.GQLDescription
import com.tle.common.workflow.node.DecisionNode

/** GraphQL representation of the decision-specific properties of a [[DecisionNode]].
  */
@GQLDescription("Details of a workflow decision that selects child steps by evaluating a script.")
final case class WorkflowDecision(
    @GQLDescription("The script used to select the child steps to proceed to.")
    script: Option[String],
    @GQLDescription("The UUID of the collection against which the decision is evaluated.")
    collectionUuid: Option[String]
)

object WorkflowDecision {
  def apply(node: DecisionNode): WorkflowDecision =
    WorkflowDecision(
      script = Option(node.getScript),
      collectionUuid = Option(node.getCollectionUuid)
    )
}
