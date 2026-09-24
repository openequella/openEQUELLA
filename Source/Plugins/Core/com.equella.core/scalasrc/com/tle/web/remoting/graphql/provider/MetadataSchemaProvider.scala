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

import com.tle.common.security.SecurityConstants
import com.tle.common.usermanagement.user.CurrentUser
import com.tle.core.filesystem.staging.service.StagingService
import com.tle.core.guice.Bind
import com.tle.core.schema.service.SchemaService
import com.tle.core.security.impl.{RequiresPrivilege, SecureEntity}
import com.tle.web.remoting.graphql.ErrorCode
import com.tle.web.remoting.graphql.schema.conversion.EditableEntityConverter.toEntityPack
import com.tle.web.remoting.graphql.schema.conversion.MetadataSchemaConverter
import com.tle.web.remoting.graphql.schema.types._
import org.slf4j.LoggerFactory

import java.util.Base64
import javax.inject.{Inject, Singleton}
import scala.jdk.CollectionConverters._

/** The provider for metadata schemas in the GraphQL API. Methods are secured with the
  * `RequiresPrivilege` annotation to ensure that only users with the appropriate privileges can
  * access them. Although most of the methods called in SchemaService are secured, not all are so
  * here were are explicit on every method.
  *
  * Note that the use of the `_VIRTUAL_BASE` privilege is a continuation of how the existing
  * BaseEntity services work. The value for this privilege is defined by @SecureEntity.
  *
  * @param schemaService
  *   the schema service used to interact with metadata schemas.
  */
