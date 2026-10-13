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

package com.tle.admin.graphql.conversion

import com.tle.admin.graphql.conversion.EntityDetailsViewConverter.applyToBaseEntity
import com.tle.admin.graphql.conversion.LanguageBundleViewConverter.toLanguageBundle
import com.tle.common.workflow.Workflow
import com.tle.common.workflow.node.{
  DecisionNode,
  ParallelNode,
  ScriptNode,
  SerialNode,
  WorkflowItem,
  WorkflowNode
}
import io.github.openequella.graphql.api.views.{
  WorkflowDecisionView,
  WorkflowNodeView,
  WorkflowScriptView,
  WorkflowTaskView,
  WorkflowView
}
import io.github.openequella.graphql.client.{WorkflowAutoAction, WorkflowMoveLive, WorkflowNodeType}

import scala.util.chaining.scalaUtilChainingOps

/** Converter for transforming a GraphQL [[WorkflowView]] to a [[Workflow]] entity. */
object WorkflowViewConverter {

  /** Converts a GraphQL [[WorkflowView]] into a [[Workflow]].
    *
    * The view lists the workflow's nodes flat. The entity rebuilds the tree from each node's parent
    * and child index when [[Workflow#getRoot]] is first called, so only those need setting here.
    *
    * @param view
    *   the GraphQL workflow view.
    * @return
    *   a new [[Workflow]] populated with the view's details and nodes.
    * @throws java.lang.IllegalArgumentException
    *   if a node's parent is missing, or a node is missing the detail for its type
    */
  def toWorkflow(view: WorkflowView): Workflow = new Workflow().tap { to =>
    applyToBaseEntity(to, view.details)
    to.setMovelive(view.moveLive)
    to.setNodes(toNodes(view.nodes))
  }

  /** Converts a flat list of node views to entity nodes, restoring parent references by UUID.
    *
    * Uses a two-pass approach:
    *   1. Create all node entities and map them by UUID (allows forward references)
    *   2. Resolve parent UUIDs to actual entity references
    *
    * @throws java.lang.IllegalArgumentException
    *   if a referenced parent is missing
    */
  private def toNodes(nodes: List[WorkflowNodeView]): java.util.Set[WorkflowNode] =
    nodes.iterator
      .map(node => node.uuid -> toNode(node))
      .toMap
      .tap(linkParents(nodes, _))
      .values
      .asHashSet

  /** Sets each entity's parent to the entity its node view references by UUID.
    *
    * @throws java.lang.IllegalArgumentException
    *   if a referenced parent is missing
    */
  private def linkParents(
      nodes: List[WorkflowNodeView],
      entitiesByUuid: Map[String, WorkflowNode]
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

  private def toNode(from: WorkflowNodeView): WorkflowNode =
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
  private def toTypedNode(from: WorkflowNodeView): Option[WorkflowNode] = from.nodeType match {
    case WorkflowNodeType.SERIAL   => Some(new SerialNode())
    case WorkflowNodeType.PARALLEL => Some(new ParallelNode())
    case WorkflowNodeType.TASK     => from.task.map(toTask)
    case WorkflowNodeType.SCRIPT   => from.script.map(toScript)
    case WorkflowNodeType.DECISION => from.decision.map(toDecision)
  }

  private def toTask(from: WorkflowTaskView): WorkflowItem = new WorkflowItem().tap { to =>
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

  private def toScript(from: WorkflowScriptView): ScriptNode = new ScriptNode().tap { to =>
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

  private def toDecision(from: WorkflowDecisionView): DecisionNode = new DecisionNode().tap { to =>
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
