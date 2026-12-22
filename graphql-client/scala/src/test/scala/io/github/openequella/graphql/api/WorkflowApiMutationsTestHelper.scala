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

object WorkflowApiMutationsTestHelper {

  /** Checks if a workflow is locked for editing by attempting to start an edit session with a
    * different user. A workflow is considered locked for editing if another user cannot start an
    * edit session on it. If the current user created the lock, then they can still start an edit
    * session, so we need to test with a different user.
    */
  def isWorkflowLockedForEditing(workflowId: Long)(implicit cfg: ClientConfiguration): Boolean =
    BaseEntityApiTestHelper.isEntityLockedForEditing(
      workflowId,
      (id, c) => WorkflowApi.startEdit(id)(c),
      (id, c) => WorkflowApi.cancelEditForced(id)(c)
    )

  /** Extracts the default locale name text from a WorkflowView.
    *
    * @param workflow
    *   The workflow view to extract the name from.
    * @return
    *   The name text if present, or None if the name bundle or strings are missing.
    */
  def getWorkflowName(workflow: WorkflowView): Option[String] =
    BaseEntityApiTestHelper.getEntityName(workflow.details)

  /** Builds a WorkflowEditView for a new workflow using the skeleton from startCreate.
    *
    * The workflow has no nodes, which is the simplest valid shape and avoids having to supply task
    * moderators.
    *
    * @param skeleton
    *   The skeleton returned from `WorkflowApi.startCreate()`.
    * @param name
    *   The name to use for the workflow. Defaults to "Test Workflow".
    * @param description
    *   Optional description for the workflow. Defaults to "A test workflow".
    * @return
    *   A fully populated WorkflowEditView ready to be passed to `WorkflowApi.add()`.
    */
  def buildNewWorkflowDetails(
      skeleton: EntitySkeletonView,
      name: String = "Test Workflow",
      description: Option[String] = Some("A test workflow")
  ): WorkflowEditView = {
    val workflowView = WorkflowView(
      details = BaseEntityApiTestHelper.buildNewEntityDetails(skeleton, name, description),
      moveLive = false,
      nodes = List.empty
    )

    WorkflowEditView(
      workflow = workflowView,
      stagingId = skeleton.stagingId,
      version = None,
      targetList = List.empty,
      otherTargetLists = List.empty
    )
  }
}
