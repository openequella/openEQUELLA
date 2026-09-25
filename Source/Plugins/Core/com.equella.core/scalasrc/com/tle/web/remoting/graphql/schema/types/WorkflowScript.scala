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

package com.tle.web.remoting.graphql.schema.types

import caliban.schema.Annotations.GQLDescription
import com.tle.common.workflow.node.ScriptNode

/** Script-specific detail for a [[ScriptNode]].
  *
  * The entity also contains a legacy `notifyOnError` column. It has no accessors and is not read
  * directly; [[ScriptNode.isNotifyNoErrorSpecified]] derives the equivalent state from the
  * notify-on-error user and group sets. The legacy column is therefore intentionally not exposed
  * through GraphQL.
  *
  * @see
  *   [[com.tle.common.workflow.node.ScriptNode]]
  */
@GQLDescription("Script-specific detail for a workflow node.")
final case class WorkflowScript(
    @GQLDescription("Language bundle containing the description of this step.")
    description: Option[LanguageBundle],

    @GQLDescription("The script executed when the item reaches this step.")
    script: Option[String],

    @GQLDescription("Whether, and at what point, this step moves the item live.")
    moveLive: WorkflowMoveLive,

    @GQLDescription("Whether the item proceeds to the next step after the script completes.")
    proceedNext: Boolean,

    @GQLDescription("Whether to notify the nominated users and groups when the script completes.")
    notifyOnCompletion: Boolean,

    @GQLDescription("IDs of users notified when the script completes.")
    usersNotifyOnCompletion: List[String],

    @GQLDescription("IDs of groups notified when the script completes.")
    groupsNotifyOnCompletion: List[String],

    @GQLDescription("IDs of users notified when the script fails.")
    usersNotifyOnError: List[String],

    @GQLDescription("IDs of groups notified when the script fails.")
    groupsNotifyOnError: List[String]
)

object WorkflowScript {
  def apply(node: ScriptNode): WorkflowScript =
    WorkflowScript(
      description = Option(node.getDescription).map(LanguageBundle.apply),
      script = Option(node.getScript),
      moveLive = WorkflowMoveLive(node.getMovelive),
      proceedNext = node.isProceedNext,
      notifyOnCompletion = node.isNotifyOnCompletion,
      usersNotifyOnCompletion = convertJavaList(node.getUsersNotifyOnCompletion)(identity),
      groupsNotifyOnCompletion = convertJavaList(node.getGroupsNotifyOnCompletion)(identity),
      usersNotifyOnError = convertJavaList(node.getUsersNotifyOnError)(identity),
      groupsNotifyOnError = convertJavaList(node.getGroupsNotifyOnError)(identity)
    )
}
