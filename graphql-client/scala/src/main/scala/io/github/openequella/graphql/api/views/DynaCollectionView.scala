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

package io.github.openequella.graphql.api.views

import caliban.client.SelectionBuilder
import io.github.openequella.graphql.client.{DynaCollection, EntityScript}

/** View model for a dynamic collection, including its details and search definition.
  *
  * Configuration of the virtualiser named by `virtualisationId`, such as the values of a manual
  * list, is stored in the entity attributes and so is returned in [[EntityDetailsView.attributes]]
  * of `details`, rather than in a field of its own.
  *
  * @param details
  *   Entity details for the dynamic collection.
  * @param usageIds
  *   IDs of the usages this dynamic collection is available to, such as searching or selection in a
  *   wizard control.
  * @param freetextQuery
  *   Free text query restricting the items. None if there is none.
  * @param collectionScripts
  *   The collections searched, each with an optional where clause.
  * @param schemaScripts
  *   The metadata schemas searched, each with an optional where clause.
  * @param virtualisationId
  *   ID of the virtualiser. None if the dynamic collection is not virtualised. Its configuration,
  *   if any, is in `details.attributes`, keyed by this ID.
  * @param virtualisationPath
  *   Metadata path whose values the dynamic collection is virtualised by. None if it is not
  *   virtualised.
  */
final case class DynaCollectionView(
    details: EntityDetailsView,
    usageIds: List[String],
    freetextQuery: Option[String],
    collectionScripts: List[EntityScriptView],
    schemaScripts: List[EntityScriptView],
    virtualisationId: Option[String],
    virtualisationPath: Option[String]
)
object DynaCollectionView {
  val selector: SelectionBuilder[DynaCollection, DynaCollectionView] =
    (
      DynaCollection.details(EntityDetailsView.selector) ~
        DynaCollection.usageIds ~
        DynaCollection.freetextQuery ~
        DynaCollection.collectionScripts(EntityScriptView.selector) ~
        DynaCollection.schemaScripts(EntityScriptView.selector) ~
        DynaCollection.virtualisationId ~
        DynaCollection.virtualisationPath
    ).mapN(DynaCollectionView.apply _)
}

/** A reference to an entity, such as a collection or metadata schema, paired with an optional where
  * clause restricting its items.
  *
  * @param entityId
  *   The database ID of the referenced entity.
  * @param entityUuid
  *   The UUID of the referenced entity.
  * @param script
  *   The where clause. None if the items of the entity are not restricted.
  */
final case class EntityScriptView(entityId: Long, entityUuid: String, script: Option[String])
object EntityScriptView {
  val selector: SelectionBuilder[EntityScript, EntityScriptView] =
    (EntityScript.entityId ~ EntityScript.entityUuid ~ EntityScript.script)
      .mapN(EntityScriptView.apply _)
}
