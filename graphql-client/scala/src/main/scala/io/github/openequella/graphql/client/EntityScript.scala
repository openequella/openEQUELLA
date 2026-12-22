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

object EntityScript {

  /** The database ID of the referenced entity.
    */
  def entityId: SelectionBuilder[EntityScript, Long] =
    _root_.caliban.client.SelectionBuilder.Field("entityId", Scalar())

  /** The UUID of the referenced entity.
    */
  def entityUuid: SelectionBuilder[EntityScript, String] =
    _root_.caliban.client.SelectionBuilder.Field("entityUuid", Scalar())

  /** The where clause, or absent if the items of the entity are not restricted.
    */
  def script: SelectionBuilder[EntityScript, scala.Option[String]] =
    _root_.caliban.client.SelectionBuilder.Field("script", OptionOf(Scalar()))
}
