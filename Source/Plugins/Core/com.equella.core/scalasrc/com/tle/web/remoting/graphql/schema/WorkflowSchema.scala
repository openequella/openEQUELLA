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
import com.tle.web.remoting.graphql.schema.types.{BaseEntityReference, EditableEntity, Workflow}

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
      @GQLName("import")
      @GQLDescription(
        "Import a workflow from a base64-encoded zip file."
      )
      importWorkflow: WorkflowImportArgs => ResultWithErrors[EditableEntity[Workflow]]
  )

  case class WorkflowImportArgs(
      @GQLDescription("Base64-encoded zip file of the workflow to import")
      zipBase64: String
  )
}
