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

package io.github.openequella.graphql.api.views

import caliban.client.SelectionBuilder
import io.github.openequella.graphql.client.{
  Workflow,
  WorkflowAutoAction,
  WorkflowDecision,
  WorkflowMoveLive,
  WorkflowNode,
  WorkflowNodeType,
  WorkflowScript,
  WorkflowTask
}

/** View model for a workflow, including its details and all of its steps.
  *
  * @param details
  *   Entity details for the workflow.
  * @param moveLive
  *   Whether items using this workflow move live when moderation completes.
  * @param nodes
  *   All steps in the workflow as a flat list. Parent relationships are expressed by each node's
  *   `parentUuid`, and sibling order by its `childIndex`.
  */
final case class WorkflowView(
    details: EntityDetailsView,
    moveLive: Boolean,
    nodes: List[WorkflowNodeView]
)
object WorkflowView {
  val selector: SelectionBuilder[Workflow, WorkflowView] =
    (
      Workflow.details(EntityDetailsView.selector) ~
        Workflow.moveLive ~
        Workflow.nodes(WorkflowNodeView.selector)
    ).mapN(WorkflowView.apply _)
}

/** A single step, or grouping of steps, in a workflow. Each of `task`, `script` and `decision` is
  * only populated for the matching `nodeType`.
  *
  * @param id
  *   Unique identifier for this node.
  * @param uuid
  *   Universally unique identifier for this node, used to resolve parent references on save.
  * @param nodeType
  *   The kind of step represented by this node.
  * @param name
  *   Display name of this node.
  * @param rejectPoint
  *   Whether rejecting at this node returns the item here rather than to the start of the workflow.
  * @param childIndex
  *   Position of this node among its siblings.
  * @param parentUuid
  *   UUID of this node's parent. None for the workflow root.
  * @param task
  *   Task-specific detail, when the node type is TASK.
  * @param script
  *   Script-specific detail, when the node type is SCRIPT.
  * @param decision
  *   Decision-specific detail, when the node type is DECISION.
  */
final case class WorkflowNodeView(
    id: Long,
    uuid: String,
    nodeType: WorkflowNodeType,
    name: Option[LanguageBundleView],
    rejectPoint: Boolean,
    childIndex: Int,
    parentUuid: Option[String],
    task: Option[WorkflowTaskView],
    script: Option[WorkflowScriptView],
    decision: Option[WorkflowDecisionView]
)
object WorkflowNodeView {
  val selector: SelectionBuilder[WorkflowNode, WorkflowNodeView] =
    (
      WorkflowNode.id ~
        WorkflowNode.uuid ~
        WorkflowNode.nodeType ~
        WorkflowNode.name(LanguageBundleView.selector) ~
        WorkflowNode.rejectPoint ~
        WorkflowNode.childIndex ~
        WorkflowNode.parentUuid ~
        WorkflowNode.task(WorkflowTaskView.selector) ~
        WorkflowNode.script(WorkflowScriptView.selector) ~
        WorkflowNode.decision(WorkflowDecisionView.selector)
    ).mapN(WorkflowNodeView.apply _)
}

/** The detail of a TASK node: who moderates it, and how.
  *
  * @param users
  *   IDs of users assigned as moderators for this task.
  * @param groups
  *   IDs of groups whose members are moderators for this task.
  * @param roles
  *   IDs of roles whose members are moderators for this task.
  * @param description
  *   Description shown to moderators.
  * @param unanimousAcceptance
  *   Whether every moderator must accept the task rather than only one moderator.
  * @param escalate
  *   Whether the task is escalated after its escalation period elapses.
  * @param escalationDays
  *   Number of days before the task is escalated.
  * @param allowEditing
  *   Whether moderators may edit the item while moderating this task.
  * @param moveLive
  *   Whether, and at what point, this task moves the item live.
  * @param priority
  *   Relative priority of this task in a moderator's task list.
  * @param autoAction
  *   The automatic action taken when the task's action period elapses.
  * @param actionDays
  *   Number of days before the automatic action is taken.
  * @param autoAssigns
  *   UUIDs of earlier tasks whose moderators are automatically assigned to this task.
  * @param autoAssignNode
  *   Metadata path containing the user ID automatically assigned to this task.
  * @param autoAssignSchemaUuid
  *   UUID of the metadata schema containing `autoAssignNode`.
  * @param userPath
  *   Metadata path containing the user ID allowed to edit the item during this task.
  * @param userSchemaUuid
  *   UUID of the metadata schema containing `userPath`.
  * @param dueDatePath
  *   Metadata path containing the due date for this task.
  * @param dueDateSchemaUuid
  *   UUID of the metadata schema containing `dueDatePath`.
  */
