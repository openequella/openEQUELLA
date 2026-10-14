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

import com.tle.beans.entity.BaseEntityLabel
import com.tle.common.workflow.Workflow

/** Service class for admin operations on workflows via the GraphQL library.
  */
trait AdminWorkflowService {

  /** Get labels for all workflows.
    */
  def listAll: java.util.List[BaseEntityLabel]

  /** Get a workflow by its ID.
    *
    * @param id
    *   the ID of the workflow.
    * @return
    *   the workflow, including all of its nodes.
    * @throws com.tle.common.beans.exception.NotFoundException
    *   if no workflow has the given ID.
    */
  def get(id: Long): Workflow

  /** Export a workflow as a zip file, which can be imported into another institution.
    *
    * @param id
    *   the ID of the workflow.
    * @param withSecurity
    *   whether to include the security ACLs of the workflow in the export.
    * @return
    *   the contents of the zip file.
    * @throws com.tle.common.beans.exception.NotFoundException
    *   if no workflow has the given ID.
    */
  def exportEntity(id: Long, withSecurity: Boolean): Array[Byte]
}
