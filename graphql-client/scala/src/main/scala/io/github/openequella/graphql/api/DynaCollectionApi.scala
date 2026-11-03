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
import io.github.openequella.graphql.api.views.{
  BaseEntityReferenceView,
  DynaCollectionEditView,
  DynaCollectionView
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
