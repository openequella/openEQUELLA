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

package com.tle.web.remoting.graphql.schema

import caliban.schema.ArgBuilder
import caliban.schema.Schema
import com.tle.web.remoting.graphql.schema.types._

/** Explicit semi-auto caliban typeclass instances for the [[Workflow]] input/output type tree.
  *
  * Adding `stopEdit` makes [[Workflow]] an input type, and with full-auto derivation its node tree
  * inlined into `WorkflowSchema.getApi` exceeds the JVM's 64 KB per-method bytecode limit. This
  * object is the same fix as [[CollectionGraphQLInstances]] - read its Scaladoc before editing, in
  * particular the requirement that instances are declared leaf-first.
  *
  * Importing `WorkflowGraphQLInstances._` into [[WorkflowSchema]] gives these instances priority
  * over the `auto._` wildcard imports for the covered types. An IDE's optimise imports will remove
  * it as unused, which brings the bytecode size error back.
  */
object WorkflowGraphQLInstances extends BaseEntityGraphQLInstances {

  // Enumerations

  implicit lazy val workflowNodeTypeArgBuilder: ArgBuilder[WorkflowNodeType] = ArgBuilder.gen
  implicit lazy val workflowNodeTypeSchema: Schema[Any, WorkflowNodeType]    = Schema.gen

  implicit lazy val workflowMoveLiveArgBuilder: ArgBuilder[WorkflowMoveLive] = ArgBuilder.gen
  implicit lazy val workflowMoveLiveSchema: Schema[Any, WorkflowMoveLive]    = Schema.gen

  implicit lazy val workflowAutoActionArgBuilder: ArgBuilder[WorkflowAutoAction] = ArgBuilder.gen
  implicit lazy val workflowAutoActionSchema: Schema[Any, WorkflowAutoAction]    = Schema.gen

  // Node type specific details

  implicit lazy val workflowTaskArgBuilder: ArgBuilder[WorkflowTask] = ArgBuilder.gen
  implicit lazy val workflowTaskSchema: Schema[Any, WorkflowTask]    = Schema.gen

  implicit lazy val workflowScriptArgBuilder: ArgBuilder[WorkflowScript] = ArgBuilder.gen
  implicit lazy val workflowScriptSchema: Schema[Any, WorkflowScript]    = Schema.gen

  implicit lazy val workflowDecisionArgBuilder: ArgBuilder[WorkflowDecision] = ArgBuilder.gen
  implicit lazy val workflowDecisionSchema: Schema[Any, WorkflowDecision]    = Schema.gen

  // Top-level workflow types

  implicit lazy val workflowNodeArgBuilder: ArgBuilder[WorkflowNode] = ArgBuilder.gen
  implicit lazy val workflowNodeSchema: Schema[Any, WorkflowNode]    = Schema.gen

  implicit lazy val workflowArgBuilder: ArgBuilder[Workflow] = ArgBuilder.gen
  implicit lazy val workflowSchema: Schema[Any, Workflow]    = Schema.gen

  implicit lazy val editableEntityWorkflowArgBuilder: ArgBuilder[EditableEntity[Workflow]] =
    ArgBuilder.gen
  implicit lazy val editableEntityWorkflowSchema: Schema[Any, EditableEntity[Workflow]] =
    Schema.gen
}
