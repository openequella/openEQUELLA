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

package io.github.openequella.graphql.api

import caliban.client.Operations.{RootMutation, RootQuery}
import caliban.client.SelectionBuilder
import io.github.openequella.graphql.ClientConfiguration
import io.github.openequella.graphql.api.views.conversions.{
  DynaCollectionConversions,
  withConvertedInput
}
import io.github.openequella.graphql.api.views.{
  BaseEntityReferenceView,
  DynaCollectionEditView,
  DynaCollectionView,
  EntitySkeletonView
}
import io.github.openequella.graphql.client.{
  DynaCollectionMutations,
  DynaCollectionQueries,
  Mutations,
  Queries
}

/** Provides access to the openEQUELLA dynamic collection API.
  */
object DynaCollectionApi
    extends ZipImportExportApi[DynaCollectionQueries, DynaCollectionMutations] {

  override protected def queryWrapper[A]
      : SelectionBuilder[DynaCollectionQueries, A] => SelectionBuilder[RootQuery, A] =
    Queries.dynaCollection

  override protected def mutationWrapper[A]
      : SelectionBuilder[DynaCollectionMutations, A] => SelectionBuilder[RootMutation, A] =
    Mutations.dynaCollection

  /** Lists all dynamic collections the current user can edit.
    *
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of BaseEntityReferenceView representing the dynamic collections or a list of
    *   ApiError if the operation failed. If no dynamic collections are found, an empty list is
    *   returned.
    */
  def listDynaCollections()(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], List[BaseEntityReferenceView]] = {
    val q = DynaCollectionQueries.list {
      BaseEntityReferenceView.selector
    }

    query(q)
  }

  /** Retrieves a dynamic collection by its ID.
    *
    * @param id
    *   The ID of the dynamic collection.
    * @param cfg
    *   The client configuration.
    * @return
    *   The matching dynamic collection, or a [[NotFoundError]] if the ID cannot be resolved.
    */
  def getById(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], DynaCollectionView] = {
    val q = DynaCollectionQueries.byId(id) {
      DynaCollectionView.selector
    }

    flatQuery(q)
  }

  /** Retrieves the ID of a dynamic collection by its UUID.
    *
    * @param uuid
    *   The UUID of the dynamic collection.
    * @param cfg
    *   The client configuration.
    * @return
    *   The ID of the matching dynamic collection, or a [[NotFoundError]] if the UUID cannot be
    *   resolved.
    */
  def getIdByUuid(uuid: String)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Long] = {
    val q = DynaCollectionQueries.idForUuid(uuid)

    flatQuery(q)
  }

  /** Exports a dynamic collection as a ZIP file, without security information.
    *
    * @param id
    *   The ID of the dynamic collection to export.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of errors or an Array[Byte] containing the exported dynamic collection as a
    *   zip file.
    * @see
    *   [[exportDynaCollectionWithSecurity]] to include security ACLs in the export.
    */
  def exportDynaCollection(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Array[Byte]] =
    exportZip(DynaCollectionQueries.export(id, withSecurity = false))

  /** Exports a dynamic collection as a ZIP file, including security ACL information.
    *
    * @param id
    *   The ID of the dynamic collection to export.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of errors or an Array[Byte] containing the exported dynamic collection as a
    *   zip file.
    * @see
    *   [[exportDynaCollection]] to export without security ACLs.
    */
  def exportDynaCollectionWithSecurity(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Array[Byte]] =
    exportZip(DynaCollectionQueries.export(id, withSecurity = true))

  /** Imports a dynamic collection from a ZIP file.
    *
    * This is the inverse of [[exportDynaCollection]]. The entity is prepared from the zip file but
    * is NOT yet persisted.
    *
    * @param zip
    *   The ZIP file bytes to import.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of errors or a DynaCollectionEditView ready for editing.
    */
  def importDynaCollection(zip: Array[Byte])(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], DynaCollectionEditView] =
    importZip(zip)(DynaCollectionMutations.`import`(_) { DynaCollectionEditView.selector })

  /** Start editing a dynamic collection by its ID.
    *
    * The dynamic collection is locked until the edit is finished with [[stopEditAndUnlock]] or
    * discarded with [[cancelEdit]].
    *
    * @param id
    *   The ID of the dynamic collection to start editing.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError, including a [[NotFoundError]] if the ID cannot be resolved, or a
    *   DynaCollectionEditView representing the editable dynamic collection.
    */
  def startEdit(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], DynaCollectionEditView] =
    flatMutate(
      DynaCollectionMutations.startEdit(id) {
        DynaCollectionEditView.selector
      }
    )

  /** Start creating a new dynamic collection.
    *
    * Returns a skeleton with the owner and a fresh staging area; populate it and pass it to [[add]]
    * or [[addAndLock]] to persist the new dynamic collection.
    *
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or an EntitySkeletonView representing the skeleton for the new
    *   dynamic collection.
    */
  def startCreate()(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], EntitySkeletonView] =
    mutate(DynaCollectionMutations.startCreate {
      EntitySkeletonView.selector
    })

  /** Cancel editing a dynamic collection, discarding any changes and unlocking it.
    *
    * @param id
    *   The ID of the dynamic collection to cancel editing.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or Unit if the operation was successful.
    * @see
    *   [[cancelEditForced]] to force-unlock even if locked by another session.
    */
  def cancelEdit(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    cancelDynaCollectionEdit(id, force = false)

  /** Cancel editing a dynamic collection and force-unlock it.
    *
    * Like [[cancelEdit]] but forcefully unlocks the dynamic collection even if it is locked by
    * another session. Use this when you need to recover a dynamic collection that is stuck locked
    * by a disconnected session.
    *
    * @param id
    *   The ID of the dynamic collection to cancel editing.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or Unit if the operation was successful.
    * @see
    *   [[cancelEdit]] to cancel normally without forcing the unlock.
    */
  def cancelEditForced(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    cancelDynaCollectionEdit(id, force = true)

  private def cancelDynaCollectionEdit(id: Long, force: Boolean)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    flatMutate(DynaCollectionMutations.cancelEdit(id, Some(force)))

  /** Add a new dynamic collection.
    *
    * Typically called after a [[startCreate]] operation, with the details for the new dynamic
    * collection populated. The dynamic collection is not locked after creation — use [[addAndLock]]
    * to keep it locked.
    *
    * @param details
    *   The dynamic collection details to add, using the same view type returned by `startEdit`.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or a BaseEntityReferenceView for the newly created dynamic
    *   collection.
    * @see
    *   [[addAndLock]] to keep the dynamic collection locked after creation.
    */
  def add(details: DynaCollectionEditView)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], BaseEntityReferenceView] =
    addDynaCollection(details, lockAfterwards = false)

  /** Add a new dynamic collection, keeping it locked for further editing.
    *
    * Like [[add]] but keeps the dynamic collection locked after creation, allowing the caller to
    * continue editing without a separate lock acquisition step.
    *
    * @param details
    *   The dynamic collection details to add, using the same view type returned by `startEdit`.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or a BaseEntityReferenceView for the newly created dynamic
    *   collection.
    * @see
    *   [[add]] to create without keeping it locked.
    */
  def addAndLock(details: DynaCollectionEditView)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], BaseEntityReferenceView] =
    addDynaCollection(details, lockAfterwards = true)

  private def addDynaCollection(details: DynaCollectionEditView, lockAfterwards: Boolean)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], BaseEntityReferenceView] =
    withConvertedInput(details, DynaCollectionConversions.toInput) { input =>
      flatMutate(DynaCollectionMutations.add(input, lockAfterwards) {
        BaseEntityReferenceView.selector
      })
    }

  /** Stop editing a dynamic collection, saving changes and keeping it locked.
    *
    * Use this when you want to persist changes but intend to continue editing. To save and release
    * the lock in one step, use [[stopEditAndUnlock]] instead.
    *
    * @param details
    *   The dynamic collection details to save, using the view type returned by `startEdit`.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or a DynaCollectionView containing the saved dynamic collection.
    * @see
    *   [[stopEditAndUnlock]] to save and release the lock in one step.
    */
  def stopEdit(details: DynaCollectionEditView)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], DynaCollectionView] =
    stopDynaCollectionEdit(details, unlock = false)

  /** Stop editing a dynamic collection, saving changes and releasing the lock.
    *
    * The standard way to finish an edit session. Use [[stopEdit]] instead if you want to save but
    * continue editing under the same lock.
    *
    * @param details
    *   The dynamic collection details to save, using the view type returned by `startEdit`.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or a DynaCollectionView containing the saved dynamic collection.
    * @see
    *   [[stopEdit]] to save while keeping the lock.
    */
  def stopEditAndUnlock(details: DynaCollectionEditView)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], DynaCollectionView] =
    stopDynaCollectionEdit(details, unlock = true)

  private def stopDynaCollectionEdit(details: DynaCollectionEditView, unlock: Boolean)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], DynaCollectionView] =
    withConvertedInput(details, DynaCollectionConversions.toInput) { input =>
      flatMutate(DynaCollectionMutations.stopEdit(input, unlock) {
        DynaCollectionView.selector
      })
    }

  /** Deletes a dynamic collection, without checking whether anything references it.
    *
    * @param id
    *   The ID of the dynamic collection to delete.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError, including a [[NotFoundError]] if the ID cannot be resolved, or
    *   Unit if the operation was successful.
    * @see
    *   [[deleteWithReferenceCheck]] to refuse the deletion of a referenced dynamic collection.
    */
  def delete(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    deleteDynaCollection(id, checkReferences = false)

  /** Deletes a dynamic collection only if nothing references it.
    *
    * Like [[delete]] but fails with an [[InUseError]] if the dynamic collection is referenced. Use
    * this to prevent accidental deletion of dynamic collections that other entities depend on.
    *
    * @param id
    *   The ID of the dynamic collection to delete.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or Unit if the operation was successful.
    * @see
    *   [[delete]] to delete without checking references.
    */
  def deleteWithReferenceCheck(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    deleteDynaCollection(id, checkReferences = true)

  private def deleteDynaCollection(id: Long, checkReferences: Boolean)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    flatMutate(DynaCollectionMutations.delete(id, Some(checkReferences)))

  /** Clones a dynamic collection, creating a copy with a new ID. The cloned dynamic collection's
    * name will be prefixed with "Copy of " in all language variants.
    *
    * @param id
    *   The ID of the dynamic collection to clone.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError, including a [[NotFoundError]] if the ID cannot be resolved, or a
    *   BaseEntityReferenceView for the newly created clone.
    */
  def clone(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], BaseEntityReferenceView] =
    flatMutate(
      DynaCollectionMutations.clone$(id) {
        BaseEntityReferenceView.selector
      }
    )
}
