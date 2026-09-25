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

/** GraphQL representation of a [[com.tle.common.workflow.Workflow]].
  *
  * All nodes of the workflow are returned in the single [[nodes]] field, as a flat list rather than
  * a nested tree. See [[WorkflowNode]] for how parent relationships are represented and why the
  * flat shape is used.
  */
@GQLDescription(
  "A workflow defining the moderation process applied to items in a collection."
)
final case class Workflow(
    @GQLDescription("Common details of the workflow.")
    details: EntityDetails,

    @GQLDescription(
      "Whether items using this workflow move live when moderation completes."
    )
    moveLive: Boolean,

    @GQLDescription(
      "All steps in this workflow, returned as a flat list. Parent " +
        "relationships are expressed by each node's parentUuid, and sibling order by its childIndex."
    )
    nodes: List[WorkflowNode]
)

object Workflow {

  /** Converts a workflow entity to its GraphQL representation. */
  def apply(entity: com.tle.common.workflow.Workflow): Workflow =
    Workflow(
      details = EntityDetails(entity),
      moveLive = entity.isMovelive,
      nodes = convertJavaList(entity.getNodes)(WorkflowNode.apply)
    )
}
