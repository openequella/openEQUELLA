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

package com.tle.admin.graphql.conversion

import com.tle.admin.graphql.conversion.DynaCollectionViewConverter.{
  fromDynaCollection,
  toDynaCollection
}
import com.tle.admin.graphql.conversion.OtherTargetListViewConverter.fromTargetListMap
import com.tle.admin.graphql.conversion.TargetListConverter.fromTargetList
import com.tle.beans.entity.DynaCollection
import com.tle.common.EntityPack
import io.github.openequella.graphql.api.views.DynaCollectionEditView

/** Converter between a GraphQL [[DynaCollectionEditView]] and an [[EntityPack]] of a
  * [[DynaCollection]].
  */
object DynaCollectionEditViewConverter {
  def toEntityPack(view: DynaCollectionEditView): EntityPack[DynaCollection] =
    EntityPackBuilder
      .forStagedEntity[DynaCollection](view.dynaCollection convert toDynaCollection, view.stagingId)
      .withVersion(view.version)
      .withTargetList(view.targetList)
      .withOtherTargetList(view.otherTargetLists)
      .build()

  def fromEntityPack(pack: EntityPack[DynaCollection]): DynaCollectionEditView =
    DynaCollectionEditView(
      dynaCollection = pack.getEntity convert fromDynaCollection,
      stagingId = pack.getStagingID,
      version = Option(pack.getVersion),
      targetList = pack.getTargetList convert fromTargetList,
      otherTargetLists = pack.getOtherTargetLists convert fromTargetListMap
    )
}
