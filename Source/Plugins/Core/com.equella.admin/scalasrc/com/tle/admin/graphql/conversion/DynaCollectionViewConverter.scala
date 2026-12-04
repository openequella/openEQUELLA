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

package com.tle.admin.graphql.conversion

import com.tle.admin.graphql.conversion.EntityDetailsViewConverter.{
  applyToBaseEntity,
  fromBaseEntity
}
import com.tle.beans.entity.itemdef.ItemDefinition
import com.tle.beans.entity.{BaseEntity, DynaCollection, Schema}
import com.tle.beans.{EntityScript, ItemDefinitionScript, SchemaScript}
import io.github.openequella.graphql.api.views.{DynaCollectionView, EntityScriptView}

import scala.util.chaining.scalaUtilChainingOps

/** Converter between a GraphQL [[DynaCollectionView]] and a [[DynaCollection]] entity. */
object DynaCollectionViewConverter {

  /** Converts a GraphQL [[DynaCollectionView]] into a [[DynaCollection]].
    *
    * @param view
    *   the GraphQL dynamic collection view.
    * @return
    *   a new [[DynaCollection]] populated with the view's values.
    */
  def toDynaCollection(view: DynaCollectionView): DynaCollection = new DynaCollection().tap { to =>
    applyToBaseEntity(to, view.details)
    to.setUsageIds(view.usageIds.asHashSet)
    view.freetextQuery.foreach(to.setFreetextQuery)
    to.setItemDefs(view.collectionScripts.map(toItemDefinitionScript).asArrayList)
    to.setSchemas(view.schemaScripts.map(toSchemaScript).asArrayList)
    view.virtualisationId.foreach(to.setVirtualisationId)
    view.virtualisationPath.foreach(to.setVirtualisationPath)
  }

  private def toItemDefinitionScript(from: EntityScriptView): ItemDefinitionScript = {
    val collection = new ItemDefinition(from.entityId).tap(_.setUuid(from.entityUuid))
    new ItemDefinitionScript(collection, from.script.orNull)
  }

  private def toSchemaScript(from: EntityScriptView): SchemaScript = {
    val schema = new Schema(from.entityId).tap(_.setUuid(from.entityUuid))
    new SchemaScript(schema, from.script.orNull)
  }

  /** Converts a [[DynaCollection]] into a GraphQL [[DynaCollectionView]], the inverse of
    * [[toDynaCollection]]. It mirrors how the server converts a dynamic collection for the GraphQL
    * API.
    *
    * @param dynaCollection
    *   the dynamic collection entity.
    * @return
    *   the GraphQL view of the dynamic collection.
    */
  def fromDynaCollection(dynaCollection: DynaCollection): DynaCollectionView =
    DynaCollectionView(
      details = fromBaseEntity(dynaCollection),
      usageIds = NullSafeCollection(dynaCollection.getUsageIds).toList,
      freetextQuery = Option(dynaCollection.getFreetextQuery),
      collectionScripts = NullSafeCollection(dynaCollection.getItemDefs) convert fromEntityScript,
      schemaScripts = NullSafeCollection(dynaCollection.getSchemas) convert fromEntityScript,
      virtualisationId = Option(dynaCollection.getVirtualisationId),
      virtualisationPath = Option(dynaCollection.getVirtualisationPath)
    )

  private def fromEntityScript(from: EntityScript[_ <: BaseEntity]): EntityScriptView =
    EntityScriptView(
      entityId = from.getEntity.getId,
      entityUuid = from.getEntity.getUuid,
      script = Option(from.getScript)
    )
}
