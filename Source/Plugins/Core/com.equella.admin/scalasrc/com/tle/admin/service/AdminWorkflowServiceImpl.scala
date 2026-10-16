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

import com.tle.admin.graphql.conversion.Converter
import com.tle.admin.graphql.conversion.WorkflowEditViewConverter.toEntityPack
import com.tle.admin.graphql.conversion.WorkflowViewConverter.toWorkflow
import com.tle.admin.helper.GraphQLQueryHelper.getEntityOrNotFound
import com.tle.admin.rest.RestConfiguration
import com.tle.beans.entity.BaseEntityLabel
import com.tle.common.EntityPack
import com.tle.common.workflow.Workflow
import io.github.openequella.graphql.ClientConfiguration
import io.github.openequella.graphql.api.WorkflowApi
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

  override def listAll(): util.List[BaseEntityLabel] =
    listAllFrom(WorkflowApi.listWorkflows())

  override def get(id: Long): Workflow =
    getEntityOrNotFound("Workflow [by id]", id, WorkflowApi.getById) convert toWorkflow

  override def exportEntity(id: Long, withSecurity: Boolean): Array[Byte] =
    exportWith(WorkflowApi.exportWorkflow, WorkflowApi.exportWorkflowWithSecurity)(
      id,
      withSecurity
    )

  override def importEntity(zip: Array[Byte]): EntityPack[Workflow] =
    importWith(WorkflowApi.importWorkflow)(_ convert toEntityPack)(zip)
}
