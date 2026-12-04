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

object DynaCollectionQueries {

  /** List all dynamic collections the current user can edit
    */
  def list[A](
      innerSelection: SelectionBuilder[BaseEntityReference, A]
  ): SelectionBuilder[DynaCollectionQueries, List[A]] =
    _root_.caliban.client.SelectionBuilder.Field("list", ListOf(Obj(innerSelection)))

  /** Export a dynamic collection, returning a base64 encoded zip file. Returns NOT_FOUND if no
    * dynamic collection has that ID.
    */
  def `export`(id: Long, withSecurity: Boolean)(implicit
      encoder0: ArgEncoder[Long],
      encoder1: ArgEncoder[Boolean]
  ): SelectionBuilder[DynaCollectionQueries, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field(
      "export",
      OptionOf(Scalar()),
      arguments =
        List(Argument("id", id, "Long!"), Argument("withSecurity", withSecurity, "Boolean!"))
    )

  /** Get the dynamic collection ID for a given UUID. Returns NOT_FOUND if no dynamic collection has
    * that UUID.
    */
  def idForUuid(uuid: String)(implicit
      encoder0: ArgEncoder[String]
  ): SelectionBuilder[DynaCollectionQueries, scala.Option[Long]] =
    _root_.caliban.client.SelectionBuilder
      .Field("idForUuid", OptionOf(Scalar()), arguments = List(Argument("uuid", uuid, "String!")))

  /** Get a dynamic collection by ID. Returns NOT_FOUND if no dynamic collection has that ID.
    */
  def byId[A](id: Long)(
      innerSelection: SelectionBuilder[DynaCollection, A]
  )(implicit encoder0: ArgEncoder[Long]): SelectionBuilder[DynaCollectionQueries, scala.Option[A]] =
    _root_.caliban.client.SelectionBuilder
      .Field("byId", OptionOf(Obj(innerSelection)), arguments = List(Argument("id", id, "Long!")))
}
