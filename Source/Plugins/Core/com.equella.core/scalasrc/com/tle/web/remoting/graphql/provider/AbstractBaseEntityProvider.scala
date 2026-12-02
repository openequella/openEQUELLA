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

import com.tle.beans.entity.BaseEntity
import com.tle.common.security.SecurityConstants
import com.tle.common.usermanagement.user.CurrentUser
import com.tle.core.entity.service.AbstractEntityService
import com.tle.core.filesystem.staging.service.StagingService
import com.tle.core.security.impl.RequiresPrivilege
import com.tle.web.remoting.graphql.ErrorCode
import com.tle.web.remoting.graphql.schema.conversion.EditableEntityConverter.toEntityPack
import com.tle.web.remoting.graphql.schema.types.{
  BaseEntityReference,
  EditableEntity,
  EditableEntitySkeleton
}
import org.slf4j.LoggerFactory

import java.util.Base64
import scala.jdk.CollectionConverters._

/** The common operations of a GraphQL provider for one type of base entity, built on the shared
  * `AbstractEntityService` methods which every entity service inherits.
  *
  * SECURITY: the methods are secured with `@RequiresPrivilege` on a `*_VIRTUAL_BASE` privilege,
  * which is resolved against the `@SecureEntity` annotation of the concrete subclass. Every
  * subclass must therefore carry a class-level `@SecureEntity`, or the Guice injector fails to be
  * created at server startup. This mirrors how `AbstractEntityServiceImpl` and its subclasses are
  * secured.
  *
  * @param entityName
  *   a human-readable name for the entity type, used in error messages and logging.
  * @param service
  *   the entity service for the concrete entity type.
  * @param stagingService
  *   used to create the staging area a newly created entity is built in.
  * @param toGraphQL
  *   converts an entity to its GraphQL representation.
  * @param fromGraphQL
  *   converts the GraphQL representation of an entity back to the entity, as needed to save the
  *   changes made while editing it.
  * @tparam E
  *   the entity type, as persisted.
  * @tparam T
  *   the GraphQL representation of the entity type.
  */