final case class WorkflowTaskView(
    users: List[String],
    groups: List[String],
    roles: List[String],
    description: Option[LanguageBundleView],
    unanimousAcceptance: Boolean,
    escalate: Boolean,
    escalationDays: Int,
    allowEditing: Boolean,
    moveLive: WorkflowMoveLive,
    priority: Int,
    autoAction: WorkflowAutoAction,
    actionDays: Int,
    autoAssigns: List[String],
    autoAssignNode: Option[String],
    autoAssignSchemaUuid: Option[String],
    userPath: Option[String],
    userSchemaUuid: Option[String],
    dueDatePath: Option[String],
    dueDateSchemaUuid: Option[String]
)
object WorkflowTaskView {
  val selector: SelectionBuilder[WorkflowTask, WorkflowTaskView] =
    (
      WorkflowTask.users ~
        WorkflowTask.groups ~
        WorkflowTask.roles ~
        WorkflowTask.description(LanguageBundleView.selector) ~
        WorkflowTask.unanimousAcceptance ~
        WorkflowTask.escalate ~
        WorkflowTask.escalationDays ~
        WorkflowTask.allowEditing ~
        WorkflowTask.moveLive ~
        WorkflowTask.priority ~
        WorkflowTask.autoAction ~
        WorkflowTask.actionDays ~
        WorkflowTask.autoAssigns ~
        WorkflowTask.autoAssignNode ~
        WorkflowTask.autoAssignSchemaUuid ~
        WorkflowTask.userPath ~
        WorkflowTask.userSchemaUuid ~
        WorkflowTask.dueDatePath ~
        WorkflowTask.dueDateSchemaUuid
    ).mapN(WorkflowTaskView.apply _)
}

/** The detail of a SCRIPT node: the script it runs, and who is notified of the outcome.
  *
  * @param description
  *   Description of this step.
  * @param script
  *   The script executed when the item reaches this step.
  * @param moveLive
  *   Whether, and at what point, this step moves the item live.
  * @param proceedNext
  *   Whether the item proceeds to the next step after the script completes.
  * @param notifyOnCompletion
  *   Whether to notify the nominated users and groups when the script completes.
  * @param usersNotifyOnCompletion
  *   IDs of users notified when the script completes.
  * @param groupsNotifyOnCompletion
  *   IDs of groups notified when the script completes.
  * @param usersNotifyOnError
  *   IDs of users notified when the script fails.
  * @param groupsNotifyOnError
  *   IDs of groups notified when the script fails.
  */
final case class WorkflowScriptView(
    description: Option[LanguageBundleView],
    script: Option[String],
    moveLive: WorkflowMoveLive,
    proceedNext: Boolean,
    notifyOnCompletion: Boolean,
    usersNotifyOnCompletion: List[String],
    groupsNotifyOnCompletion: List[String],
    usersNotifyOnError: List[String],
    groupsNotifyOnError: List[String]
)
object WorkflowScriptView {
  val selector: SelectionBuilder[WorkflowScript, WorkflowScriptView] =
    (
      WorkflowScript.description(LanguageBundleView.selector) ~
        WorkflowScript.script ~
        WorkflowScript.moveLive ~
        WorkflowScript.proceedNext ~
        WorkflowScript.notifyOnCompletion ~
        WorkflowScript.usersNotifyOnCompletion ~
        WorkflowScript.groupsNotifyOnCompletion ~
        WorkflowScript.usersNotifyOnError ~
        WorkflowScript.groupsNotifyOnError
    ).mapN(WorkflowScriptView.apply _)
}

/** The detail of a DECISION node: how it selects the child steps to proceed to.
  *
  * @param script
  *   The script used to select the child steps to proceed to.
  * @param collectionUuid
  *   The UUID of the collection against which the decision is evaluated.
  */
final case class WorkflowDecisionView(script: Option[String], collectionUuid: Option[String])
object WorkflowDecisionView {
  val selector: SelectionBuilder[WorkflowDecision, WorkflowDecisionView] =
    (WorkflowDecision.script ~ WorkflowDecision.collectionUuid).mapN(WorkflowDecisionView.apply _)
}
