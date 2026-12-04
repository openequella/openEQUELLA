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

package com.tle.web.remoting.graphql.schema

import caliban._
import caliban.schema.Annotations.{GQLDescription, GQLName}
import caliban.schema.ArgBuilder.auto._
import caliban.schema.Schema.auto._
import com.tle.core.guice.Bind
import com.tle.web.remoting.graphql.provider.WorkflowProvider
import com.tle.web.remoting.graphql.schema.WorkflowGraphQLInstances._
import com.tle.web.remoting.graphql.schema.types.{
  BaseEntityReference,
  EditableEntity,
  EditableEntitySkeleton,
  Workflow
}

import javax.inject.{Inject, Singleton}

@Bind
@Singleton
class WorkflowSchema @Inject() (workflowProvider: WorkflowProvider) extends SchemaProvider {

  override def getApi: GraphQL[Any] = graphQL(
    RootResolver(
      queries,
      mutations
    )
  )

  private val queries = Queries(
    workflow = WorkflowQueryOps(
      list = () => workflowProvider.list(),
      export = args => workflowProvider.export(args.id, args.withSecurity),
      idForUuid = args => workflowProvider.getIdForUuid(args.value),
      byId = args => workflowProvider.byId(args.id)
    )
  )

  private val mutations = Mutations(
    workflow = WorkflowMutationOps(
      startEdit = args => workflowProvider.startEdit(args.id),
      startCreate = () => workflowProvider.startCreate(),
      cancelEdit = args => workflowProvider.cancelEdit(args.id, args.force.getOrElse(false)),
      add = args => workflowProvider.add(args.details, args.lockAfterwards),
      stopEdit = args => workflowProvider.stopEdit(args.details, args.unlock),
      delete = args => workflowProvider.delete(args.id, args.checkReferences.getOrElse(true)),
      cloneWorkflow = args => workflowProvider.clone(args.id),
      importWorkflow = args => workflowProvider.importEntity(args.zipBase64)
    )
  )

  case class Queries(
      @GQLDescription("Queries for Workflows")
      workflow: WorkflowQueryOps
  )

  @GQLName("WorkflowQueries")
  case class WorkflowQueryOps(
      @GQLDescription("List all workflows the current user can edit")
      list: () => List[BaseEntityReference],
      @GQLDescription(
        "Export a workflow, returning a base64 encoded zip file. Returns NOT_FOUND if no workflow has that ID."
      )
      export: WorkflowExportArgs => ResultWithErrors[String],
      @GQLDescription(
        "Get the workflow ID for a given UUID. Returns NOT_FOUND if no workflow has that UUID."
      )
      idForUuid: WorkflowIdForUuidArgs => ResultWithErrors[Long],
      @GQLDescription("Get a workflow by ID. Returns NOT_FOUND if no workflow has that ID.")
      byId: WorkflowByIdArgs => ResultWithErrors[Workflow]
  )

  case class WorkflowExportArgs(
      @GQLDescription("ID of the workflow to export")
      id: Long,
      @GQLDescription("Whether to include security information in the export")
      withSecurity: Boolean
  )

  // The argument is named `value` for symmetry with the `idForUuid` of the other entity types.
  case class WorkflowIdForUuidArgs(
      @GQLDescription("UUID of the workflow")
      value: String
  )

  case class WorkflowByIdArgs(
      @GQLDescription("ID of the workflow")
      id: Long
  )

  case class Mutations(
      @GQLDescription("Operations for managing Workflows")
      workflow: WorkflowMutationOps
  )

  @GQLName("WorkflowMutations")
  case class WorkflowMutationOps(
      @GQLDescription(
        "Start editing an existing workflow - locking it and creating a staging area. Expected " +
          "that it will be followed by a stopEdit or cancelEdit operation. Returns NOT_FOUND if " +
          "no workflow has that ID, or LOCKED if it is being edited in another session."
      )
      startEdit: WorkflowStartEditArgs => ResultWithErrors[EditableEntity[Workflow]],
      @GQLDescription(
        "Start creating a new workflow. Typically followed by an add operation with details for the new workflow."
      )
      startCreate: () => EditableEntitySkeleton,
      @GQLDescription(
        "Cancel editing a workflow - discarding any changes made and unlocking the workflow."
      )
      cancelEdit: WorkflowCancelEditArgs => ResultWithErrors[Unit],
      @GQLDescription(
        "Add a new workflow - typically after a startCreate operation, with details for the new workflow."
      )
      add: WorkflowAddArgs => ResultWithErrors[BaseEntityReference],
      @GQLDescription("Stop editing a workflow - saving changes and optionally unlocking.")
      stopEdit: WorkflowStopEditArgs => ResultWithErrors[Workflow],
      @GQLDescription(
        "Delete a workflow - with consideration to references controllable by args. Returns " +
          "NOT_FOUND if no workflow has that ID, or IN_USE if it is referenced and references " +
          "are checked."
      )
      delete: WorkflowDeleteArgs => ResultWithErrors[Unit],
      @GQLName("clone")
      @GQLDescription("Clone a workflow - creating a copy of the workflow with a new ID.")
      cloneWorkflow: WorkflowCloneArgs => ResultWithErrors[BaseEntityReference],
      @GQLName("import")
      @GQLDescription(
        "Import a workflow from a base64-encoded zip file."
      )
      importWorkflow: WorkflowImportArgs => ResultWithErrors[EditableEntity[Workflow]]
  )

  case class WorkflowStartEditArgs(
      @GQLDescription("ID of the workflow to edit")
      id: Long
  )

  case class WorkflowCancelEditArgs(
      @GQLDescription("ID of the workflow to cancel editing")
      id: Long,
      @GQLDescription(
        "Whether to force cancel the edit session, if true, removes the lock regardless of which session owns it (forced unlock); if false, only removes the lock if the current session owns it. Defaults to false if not provided."
      )
      force: Option[Boolean] = None
  )

  case class WorkflowAddArgs(
      @GQLDescription("Details of the workflow to add")
      details: EditableEntity[Workflow],
      @GQLDescription(
        "Whether the newly added workflow should be locked for editing after creation"
      )
      lockAfterwards: Boolean
  )

  case class WorkflowStopEditArgs(
      @GQLDescription("Details of the workflow to save")
      details: EditableEntity[Workflow],
      @GQLDescription(
        "Whether to unlock the workflow after saving, if false, keeps it locked for continued editing"
      )
      unlock: Boolean
  )

  case class WorkflowDeleteArgs(
      @GQLDescription("ID of the workflow to delete")
      id: Long,
      @GQLDescription(
        "Whether to check for referencing entities before deletion, if true, the deletion will only proceed if there are no referencing entities; if false, will attempt to delete the workflow regardless of references which may fail. Defaults to true if not provided."
      )
      checkReferences: Option[Boolean] = Some(true)
  )

  case class WorkflowCloneArgs(
      @GQLDescription("ID of the workflow to clone")
      id: Long
  )

  case class WorkflowImportArgs(
      @GQLDescription("Base64-encoded zip file of the workflow to import")
      zipBase64: String
  )
}
