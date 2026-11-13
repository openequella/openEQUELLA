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

import io.github.openequella.graphql.ClientConfiguration
import io.github.openequella.graphql.api.views._
import io.github.openequella.graphql.test.BaseEntityApiTestHelper

object DynaCollectionApiMutationsTestHelper {

  /** Checks if a dynamic collection is locked for editing by attempting to start an edit session
    * with a different user. A dynamic collection is considered locked for editing if another user
    * cannot start an edit session on it. If the current user created the lock, then they can still
    * start an edit session, so we need to test with a different user.
    */
  def isDynaCollectionLockedForEditing(dynaCollectionId: Long)(implicit
      cfg: ClientConfiguration
  ): Boolean =
    BaseEntityApiTestHelper.isEntityLockedForEditing(
      dynaCollectionId,
      (id, c) => DynaCollectionApi.startEdit(id)(c),
      (id, c) => DynaCollectionApi.cancelEditForced(id)(c)
    )

  /** Extracts the default locale name text from a DynaCollectionView.
    *
    * @param dynaCollection
    *   The dynamic collection view to extract the name from.
    * @return
    *   The name text if present, or None if the name bundle or strings are missing.
    */
  def getDynaCollectionName(dynaCollection: DynaCollectionView): Option[String] =
    BaseEntityApiTestHelper.getEntityName(dynaCollection.details)

  /** Builds a DynaCollectionEditView for a new dynamic collection using the skeleton from
    * startCreate.
    *
    * The dynamic collection has no usages, query, scripts or virtualisation, which is the simplest
    * valid shape.
    *
    * @param skeleton
    *   The skeleton returned from `DynaCollectionApi.startCreate()`.
    * @param name
    *   The name to use for the dynamic collection. Defaults to "Test Dynamic Collection".
    * @param description
    *   Optional description for the dynamic collection. Defaults to "A test dynamic collection".
    * @return
    *   A fully populated DynaCollectionEditView ready to be passed to `DynaCollectionApi.add()`.
    */
  def buildNewDynaCollectionDetails(
      skeleton: EntitySkeletonView,
      name: String = "Test Dynamic Collection",
      description: Option[String] = Some("A test dynamic collection")
  ): DynaCollectionEditView = {
    val dynaCollectionView = DynaCollectionView(
      details = BaseEntityApiTestHelper.buildNewEntityDetails(skeleton, name, description),
      usageIds = List.empty,
      freetextQuery = None,
      collectionScripts = List.empty,
      schemaScripts = List.empty,
      virtualisationId = None,
      virtualisationPath = None
    )

    DynaCollectionEditView(
      dynaCollection = dynaCollectionView,
      stagingId = skeleton.stagingId,
      version = None,
      targetList = List.empty,
      otherTargetLists = List.empty
    )
  }
}
