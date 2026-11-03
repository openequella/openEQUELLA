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

package com.tle.web.remoting.graphql.schema.conversion

import com.tle.beans.entity.itemdef.ItemDefinition
import com.tle.beans.entity.Schema
import com.tle.beans.{ItemDefinitionScript, SchemaScript}
import com.tle.web.remoting.graphql.schema.conversion.EntityDetailsConverter.populateBaseEntity
import com.tle.web.remoting.graphql.schema.types.{DynaCollection, EntityScript}

import scala.util.chaining.scalaUtilChainingOps

/** Converts GraphQL dynamic collection representations to Hibernate dynamic collection entities. */
object DynaCollectionConverter {

  /** Converts a GraphQL dynamic collection to its Hibernate entity representation.
    *
    * The collections and metadata schemas referenced by the entity scripts are converted to
    * references holding only their ID and UUID, as for the schema and workflow of a collection in
    * [[CollectionDefinitionConverter]]. The ID is all Hibernate needs to save the association; the
    * UUID is set too because it is read when the saved entity is converted back to its GraphQL
    * representation.
    *
    * @param from
    *   the GraphQL dynamic collection
    * @return
    *   a new [[com.tle.beans.entity.DynaCollection]] entity populated with the provided values
    */
  def toDynaCollection(from: DynaCollection): com.tle.beans.entity.DynaCollection =
    new com.tle.beans.entity.DynaCollection().tap { to =>
      populateBaseEntity(from.details, to)
      to.setUsageIds(from.usageIds.asHashSet)
      from.freetextQuery.foreach(to.setFreetextQuery)
      to.setItemDefs(from.collectionScripts.map(toItemDefinitionScript).asArrayList)
      to.setSchemas(from.schemaScripts.map(toSchemaScript).asArrayList)
      from.virtualisationId.foreach(to.setVirtualisationId)
      from.virtualisationPath.foreach(to.setVirtualisationPath)
    }

  private def toItemDefinitionScript(from: EntityScript): ItemDefinitionScript = {
    val collection = new ItemDefinition(from.entityId).tap(_.setUuid(from.entityUuid))
    new ItemDefinitionScript(collection, from.script.orNull)
  }

  private def toSchemaScript(from: EntityScript): SchemaScript = {
    val schema = new Schema(from.entityId).tap(_.setUuid(from.entityUuid))
    new SchemaScript(schema, from.script.orNull)
  }
}
