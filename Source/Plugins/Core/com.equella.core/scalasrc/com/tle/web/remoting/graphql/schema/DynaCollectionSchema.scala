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
import com.tle.web.remoting.graphql.provider.DynaCollectionProvider
import com.tle.web.remoting.graphql.schema.types.{
  BaseEntityReference,
  DynaCollection,
  EditableEntity,
  EditableEntitySkeleton
}

import javax.inject.{Inject, Singleton}

@Bind
@Singleton
class DynaCollectionSchema @Inject() (dynaCollectionProvider: DynaCollectionProvider)
    extends SchemaProvider {

  override def getApi: GraphQL[Any] = graphQL(
    RootResolver(
      queries,
      mutations
    )
  )

  private val queries = Queries(
    dynaCollection = DynaCollectionQueryOps(
      list = () => dynaCollectionProvider.list(),
      export = args => dynaCollectionProvider.export(args.id, args.withSecurity),
      idForUuid = args => dynaCollectionProvider.getIdForUuid(args.uuid),
      byId = args => dynaCollectionProvider.byId(args.id)
    )
  )

  private val mutations = Mutations(
    dynaCollection = DynaCollectionMutationOps(
      startEdit = args => dynaCollectionProvider.startEdit(args.id),
      startCreate = () => dynaCollectionProvider.startCreate(),
      cancelEdit = args => dynaCollectionProvider.cancelEdit(args.id, args.force.getOrElse(false)),
      add = args => dynaCollectionProvider.add(args.details, args.lockAfterwards),
      stopEdit = args => dynaCollectionProvider.stopEdit(args.details, args.unlock),
      delete = args => dynaCollectionProvider.delete(args.id, args.checkReferences.getOrElse(true)),
      cloneDynaCollection = args => dynaCollectionProvider.clone(args.id),
      importDynaCollection = args => dynaCollectionProvider.importEntity(args.zipBase64)
    )
  )

  case class Queries(
      @GQLDescription("Queries for Dynamic Collections")
      dynaCollection: DynaCollectionQueryOps
  )

  @GQLName("DynaCollectionQueries")
  case class DynaCollectionQueryOps(
      @GQLDescription("List all dynamic collections the current user can edit")
      list: () => List[BaseEntityReference],
      @GQLDescription(
        "Export a dynamic collection, returning a base64 encoded zip file. Returns NOT_FOUND if " +
          "no dynamic collection has that ID."
      )
      export: DynaCollectionExportArgs => ResultWithErrors[String],
      @GQLDescription(
        "Get the dynamic collection ID for a given UUID. Returns NOT_FOUND if no dynamic " +
          "collection has that UUID."
      )
      idForUuid: DynaCollectionIdForUuidArgs => ResultWithErrors[Long],
      @GQLDescription(
        "Get a dynamic collection by ID. Returns NOT_FOUND if no dynamic collection has that ID."
      )
      byId: DynaCollectionByIdArgs => ResultWithErrors[DynaCollection]
  )

  case class DynaCollectionExportArgs(
      @GQLDescription("ID of the dynamic collection to export")
      id: Long,
      @GQLDescription("Whether to include security information in the export")
      withSecurity: Boolean
  )

  case class DynaCollectionIdForUuidArgs(
      @GQLDescription("UUID of the dynamic collection")
      uuid: String
  )

  case class DynaCollectionByIdArgs(
      @GQLDescription("ID of the dynamic collection")
      id: Long
  )

  case class Mutations(
      @GQLDescription("Operations for managing Dynamic Collections")
      dynaCollection: DynaCollectionMutationOps
  )

  @GQLName("DynaCollectionMutations")
  case class DynaCollectionMutationOps(
      @GQLDescription(
        "Start editing an existing dynamic collection - locking it and creating a staging area. " +
          "Expected that it will be followed by a stopEdit or cancelEdit operation. Returns " +
          "NOT_FOUND if no dynamic collection has that ID, or LOCKED if it is being edited in " +
          "another session."
      )
      startEdit: DynaCollectionStartEditArgs => ResultWithErrors[EditableEntity[DynaCollection]],
      @GQLDescription(
        "Start creating a new dynamic collection. Typically followed by an add operation with " +
          "details for the new dynamic collection."
      )
      startCreate: () => EditableEntitySkeleton,
      @GQLDescription(
        "Cancel editing a dynamic collection - discarding any changes made and unlocking the " +
          "dynamic collection."
      )
      cancelEdit: DynaCollectionCancelEditArgs => ResultWithErrors[Unit],
      @GQLDescription(
        "Add a new dynamic collection - typically after a startCreate operation, with details " +
          "for the new dynamic collection."
      )
      add: DynaCollectionAddArgs => ResultWithErrors[BaseEntityReference],
      @GQLDescription(
        "Stop editing a dynamic collection - saving changes and optionally unlocking."
      )
      stopEdit: DynaCollectionStopEditArgs => ResultWithErrors[DynaCollection],
      @GQLDescription(
        "Delete a dynamic collection - with consideration to references controllable by args. " +
          "Returns NOT_FOUND if no dynamic collection has that ID, or IN_USE if it is referenced " +
          "and references are checked."
      )
      delete: DynaCollectionDeleteArgs => ResultWithErrors[Unit],
      @GQLName("clone")
      @GQLDescription(
        "Clone a dynamic collection - creating a copy of the dynamic collection with a new ID."
      )
      cloneDynaCollection: DynaCollectionCloneArgs => ResultWithErrors[BaseEntityReference],
      @GQLName("import")
      @GQLDescription("Import a dynamic collection from a base64-encoded zip file.")
      importDynaCollection: DynaCollectionImportArgs => ResultWithErrors[
        EditableEntity[DynaCollection]
      ]
  )

  case class DynaCollectionStartEditArgs(
      @GQLDescription("ID of the dynamic collection to edit")
      id: Long
  )

  case class DynaCollectionCancelEditArgs(
      @GQLDescription("ID of the dynamic collection to cancel editing")
      id: Long,
      @GQLDescription(
        "Whether to force cancel the edit session, if true, removes the lock regardless of which session owns it (forced unlock); if false, only removes the lock if the current session owns it. Defaults to false if not provided."
      )
      force: Option[Boolean] = None
  )

  case class DynaCollectionAddArgs(
      @GQLDescription("Details of the dynamic collection to add")
      details: EditableEntity[DynaCollection],
      @GQLDescription(
        "Whether the newly added dynamic collection should be locked for editing after creation"
      )
      lockAfterwards: Boolean
  )

  case class DynaCollectionStopEditArgs(
      @GQLDescription("Details of the dynamic collection to save")
      details: EditableEntity[DynaCollection],
      @GQLDescription(
        "Whether to unlock the dynamic collection after saving, if false, keeps it locked for continued editing"
      )
      unlock: Boolean
  )

  case class DynaCollectionDeleteArgs(
      @GQLDescription("ID of the dynamic collection to delete")
      id: Long,
      @GQLDescription(
        "Whether to check for referencing entities before deletion, if true, the deletion will only proceed if there are no referencing entities; if false, will attempt to delete the dynamic collection regardless of references which may fail. Defaults to true if not provided."
      )
      checkReferences: Option[Boolean] = Some(true)
  )

  case class DynaCollectionCloneArgs(
      @GQLDescription("ID of the dynamic collection to clone")
      id: Long
  )

  case class DynaCollectionImportArgs(
      @GQLDescription("Base64-encoded zip file of the dynamic collection to import")
      zipBase64: String
  )
}
