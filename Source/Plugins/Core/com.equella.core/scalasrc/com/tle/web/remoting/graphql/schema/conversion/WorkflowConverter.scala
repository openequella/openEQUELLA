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

package com.tle.web.remoting.graphql.schema.conversion

import com.tle.common.workflow.node.{
  DecisionNode,
  ParallelNode,
  ScriptNode,
  SerialNode,
  WorkflowItem,
  WorkflowNode => WorkflowNodeEntity
}
import com.tle.web.remoting.graphql.schema.conversion.EntityDetailsConverter.{
  populateBaseEntity,
  toLanguageBundle
}
import com.tle.web.remoting.graphql.schema.types.{
  Workflow,
  WorkflowAutoAction,
  WorkflowDecision,
  WorkflowMoveLive,
  WorkflowNode,
  WorkflowNodeType,
  WorkflowScript,
  WorkflowTask
}

import scala.util.chaining.scalaUtilChainingOps

/** Converts GraphQL workflow representations to Hibernate workflow entities. */
object WorkflowConverter {

  /** Converts a GraphQL workflow to its Hibernate entity representation. */
  def toWorkflow(from: Workflow): com.tle.common.workflow.Workflow =
    new com.tle.common.workflow.Workflow().tap { to =>
      populateBaseEntity(from.details, to)
      to.setMovelive(from.moveLive)
      to.setNodes(toNodes(from.nodes))
    }

  /** Converts a flat list of GraphQL nodes to entity nodes, restoring parent references by UUID.
    *
    * Uses a two-pass approach:
    *   1. Create all node entities and map them by UUID (allows forward references)
    *   2. Resolve parent UUIDs to actual entity references
    *
    * @throws java.lang.IllegalArgumentException
    *   if a referenced parent is missing
    */
  private def toNodes(nodes: List[WorkflowNode]): java.util.Set[WorkflowNodeEntity] =
    nodes.iterator
      .map(node => node.uuid -> toNode(node))
      .toMap
      .tap(linkParents(nodes, _))
      .values
      .asHashSet

  /** Sets each entity's parent to the entity its GraphQL node references by UUID.
    *
    * @throws java.lang.IllegalArgumentException
    *   if a referenced parent is missing
    */
  private def linkParents(
      nodes: List[WorkflowNode],
      entitiesByUuid: Map[String, WorkflowNodeEntity]
  ): Unit =
    for {
      node       <- nodes
      parentUuid <- node.parentUuid
    } {
      val parent = entitiesByUuid.getOrElse(
        parentUuid,
        throw new IllegalArgumentException(
          s"Parent node $parentUuid for node ${node.uuid} not found"
        )
      )

      entitiesByUuid(node.uuid).setParent(parent)
    }

  private def toNode(from: WorkflowNode): WorkflowNodeEntity =
    toTypedNode(from)
      .getOrElse(
        throw new IllegalArgumentException(
          s"${from.nodeType} node ${from.uuid} is missing its details"
        )
      )
      .tap { to =>
        to.setId(from.id)
        to.setUuid(from.uuid)
        to.setRejectPoint(from.rejectPoint)
        to.setChildIndex(from.childIndex)
        from.name.foreach(bundle => to.setName(bundle convert toLanguageBundle))
      }

  // Creates the entity subclass for the node type, or None if its type-specific detail is missing.
  private def toTypedNode(from: WorkflowNode): Option[WorkflowNodeEntity] = from.nodeType match {
    case WorkflowNodeType.SERIAL   => Some(new SerialNode())
    case WorkflowNodeType.PARALLEL => Some(new ParallelNode())
    case WorkflowNodeType.TASK     => from.task.map(toTask)
    case WorkflowNodeType.SCRIPT   => from.script.map(toScript)
    case WorkflowNodeType.DECISION => from.decision.map(toDecision)
  }

  private def toTask(from: WorkflowTask): WorkflowItem = new WorkflowItem().tap { to =>
    to.setUsers(from.users.asHashSet)
    to.setGroups(from.groups.asHashSet)
    to.setRoles(from.roles.asHashSet)
    to.setAutoAssigns(from.autoAssigns.asHashSet)
    from.description.foreach(bundle => to.setDescription(bundle convert toLanguageBundle))
    to.setUnanimousacceptance(from.unanimousAcceptance)
    to.setEscalate(from.escalate)
    to.setEscalationdays(from.escalationDays)
    to.setAllowEditing(from.allowEditing)
    to.setMovelive(toMoveLive(from.moveLive))
    to.setPriority(from.priority)
    to.setAutoAction(toAutoAction(from.autoAction))
    to.setActionDays(from.actionDays)
    from.autoAssignNode.foreach(to.setAutoAssignNode)
    from.autoAssignSchemaUuid.foreach(to.setAutoAssignSchemaUuid)
    from.userPath.foreach(to.setUserPath)
    from.userSchemaUuid.foreach(to.setUserSchemaUuid)
    from.dueDatePath.foreach(to.setDueDatePath)
    from.dueDateSchemaUuid.foreach(to.setDueDateSchemaUuid)
  }

  private def toScript(from: WorkflowScript): ScriptNode = new ScriptNode().tap { to =>
    from.description.foreach(bundle => to.setDescription(bundle convert toLanguageBundle))
    from.script.foreach(to.setScript)
    to.setMovelive(toMoveLive(from.moveLive))
    to.setProceedNext(from.proceedNext)
    to.setNotifyOnCompletion(from.notifyOnCompletion)
    to.setUsersNotifyOnCompletion(from.usersNotifyOnCompletion.asHashSet)
    to.setGroupsNotifyOnCompletion(from.groupsNotifyOnCompletion.asHashSet)
    to.setUsersNotifyOnError(from.usersNotifyOnError.asHashSet)
    to.setGroupsNotifyOnError(from.groupsNotifyOnError.asHashSet)
  }

  private def toDecision(from: WorkflowDecision): DecisionNode = new DecisionNode().tap { to =>
    from.script.foreach(to.setScript)
    from.collectionUuid.foreach(to.setCollectionUuid)
  }

  private def toMoveLive(from: WorkflowMoveLive): WorkflowItem.MoveLive = from match {
    case WorkflowMoveLive.NO       => WorkflowItem.MoveLive.NO
    case WorkflowMoveLive.ARRIVAL  => WorkflowItem.MoveLive.ARRIVAL
    case WorkflowMoveLive.ACCEPTED => WorkflowItem.MoveLive.ACCEPTED
  }

  private def toAutoAction(from: WorkflowAutoAction): WorkflowItem.AutoAction = from match {
    case WorkflowAutoAction.NONE   => WorkflowItem.AutoAction.NONE
    case WorkflowAutoAction.ACCEPT => WorkflowItem.AutoAction.ACCEPT
    case WorkflowAutoAction.REJECT => WorkflowItem.AutoAction.REJECT
  }
}
