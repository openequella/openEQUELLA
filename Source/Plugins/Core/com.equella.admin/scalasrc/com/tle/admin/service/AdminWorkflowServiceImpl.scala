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
import com.tle.admin.graphql.conversion.Converter
import com.tle.admin.graphql.conversion.WorkflowViewConverter.toWorkflow
import com.tle.admin.helper.GraphQLQueryHelper.{executeOrThrow, getEntityOrNotFound}
import com.tle.beans.entity.BaseEntityLabel
import com.tle.common.workflow.Workflow
import io.github.openequella.graphql.ClientConfiguration
import io.github.openequella.graphql.api.{ApiError, WorkflowApi}
import org.slf4j.{Logger, LoggerFactory}

import javax.inject.{Inject, Singleton}
import scala.jdk.CollectionConverters._

@Singleton
class AdminWorkflowServiceImpl @Inject() (implicit
    val cfg: ClientConfiguration
) extends AdminWorkflowService {

  private implicit val LOGGER: Logger = LoggerFactory.getLogger(classOf[AdminWorkflowServiceImpl])

  override def listAll: java.util.List[BaseEntityLabel] =
    executeOrThrow("listing workflows")(WorkflowApi.listWorkflows())
      .map(toBaseEntityLabel)
      .asJava

  override def get(id: Long): Workflow =
    getEntityOrNotFound("Workflow [by id]", id, WorkflowApi.getById) convert
      toWorkflow

  override def exportEntity(id: Long, withSecurity: Boolean): Array[Byte] = {
    val exportFn: Long => Either[List[ApiError], Array[Byte]] =
      if (withSecurity) WorkflowApi.exportWorkflowWithSecurity(_)
      else WorkflowApi.exportWorkflow(_)

    getEntityOrNotFound("Workflow [export]", id, exportFn)
  }
}
