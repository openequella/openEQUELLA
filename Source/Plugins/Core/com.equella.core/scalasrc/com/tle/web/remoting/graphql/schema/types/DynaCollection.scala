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

/** GraphQL representation of a [[com.tle.beans.entity.DynaCollection]].
  *
  * Configuration of the virtualiser named by [[virtualisationId]], such as the values of a manual
  * list, is stored in the entity attributes and so is returned in [[EntityDetails.attributes]].
  */
@GQLDescription(
  "A dynamic collection - a saved search across collections and metadata schemas, optionally " +
    "virtualised into one collection per value found at a metadata path."
)
final case class DynaCollection(
    @GQLDescription("Common details of the dynamic collection.")
    details: EntityDetails,
    @GQLDescription(
      "IDs of the usages this dynamic collection is available to, such as searching or " +
        "selection in a wizard control."
    )
    usageIds: List[String],
    @GQLDescription("Free text query restricting the items, or absent if there is none.")
    freetextQuery: Option[String],
    @GQLDescription("The collections searched, each with an optional where clause.")
    collectionScripts: List[EntityScript],
    @GQLDescription("The metadata schemas searched, each with an optional where clause.")
    schemaScripts: List[EntityScript],
    @GQLDescription(
      "ID of the virtualiser, or absent if the dynamic collection is not virtualised."
    )
    virtualisationId: Option[String],
    @GQLDescription(
      "Metadata path whose values the dynamic collection is virtualised by, or absent if it " +
        "is not virtualised."
    )
    virtualisationPath: Option[String]
)

object DynaCollection {

  /** Converts a dynamic collection entity to its GraphQL representation. */
  def apply(entity: com.tle.beans.entity.DynaCollection): DynaCollection =
    DynaCollection(
      details = EntityDetails(entity),
      usageIds = convertJavaList(entity.getUsageIds)(identity),
      freetextQuery = Option(entity.getFreetextQuery),
      collectionScripts = convertJavaList(entity.getItemDefs)(EntityScript(_)),
      schemaScripts = convertJavaList(entity.getSchemas)(EntityScript(_)),
      virtualisationId = Option(entity.getVirtualisationId),
      virtualisationPath = Option(entity.getVirtualisationPath)
    )
}
