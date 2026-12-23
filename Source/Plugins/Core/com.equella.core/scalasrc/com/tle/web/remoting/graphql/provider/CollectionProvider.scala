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

package com.tle.web.remoting.graphql.provider

import com.tle.beans.entity.itemdef.ItemDefinition
import com.tle.common.security.SecurityConstants
import com.tle.core.collection.service.ItemDefinitionService
import com.tle.core.filesystem.staging.service.StagingService
import com.tle.core.guice.Bind
import com.tle.core.security.impl.{RequiresPrivilege, SecureEntity}
import com.tle.core.xml.service.XmlService
import com.tle.web.remoting.graphql.schema.conversion.CollectionDefinitionConverter
import com.tle.web.remoting.graphql.schema.types.{BaseEntityReference, CollectionDefinition}
import org.slf4j.LoggerFactory

import javax.inject.{Inject, Singleton}
import scala.jdk.CollectionConverters._

/** The provider for collections (Item Definitions) in the GraphQL API. The operations common to all
  * base entities are inherited from [[AbstractBaseEntityProvider]], and resolve their
  * `*_VIRTUAL_BASE` privileges against the `@SecureEntity` of this class. The operations specific
  * to collections are defined here, and are secured explicitly in the same way - not all of the
  * methods they call in ItemDefinitionService are secured.
  *
  * Saving a collection replaces all of its item status and metadata rule access control lists with
  * those submitted, so any left out are cleared - see `ItemDefinitionServiceImpl.saveTargetLists`.
  *
  * @param itemDefinitionService
  *   the item definition service used to interact with collections.
  * @param stagingService
  *   used by the creation operations to stage a new collection.
  * @param xmlService
  *   used to convert the XML held by a collection to and from its GraphQL representation.
  */
@Bind
@Singleton
@SecureEntity(ItemDefinitionService.ENTITY_TYPE)
class CollectionProvider @Inject() (
    itemDefinitionService: ItemDefinitionService,
    stagingService: StagingService,
    xmlService: XmlService
) extends AbstractBaseEntityProvider[ItemDefinition, CollectionDefinition](
      entityName = "Collection",
      service = itemDefinitionService,
      stagingService = stagingService,
      toGraphQL = CollectionDefinition(_, xmlService),
      fromGraphQL = CollectionDefinitionConverter.toItemDefinition(_, xmlService)
    ) {
  private val LOGGER = LoggerFactory.getLogger(classOf[CollectionProvider])

  /** Get a collection by UUID.
    *
    * @param uuid
    *   the UUID of the collection.
    * @return
    *   the collection, or a `NOT_FOUND` error if no collection has that UUID.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def collectionByUuid(uuid: String): Either[ProviderError, CollectionDefinition] = {
    LOGGER.debug(s"Getting collection by UUID: $uuid")
    errorIfNotFound(s"Collection with UUID of $uuid not found") {
      itemDefinitionService.getByUuid(uuid)
    }.map(CollectionDefinition(_, xmlService))
  }

  /** List the wizard categories in use across all collections in the institution.
    *
    * @return
    *   a list of distinct wizard category names, sorted case-insensitively (natural order).
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def listCategories(): List[String] = {
    LOGGER.debug("Listing all wizard categories")
    itemDefinitionService.enumerateCategories().asScala.toList
  }

  /** List the collections which use the specified schema.
    *
    * @param schemaId
    *   the ID of the schema.
    * @return
    *   a list of `BaseEntityReference` objects representing the collections using the schema.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def listCollectionsForSchema(schemaId: Long): List[BaseEntityReference] = {
    LOGGER.debug(s"Listing collections for schema with id $schemaId")
    itemDefinitionService.listAllForSchema(schemaId).asScala.map(BaseEntityReference(_)).toList
  }
}