@Bind
@Singleton
@SecureEntity(SchemaService.ENTITY_TYPE)
class MetadataSchemaProvider @Inject() (
    schemaService: SchemaService,
    stagingService: StagingService
) {
  private val LOGGER = LoggerFactory.getLogger(classOf[MetadataSchemaProvider])

  private def schemaNotFound(id: Long): String = s"Metadata schema with id of $id not found"

  /** List all metadata schemas the current user can edit.
    *
    * @param includeSystem
    *   whether to also include 'system type' schemas, which are hidden by default - such as the "My
    *   Content" schema backing the Scrapbook. Needed by callers assigning ACLs, such as the Admin
    *   Console Security Manager. The per-schema ACL filtering applies either way - this flag only
    *   controls the inclusion of system schemas.
    * @return
    *   a list of `BaseEntityReference` objects representing the metadata schemas.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def listSchemas(includeSystem: Boolean): List[BaseEntityReference] = {
    LOGGER.debug(s"Listing all metadata schemas (includeSystem: $includeSystem)")
    val schemas =
      if (includeSystem) schemaService.listEditableIncludingSystem()
      else schemaService.listEditable()

    schemas.asScala.map(BaseEntityReference(_)).toList
  }

  /** Export a metadata schema as a base64 String representing the contents of a zip file. This can
    * then be decoded as a byte array and saved to a file. The resulting file can be imported into
    * another system.
    *
    * @param id
    *   the ID of the metadata schema to export.
    * @param withSecurity
    *   whether to include security information in the export.
    * @return
    *   a base64 encoded string representing the exported zip file, or a `NOT_FOUND` error if no
    *   metadata schema has that ID.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def exportSchema(id: Long, withSecurity: Boolean): Either[ProviderError, String] = {
    LOGGER.debug(s"Exporting metadata schema with id $id")
    errorIfNotFound(schemaNotFound(id)) {
      schemaService.exportEntity(id, withSecurity)
    }.map(zipFile => Base64.getEncoder.encodeToString(zipFile))
  }

  /** Import a metadata schema from a base64-encoded zip file. This is the inverse of
    * [[exportSchema]]. The entity is extracted into a staging area and prepared for editing but is
    * NOT yet persisted — the caller must follow up with [[stopEdit]] to complete the import, or
    * [[cancelEdit]] to discard it.
    *
    * @param zipBase64
    *   a base64-encoded string representing the zip file to import.
    * @return
    *   Either a ProviderError if the operation fails, or an EditableEntity containing the imported
    *   metadata schema ready for editing.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def importSchema(
      zipBase64: String
  ): Either[ProviderError, EditableEntity[MetadataSchema]] = {
    LOGGER.debug("Importing metadata schema from base64 zip")
    importBaseEntity("metadata schema", zipBase64, schemaService.importEntity)(MetadataSchema.apply)
  }

  /** Get the metadata schema ID for a given UUID.
    *
    * @param uuid
    *   the UUID of the metadata schema.
    * @return
    *   the ID of the metadata schema, or a `NOT_FOUND` error if no metadata schema has that UUID.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def schemaIdForUuid(uuid: String): Either[ProviderError, Long] = {
    LOGGER.debug(s"Getting metadata schema ID for UUID $uuid")
    idForUuid(uuid, schemaService.identifyByUuid)
      .toRight(ProviderError(s"Metadata schema with uuid of $uuid not found", ErrorCode.NOT_FOUND))
  }

  /** Start editing an existing metadata schema. This method returns an `EditableBaseEntity` that
    * contains the metadata schema and its associated staging area. It is expected that it will be
    * followed with a cancel or stop edit operation.
    *
    * @param id
    *   the ID of the metadata schema to edit.
    * @return
    *   an `EditableBaseEntity` containing the metadata schema and staging information.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def startEdit(id: Long): EditableEntity[MetadataSchema] = {
    LOGGER.debug(s"Editing metadata schema with id $id")
    EditableEntity(schemaService.startEdit(id), MetadataSchema.apply)
  }

  /** Start creating a new metadata schema. This method returns an `EditableBaseEntitySkeleton` that
    * contains the necessary information to start creating a new metadata schema. It is expected
    * that it will be followed be a call to `add` with the details of the new metadata schema to be
    * created.
    *
    * @return
    *   an `EditableBaseEntitySkeleton` ready for editing.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def startCreate(): EditableEntitySkeleton = {
    LOGGER.debug("Creating new metadata schema, ready for editing")
    EditableEntitySkeleton(
      owner = CurrentUser.getUserID,
      stagingId = stagingService.createStagingArea().getUuid
    )
  }

  /** Cancel the editing session for a metadata schema and remove its lock.
    *
    * @param id
    *   the ID of the metadata schema being edited.
    * @param force
    *   if true, removes the lock regardless of which session owns it (forced unlock); if false,
    *   only removes the lock if the current session owns it.
    * @return
    *   Either a ProviderError if the operation fails, or Unit on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def cancelEdit(id: Long, force: Boolean = false): Either[ProviderError, Unit] = {
    LOGGER.debug(s"Cancelling edit of metadata schema with id $id")
    ProviderError.Try(s"Failed to cancel edit of metadata schema with id $id: ") {
      schemaService.cancelEdit(id, force)
    }
  }

  /** Completes the editing session for a new metadata schema by saving the changes - following the
    * initial `startCreate` call. Optionally re-locks the schema for continued editing if
    * `lockAfterwards` is true; otherwise, leaves it unlocked. Note that the details parameter must
    * contain the necessary information to identify the metadata schema being added based on that
    * returned from `startCreate`.
    *
    * @param details
    *   the details of the metadata schema being added.
    * @param lockAfterwards
    *   if true, re-locks the metadata schema after saving (useful for continuing to edit); if
    *   false, leaves it unlocked.
    * @return
    *   Either a ProviderError if the operation fails, or a BaseEntityReference to the newly created
    *   metadata schema on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def add(
      details: EditableEntity[MetadataSchema],
      lockAfterwards: Boolean
  ): Either[ProviderError, BaseEntityReference] = {
    LOGGER.debug(s"Adding new metadata schema with details: ${details.entity}")
    ProviderError.Try("Failed to add new metadata schema: ") {
      val ref =
        schemaService.add(toEntityPack(details, MetadataSchemaConverter.toSchema), lockAfterwards)
      BaseEntityReference(ref)
    }
  }

  /** Completes the editing session for an existing metadata schema by saving the changes -
    * following the initial `startEdit` call. Optionally unlocks the schema after saving if `unlock`
    * is true; otherwise, keeps it locked for continued editing. Note that the details parameter
    * must contain the necessary information to identify the metadata schema being edited based on
    * that returned from `startEdit`.
    *
    * @param details
    *   the details of the metadata schema being saved.
    * @param unlock
    *   if true, unlocks the metadata schema after saving; if false, keeps it locked (useful for
    *   continuing to edit).
    * @return
    *   Either a ProviderError if the operation fails, or a MetadataSchema representing the saved
    *   entity on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def stopEdit(
      details: EditableEntity[MetadataSchema],
      unlock: Boolean
  ): Either[ProviderError, MetadataSchema] = {
    LOGGER.debug(s"Stopping edit of metadata schema with details: ${details.entity}")
    ProviderError.Try("Failed to stop edit of metadata schema: ") {
      MetadataSchema(
        schemaService.stopEdit(toEntityPack(details, MetadataSchemaConverter.toSchema), unlock)
      )
    }
  }

  /** Delete a metadata schema, with consideration to references controllable by the checkReferences
    * argument.
    *
    * @param id
    *   the ID of the metadata schema to delete.
    * @param checkReferences
    *   if true, the deletion will only proceed if there are no references to the schema; if false,
    *   the schema will be deleted regardless of references (use with caution).
    * @return
    *   Either a ProviderError if the operation fails, or Unit on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def delete(id: Long, checkReferences: Boolean = true): Either[ProviderError, Unit] = {
    LOGGER.debug(s"Deleting metadata schema with id $id, checkReferences: $checkReferences")
    ProviderError.Try(s"Failed to delete metadata schema with id $id: ") {
      schemaService.delete(id, checkReferences)
    }
  }

  /** Get a metadata schema by ID.
    *
    * @param id
    *   the ID of the metadata schema.
    * @return
    *   the metadata schema, or a `NOT_FOUND` error if no metadata schema has that ID.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def schemaById(id: Long): Either[ProviderError, MetadataSchema] = {
    LOGGER.debug(s"Getting metadata schema by ID: $id")
    errorIfNotFound(schemaNotFound(id)) {
      schemaService.get(id)
    }.map(MetadataSchema.apply)
  }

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

  /** Clone a metadata schema, creating a copy with a new ID.
    *
    * @param id
    *   the ID of the metadata schema to clone.
    * @return
    *   Either a ProviderError if the operation fails, or a BaseEntityReference to the cloned
    *   metadata schema on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def clone(id: Long): Either[ProviderError, BaseEntityReference] = {
    LOGGER.debug(s"Cloning metadata schema with id $id")
    ProviderError.Try(s"Failed to clone metadata schema with id $id: ") {
      BaseEntityReference(schemaService.clone(id))
    }
  }
}
