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
import com.tle.beans.entity.itemdef.ItemDefinition
import com.tle.core.collection.service.ItemDefinitionService
import com.tle.core.filesystem.staging.service.StagingService
import com.tle.core.guice.Bind
import com.tle.core.security.impl.{RequiresPrivilege, SecureEntity}
import com.tle.core.xml.service.XmlService
import com.tle.web.remoting.graphql.ErrorCode
import com.tle.web.remoting.graphql.schema.conversion.CollectionDefinitionConverter
import com.tle.web.remoting.graphql.schema.conversion.EditableEntityConverter.toEntityPack
import com.tle.web.remoting.graphql.schema.types.{
  BaseEntityReference,
  CollectionDefinition,
  EditableEntity,
  EditableEntitySkeleton
}
import org.slf4j.LoggerFactory

import java.util.Base64
import javax.inject.{Inject, Singleton}
import scala.jdk.CollectionConverters._

/** The provider for collections (Item Definitions) in the GraphQL API. Methods are secured with the
  * `RequiresPrivilege` annotation to ensure that only users with the appropriate privileges can
  * access them. Although most of the methods called in ItemDefinitionService are secured, not all
  * are so here we are explicit on every method.
  *
  * Note that the use of the `_VIRTUAL_BASE` privilege is a continuation of how the existing
  * BaseEntity services work. The value for this privilege is defined by @SecureEntity.
  *
  * @param itemDefinitionService
  *   the item definition service used to interact with collections.
  * @param stagingService
  *   the staging service for import/export operations.
  */
