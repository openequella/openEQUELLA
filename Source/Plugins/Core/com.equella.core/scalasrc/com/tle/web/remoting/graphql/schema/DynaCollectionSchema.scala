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
import com.tle.web.remoting.graphql.schema.types.{BaseEntityReference, DynaCollection}

import javax.inject.{Inject, Singleton}

@Bind
@Singleton
class DynaCollectionSchema @Inject() (dynaCollectionProvider: DynaCollectionProvider)
    extends SchemaProvider {

  override def getApi: GraphQL[Any] = graphQL(RootResolver(queries))

  private val queries = Queries(
    dynaCollection = DynaCollectionQueryOps(
      list = () => dynaCollectionProvider.list(),
      idForUuid = args => dynaCollectionProvider.getIdForUuid(args.uuid),
      byId = args => dynaCollectionProvider.byId(args.id)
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
        "Get the dynamic collection ID for a given UUID. Returns NOT_FOUND if no dynamic " +
          "collection has that UUID."
      )
      idForUuid: DynaCollectionIdForUuidArgs => ResultWithErrors[Long],
      @GQLDescription(
        "Get a dynamic collection by ID. Returns NOT_FOUND if no dynamic collection has that ID."
      )
      byId: DynaCollectionByIdArgs => ResultWithErrors[DynaCollection]
  )

  case class DynaCollectionIdForUuidArgs(
      @GQLDescription("UUID of the dynamic collection")
      uuid: String
  )

  case class DynaCollectionByIdArgs(
      @GQLDescription("ID of the dynamic collection")
      id: Long
  )
}
