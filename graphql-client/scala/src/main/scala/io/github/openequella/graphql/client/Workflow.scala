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

package io.github.openequella.graphql.client

import caliban.client.FieldBuilder._
import caliban.client._

object Workflow {

  /** Common details of the workflow.
    */
  def details[A](
      innerSelection: SelectionBuilder[EntityDetails, A]
  ): SelectionBuilder[Workflow, A] =
    _root_.caliban.client.SelectionBuilder.Field("details", Obj(innerSelection))

  /** Whether items using this workflow move live when moderation completes.
    */
  def moveLive: SelectionBuilder[Workflow, Boolean] =
    _root_.caliban.client.SelectionBuilder.Field("moveLive", Scalar())

  /** All steps in this workflow, returned as a flat list. Parent relationships are expressed by
    * each node's parentUuid, and sibling order by its childIndex.
    */
  def nodes[A](
      innerSelection: SelectionBuilder[WorkflowNode, A]
  ): SelectionBuilder[Workflow, List[A]] =
    _root_.caliban.client.SelectionBuilder.Field("nodes", ListOf(Obj(innerSelection)))
}