@Bind
@Singleton
@SecureEntity(ItemDefinitionService.ENTITY_TYPE)
class CollectionProvider @Inject() (
    itemDefinitionService: ItemDefinitionService,
    stagingService: StagingService,
    xmlService: XmlService
) {
  private val LOGGER = LoggerFactory.getLogger(classOf[CollectionProvider])

  private def collectionNotFound(id: Long): String = s"Collection with id of $id not found"

  private def collectionByUuidNotFound(uuid: String): String =
    s"Collection with uuid of $uuid not found"

  /** List all collections the current user can edit.
    *
    * @param includeSystem
    *   whether to also include 'system type' collections, which are hidden by default - such as the
    *   "My Content" collection backing the Scrapbook. Needed by callers assigning ACLs, such as the
    *   Admin Console Security Manager. The per-collection ACL filtering applies either way - this
    *   flag only controls the inclusion of system collections.
    * @return
    *   a list of `BaseEntityReference` objects representing the collections.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def listCollections(includeSystem: Boolean): List[BaseEntityReference] = {
    LOGGER.debug(s"Listing all collections (includeSystem: $includeSystem)")
    val collections =
      if (includeSystem) itemDefinitionService.listEditableIncludingSystem()
      else itemDefinitionService.listEditable()

    collections.asScala.map(BaseEntityReference(_)).toList
  }

  /** Start an editing session for a collection. Locks the collection for editing and returns it as
    * an [[EditableEntity]] ready for modification. Expected to be followed by a `stopEdit` or
    * `cancelEdit` operation.
    *
    * @param id
    *   the ID of the collection to edit.
    * @return
    *   an `EditableEntity` containing the collection definition and staging information.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def startEdit(id: Long): EditableEntity[CollectionDefinition] = {
    LOGGER.debug(s"Editing collection with id $id")
    EditableEntity(
      itemDefinitionService.startEdit(id),
      (entity: ItemDefinition) => CollectionDefinition(entity, xmlService)
    )
  }

  /** Start creating a new collection. This method returns an `EditableEntitySkeleton` that contains
    * the necessary information to start creating a new collection. It is expected that it will be
    * followed by a call to `add` with the details of the new collection to be created.
    *
    * @return
    *   an `EditableEntitySkeleton` ready for editing.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def startCreate(): EditableEntitySkeleton = {
    LOGGER.debug("Creating new collection, ready for editing")
    EditableEntitySkeleton(
      owner = CurrentUser.getUserID,
      stagingId = stagingService.createStagingArea().getUuid
    )
  }

  /** Completes the editing session for a new collection by saving the changes - following the
    * initial `startCreate` call. Optionally re-locks the collection for continued editing if
    * `lockAfterwards` is true; otherwise, leaves it unlocked. Note that the details parameter must
    * contain the necessary information to identify the collection being added based on that
    * returned from `startCreate`.
    *
    * @param details
    *   the details of the collection being added.
    * @param lockAfterwards
    *   if true, re-locks the collection after saving (useful for continuing to edit); if false,
    *   leaves it unlocked.
    * @return
    *   Either a ProviderError if the operation fails, or a BaseEntityReference to the newly created
    *   collection on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def add(
      details: EditableEntity[CollectionDefinition],
      lockAfterwards: Boolean
  ): Either[ProviderError, BaseEntityReference] = {
    LOGGER.debug(s"Adding new collection with details: ${details.entity}")
    ProviderError.Try("Failed to add new collection: ") {
      val ref = itemDefinitionService.add(
        toEntityPack(details, CollectionDefinitionConverter.toItemDefinition(_, xmlService)),
        lockAfterwards
      )
      BaseEntityReference(ref)
    }
  }

  /** Completes the editing session for an existing collection by saving the changes — following the
    * initial `startEdit` or `importCollection` call. Optionally unlocks the collection after saving
    * if `unlock` is true; otherwise, keeps it locked for continued editing. Note that the details
    * parameter must contain the necessary information to identify the collection being edited, as
    * returned from `startEdit` or `importCollection`.
    *
    * @param details
    *   the details of the collection being saved.
    * @param unlock
    *   if true, unlocks the collection after saving; if false, keeps it locked (useful for
    *   continuing to edit).
    * @return
    *   Either a ProviderError if the operation fails, or a CollectionDefinition representing the
    *   saved entity on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def stopEdit(
      details: EditableEntity[CollectionDefinition],
      unlock: Boolean
  ): Either[ProviderError, CollectionDefinition] = {
    LOGGER.debug(s"Stopping edit of collection with details: ${details.entity}")
    ProviderError.Try("Failed to stop edit of collection: ") {
      CollectionDefinition(
        itemDefinitionService.stopEdit(
          toEntityPack(details, CollectionDefinitionConverter.toItemDefinition(_, xmlService)),
          unlock
        ),
        xmlService
      )
    }
  }

  /** Export a collection as a base64 String representing the contents of a zip file. This can then
    * be decoded as a byte array and saved to a file. The resulting file can be imported into
    * another system.
    *
    * @param id
    *   the ID of the collection to export.
    * @param withSecurity
    *   whether to include security information in the export.
    * @return
    *   a base64 encoded string representing the exported zip file, or a `NOT_FOUND` error if no
    *   collection has that ID.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def exportCollection(id: Long, withSecurity: Boolean): Either[ProviderError, String] = {
    LOGGER.debug(s"Exporting collection with id $id")
    errorIfNotFound(collectionNotFound(id)) {
      itemDefinitionService.exportEntity(id, withSecurity)
    }.map(zipFile => Base64.getEncoder.encodeToString(zipFile))
  }

  /** Import a collection from a base64-encoded zip file. This is the inverse of
    * [[exportCollection]]. The entity is extracted into a staging area and prepared for editing but
    * is NOT yet persisted — the caller must follow up with [[stopEdit]] to complete the import, or
    * [[cancelEdit]] to discard it.
    *
    * @param zipBase64
    *   a base64-encoded string representing the zip file to import.
    * @return
    *   Either a ProviderError if the operation fails, or an EditableEntity containing the imported
    *   collection ready for editing.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def importCollection(
      zipBase64: String
  ): Either[ProviderError, EditableEntity[CollectionDefinition]] = {
    LOGGER.debug("Importing collection from base64 zip")
    importBaseEntity("collection", zipBase64, itemDefinitionService.importEntity)(
      (entity: ItemDefinition) => CollectionDefinition(entity, xmlService)
    )
  }

  /** Get the collection ID for a given UUID.
    *
    * @param uuid
    *   the UUID of the collection.
    * @return
    *   the ID of the collection, or a `NOT_FOUND` error if no collection has that UUID.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def collectionIdForUuid(uuid: String): Either[ProviderError, Long] = {
    LOGGER.debug(s"Getting collection ID for UUID $uuid")
    idForUuid(uuid, itemDefinitionService.identifyByUuid)
      .toRight(ProviderError(collectionByUuidNotFound(uuid), ErrorCode.NOT_FOUND))
  }

  /** Get a collection by ID.
    *
    * @param id
    *   the ID of the collection.
    * @return
    *   the collection, or a `NOT_FOUND` error if no collection has that ID.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def collectionById(id: Long): Either[ProviderError, CollectionDefinition] = {
    LOGGER.debug(s"Getting collection by ID: $id")
    errorIfNotFound(collectionNotFound(id)) {
      itemDefinitionService.get(id)
    }.map(CollectionDefinition(_, xmlService))
  }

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
    errorIfNotFound(collectionByUuidNotFound(uuid)) {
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

  /** Clone a collection, creating a copy with a new ID.
    *
    * @param id
    *   the ID of the collection to clone.
    * @return
    *   Either a ProviderError if the operation fails, or a BaseEntityReference to the cloned
    *   collection on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def cloneCollection(id: Long): Either[ProviderError, BaseEntityReference] = {
    LOGGER.debug(s"Cloning collection with id $id")
    ProviderError.Try(s"Failed to clone collection with id $id: ") {
      BaseEntityReference(itemDefinitionService.clone(id))
    }
  }

  /** Delete a collection, with consideration to references controllable by the checkReferences
    * argument.
    *
    * @param id
    *   the ID of the collection to delete.
    * @param checkReferences
    *   if true, the deletion will only proceed if there are no references to the collection; if
    *   false, the collection will be deleted regardless of references (use with caution).
    * @return
    *   Either a ProviderError if the operation fails, or Unit on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def deleteCollection(id: Long, checkReferences: Boolean = true): Either[ProviderError, Unit] = {
    LOGGER.debug(s"Deleting collection with id $id, checkReferences: $checkReferences")
    ProviderError.Try(s"Failed to delete collection with id $id: ") {
      itemDefinitionService.delete(id, checkReferences)
    }
  }

  /** Cancel an editing session for a collection and remove its lock. This is typically used to
    * cancel an import operation that is in progress.
    *
    * @param id
    *   the ID of the collection being edited.
    * @param force
    *   if true, removes the lock regardless of which session owns it (forced unlock); if false,
    *   only removes the lock if the current session owns it.
    * @return
    *   Either a ProviderError if the operation fails, or Unit on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def cancelEdit(id: Long, force: Boolean = false): Either[ProviderError, Unit] = {
    LOGGER.debug(s"Cancelling edit of collection with id $id")
    ProviderError.Try(s"Failed to cancel edit of collection with id $id: ") {
      itemDefinitionService.cancelEdit(id, force)
    }
  }
}
