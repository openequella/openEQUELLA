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

object WorkflowScript {

  /** Language bundle containing the description of this step.
    */
  def description[A](
      innerSelection: SelectionBuilder[LanguageBundle, A]
  ): SelectionBuilder[WorkflowScript, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field("description", OptionOf(Obj(innerSelection)))

  /** The script executed when the item reaches this step.
    */
  def script: SelectionBuilder[WorkflowScript, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("script", OptionOf(Scalar()))

  /** Whether, and at what point, this step moves the item live.
    */
  def moveLive: SelectionBuilder[WorkflowScript, WorkflowMoveLive] =
    _root_.caliban.client.SelectionBuilder.Field("moveLive", Scalar())

  /** Whether the item proceeds to the next step after the script completes.
    */
  def proceedNext: SelectionBuilder[WorkflowScript, Boolean] =
    _root_.caliban.client.SelectionBuilder.Field("proceedNext", Scalar())

  /** Whether to notify the nominated users and groups when the script completes.
    */
  def notifyOnCompletion: SelectionBuilder[WorkflowScript, Boolean] =
    _root_.caliban.client.SelectionBuilder.Field("notifyOnCompletion", Scalar())

  /** IDs of users notified when the script completes.
    */
  def usersNotifyOnCompletion: SelectionBuilder[WorkflowScript, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("usersNotifyOnCompletion", ListOf(Scalar()))

  /** IDs of groups notified when the script completes.
    */
  def groupsNotifyOnCompletion: SelectionBuilder[WorkflowScript, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("groupsNotifyOnCompletion", ListOf(Scalar()))

  /** IDs of users notified when the script fails.
    */
  def usersNotifyOnError: SelectionBuilder[WorkflowScript, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("usersNotifyOnError", ListOf(Scalar()))

  /** IDs of groups notified when the script fails.
    */
  def groupsNotifyOnError: SelectionBuilder[WorkflowScript, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("groupsNotifyOnError", ListOf(Scalar()))
}
