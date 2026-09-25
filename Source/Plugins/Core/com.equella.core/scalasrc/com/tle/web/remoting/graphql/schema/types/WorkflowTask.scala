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
import com.tle.common.workflow.node.WorkflowItem

/** Whether, and at what point, a workflow step moves the item live.
  *
  * @see
  *   [[com.tle.common.workflow.node.WorkflowItem.MoveLive]]
  */
@GQLDescription("Whether, and at what point, a workflow step moves the item live.")
sealed trait WorkflowMoveLive

object WorkflowMoveLive {
  @GQLDescription("The step does not move the item live.")
  case object NO extends WorkflowMoveLive

  @GQLDescription("The item is moved live when it reaches the step.")
  case object ARRIVAL extends WorkflowMoveLive

  @GQLDescription("The item is moved live when the step is accepted.")
  case object ACCEPTED extends WorkflowMoveLive

  def apply(moveLive: WorkflowItem.MoveLive): WorkflowMoveLive = moveLive match {
    case WorkflowItem.MoveLive.NO       => NO
    case WorkflowItem.MoveLive.ARRIVAL  => ARRIVAL
    case WorkflowItem.MoveLive.ACCEPTED => ACCEPTED
  }
}

/** The automatic action taken when a moderation task's action period elapses.
  *
  * @see
  *   [[com.tle.common.workflow.node.WorkflowItem.AutoAction]]
  */
@GQLDescription("The automatic action taken when a moderation task's action period elapses.")
sealed trait WorkflowAutoAction

object WorkflowAutoAction {
  @GQLDescription("No automatic action is taken; the task continues to wait for a moderator.")
  case object NONE extends WorkflowAutoAction

  @GQLDescription("The task is automatically accepted.")
  case object ACCEPT extends WorkflowAutoAction

  @GQLDescription("The task is automatically rejected.")
  case object REJECT extends WorkflowAutoAction

  def apply(autoAction: WorkflowItem.AutoAction): WorkflowAutoAction = autoAction match {
    case WorkflowItem.AutoAction.NONE   => NONE
    case WorkflowItem.AutoAction.ACCEPT => ACCEPT
    case WorkflowItem.AutoAction.REJECT => REJECT
  }
}

/** Task-specific detail for a [[WorkflowItem]].
  *
  * Defines the moderators assigned to the task and the rules governing how the task is moderated,
  * escalated and completed.
  */
@GQLDescription("Task-specific detail for a workflow node.")
final case class WorkflowTask(
    @GQLDescription("IDs of users assigned as moderators for this task.")
    users: List[String],

    @GQLDescription("IDs of groups whose members are moderators for this task.")
    groups: List[String],

    @GQLDescription("IDs of roles whose members are moderators for this task.")
    roles: List[String],

    @GQLDescription("Language bundle containing the description shown to moderators.")
    description: Option[LanguageBundle],

    @GQLDescription(
      "Whether every moderator must accept the task rather than only one moderator."
    )
    unanimousAcceptance: Boolean,

    @GQLDescription("Whether the task is escalated after its escalation period elapses.")
    escalate: Boolean,

    @GQLDescription("Number of days before the task is escalated.")
    escalationDays: Int,

    @GQLDescription("Whether moderators may edit the item while moderating this task.")
    allowEditing: Boolean,

    @GQLDescription("Whether, and at what point, this task moves the item live.")
    moveLive: WorkflowMoveLive,

    @GQLDescription("Relative priority of this task in a moderator's task list.")
    priority: Int,

    @GQLDescription("The automatic action taken when the task's action period elapses.")
    autoAction: WorkflowAutoAction,

    @GQLDescription("Number of days before the automatic action is taken.")
    actionDays: Int,

    @GQLDescription(
      "UUIDs of earlier tasks whose moderators are automatically assigned to this task."
    )
    autoAssigns: List[String],

    @GQLDescription("Metadata path containing the user ID automatically assigned to this task.")
    autoAssignNode: Option[String],

    @GQLDescription("UUID of the metadata schema containing `autoAssignNode`.")
    autoAssignSchemaUuid: Option[String],

    @GQLDescription(
      "Metadata path containing the user ID allowed to edit the item during this task."
    )
    userPath: Option[String],

    @GQLDescription("UUID of the metadata schema containing `userPath`.")
    userSchemaUuid: Option[String],

    @GQLDescription("Metadata path containing the due date for this task.")
    dueDatePath: Option[String],

    @GQLDescription("UUID of the metadata schema containing `dueDatePath`.")
    dueDateSchemaUuid: Option[String]
)

object WorkflowTask {
  def apply(item: WorkflowItem): WorkflowTask =
    WorkflowTask(
      users = convertJavaList(item.getUsers)(identity),
      groups = convertJavaList(item.getGroups)(identity),
      roles = convertJavaList(item.getRoles)(identity),
      description = Option(item.getDescription).map(LanguageBundle.apply),
      unanimousAcceptance = item.isUnanimousacceptance,
      escalate = item.isEscalate,
      escalationDays = item.getEscalationdays,
      allowEditing = item.isAllowEditing,
      moveLive = WorkflowMoveLive(item.getMovelive),
      priority = item.getPriority,
      autoAction = WorkflowAutoAction(item.getAutoAction),
      actionDays = item.getActionDays,
      autoAssigns = convertJavaList(item.getAutoAssigns)(identity),
      autoAssignNode = Option(item.getAutoAssignNode),
      autoAssignSchemaUuid = Option(item.getAutoAssignSchemaUuid),
      userPath = Option(item.getUserPath),
      userSchemaUuid = Option(item.getUserSchemaUuid),
      dueDatePath = Option(item.getDueDatePath),
      dueDateSchemaUuid = Option(item.getDueDateSchemaUuid)
    )
}
