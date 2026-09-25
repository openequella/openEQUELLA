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
import com.tle.common.workflow.node.{
  DecisionNode,
  ParallelNode,
  ScriptNode,
  SerialNode,
  WorkflowItem,
  WorkflowNode => WorkflowNodeEntity
}

/** The kind of step represented by a workflow node.
  *
  * Mirrors the single-character discriminator stored by [[WorkflowNodeEntity]].
  */
@GQLDescription("The kind of step represented by a workflow node.")
sealed trait WorkflowNodeType

object WorkflowNodeType {
  @GQLDescription("A group of child steps which run one after another.")
  case object SERIAL extends WorkflowNodeType

  @GQLDescription("A group of child steps which run in parallel.")
  case object PARALLEL extends WorkflowNodeType

  @GQLDescription("A branch which selects child steps by evaluating a script.")
  case object DECISION extends WorkflowNodeType

  @GQLDescription("A moderation task assigned to moderators who accept or reject the item.")
  case object TASK extends WorkflowNodeType

  @GQLDescription("A step which executes a script instead of involving a moderator.")
  case object SCRIPT extends WorkflowNodeType

  def apply(nodeType: Char): WorkflowNodeType = nodeType match {
    case WorkflowNodeEntity.SERIAL_TYPE   => SERIAL
    case WorkflowNodeEntity.PARALLEL_TYPE => PARALLEL
    case WorkflowNodeEntity.DECISION_TYPE => DECISION
    case WorkflowNodeEntity.ITEM_TYPE     => TASK
    case WorkflowNodeEntity.SCRIPT_TYPE   => SCRIPT
    case unknown                          =>
      throw new IllegalArgumentException(
        s"Unknown workflow node type discriminator: '$unknown'"
      )
  }
}

/** GraphQL representation of a node in a workflow.
  *
  * Workflow nodes form a tree conceptually, but are represented as a flat list in GraphQL, matching
  * the persistence model used by the workflow entities. A workflow query returns all nodes in
  * [[Workflow.nodes]] in a single response, so clients do not need to fetch nodes individually.
  *
  * Each node references its parent through [[parentUuid]], while [[childIndex]] defines its
  * position among siblings. Clients reconstruct the tree from these relationships.
  *
  * This also avoids exposing recursively nested children fields, which would require GraphQL
  * clients to choose a fixed selection depth even though workflow trees may be arbitrarily deep.
  *
  * Node-type-specific details are exposed through the mutually exclusive [[task]], [[script]], and
  * [[decision]] fields, selected by the [[nodeType]] discriminator.
  *
  * This uses a tagged representation (a case class plus an enum discriminator) rather than a
  * GraphQL union because unions can only be used as output types, while this type must also support
  * input when workflow nodes are saved.
  *
  * `TASK`, `SCRIPT`, and `DECISION`` nodes populate their corresponding detail field. `SERIAL`` and
  * `PARALLEL` nodes do not populate any of them.
  *
  * @see
  *   [[com.tle.common.workflow.node.WorkflowNode]]
  */
@GQLDescription("A single step, or grouping of steps, within a workflow.")
final case class WorkflowNode(
    @GQLDescription("Unique identifier for this node.")
    id: Long,

    @GQLDescription(
      "Universally unique identifier for this node, used to resolve parent references on save."
    )
    uuid: String,

    @GQLDescription("The kind of step represented by this node.")
    nodeType: WorkflowNodeType,

    @GQLDescription("Language bundle containing the display name of this node.")
    name: Option[LanguageBundle],

    @GQLDescription(
      "Whether rejecting at this node returns the item here rather than to the start of the workflow."
    )
    rejectPoint: Boolean,

    @GQLDescription("Position of this node among its siblings.")
    childIndex: Int,

    @GQLDescription("UUID of this node's parent. None for the workflow root.")
    parentUuid: Option[String],

    @GQLDescription("Task-specific detail. Only populated when the node type is TASK.")
    task: Option[WorkflowTask],

    @GQLDescription("Script-specific detail. Only populated when the node type is SCRIPT.")
    script: Option[WorkflowScript],

    @GQLDescription("Decision-specific detail. Only populated when the node type is DECISION.")
    decision: Option[WorkflowDecision]
)

object WorkflowNode {

  /** Converts a workflow node entity to its GraphQL representation. */
  def apply(node: WorkflowNodeEntity): WorkflowNode = {
    val (nodeType, task, script, decision) = node match {
      case _: SerialNode   => (WorkflowNodeType.SERIAL, None, None, None)
      case _: ParallelNode => (WorkflowNodeType.PARALLEL, None, None, None)
      case d: DecisionNode => (WorkflowNodeType.DECISION, None, None, Some(WorkflowDecision(d)))
      case t: WorkflowItem => (WorkflowNodeType.TASK, Some(WorkflowTask(t)), None, None)
      case s: ScriptNode   => (WorkflowNodeType.SCRIPT, None, Some(WorkflowScript(s)), None)
    }

    WorkflowNode(
      id = node.getId,
      uuid = node.getUuid,
      nodeType,
      name = Option(node.getName).map(LanguageBundle.apply),
      rejectPoint = node.isRejectPoint,
      childIndex = node.getChildIndex,
      parentUuid = Option(node.getParent).map(_.getUuid),
      task,
      script,
      decision
    )
  }
}
