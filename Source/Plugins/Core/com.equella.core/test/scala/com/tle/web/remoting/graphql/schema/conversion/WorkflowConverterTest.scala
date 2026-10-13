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

package com.tle.web.remoting.graphql.schema.conversion

import com.tle.common.workflow.node.{
  DecisionNode,
  ParallelNode,
  ScriptNode,
  SerialNode,
  WorkflowItem,
  WorkflowNode => WorkflowNodeEntity
}
import com.tle.beans.entity.{LanguageBundle => LanguageBundleEntity}
import com.tle.common.workflow.{Workflow => WorkflowEntity}
import com.tle.web.remoting.graphql.schema.types._
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.Matcher
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks._

import scala.jdk.CollectionConverters._
import scala.reflect.ClassTag

/** Tests conversion between the GraphQL workflow model and the workflow entity model, including
  * node type mapping and restoration of parent references from UUIDs.
  */
class WorkflowConverterTest
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with BaseEntityMatchers {
  import WorkflowTestFixtures._

  describe("WorkflowConverter.toWorkflow") {

    it("maps workflow fields") {
      Given("a workflow with all workflow-level fields populated")
      val from = workflow(
        List(rootNode),
        moveLive = true
      )

      When("it is converted to a workflow entity")
      val result = WorkflowConverter.toWorkflow(from)

      Then("the Base Entity fields are mapped")
      result should matchBaseEntityDetails(entityDetails)

      And("the workflow-specific fields are mapped")
      result.isMovelive shouldBe from.moveLive

      And("the workflow nodes are mapped")
      result.getNodes should have size 1
    }

    it("maps each node type to its corresponding entity type") {
      Given("a workflow containing every node type")
      val from = workflow(
        List(
          rootNode,
          parallelNode,
          taskNode(parentUuid = Some(rootNodeUuid)),
          scriptNode(parentUuid = Some(rootNodeUuid)),
          decisionNode(parentUuid = Some(rootNodeUuid))
        )
      )

      When("it is converted to a workflow entity")
      val result = WorkflowConverter.toWorkflow(from)

      Then("each node uses the corresponding entity type")
      getNode(result, rootNodeUuid) shouldBe a[SerialNode]
      getNode(result, "parallel") shouldBe a[ParallelNode]
      getNode(result, taskNodeUuid) shouldBe a[WorkflowItem]
      getNode(result, scriptNodeUuid) shouldBe a[ScriptNode]
      getNode(result, decisionNodeUuid) shouldBe a[DecisionNode]
    }

    it("maps fields common to all node types") {
      Given("a node with all common fields populated")
      val expected = node(
        uuid = rootNodeUuid,
        nodeType = WorkflowNodeType.SERIAL,
        id = 42L,
        childIndex = 2,
        name = Some(nameBundle),
        rejectPoint = true
      )
      val from = workflow(List(expected))

      When("it is converted to a workflow entity")
      val actual = getNode(WorkflowConverter.toWorkflow(from), expected.uuid)

      Then("the common node fields are mapped")
      actual.getId shouldBe expected.id
      actual.getUuid shouldBe expected.uuid
      actual.getChildIndex shouldBe expected.childIndex
      actual.isRejectPoint shouldBe expected.rejectPoint
      actual.getName should matchLanguageBundle(expected.name.get)
    }

    it("restores parent references from parent UUIDs") {
      Given("a workflow with child node referencing its parent by UUID")
      val childNodeUuid = "child"
      val from          = workflow(
        List(
          rootNode,
          taskNode(
            uuid = childNodeUuid,
            parentUuid = Some(rootNodeUuid)
          )
        )
      )

      When("it is converted to a workflow entity")
      val result = WorkflowConverter.toWorkflow(from)

      Then("the child references the converted parent instance")
      getNode(result, childNodeUuid).getParent should be theSameInstanceAs getNode(
        result,
        rootNodeUuid
      )

      And("the root has no parent")
      getNode(result, rootNodeUuid).getParent shouldBe null
    }

    it("fails when a parent UUID does not exist") {
      Given("a workflow containing a dangling parent UUID")
      val nodeUuid = "does-not-exist"
      val from     = workflow(
        List(
          rootNode,
          taskNode(
            uuid = "orphan",
            parentUuid = Some(nodeUuid)
          )
        )
      )

      When("it is converted to a workflow entity")
      val error =
        the[IllegalArgumentException] thrownBy WorkflowConverter.toWorkflow(from)

      Then("the error identifies both the node and its missing parent")
      error.getMessage should include(nodeUuid)
      error.getMessage should include("orphan")
    }

    it("fails when a node is missing its type-specific details") {
      Given("node types which require type-specific details")
      val nodeTypes = Table(
        "nodeType",
        WorkflowNodeType.TASK,
        WorkflowNodeType.SCRIPT,
        WorkflowNodeType.DECISION
      )
      val nodeUuid = "incomplete-uuid"

      forAll(nodeTypes) { nodeType =>
        val from = workflow(List(node(uuid = nodeUuid, nodeType = nodeType)))

        When(s"a $nodeType node without its details is converted")
        val error =
          the[IllegalArgumentException] thrownBy WorkflowConverter.toWorkflow(from)

        Then("the error identifies the node and its type")
        error.getMessage should include(nodeUuid)
        error.getMessage should include(nodeType.toString)
      }
    }

    it("maps task fields") {
      Given("a workflow containing a fully populated task")
      val from = workflow(List(taskNode()))

      When("it is converted to a workflow entity")
      val result = WorkflowConverter.toWorkflow(from)

      Then("the task fields are mapped")
      getNodeAs[WorkflowItem](result, taskNodeUuid) should matchTask(taskDetails)
    }

    it("maps script fields") {
      Given("a workflow containing a fully populated script node")
      val from = workflow(List(scriptNode()))

      When("it is converted to a workflow entity")
      val result = WorkflowConverter.toWorkflow(from)

      Then("the script fields are mapped")
      getNodeAs[ScriptNode](result, scriptNodeUuid) should matchScript(scriptDetails)
    }

    it("maps decision fields") {
      Given("a workflow containing a fully populated decision node")
      val from = workflow(List(decisionNode()))

      When("it is converted to a workflow entity")
      val result = WorkflowConverter.toWorkflow(from)

      Then("the decision fields are mapped")
      getNodeAs[DecisionNode](result, decisionNodeUuid) should matchDecision(decisionDetails)
    }
  }

  // Finds the workflow node with the given UUID, failing the test if no such node exists.
  private def getNode(workflow: WorkflowEntity, uuid: String): WorkflowNodeEntity =
    workflow.getNodes.asScala
      .find(_.getUuid == uuid)
      .getOrElse(fail(s"No node with UUID '$uuid' was found in the workflow entity."))

  // As [[getNode]], but also asserts the entity type of the node so that type-specific fields can
  // be checked.
  private def getNodeAs[T <: WorkflowNodeEntity: ClassTag](
      workflow: WorkflowEntity,
      uuid: String
  ): T =
    getNode(workflow, uuid) match {
      case node: T => node
      case other   =>
        fail(
          s"Expected node '$uuid' to be ${implicitly[ClassTag[T]].runtimeClass.getSimpleName}, " +
            s"but got ${other.getClass.getSimpleName}"
        )
    }

  private def matchTask(expected: WorkflowTask): Matcher[WorkflowItem] =
    fieldsMatcher[WorkflowItem]("Task") { actual =>
      List(
        unorderedMismatch("users", actual.getUsers, expected.users),
        unorderedMismatch("groups", actual.getGroups, expected.groups),
        unorderedMismatch("roles", actual.getRoles, expected.roles),
        unorderedMismatch("autoAssigns", actual.getAutoAssigns, expected.autoAssigns),
        mismatch("unanimousAcceptance", actual.isUnanimousacceptance, expected.unanimousAcceptance),
        mismatch("escalate", actual.isEscalate, expected.escalate),
        mismatch("escalationDays", actual.getEscalationdays, expected.escalationDays),
        mismatch("allowEditing", actual.isAllowEditing, expected.allowEditing),
        mismatch("moveLive", WorkflowMoveLive(actual.getMovelive), expected.moveLive),
        mismatch("priority", actual.getPriority, expected.priority),
        mismatch("autoAction", WorkflowAutoAction(actual.getAutoAction), expected.autoAction),
        mismatch("actionDays", actual.getActionDays, expected.actionDays),
        nullableMismatch("autoAssignNode", actual.getAutoAssignNode, expected.autoAssignNode),
        nullableMismatch(
          "autoAssignSchemaUuid",
          actual.getAutoAssignSchemaUuid,
          expected.autoAssignSchemaUuid
        ),
        nullableMismatch("userPath", actual.getUserPath, expected.userPath),
        nullableMismatch("userSchemaUuid", actual.getUserSchemaUuid, expected.userSchemaUuid),
        nullableMismatch("dueDatePath", actual.getDueDatePath, expected.dueDatePath),
        nullableMismatch(
          "dueDateSchemaUuid",
          actual.getDueDateSchemaUuid,
          expected.dueDateSchemaUuid
        )
      ).flatten ++ descriptionMismatches(actual.getDescription, expected.description)
    }

  private def matchScript(expected: WorkflowScript): Matcher[ScriptNode] =
    fieldsMatcher[ScriptNode]("Script node") { actual =>
      List(
        nullableMismatch("script", actual.getScript, expected.script),
        mismatch("moveLive", WorkflowMoveLive(actual.getMovelive), expected.moveLive),
        mismatch("proceedNext", actual.isProceedNext, expected.proceedNext),
        mismatch("notifyOnCompletion", actual.isNotifyOnCompletion, expected.notifyOnCompletion),
        unorderedMismatch(
          "usersNotifyOnCompletion",
          actual.getUsersNotifyOnCompletion,
          expected.usersNotifyOnCompletion
        ),
        unorderedMismatch(
          "groupsNotifyOnCompletion",
          actual.getGroupsNotifyOnCompletion,
          expected.groupsNotifyOnCompletion
        ),
        unorderedMismatch(
          "usersNotifyOnError",
          actual.getUsersNotifyOnError,
          expected.usersNotifyOnError
        ),
        unorderedMismatch(
          "groupsNotifyOnError",
          actual.getGroupsNotifyOnError,
          expected.groupsNotifyOnError
        )
      ).flatten ++ descriptionMismatches(actual.getDescription, expected.description)
    }

  private def matchDecision(expected: WorkflowDecision): Matcher[DecisionNode] =
    fieldsMatcher[DecisionNode]("Decision node") { actual =>
      List(
        nullableMismatch("script", actual.getScript, expected.script),
        nullableMismatch("collectionUuid", actual.getCollectionUuid, expected.collectionUuid)
      ).flatten
    }

  private def descriptionMismatches(
      actual: LanguageBundleEntity,
      expected: Option[LanguageBundle]
  ): List[String] =
    expected.toList.flatMap(b =>
      mismatchWithFieldPrefix("description", languageBundleMismatches(actual, b))
    )

  // As `mismatch`, but ignores order while still counting duplicates, as `theSameElementsAs` does.
  private def unorderedMismatch(
      field: String,
      actual: java.util.Collection[String],
      expected: List[String]
  ): Option[String] =
    mismatch(field, actual.asScala.toList.sorted, expected.sorted)

  // As `mismatch`, but treats a null actual value as `None`, for nullable Java getters.
  private def nullableMismatch[A](field: String, actual: A, expected: Option[A]): Option[String] =
    mismatch(field, Option(actual), expected)
}
