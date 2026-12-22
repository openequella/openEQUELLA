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

package com.tle.web.remoting.graphql.provider

import com.tle.common.workflow.{Workflow => WorkflowEntity}
import com.tle.core.filesystem.staging.service.StagingService
import com.tle.core.guice.Bind
import com.tle.core.security.impl.SecureEntity
import com.tle.core.workflow.service.WorkflowService
import com.tle.web.remoting.graphql.schema.conversion.WorkflowConverter
import com.tle.web.remoting.graphql.schema.types.Workflow

import javax.inject.{Inject, Singleton}

/** The provider for workflows in the GraphQL API. The operations common to all base entities are
  * inherited from [[AbstractBaseEntityProvider]], and resolve their `*_VIRTUAL_BASE` privileges
  * against the `@SecureEntity` of this class.
  *
  * Saving a workflow ignores any task access control lists submitted with it, and regenerates them
  * from each task's moderators - see `WorkflowServiceImpl.saveTargetLists`.
  *
  * @param workflowService
  *   the workflow service used to interact with workflows.
  * @param stagingService
  *   used by the creation operations to stage a new workflow.
  */
@Bind
@Singleton
@SecureEntity(WorkflowService.ENTITY_TYPE)
class WorkflowProvider @Inject() (
    workflowService: WorkflowService,
    stagingService: StagingService
) extends AbstractBaseEntityProvider[WorkflowEntity, Workflow](
      entityName = "Workflow",
      service = workflowService,
      stagingService = stagingService,
      toGraphQL = Workflow.apply,
      fromGraphQL = WorkflowConverter.toWorkflow
    )
