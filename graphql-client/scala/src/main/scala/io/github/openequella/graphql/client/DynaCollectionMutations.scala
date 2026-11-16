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

object DynaCollectionMutations {

  /** Start editing an existing dynamic collection - locking it and creating a staging area.
    * Expected that it will be followed by a stopEdit or cancelEdit operation. Returns NOT_FOUND if
    * no dynamic collection has that ID, or LOCKED if it is being edited in another session.
    */
  def startEdit[A](id: Long)(innerSelection: SelectionBuilder[EditableEntityDynaCollection, A])(
      implicit encoder0: ArgEncoder[Long]
  ): SelectionBuilder[DynaCollectionMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "startEdit",
      OptionOf(Obj(innerSelection)),
      arguments = List(Argument("id", id, "Long!"))
    )

  /** Start creating a new dynamic collection. Typically followed by an add operation with details
    * for the new dynamic collection.
    */
  def startCreate[A](
      innerSelection: SelectionBuilder[EditableEntitySkeleton, A]
  ): SelectionBuilder[DynaCollectionMutations, A] =
    _root_.caliban.client.SelectionBuilder.Field("startCreate", Obj(innerSelection))

  /** Cancel editing a dynamic collection - discarding any changes made and unlocking the dynamic
    * collection.
    */
  def cancelEdit(id: Long, force: scala.Option[Boolean] = None)(implicit
      encoder0: ArgEncoder[Long],
      encoder1: ArgEncoder[scala.Option[Boolean]]
  ): SelectionBuilder[DynaCollectionMutations, scala.Option[Unit]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "cancelEdit",
      OptionOf(Scalar()),
      arguments = List(Argument("id", id, "Long!"), Argument("force", force, "Boolean"))
    )

  /** Add a new dynamic collection - typically after a startCreate operation, with details for the
    * new dynamic collection.
    */
  def add[A](details: EditableEntityDynaCollectionInput, lockAfterwards: Boolean)(
      innerSelection: SelectionBuilder[BaseEntityReference, A]
  )(implicit
      encoder0: ArgEncoder[EditableEntityDynaCollectionInput],
      encoder1: ArgEncoder[Boolean]
  ): SelectionBuilder[DynaCollectionMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "add",
      OptionOf(Obj(innerSelection)),
      arguments = List(
        Argument("details", details, "EditableEntityDynaCollectionInput!"),
        Argument("lockAfterwards", lockAfterwards, "Boolean!")
      )
    )

  /** Stop editing a dynamic collection - saving changes and optionally unlocking.
    */
  def stopEdit[A](details: EditableEntityDynaCollectionInput, unlock: Boolean)(
      innerSelection: SelectionBuilder[DynaCollection, A]
  )(implicit
      encoder0: ArgEncoder[EditableEntityDynaCollectionInput],
      encoder1: ArgEncoder[Boolean]
  ): SelectionBuilder[DynaCollectionMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "stopEdit",
      OptionOf(Obj(innerSelection)),
      arguments = List(
        Argument("details", details, "EditableEntityDynaCollectionInput!"),
        Argument("unlock", unlock, "Boolean!")
      )
    )

  /** Delete a dynamic collection - with consideration to references controllable by args. Returns
    * NOT_FOUND if no dynamic collection has that ID, or IN_USE if it is referenced and references
    * are checked.
    */
  def delete(id: Long, checkReferences: scala.Option[Boolean] = None)(implicit
      encoder0: ArgEncoder[Long],
      encoder1: ArgEncoder[scala.Option[Boolean]]
  ): SelectionBuilder[DynaCollectionMutations, scala.Option[Unit]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "delete",
      OptionOf(Scalar()),
      arguments =
        List(Argument("id", id, "Long!"), Argument("checkReferences", checkReferences, "Boolean"))
    )

  /** Clone a dynamic collection - creating a copy of the dynamic collection with a new ID.
    */
  def clone$[A](id: Long)(innerSelection: SelectionBuilder[BaseEntityReference, A])(implicit
      encoder0: ArgEncoder[Long]
  ): SelectionBuilder[DynaCollectionMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder
      .Field("clone", OptionOf(Obj(innerSelection)), arguments = List(Argument("id", id, "Long!")))

  /** Import a dynamic collection from a base64-encoded zip file.
    */
  def `import`[A](
      zipBase64: String
  )(innerSelection: SelectionBuilder[EditableEntityDynaCollection, A])(implicit
      encoder0: ArgEncoder[String]
  ): SelectionBuilder[DynaCollectionMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "import",
      OptionOf(Obj(innerSelection)),
      arguments = List(Argument("zipBase64", zipBase64, "String!"))
    )
}
