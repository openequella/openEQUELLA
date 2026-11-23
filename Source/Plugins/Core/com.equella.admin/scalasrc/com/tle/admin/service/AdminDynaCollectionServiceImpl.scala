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

package com.tle.admin.service

import com.tle.admin.graphql.conversion.BaseEntityReferenceViewConverter.toBaseEntityLabel
import com.tle.admin.graphql.conversion.DynaCollectionEditViewConverter.{
  fromEntityPack,
  toEntityPack
}
import com.tle.admin.graphql.conversion.DynaCollectionViewConverter.toDynaCollection
import com.tle.admin.graphql.conversion.{Converter, EntitySkeletonViewConverter}
import com.tle.admin.helper.GraphQLQueryHelper.{executeOrThrow, getEntityOrNotFound}
import com.tle.admin.rest.RestConfiguration
import com.tle.beans.entity.{BaseEntityLabel, DynaCollection}
import com.tle.common.EntityPack
import io.github.openequella.graphql.ClientConfiguration
import io.github.openequella.graphql.api.DynaCollectionApi
import io.github.openequella.graphql.api.views.DynaCollectionEditView
import org.slf4j.{Logger, LoggerFactory}

import java.util
import javax.inject.{Inject, Singleton}

@Singleton
class AdminDynaCollectionServiceImpl @Inject() (implicit
    val cfg: ClientConfiguration,
    val restCfg: RestConfiguration
) extends AdminEntityService[DynaCollection]
    with AdminDynaCollectionService {
  private implicit val LOGGER: Logger =
    LoggerFactory.getLogger(classOf[AdminDynaCollectionServiceImpl])

  override def entityDescription: String = "dynamic collection"

  override def get(id: Long): DynaCollection =
    getEntityOrNotFound(
      "Dynamic collection [by id]",
      id,
      DynaCollectionApi.getById
    ) convert toDynaCollection

  // The server's list query already returns only the dynamic collections the user can edit.
  override def listEditable(): util.List[BaseEntityLabel] =
    listAll()

  override def listAll(): util.List[BaseEntityLabel] =
    listAllFrom(DynaCollectionApi.listDynaCollections())

  override def identifyByUuid(uuid: String): Long =
    idByUuid(DynaCollectionApi.getIdByUuid)(uuid)

  override def exportEntity(id: Long, withSecurity: Boolean): Array[Byte] =
    exportWith(
      DynaCollectionApi.exportDynaCollection,
      DynaCollectionApi.exportDynaCollectionWithSecurity
    )(id, withSecurity)

  override def importEntity(zip: Array[Byte]): EntityPack[DynaCollection] =
    importWith(DynaCollectionApi.importDynaCollection)(_ convert toEntityPack)(zip)

  override def startEdit(id: Long): EntityPack[DynaCollection] =
    startEditWith(DynaCollectionApi.startEdit)(_ convert toEntityPack)(id)

  override def startCreate(): EntityPack[DynaCollection] =
    executeOrThrow("starting creation of new dynamic collection")(
      DynaCollectionApi.startCreate()
    ) convert EntitySkeletonViewConverter.toEntityPack(new DynaCollection)

  override def cancelEdit(id: Long, force: Boolean): Unit =
    cancelEditWith(DynaCollectionApi.cancelEdit, DynaCollectionApi.cancelEditForced)(id, force)

  override def stopEdit(pack: EntityPack[DynaCollection], unlock: Boolean): DynaCollection =
    stopEditWith(DynaCollectionApi.stopEdit, DynaCollectionApi.stopEditAndUnlock)(
      _ convert fromEntityPack
    )(_ convert toDynaCollection)(pack, unlock)

  override def delete(entityid: Long, checkReferences: Boolean): Unit =
    deleteWith(DynaCollectionApi.delete, DynaCollectionApi.deleteWithReferenceCheck)(
      entityid,
      checkReferences
    )

  override def add(pack: EntityPack[DynaCollection], lockAfterwards: Boolean): BaseEntityLabel = {
    val details: DynaCollectionEditView = pack convert fromEntityPack
    executeOrThrow("adding new dynamic collection")(
      if (lockAfterwards) DynaCollectionApi.addAndLock(details)
      else DynaCollectionApi.add(details)
    ) convert toBaseEntityLabel
  }

  override def clone(id: Long): BaseEntityLabel =
    cloneWith(DynaCollectionApi.clone)(id)

  override def isStartCreateSupported: Boolean = true
}
