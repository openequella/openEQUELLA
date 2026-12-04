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

object MetadataSchemaMutations {

  /** Start editing an existing metadata schema. Expected that it will be followed by a stopEdit or
    * cancelEdit operation. Returns NOT_FOUND if no metadata schema has that ID, or LOCKED if it is
    * being edited in another session.
    */
  def startEdit[A](id: Long)(innerSelection: SelectionBuilder[EditableEntityMetadataSchema, A])(
      implicit encoder0: ArgEncoder[Long]
  ): SelectionBuilder[MetadataSchemaMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "startEdit",
      OptionOf(Obj(innerSelection)),
      arguments = List(Argument("id", id, "Long!"))
    )

  /** Start creating a new metadata schema. Typically followed by an add operation with details for
    * new schema.
    */
  def startCreate[A](
      innerSelection: SelectionBuilder[EditableEntitySkeleton, A]
  ): SelectionBuilder[MetadataSchemaMutations, A] =
    _root_.caliban.client.SelectionBuilder.Field("startCreate", Obj(innerSelection))

  /** Cancel editing a metadata schema - discarding any changes made and unlocking the schema.
    */
  def cancelEdit(id: Long, force: scala.Option[Boolean] = None)(implicit
      encoder0: ArgEncoder[Long],
      encoder1: ArgEncoder[scala.Option[Boolean]]
  ): SelectionBuilder[MetadataSchemaMutations, scala.Option[Unit]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "cancelEdit",
      OptionOf(Scalar()),
      arguments = List(Argument("id", id, "Long!"), Argument("force", force, "Boolean"))
    )

  /** Add a new metadata schema - typically after a startCreate operation, with details for the new
    * schema.
    */
  def add[A](details: EditableEntityMetadataSchemaInput, lockAfterwards: Boolean)(
      innerSelection: SelectionBuilder[BaseEntityReference, A]
  )(implicit
      encoder0: ArgEncoder[EditableEntityMetadataSchemaInput],
      encoder1: ArgEncoder[Boolean]
  ): SelectionBuilder[MetadataSchemaMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "add",
      OptionOf(Obj(innerSelection)),
      arguments = List(
        Argument("details", details, "EditableEntityMetadataSchemaInput!"),
        Argument("lockAfterwards", lockAfterwards, "Boolean!")
      )
    )

  /** Stop editing a metadata schema - saving changes and optionally unlocking.
    */
  def stopEdit[A](details: EditableEntityMetadataSchemaInput, unlock: Boolean)(
      innerSelection: SelectionBuilder[MetadataSchema, A]
  )(implicit
      encoder0: ArgEncoder[EditableEntityMetadataSchemaInput],
      encoder1: ArgEncoder[Boolean]
  ): SelectionBuilder[MetadataSchemaMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "stopEdit",
      OptionOf(Obj(innerSelection)),
      arguments = List(
        Argument("details", details, "EditableEntityMetadataSchemaInput!"),
        Argument("unlock", unlock, "Boolean!")
      )
    )

  /** Delete a metadata schema - with consideration to references controllable by args.
    */
  def delete(id: Long, checkReferences: scala.Option[Boolean] = None)(implicit
      encoder0: ArgEncoder[Long],
      encoder1: ArgEncoder[scala.Option[Boolean]]
  ): SelectionBuilder[MetadataSchemaMutations, scala.Option[Unit]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "delete",
      OptionOf(Scalar()),
      arguments =
        List(Argument("id", id, "Long!"), Argument("checkReferences", checkReferences, "Boolean"))
    )

  /** Clone a metadata schema - creating a copy of the schema with a new ID.
    */
  def clone$[A](id: Long)(innerSelection: SelectionBuilder[BaseEntityReference, A])(implicit
      encoder0: ArgEncoder[Long]
  ): SelectionBuilder[MetadataSchemaMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder
      .Field("clone", OptionOf(Obj(innerSelection)), arguments = List(Argument("id", id, "Long!")))

  /** Import a metadata schema from a base64-encoded zip file. Returns an editable entity ready for
    * stopEdit to complete the import.
    */
  def `import`[A](
      zipBase64: String
  )(innerSelection: SelectionBuilder[EditableEntityMetadataSchema, A])(implicit
      encoder0: ArgEncoder[String]
  ): SelectionBuilder[MetadataSchemaMutations, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "import",
      OptionOf(Obj(innerSelection)),
      arguments = List(Argument("zipBase64", zipBase64, "String!"))
    )
}
