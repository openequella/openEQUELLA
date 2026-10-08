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

object WorkflowNode {

  /** Unique identifier for this node.
    */
  def id: SelectionBuilder[WorkflowNode, Long] =
    _root_.caliban.client.SelectionBuilder.Field("id", Scalar())

  /** Universally unique identifier for this node, used to resolve parent references on save.
    */
  def uuid: SelectionBuilder[WorkflowNode, String] =
    _root_.caliban.client.SelectionBuilder.Field("uuid", Scalar())

  /** The kind of step represented by this node.
    */
  def nodeType: SelectionBuilder[WorkflowNode, WorkflowNodeType] =
    _root_.caliban.client.SelectionBuilder.Field("nodeType", Scalar())

  /** Language bundle containing the display name of this node.
    */
  def name[A](
      innerSelection: SelectionBuilder[LanguageBundle, A]
  ): SelectionBuilder[WorkflowNode, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field("name", OptionOf(Obj(innerSelection)))

  /** Whether rejecting at this node returns the item here rather than to the start of the workflow.
    */
  def rejectPoint: SelectionBuilder[WorkflowNode, Boolean] =
    _root_.caliban.client.SelectionBuilder.Field("rejectPoint", Scalar())

  /** Position of this node among its siblings.
    */
  def childIndex: SelectionBuilder[WorkflowNode, Int] =
    _root_.caliban.client.SelectionBuilder.Field("childIndex", Scalar())

  /** UUID of this node's parent. None for the workflow root.
    */
  def parentUuid: SelectionBuilder[WorkflowNode, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("parentUuid", OptionOf(Scalar()))

  /** Task-specific detail. Only populated when the node type is TASK.
    */
  def task[A](
      innerSelection: SelectionBuilder[WorkflowTask, A]
  ): SelectionBuilder[WorkflowNode, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field("task", OptionOf(Obj(innerSelection)))

  /** Script-specific detail. Only populated when the node type is SCRIPT.
    */
  def script[A](
      innerSelection: SelectionBuilder[WorkflowScript, A]
  ): SelectionBuilder[WorkflowNode, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field("script", OptionOf(Obj(innerSelection)))

  /** Decision-specific detail. Only populated when the node type is DECISION.
    */
  def decision[A](
      innerSelection: SelectionBuilder[WorkflowDecision, A]
  ): SelectionBuilder[WorkflowNode, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field("decision", OptionOf(Obj(innerSelection)))
}
