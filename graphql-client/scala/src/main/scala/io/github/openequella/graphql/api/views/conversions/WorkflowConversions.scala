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

package io.github.openequella.graphql.api.views.conversions

import io.github.openequella.graphql.api.views.{
  WorkflowDecisionView,
  WorkflowEditView,
  WorkflowNodeView,
  WorkflowScriptView,
  WorkflowTaskView,
  WorkflowView
}
import io.github.openequella.graphql.client.{
  EditableEntityWorkflowInput,
  WorkflowDecisionInput,
  WorkflowInput,
  WorkflowNodeInput,
  WorkflowScriptInput,
  WorkflowTaskInput
}
import io.scalaland.chimney.Transformer
import io.scalaland.chimney.dsl._

/** Provides Chimney transformers and conversion functions for workflow types.
  *
  * This object contains:
  *   - Implicit transformers for workflow specific types
  *   - Explicit conversion functions for use in the WorkflowApi
  */
object WorkflowConversions {
  import CommonConversions._

  /** Transformer for WorkflowTaskView to WorkflowTaskInput. */
  implicit val workflowTaskViewToInput: Transformer[WorkflowTaskView, WorkflowTaskInput] =
    Transformer.derive[WorkflowTaskView, WorkflowTaskInput]

  /** Transformer for WorkflowScriptView to WorkflowScriptInput. */
  implicit val workflowScriptViewToInput: Transformer[WorkflowScriptView, WorkflowScriptInput] =
    Transformer.derive[WorkflowScriptView, WorkflowScriptInput]

  /** Transformer for WorkflowDecisionView to WorkflowDecisionInput. */
  implicit val workflowDecisionViewToInput
      : Transformer[WorkflowDecisionView, WorkflowDecisionInput] =
    Transformer.derive[WorkflowDecisionView, WorkflowDecisionInput]

  /** Transformer for WorkflowNodeView to WorkflowNodeInput. */
  implicit val workflowNodeViewToInput: Transformer[WorkflowNodeView, WorkflowNodeInput] =
    Transformer.derive[WorkflowNodeView, WorkflowNodeInput]

  /** Transformer for WorkflowView to WorkflowInput. */
  implicit val workflowViewToInput: Transformer[WorkflowView, WorkflowInput] =
    Transformer.derive[WorkflowView, WorkflowInput]

  /** Transformer for WorkflowEditView to EditableEntityWorkflowInput. */
  implicit val workflowEditViewToInput: Transformer[WorkflowEditView, EditableEntityWorkflowInput] =
    Transformer
      .define[WorkflowEditView, EditableEntityWorkflowInput]
      .withFieldRenamed(_.workflow, _.entity)
      .buildTransformer

  /** Converts a WorkflowEditView to an EditableEntityWorkflowInput.
    *
    * This function provides an explicit conversion for use in the WorkflowApi, encapsulating the
    * transformation logic and keeping the API code clean.
    *
    * @param view
    *   The WorkflowEditView to convert.
    * @return
    *   The corresponding EditableEntityWorkflowInput.
    */
  def toInput(view: WorkflowEditView): EditableEntityWorkflowInput =
    view.transformInto[EditableEntityWorkflowInput]
}
