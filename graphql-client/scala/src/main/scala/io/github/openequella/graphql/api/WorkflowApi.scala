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
import io.github.openequella.graphql.api.views.conversions.{WorkflowConversions, withConvertedInput}
import io.github.openequella.graphql.api.views.{
  BaseEntityReferenceView,
  EntitySkeletonView,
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

  /** Start editing a workflow by its ID.
    *
    * The workflow is locked until the edit is finished with [[stopEditAndUnlock]] or discarded with
    * [[cancelEdit]].
    *
    * @param id
    *   The ID of the workflow to start editing.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError, including a [[NotFoundError]] if the ID cannot be resolved, or a
    *   WorkflowEditView representing the editable workflow.
    */
  def startEdit(id: Long)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], WorkflowEditView] =
    flatMutate(
      WorkflowMutations.startEdit(id) {
        WorkflowEditView.selector
      }
    )

  /** Start creating a new workflow.
    *
    * Returns a skeleton with the owner and a fresh staging area; populate it and pass it to [[add]]
    * or [[addAndLock]] to persist the new workflow.
    *
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or an EntitySkeletonView representing the skeleton for the new
    *   workflow.
    */
  def startCreate()(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], EntitySkeletonView] =
    mutate(WorkflowMutations.startCreate {
      EntitySkeletonView.selector
    })

  /** Cancel editing a workflow, discarding any changes and unlocking it.
    *
    * @param id
    *   The ID of the workflow to cancel editing.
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
    cancelWorkflowEdit(id, force = false)

  /** Cancel editing a workflow and force-unlock it.
    *
    * Like [[cancelEdit]] but forcefully unlocks the workflow even if it is locked by another
    * session. Use this when you need to recover a workflow that is stuck locked by a disconnected
    * session.
    *
    * @param id
    *   The ID of the workflow to cancel editing.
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
    cancelWorkflowEdit(id, force = true)

  private def cancelWorkflowEdit(id: Long, force: Boolean)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], Unit] =
    flatMutate(WorkflowMutations.cancelEdit(id, Some(force)))

  /** Add a new workflow.
    *
    * Typically called after a [[startCreate]] operation, with the details for the new workflow
    * populated. The workflow is not locked after creation — use [[addAndLock]] to keep it locked.
    *
    * @param details
    *   The workflow details to add, using the same view type returned by `startEdit`.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or a BaseEntityReferenceView for the newly created workflow.
    * @see
    *   [[addAndLock]] to keep the workflow locked after creation.
    */
  def add(details: WorkflowEditView)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], BaseEntityReferenceView] =
    addWorkflow(details, lockAfterwards = false)

  /** Add a new workflow, keeping it locked for further editing.
    *
    * Like [[add]] but keeps the workflow locked after creation, allowing the caller to continue
    * editing without a separate lock acquisition step.
    *
    * @param details
    *   The workflow details to add, using the same view type returned by `startEdit`.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or a BaseEntityReferenceView for the newly created workflow.
    * @see
    *   [[add]] to create without keeping it locked.
    */
  def addAndLock(details: WorkflowEditView)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], BaseEntityReferenceView] =
    addWorkflow(details, lockAfterwards = true)

  private def addWorkflow(details: WorkflowEditView, lockAfterwards: Boolean)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], BaseEntityReferenceView] =
    withConvertedInput(details, WorkflowConversions.toInput) { input =>
      flatMutate(WorkflowMutations.add(input, lockAfterwards) {
        BaseEntityReferenceView.selector
      })
    }

  /** Stop editing a workflow, saving changes and keeping it locked.
    *
    * Use this when you want to persist changes but intend to continue editing. To save and release
    * the lock in one step, use [[stopEditAndUnlock]] instead.
    *
    * The access control lists of the tasks are not sent: the server regenerates them from the
    * moderators of each task when the workflow is saved.
    *
    * @param details
    *   The workflow details to save, using the view type returned by `startEdit`.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or a WorkflowView containing the saved workflow.
    * @see
    *   [[stopEditAndUnlock]] to save and release the lock in one step.
    */
  def stopEdit(details: WorkflowEditView)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], WorkflowView] =
    stopWorkflowEdit(details, unlock = false)

  /** Stop editing a workflow, saving changes and releasing the lock.
    *
    * The standard way to finish an edit session. Use [[stopEdit]] instead if you want to save but
    * continue editing under the same lock.
    *
    * @param details
    *   The workflow details to save, using the view type returned by `startEdit`.
    * @param cfg
    *   The client configuration.
    * @return
    *   Either a list of ApiError or a WorkflowView containing the saved workflow.
    * @see
    *   [[stopEdit]] to save while keeping the lock.
    */
  def stopEditAndUnlock(details: WorkflowEditView)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], WorkflowView] =
    stopWorkflowEdit(details, unlock = true)

  private def stopWorkflowEdit(details: WorkflowEditView, unlock: Boolean)(implicit
      cfg: ClientConfiguration
  ): Either[List[ApiError], WorkflowView] =
    withConvertedInput(details, WorkflowConversions.toInput) { input =>
      flatMutate(WorkflowMutations.stopEdit(input, unlock) {
        WorkflowView.selector
      })
    }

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
