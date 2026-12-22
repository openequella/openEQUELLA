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

import com.tle.beans.entity.Schema
import com.tle.common.security.SecurityConstants
import com.tle.core.filesystem.staging.service.StagingService
import com.tle.core.guice.Bind
import com.tle.core.schema.service.SchemaService
import com.tle.core.security.impl.{RequiresPrivilege, SecureEntity}
import com.tle.web.remoting.graphql.schema.conversion.MetadataSchemaConverter
import com.tle.web.remoting.graphql.schema.types.{BaseEntityReference, MetadataSchema}
import org.slf4j.LoggerFactory

import javax.inject.{Inject, Singleton}
import scala.jdk.CollectionConverters._

/** The provider for metadata schemas in the GraphQL API. The operations common to all base entities
  * are inherited from [[AbstractBaseEntityProvider]], and resolve their `*_VIRTUAL_BASE` privileges
  * against the `@SecureEntity` of this class. The operations specific to metadata schemas are
  * defined here, and are secured explicitly in the same way - not all of the methods they call in
  * SchemaService are secured.
  *
  * @param schemaService
  *   the schema service used to interact with metadata schemas.
  * @param stagingService
  *   used by the creation operations to stage a new metadata schema.
  */
@Bind
@Singleton
@SecureEntity(SchemaService.ENTITY_TYPE)
class MetadataSchemaProvider @Inject() (
    schemaService: SchemaService,
    stagingService: StagingService
) extends AbstractBaseEntityProvider[Schema, MetadataSchema](
      entityName = "Metadata schema",
      service = schemaService,
      stagingService = stagingService,
      toGraphQL = MetadataSchema.apply,
      fromGraphQL = MetadataSchemaConverter.toSchema
    ) {
  private val LOGGER = LoggerFactory.getLogger(classOf[MetadataSchemaProvider])

  /** Get the uses of a metadata schema by ID.
    *
    * @param id
    *   the ID of the metadata schema.
    * @return
    *   a list of uses for the schema.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def getUses(id: Long): List[BaseEntityReference] = {
    LOGGER.debug(s"Getting uses of metadata schema with ID: $id")
    schemaService.getSchemaUses(id).asScala.map(BaseEntityReference(_)).toList
  }

  /** Get the types of schema import transformations for a metadata schema by ID.
    *
    * @param id
    *   the ID of the metadata schema.
    * @return
    *   a list of import transformation types.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def getImportTypes(id: Long): List[String] = {
    LOGGER.debug(s"Getting import types for metadata schema with ID: $id")
    schemaService.getImportSchemaTypes(id).asScala.toList
  }

  /** Check if a metadata schema has any references (i.e., is being used by any items or other
    * entities).
    *
    * @param id
    *   the ID of the metadata schema.
    * @return
    *   true if the schema has references, false otherwise.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def hasReferences(id: Long): Boolean = {
    LOGGER.debug(s"Checking for references to metadata schema with ID: $id")
    schemaService.hasReferencingClasses(id)
  }
}
