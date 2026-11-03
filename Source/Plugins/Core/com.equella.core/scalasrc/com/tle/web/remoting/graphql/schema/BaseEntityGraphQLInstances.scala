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

import caliban.schema.ArgBuilder
import caliban.schema.Schema
import com.tle.web.remoting.graphql.schema.types._

/** Explicit semi-auto caliban typeclass instances for the types shared by every base entity input
  * type tree - the common entity details, and the access control lists of an [[EditableEntity]].
  *
  * Mixed into the per-entity instance objects, such as [[CollectionGraphQLInstances]] and
  * [[WorkflowGraphQLInstances]], whose entity types are deep enough as input types to need
  * semi-auto derivation. See [[CollectionGraphQLInstances]] for why those objects exist, and why
  * the leaf-first declaration order matters. The instances here are all leaves relative to the
  * per-entity types, so they are always available when the per-entity instances are derived.
  */
trait BaseEntityGraphQLInstances {

  implicit lazy val languageStringArgBuilder: ArgBuilder[LanguageString] = ArgBuilder.gen
  implicit lazy val languageStringSchema: Schema[Any, LanguageString]    = Schema.gen

  implicit lazy val languageBundleArgBuilder: ArgBuilder[LanguageBundle] = ArgBuilder.gen
  implicit lazy val languageBundleSchema: Schema[Any, LanguageBundle]    = Schema.gen

  implicit lazy val entityDetailsArgBuilder: ArgBuilder[EntityDetails] = ArgBuilder.gen
  implicit lazy val entityDetailsSchema: Schema[Any, EntityDetails]    = Schema.gen

  implicit lazy val targetListEntryArgBuilder: ArgBuilder[TargetListEntry] = ArgBuilder.gen
  implicit lazy val targetListEntrySchema: Schema[Any, TargetListEntry]    = Schema.gen

  implicit lazy val otherTargetListTypeArgBuilder: ArgBuilder[OtherTargetListType] = ArgBuilder.gen
  implicit lazy val otherTargetListTypeSchema: Schema[Any, OtherTargetListType]    = Schema.gen

  implicit lazy val otherTargetListArgBuilder: ArgBuilder[OtherTargetList] = ArgBuilder.gen
  implicit lazy val otherTargetListSchema: Schema[Any, OtherTargetList]    = Schema.gen
}
