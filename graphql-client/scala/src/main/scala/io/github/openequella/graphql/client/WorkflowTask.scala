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

import caliban.client.FieldBuilder._
import caliban.client._

object WorkflowTask {

  /** IDs of users assigned as moderators for this task.
    */
  def users: SelectionBuilder[WorkflowTask, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("users", ListOf(Scalar()))

  /** IDs of groups whose members are moderators for this task.
    */
  def groups: SelectionBuilder[WorkflowTask, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("groups", ListOf(Scalar()))

  /** IDs of roles whose members are moderators for this task.
    */
  def roles: SelectionBuilder[WorkflowTask, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("roles", ListOf(Scalar()))

  /** Language bundle containing the description shown to moderators.
    */
  def description[A](
      innerSelection: SelectionBuilder[LanguageBundle, A]
  ): SelectionBuilder[WorkflowTask, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field("description", OptionOf(Obj(innerSelection)))

  /** Whether every moderator must accept the task rather than only one moderator.
    */
  def unanimousAcceptance: SelectionBuilder[WorkflowTask, Boolean] =
    _root_.caliban.client.SelectionBuilder.Field("unanimousAcceptance", Scalar())

  /** Whether the task is escalated after its escalation period elapses.
    */
  def escalate: SelectionBuilder[WorkflowTask, Boolean] =
    _root_.caliban.client.SelectionBuilder.Field("escalate", Scalar())

  /** Number of days before the task is escalated.
    */
  def escalationDays: SelectionBuilder[WorkflowTask, Int] =
    _root_.caliban.client.SelectionBuilder.Field("escalationDays", Scalar())

  /** Whether moderators may edit the item while moderating this task.
    */
  def allowEditing: SelectionBuilder[WorkflowTask, Boolean] =
    _root_.caliban.client.SelectionBuilder.Field("allowEditing", Scalar())

  /** Whether, and at what point, this task moves the item live.
    */
  def moveLive: SelectionBuilder[WorkflowTask, WorkflowMoveLive] =
    _root_.caliban.client.SelectionBuilder.Field("moveLive", Scalar())

  /** Relative priority of this task in a moderator's task list.
    */
  def priority: SelectionBuilder[WorkflowTask, Int] =
    _root_.caliban.client.SelectionBuilder.Field("priority", Scalar())

  /** The automatic action taken when the task's action period elapses.
    */
  def autoAction: SelectionBuilder[WorkflowTask, WorkflowAutoAction] =
    _root_.caliban.client.SelectionBuilder.Field("autoAction", Scalar())

  /** Number of days before the automatic action is taken.
    */
  def actionDays: SelectionBuilder[WorkflowTask, Int] =
    _root_.caliban.client.SelectionBuilder.Field("actionDays", Scalar())

  /** UUIDs of earlier tasks whose moderators are automatically assigned to this task.
    */
  def autoAssigns: SelectionBuilder[WorkflowTask, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("autoAssigns", ListOf(Scalar()))

  /** Metadata path containing the user ID automatically assigned to this task.
    */
  def autoAssignNode: SelectionBuilder[WorkflowTask, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("autoAssignNode", OptionOf(Scalar()))

  /** UUID of the metadata schema containing `autoAssignNode`.
    */
  def autoAssignSchemaUuid: SelectionBuilder[WorkflowTask, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("autoAssignSchemaUuid", OptionOf(Scalar()))

  /** Metadata path containing the user ID allowed to edit the item during this task.
    */
  def userPath: SelectionBuilder[WorkflowTask, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("userPath", OptionOf(Scalar()))

  /** UUID of the metadata schema containing `userPath`.
    */
  def userSchemaUuid: SelectionBuilder[WorkflowTask, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("userSchemaUuid", OptionOf(Scalar()))

  /** Metadata path containing the due date for this task.
    */
  def dueDatePath: SelectionBuilder[WorkflowTask, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("dueDatePath", OptionOf(Scalar()))

  /** UUID of the metadata schema containing `dueDatePath`.
    */
  def dueDateSchemaUuid: SelectionBuilder[WorkflowTask, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("dueDateSchemaUuid", OptionOf(Scalar()))
}
