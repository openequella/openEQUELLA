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
import com.tle.admin.graphql.conversion.WorkflowEditViewConverter.{fromEntityPack, toEntityPack}
import com.tle.admin.graphql.conversion.WorkflowViewConverter.toWorkflow
import com.tle.admin.graphql.conversion.{Converter, EntitySkeletonViewConverter}
import com.tle.admin.helper.GraphQLQueryHelper.{executeOrThrow, getEntityOrNotFound}
import com.tle.admin.rest.RestConfiguration
import com.tle.beans.entity.BaseEntityLabel
import com.tle.common.EntityPack
import com.tle.common.workflow.Workflow
import io.github.openequella.graphql.ClientConfiguration
import io.github.openequella.graphql.api.WorkflowApi
import io.github.openequella.graphql.api.views.WorkflowEditView
import org.slf4j.{Logger, LoggerFactory}

import java.util
import javax.inject.{Inject, Singleton}

@Singleton
class AdminWorkflowServiceImpl @Inject() (implicit
    val cfg: ClientConfiguration,
    val restCfg: RestConfiguration
) extends AdminEntityService[Workflow]
    with AdminWorkflowService {

  private implicit val LOGGER: Logger = LoggerFactory.getLogger(classOf[AdminWorkflowServiceImpl])

  override def entityDescription: String = "workflow"

  override def get(id: Long): Workflow =
    getEntityOrNotFound("Workflow [by id]", id, WorkflowApi.getById) convert toWorkflow

  override def listEditable(): util.List[BaseEntityLabel] =
    listAll()

  override def listAll(): util.List[BaseEntityLabel] =
    listAllFrom(WorkflowApi.listWorkflows())

  override def identifyByUuid(uuid: String): Long =
    idByUuid(WorkflowApi.getIdByUuid)(uuid)

  override def exportEntity(id: Long, withSecurity: Boolean): Array[Byte] =
    exportWith(WorkflowApi.exportWorkflow, WorkflowApi.exportWorkflowWithSecurity)(
      id,
      withSecurity
    )

  override def importEntity(zip: Array[Byte]): EntityPack[Workflow] =
    importWith(WorkflowApi.importWorkflow)(_ convert toEntityPack)(zip)

  override def startEdit(id: Long): EntityPack[Workflow] =
    startEditWith(WorkflowApi.startEdit)(_ convert toEntityPack)(id)

  override def startCreate(): EntityPack[Workflow] =
    executeOrThrow("starting creation of new workflow")(
      WorkflowApi.startCreate()
    ) convert EntitySkeletonViewConverter.toEntityPack(new Workflow)

  override def cancelEdit(id: Long, force: Boolean): Unit =
    cancelEditWith(WorkflowApi.cancelEdit, WorkflowApi.cancelEditForced)(id, force)

  override def stopEdit(pack: EntityPack[Workflow], unlock: Boolean): Workflow =
    stopEditWith(WorkflowApi.stopEdit, WorkflowApi.stopEditAndUnlock)(
      _ convert fromEntityPack
    )(_ convert toWorkflow)(pack, unlock)

  override def delete(entityid: Long, checkReferences: Boolean): Unit =
    deleteWith(WorkflowApi.delete, WorkflowApi.deleteWithReferenceCheck)(
      entityid,
      checkReferences
    )

  override def add(pack: EntityPack[Workflow], lockAfterwards: Boolean): BaseEntityLabel = {
    val details: WorkflowEditView = pack convert fromEntityPack

    executeOrThrow("adding new workflow")(
      if (lockAfterwards) WorkflowApi.addAndLock(details)
      else WorkflowApi.add(details)
    ) convert toBaseEntityLabel
  }

  override def clone(id: Long): BaseEntityLabel =
    cloneWith(WorkflowApi.clone)(id)

  override def isStartCreateSupported: Boolean = true
}
