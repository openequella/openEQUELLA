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

import com.tle.admin.graphql.conversion.OtherTargetListViewConverter.fromTargetListMap
import com.tle.admin.graphql.conversion.TargetListConverter.fromTargetList
import com.tle.admin.graphql.conversion.WorkflowViewConverter.{fromWorkflow, toWorkflow}
import com.tle.common.EntityPack
import com.tle.common.workflow.Workflow
import io.github.openequella.graphql.api.views.WorkflowEditView

object WorkflowEditViewConverter {
  def toEntityPack(view: WorkflowEditView): EntityPack[Workflow] =
    EntityPackBuilder
      .forStagedEntity[Workflow](view.workflow convert toWorkflow, view.stagingId)
      .withVersion(view.version)
      .withTargetList(view.targetList)
      .withOtherTargetList(view.otherTargetLists)
      .build()

  def fromEntityPack(pack: EntityPack[Workflow]): WorkflowEditView = {
    val workflow         = pack.getEntity convert fromWorkflow
    val targetList       = pack.getTargetList convert fromTargetList
    val otherTargetLists = pack.getOtherTargetLists convert fromTargetListMap

    WorkflowEditView(
      workflow = workflow,
      stagingId = pack.getStagingID,
      version = Option(pack.getVersion),
      targetList = targetList,
      otherTargetLists = otherTargetLists
    )
  }
}
