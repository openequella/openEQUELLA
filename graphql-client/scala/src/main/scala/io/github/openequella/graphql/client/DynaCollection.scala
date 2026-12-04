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

object DynaCollection {

  /** Common details of the dynamic collection.
    */
  def details[A](
      innerSelection: SelectionBuilder[EntityDetails, A]
  ): SelectionBuilder[DynaCollection, A] =
    _root_.caliban.client.SelectionBuilder.Field("details", Obj(innerSelection))

  /** IDs of the usages this dynamic collection is available to, such as searching or selection in a
    * wizard control.
    */
  def usageIds: SelectionBuilder[DynaCollection, List[String]] =
    _root_.caliban.client.SelectionBuilder.Field("usageIds", ListOf(Scalar()))

  /** Free text query restricting the items, or absent if there is none.
    */
  def freetextQuery: SelectionBuilder[DynaCollection, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("freetextQuery", OptionOf(Scalar()))

  /** The collections searched, each with an optional where clause.
    */
  def collectionScripts[A](
      innerSelection: SelectionBuilder[EntityScript, A]
  ): SelectionBuilder[DynaCollection, List[A]] =
    _root_.caliban.client.SelectionBuilder.Field("collectionScripts", ListOf(Obj(innerSelection)))

  /** The metadata schemas searched, each with an optional where clause.
    */
  def schemaScripts[A](
      innerSelection: SelectionBuilder[EntityScript, A]
  ): SelectionBuilder[DynaCollection, List[A]] =
    _root_.caliban.client.SelectionBuilder.Field("schemaScripts", ListOf(Obj(innerSelection)))

  /** ID of the virtualiser, or absent if the dynamic collection is not virtualised.
    */
  def virtualisationId: SelectionBuilder[DynaCollection, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("virtualisationId", OptionOf(Scalar()))

  /** Metadata path whose values the dynamic collection is virtualised by, or absent if it is not
    * virtualised.
    */
  def virtualisationPath: SelectionBuilder[DynaCollection, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("virtualisationPath", OptionOf(Scalar()))
}
