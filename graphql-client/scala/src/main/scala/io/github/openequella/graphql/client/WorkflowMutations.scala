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

object WorkflowMutations {

  /** Start editing an existing workflow - locking it and creating a staging area. Expected that it
    * will be followed by a stopEdit or cancelEdit operation. Returns NOT_FOUND if no workflow has
    * that ID, or LOCKED if it is being edited in another session.
    */
  def startEdit[A](id: Long)(
      innerSelection: SelectionBuilder[EditableEntityWorkflow, A]
  )(implicit encoder0: ArgEncoder[Long]): SelectionBuilder[WorkflowMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "startEdit",
      OptionOf(Obj(innerSelection)),
      arguments = List(Argument("id", id, "Long!"))
    )

  /** Start creating a new workflow. Typically followed by an add operation with details for the new
    * workflow.
    */
  def startCreate[A](
      innerSelection: SelectionBuilder[EditableEntitySkeleton, A]
  ): SelectionBuilder[WorkflowMutations, A] =
    _root_.caliban.client.SelectionBuilder.Field("startCreate", Obj(innerSelection))

  /** Cancel editing a workflow - discarding any changes made and unlocking the workflow.
    */
  def cancelEdit(id: Long, force: scala.Option[Boolean] = None)(implicit
      encoder0: ArgEncoder[Long],
      encoder1: ArgEncoder[scala.Option[Boolean]]
  ): SelectionBuilder[WorkflowMutations, scala.Option[Unit]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "cancelEdit",
      OptionOf(Scalar()),
      arguments = List(Argument("id", id, "Long!"), Argument("force", force, "Boolean"))
    )

  /** Add a new workflow - typically after a startCreate operation, with details for the new
    * workflow.
    */
  def add[A](details: EditableEntityWorkflowInput, lockAfterwards: Boolean)(
      innerSelection: SelectionBuilder[BaseEntityReference, A]
  )(implicit
      encoder0: ArgEncoder[EditableEntityWorkflowInput],
      encoder1: ArgEncoder[Boolean]
  ): SelectionBuilder[WorkflowMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "add",
      OptionOf(Obj(innerSelection)),
      arguments = List(
        Argument("details", details, "EditableEntityWorkflowInput!"),
        Argument("lockAfterwards", lockAfterwards, "Boolean!")
      )
    )

  /** Stop editing a workflow - saving changes and optionally unlocking.
    */
  def stopEdit[A](details: EditableEntityWorkflowInput, unlock: Boolean)(
      innerSelection: SelectionBuilder[Workflow, A]
  )(implicit
      encoder0: ArgEncoder[EditableEntityWorkflowInput],
      encoder1: ArgEncoder[Boolean]
  ): SelectionBuilder[WorkflowMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "stopEdit",
      OptionOf(Obj(innerSelection)),
      arguments = List(
        Argument("details", details, "EditableEntityWorkflowInput!"),
        Argument("unlock", unlock, "Boolean!")
      )
    )

  /** Delete a workflow - with consideration to references controllable by args. Returns NOT_FOUND
    * if no workflow has that ID, or IN_USE if it is referenced and references are checked.
    */
  def delete(id: Long, checkReferences: scala.Option[Boolean] = None)(implicit
      encoder0: ArgEncoder[Long],
      encoder1: ArgEncoder[scala.Option[Boolean]]
  ): SelectionBuilder[WorkflowMutations, scala.Option[Unit]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "delete",
      OptionOf(Scalar()),
      arguments =
        List(Argument("id", id, "Long!"), Argument("checkReferences", checkReferences, "Boolean"))
    )

  /** Clone a workflow - creating a copy of the workflow with a new ID.
    */
  def clone$[A](id: Long)(innerSelection: SelectionBuilder[BaseEntityReference, A])(implicit
      encoder0: ArgEncoder[Long]
  ): SelectionBuilder[WorkflowMutations, scala.Option[A]] = _root_.caliban.client.SelectionBuilder
    .Field("clone", OptionOf(Obj(innerSelection)), arguments = List(Argument("id", id, "Long!")))

  /** Import a workflow from a base64-encoded zip file.
    */
  def `import`[A](zipBase64: String)(
      innerSelection: SelectionBuilder[EditableEntityWorkflow, A]
  )(implicit encoder0: ArgEncoder[String]): SelectionBuilder[WorkflowMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "import",
      OptionOf(Obj(innerSelection)),
      arguments = List(Argument("zipBase64", zipBase64, "String!"))
    )
}
