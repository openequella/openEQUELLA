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

package com.tle.web.remoting.graphql.schema.types

import caliban.schema.Annotations.GQLDescription
import com.tle.beans.entity.BaseEntity

/** GraphQL representation of a [[com.tle.beans.EntityScript]] - a base entity paired with a where
  * clause restricting the items of that entity.
  *
  * Only the identity of the referenced entity is included. Consumers resolve anything further with
  * that entity type's own lookup.
  */
@GQLDescription(
  "A base entity paired with a where clause restricting the items of that entity."
)
final case class EntityScript(
    @GQLDescription("The database ID of the referenced entity.")
    entityId: Long,
    @GQLDescription("The UUID of the referenced entity.")
    entityUuid: String,
    @GQLDescription("The where clause, or absent if the items of the entity are not restricted.")
    script: Option[String]
)

object EntityScript {

  /** Converts an entity script to its GraphQL representation. */
  def apply[T <: BaseEntity](entityScript: com.tle.beans.EntityScript[T]): EntityScript =
    EntityScript(
      entityId = entityScript.getEntity.getId,
      entityUuid = entityScript.getEntity.getUuid,
      script = Option(entityScript.getScript)
    )
}