abstract class AbstractBaseEntityProvider[E <: BaseEntity, T](
    entityName: String,
    service: AbstractEntityService[_, E],
    stagingService: StagingService,
    toGraphQL: E => T,
    fromGraphQL: T => E
) {
  // Strip Guice's generated subclass suffix so logs use the concrete provider name (e.g. WorkflowProvider).
  private val LOGGER = LoggerFactory.getLogger(getClass.getName.split("\\$\\$").head)

  private def notFoundById(id: Long): String = s"$entityName with ID of $id not found"

  private def notFoundByUuid(uuid: String): String = s"$entityName with UUID of $uuid not found"

  /** List all entities of this type the current user can edit.
    *
    * @param includeSystem
    *   whether to also include 'system type' entities, which are hidden by default - such as the
    *   "My Content" collection and schema backing the Scrapbook. Needed by callers assigning ACLs,
    *   such as the Admin Console Security Manager. The per-entity ACL filtering applies either way -
    *   this flag only controls the inclusion of system entities.
    * @return
    *   a list of `BaseEntityReference` objects representing the entities.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def list(includeSystem: Boolean = false): List[BaseEntityReference] = {
    LOGGER.debug(s"Listing all ${entityName}s (includeSystem: $includeSystem)")
    val entities =
      if (includeSystem) service.listEditableIncludingSystem()
      else service.listEditable()

    entities.asScala.map(BaseEntityReference(_)).toList
  }

  /** Get an entity by ID.
    *
    * @param id
    *   the ID of the entity.
    * @return
    *   the entity, or a `NOT_FOUND` error if no entity of this type has that ID in the current
    *   institution.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def byId(id: Long): Either[ProviderError, T] = {
    LOGGER.debug(s"Getting $entityName by ID: $id")
    errorIfNotFound(notFoundById(id)) {
      service.get(id)
    }.map(toGraphQL)
  }

  /** Get the ID of an entity for a given UUID.
    *
    * @param uuid
    *   the UUID of the entity.
    * @return
    *   the ID of the entity, or a `NOT_FOUND` error if no entity of this type has that UUID.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def getIdForUuid(uuid: String): Either[ProviderError, Long] = {
    LOGGER.debug(s"Getting $entityName ID for UUID $uuid")
    idForUuid(uuid, service.identifyByUuid)
      .toRight(ProviderError(notFoundByUuid(uuid), ErrorCode.NOT_FOUND))
  }

  /** Export an entity as a base64 String representing the contents of a zip file. This can then be
    * decoded as a byte array and saved to a file. The resulting file can be imported into another
    * system.
    *
    * @param id
    *   the ID of the entity to export.
    * @param withSecurity
    *   whether to include security information in the export.
    * @return
    *   a base64 encoded string representing the exported zip file, or a `NOT_FOUND` error if no
    *   entity of this type has that ID in the current institution.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def export(id: Long, withSecurity: Boolean): Either[ProviderError, String] = {
    LOGGER.debug(s"Exporting $entityName with ID: $id")
    errorIfNotFound(notFoundById(id)) {
      service.exportEntity(id, withSecurity)
    }.map(Base64.getEncoder.encodeToString)
  }

  /** Import an entity from a base64-encoded zip file. This is the inverse of [[export]]. The entity
    * is extracted into a staging area and prepared for editing but is NOT yet persisted.
    *
    * @param zipBase64
    *   a base64-encoded string representing the zip file to import.
    * @return
    *   Either a ProviderError if the operation fails, or an EditableEntity containing the imported
    *   entity ready for editing.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def importEntity(zipBase64: String): Either[ProviderError, EditableEntity[T]] = {
    LOGGER.debug(s"Importing $entityName from base64 zip")
    importBaseEntity(entityName, zipBase64, service.importEntity)(toGraphQL)
  }

  /** Start editing an existing entity. The entity is locked to the current session and a staging
    * area is created for it. It is expected that this will be followed by a stop edit operation to
    * save the changes, or [[cancelEdit]] to discard them and release the lock.
    *
    * @param id
    *   the ID of the entity to edit.
    * @return
    *   Either a ProviderError if the operation fails - `NOT_FOUND` if no entity of this type has
    *   that ID in the current institution, or `LOCKED` if it is already being edited in another
    *   session - or an EditableEntity containing the entity ready for editing.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def startEdit(id: Long): Either[ProviderError, EditableEntity[T]] = {
    LOGGER.debug(s"Starting edit of $entityName with ID $id")
    ProviderError.Try(s"Failed to start edit of $entityName with ID $id: ") {
      EditableEntity(service.startEdit(id), toGraphQL)
    }
  }

  /** Completes the editing session for an existing entity by saving the changes - following the
    * initial [[startEdit]] call. Optionally unlocks the entity after saving if `unlock` is true;
    * otherwise, keeps it locked for continued editing. Note that the details parameter must contain
    * the necessary information to identify the entity being edited based on that returned from
    * [[startEdit]].
    *
    * The `otherTargetLists` of the details are not passed on to the service, so this is only
    * suitable for entity types whose service does not rely on them when saving. Workflows are one
    * such type: their service regenerates the access control lists of the tasks from the tasks'
    * moderators - see `WorkflowServiceImpl.saveTargetLists`.
    *
    * @param details
    *   the details of the entity being saved.
    * @param unlock
    *   if true, unlocks the entity after saving; if false, keeps it locked (useful for continuing
    *   to edit).
    * @return
    *   Either a ProviderError if the operation fails, or the saved entity on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def stopEdit(details: EditableEntity[T], unlock: Boolean): Either[ProviderError, T] = {
    LOGGER.debug(
      s"Stopping edit of $entityName in staging area ${details.stagingId}, unlock: $unlock"
    )
    ProviderError.Try(s"Failed to stop edit of $entityName: ") {
      toGraphQL(service.stopEdit(toEntityPack(details, fromGraphQL), unlock))
    }
  }

  /** Cancel the editing session for an entity, discarding any changes and removing its lock.
    *
    * @param id
    *   the ID of the entity being edited.
    * @param force
    *   if true, removes the lock regardless of which session owns it (forced unlock); if false,
    *   only removes the lock if the current session owns it.
    * @return
    *   Either a ProviderError if the operation fails, or Unit on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def cancelEdit(id: Long, force: Boolean = false): Either[ProviderError, Unit] = {
    LOGGER.debug(s"Cancelling edit of $entityName with ID $id, force: $force")
    ProviderError.Try(s"Failed to cancel edit of $entityName with ID $id: ") {
      service.cancelEdit(id, force)
    }
  }

  /** Delete an entity, with consideration to references controllable by the checkReferences
    * argument.
    *
    * @param id
    *   the ID of the entity to delete.
    * @param checkReferences
    *   if true, the deletion will only proceed if there are no references to the entity, failing
    *   with `IN_USE` otherwise; if false, the entity will be deleted regardless of references (use
    *   with caution).
    * @return
    *   Either a ProviderError if the operation fails - `NOT_FOUND` if no entity of this type has
    *   that ID in the current institution - or Unit on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.EDIT_VIRTUAL_BASE)
  def delete(id: Long, checkReferences: Boolean = true): Either[ProviderError, Unit] = {
    LOGGER.debug(s"Deleting $entityName with ID $id, checkReferences: $checkReferences")
    ProviderError.Try(s"Failed to delete $entityName with ID $id: ") {
      service.delete(id, checkReferences)
    }
  }

  /** Clone an entity, creating a copy with a new ID.
    *
    * @param id
    *   the ID of the entity to clone.
    * @return
    *   Either a ProviderError if the operation fails, or a BaseEntityReference to the cloned entity
    *   on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def clone(id: Long): Either[ProviderError, BaseEntityReference] = {
    LOGGER.debug(s"Cloning $entityName with ID $id")
    ProviderError.Try(s"Failed to clone $entityName with ID $id: ") {
      BaseEntityReference(service.clone(id))
    }
  }

  /** Start creating a new entity. This returns an `EditableEntitySkeleton` with the essential
    * metadata - owner and staging area - needed to begin building a new entity. It is expected that
    * it will be followed by a call to [[add]] with the details of the new entity.
    *
    * @return
    *   an `EditableEntitySkeleton` ready for editing.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def startCreate(): EditableEntitySkeleton = {
    LOGGER.debug(s"Creating new $entityName, ready for editing")
    EditableEntitySkeleton(
      owner = CurrentUser.getUserID,
      stagingId = stagingService.createStagingArea().getUuid
    )
  }

  /** Add a new entity - typically after a [[startCreate]] call, with the details of the new entity
    * to be saved.
    *
    * @param details
    *   the details of the new entity.
    * @param lockAfterwards
    *   whether the newly added entity should be locked for editing after creation.
    * @return
    *   Either a ProviderError if the operation fails, or a `BaseEntityReference` to the new entity
    *   on success.
    */
  @RequiresPrivilege(priv = SecurityConstants.CREATE_VIRTUAL_BASE)
  def add(
      details: EditableEntity[T],
      lockAfterwards: Boolean
  ): Either[ProviderError, BaseEntityReference] = {
    LOGGER.debug(s"Adding new $entityName")
    ProviderError.Try(s"Failed to add new $entityName: ") {
      BaseEntityReference(service.add(toEntityPack(details, fromGraphQL), lockAfterwards))
    }
  }
}
