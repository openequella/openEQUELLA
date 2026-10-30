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
  WorkflowEditView,
  WorkflowView
}
import io.github.openequella.graphql.client.{Mutations, Queries, WorkflowMutations, WorkflowQueries}

/** Provides access to the openEQUELLA workflow API.
  */
object WorkflowApi extends ZipImportExportApi[WorkflowQueries, WorkflowMutations] {

  override protected def queryWrapper[A]
      : SelectionBuilder[WorkflowQueries, A] => SelectionBuilder[RootQuery, A] =
    Queries.workflow

  override protected def mutationWrapper[A]
      : SelectionBuilder[WorkflowMutations, A] => SelectionBuilder[RootMutation, A] =
    Mutations.workflow

  /** Lists all workflows the current user can edit.
    *
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of BaseEntityReferenceView representing the workflows or a list of ApiError if
    *   the operation failed. If no workflows are found, an empty list is returned.
    */
  def listWorkflows()(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], List[BaseEntityReferenceView]] = {
    val q = WorkflowQueries.list {
      BaseEntityReferenceView.selector
    }

    query(q)
  }

  /** Retrieves a workflow by its ID.
    *
    * @param id
    *   The ID of the workflow.
    * @param cfg
    *   The client configuration.
    * @return
    *   The matching workflow, or a [[NotFoundError]] if the ID cannot be resolved.
    */
  def getById(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], WorkflowView] = {
    val q = WorkflowQueries.byId(id) {
      WorkflowView.selector
    }

    flatQuery(q)
  }

  /** Retrieves the ID of a workflow by its UUID.
    *
    * @param uuid
    *   The UUID of the workflow.
    * @param cfg
    *   The client configuration.
    * @return
    *   The ID of the matching workflow, or a [[NotFoundError]] if the UUID cannot be resolved.
    */
  def getIdByUuid(uuid: String)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Long] = {
    val q = WorkflowQueries.idForUuid(uuid)

    flatQuery(q)
  }

  /** Exports a workflow as a ZIP file, without security information.
    *
    * @param id
    *   The ID of the workflow to export.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of errors or an Array[Byte] containing the exported workflow as a zip file.
    * @see
    *   [[exportWorkflowWithSecurity]] to include security ACLs in the export.
    */
  def exportWorkflow(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Array[Byte]] =
    exportZip(WorkflowQueries.export(id, withSecurity = false))

  /** Exports a workflow as a ZIP file, including security ACL information.
    *
    * @param id
    *   The ID of the workflow to export.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of errors or an Array[Byte] containing the exported workflow as a zip file.
    * @see
    *   [[exportWorkflow]] to export without security ACLs.
    */
  def exportWorkflowWithSecurity(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Array[Byte]] =
    exportZip(WorkflowQueries.export(id, withSecurity = true))

  /** Imports a workflow from a ZIP file.
    *
    * This is the inverse of [[exportWorkflow]]. The entity is prepared from the zip file but is NOT
    * yet persisted.
    *
    * @param zip
    *   The ZIP file bytes to import.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of errors or a WorkflowEditView ready for editing.
    */
  def importWorkflow(zip: Array[Byte])(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], WorkflowEditView] =
    importZip(zip)(WorkflowMutations.`import`(_) { WorkflowEditView.selector })

  /** Deletes a workflow, without checking whether anything references it.
    *
    * @param id
    *   The ID of the workflow to delete.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError, including a [[NotFoundError]] if the ID cannot be resolved, or
    *   Unit if the operation was successful.
    * @see
    *   [[deleteWithReferenceCheck]] to refuse the deletion of a referenced workflow.
    */
  def delete(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    deleteWorkflow(id, checkReferences = false)

  /** Deletes a workflow only if nothing references it.
    *
    * Like [[delete]] but fails with an [[InUseError]] if the workflow is referenced, such as by a
    * collection. Use this to prevent accidental deletion of workflows that other entities depend
    * on.
    *
    * @param id
    *   The ID of the workflow to delete.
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
    deleteWorkflow(id, checkReferences = true)

  private def deleteWorkflow(id: Long, checkReferences: Boolean)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    flatMutate(WorkflowMutations.delete(id, Some(checkReferences)))

  /** Clones a workflow, creating a copy with a new ID. The cloned workflow's name will be prefixed
    * with "Copy of " in all language variants.
    *
    * @param id
    *   The ID of the workflow to clone.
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
      WorkflowMutations.clone$(id) {
        BaseEntityReferenceView.selector
      }
    )
}
