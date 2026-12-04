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

import io.github.openequella.graphql.api.views.{
  EntityDetailsView,
  LanguageBundleView,
  LanguageStringView,
  WorkflowDecisionView,
  WorkflowNodeView,
  WorkflowScriptView,
  WorkflowTaskView,
  WorkflowView
}
import io.github.openequella.graphql.client.{WorkflowAutoAction, WorkflowMoveLive, WorkflowNodeType}

import java.time.LocalDateTime
import java.util.Locale

/** Workflow views for converter tests - the Admin Console counterpart of the server's
  * `WorkflowTestFixtures`.
  */
object WorkflowViewTestFixtures {

  val nameBundle: LanguageBundleView =
    LanguageBundleView(
      id = 100L,
      strings = List(
        LanguageStringView(
          id = 1L,
          priority = 1,
          locale = Locale.ENGLISH.toString,
          text = "Review"
        ),
        LanguageStringView(
          id = 2L,
          priority = 2,
          locale = Locale.FRENCH.toString,
          text = "Révision"
        )
      )
    )

  val descriptionBundle: LanguageBundleView =
    LanguageBundleView(
      id = 101L,
      strings = List(
        LanguageStringView(
          id = 3L,
          priority = 1,
          locale = Locale.ENGLISH.toString,
          text = "Please review"
        )
      )
    )

  val entityDetails: EntityDetailsView =
    EntityDetailsView(
      id = 42L,
      uuid = "workflow-uuid",
      owner = "an-owner",
      dateCreated = Some(LocalDateTime.of(2026, 1, 15, 10, 30)),
      dateModified = Some(LocalDateTime.of(2026, 2, 20, 14, 45, 30)),
      nameBundle = Some(nameBundle),
      descriptionBundle = Some(descriptionBundle),
      attributes = Map(
        "attr1" -> "value1",
        "attr2" -> "value2"
      ),
      disabled = true
    )

  val taskDetails: WorkflowTaskView =
    WorkflowTaskView(
      users = List("user-a", "user-b"),
      groups = List("group-a"),
      roles = List("role-a"),
      description = Some(descriptionBundle),
      unanimousAcceptance = true,
      escalate = true,
      escalationDays = 7,
      allowEditing = false,
      moveLive = WorkflowMoveLive.ACCEPTED,
      priority = 30,
      autoAction = WorkflowAutoAction.REJECT,
      actionDays = 3,
      autoAssigns = List("earlier-task-uuid"),
      autoAssignNode = Some("/xml/assignee"),
      autoAssignSchemaUuid = Some("assign-schema-uuid"),
      userPath = Some("/xml/user"),
      userSchemaUuid = Some("user-schema-uuid"),
      dueDatePath = Some("/xml/due"),
      dueDateSchemaUuid = Some("due-schema-uuid")
    )

  val scriptDetails: WorkflowScriptView =
    WorkflowScriptView(
      description = Some(descriptionBundle),
      script = Some("return true;"),
      moveLive = WorkflowMoveLive.ARRIVAL,
      proceedNext = true,
      notifyOnCompletion = true,
      usersNotifyOnCompletion = List("user-c"),
      groupsNotifyOnCompletion = List("group-c"),
      usersNotifyOnError = List("user-d"),
      groupsNotifyOnError = List("group-b")
    )

  val decisionDetails: WorkflowDecisionView =
    WorkflowDecisionView(
      script = Some("xml.get('a') == 'b'"),
      collectionUuid = Some("collection-uuid")
    )

  val rootNodeUuid     = "root"
  val parallelNodeUuid = "parallel"
  val taskNodeUuid     = "task"
  val scriptNodeUuid   = "script"
  val decisionNodeUuid = "decision"

  val rootNode: WorkflowNodeView =
    node(
      uuid = rootNodeUuid,
      nodeType = WorkflowNodeType.SERIAL
    )

  val parallelNode: WorkflowNodeView =
    node(
      uuid = parallelNodeUuid,
      nodeType = WorkflowNodeType.PARALLEL,
      parentUuid = Some(rootNodeUuid)
    )

  def workflow(
      nodes: List[WorkflowNodeView],
      moveLive: Boolean = false
  ): WorkflowView =
    WorkflowView(
      details = entityDetails,
      moveLive = moveLive,
      nodes = nodes
    )

  def node(
      uuid: String,
      nodeType: WorkflowNodeType,
      id: Long = 0L,
      parentUuid: Option[String] = None,
      childIndex: Int = 0,
      name: Option[LanguageBundleView] = None,
      rejectPoint: Boolean = false,
      task: Option[WorkflowTaskView] = None,
      script: Option[WorkflowScriptView] = None,
      decision: Option[WorkflowDecisionView] = None
  ): WorkflowNodeView =
    WorkflowNodeView(
      id = id,
      uuid = uuid,
      nodeType = nodeType,
      name = name,
      rejectPoint = rejectPoint,
      childIndex = childIndex,
      parentUuid = parentUuid,
      task = task,
      script = script,
      decision = decision
    )

  def taskNode(
      uuid: String = taskNodeUuid,
      parentUuid: Option[String] = None,
      childIndex: Int = 0
  ): WorkflowNodeView =
    node(
      uuid = uuid,
      nodeType = WorkflowNodeType.TASK,
      parentUuid = parentUuid,
      childIndex = childIndex,
      task = Some(taskDetails)
    )

  def scriptNode(
      uuid: String = scriptNodeUuid,
      parentUuid: Option[String] = None,
      childIndex: Int = 0
  ): WorkflowNodeView =
    node(
      uuid = uuid,
      nodeType = WorkflowNodeType.SCRIPT,
      parentUuid = parentUuid,
      childIndex = childIndex,
      script = Some(scriptDetails)
    )

  def decisionNode(
      uuid: String = decisionNodeUuid,
      parentUuid: Option[String] = None,
      childIndex: Int = 0
  ): WorkflowNodeView =
    node(
      uuid = uuid,
      nodeType = WorkflowNodeType.DECISION,
      parentUuid = parentUuid,
      childIndex = childIndex,
      decision = Some(decisionDetails)
    )
}
