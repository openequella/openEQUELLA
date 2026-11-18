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

import com.tle.beans.entity.{LanguageBundle => LanguageBundleEntity}
import com.tle.common.workflow.Workflow
import com.tle.common.workflow.node.{
  DecisionNode,
  ParallelNode,
  ScriptNode,
  SerialNode,
  WorkflowItem,
  WorkflowNode
}
import io.github.openequella.graphql.api.views.{
  LanguageBundleView,
  WorkflowDecisionView,
  WorkflowNodeView,
  WorkflowScriptView,
  WorkflowTaskView,
  WorkflowView
}
import io.github.openequella.graphql.client.WorkflowNodeType
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.Matcher
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks._

import scala.jdk.CollectionConverters._
import scala.reflect.ClassTag

/** Tests conversion between the GraphQL workflow view and the workflow entity model, in both
  * directions, including node type mapping, parent references by UUID, and the tree the entity
  * rebuilds from them. The view to entity direction mirrors the server's `WorkflowConverterTest`.
  */
class WorkflowViewConverterSpec
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with BaseEntityViewMatchers {
  import WorkflowViewTestFixtures._

  describe("WorkflowViewConverter.toWorkflow") {

    it("maps workflow fields") {
      Given("a workflow with all workflow-level fields populated")
      val from = workflow(
        List(rootNode),
        moveLive = true
      )

      When("it is converted to a workflow entity")
      val result = WorkflowViewConverter.toWorkflow(from)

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
      val result = WorkflowViewConverter.toWorkflow(from)

      Then("each node uses the corresponding entity type")
      getNode(result, rootNodeUuid) shouldBe a[SerialNode]
      getNode(result, parallelNodeUuid) shouldBe a[ParallelNode]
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
      val actual = getNode(WorkflowViewConverter.toWorkflow(from), expected.uuid)

      Then("the common node fields are mapped")
      actual should matchNode(expected)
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
      val result = WorkflowViewConverter.toWorkflow(from)

      Then("the child references the converted parent instance")
      getNode(result, childNodeUuid).getParent should be theSameInstanceAs getNode(
        result,
        rootNodeUuid
      )

      And("the root has no parent")
      getNode(result, rootNodeUuid).getParent shouldBe null
    }

    it("rebuilds the tree with siblings in child index order") {
      Given("a workflow whose nodes are listed out of tree order")
      // The tree these nodes describe, with each node's child index:
      //
      //   root (SERIAL)
      //   ├── [0] task-1
      //   ├── [1] parallel (PARALLEL)
      //   │   ├── [0] task-2a
      //   │   └── [1] task-2b
      //   └── [2] task-3
      //
      // They are deliberately listed in neither tree nor index order, with the root in the middle,
      // so the order can only come from each node's parent and child index.
      val task1Uuid  = "task-1"
      val task2aUuid = "task-2a"
      val task2bUuid = "task-2b"
      val task3Uuid  = "task-3"
      val from       = workflow(
        List(
          taskNode(uuid = task3Uuid, parentUuid = Some(rootNodeUuid), childIndex = 2),
          parallelNode.copy(childIndex = 1),
          taskNode(uuid = task2bUuid, parentUuid = Some(parallelNodeUuid), childIndex = 1),
          taskNode(uuid = task2aUuid, parentUuid = Some(parallelNodeUuid), childIndex = 0),
          rootNode,
          taskNode(uuid = task1Uuid, parentUuid = Some(rootNodeUuid), childIndex = 0)
        )
      )

      When("it is converted to a workflow entity")
      val result = WorkflowViewConverter.toWorkflow(from)

      Then("the root is the node without a parent")
      val root = result.getRoot
      root.getUuid shouldBe rootNodeUuid

      And("each node's children are in child index order")
      childUuids(root) shouldBe List(task1Uuid, parallelNodeUuid, task3Uuid)
      childUuids(getNode(result, parallelNodeUuid)) shouldBe List(task2aUuid, task2bUuid)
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
        the[IllegalArgumentException] thrownBy WorkflowViewConverter.toWorkflow(from)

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
          the[IllegalArgumentException] thrownBy WorkflowViewConverter.toWorkflow(from)

        Then("the error identifies the node and its type")
        error.getMessage should include(nodeUuid)
        error.getMessage should include(nodeType.toString)
      }
    }

    it("maps task fields") {
      Given("a workflow containing a fully populated task")
      val from = workflow(List(taskNode()))

      When("it is converted to a workflow entity")
      val result = WorkflowViewConverter.toWorkflow(from)

      Then("the task fields are mapped")
      getNodeAs[WorkflowItem](result, taskNodeUuid) should matchTask(taskDetails)
    }

    it("maps script fields") {
      Given("a workflow containing a fully populated script node")
      val from = workflow(List(scriptNode()))

      When("it is converted to a workflow entity")
      val result = WorkflowViewConverter.toWorkflow(from)

      Then("the script fields are mapped")
      getNodeAs[ScriptNode](result, scriptNodeUuid) should matchScript(scriptDetails)
    }

    it("maps decision fields") {
      Given("a workflow containing a fully populated decision node")
      val from = workflow(List(decisionNode()))

      When("it is converted to a workflow entity")
      val result = WorkflowViewConverter.toWorkflow(from)

      Then("the decision fields are mapped")
      getNodeAs[DecisionNode](result, decisionNodeUuid) should matchDecision(decisionDetails)
    }
  }

  describe("WorkflowViewConverter.fromWorkflow") {

    it("maps workflow fields") {
      Given("a workflow with all workflow-level fields populated")
      val from = WorkflowViewConverter.toWorkflow(workflow(List(rootNode), moveLive = true))

      When("it is converted to a workflow view")
      val result = WorkflowViewConverter.fromWorkflow(from)

      Then("the Base Entity fields are mapped")
      from should matchBaseEntityDetails(result.details)

      And("the workflow-specific fields are mapped")
      result.moveLive shouldBe from.isMovelive

      And("the workflow nodes are mapped")
      result.nodes should have size 1
    }

    it("maps each entity type to its corresponding node type") {
      Given("a workflow containing every node type")
      val from = WorkflowViewConverter.toWorkflow(
        workflow(
          List(
            rootNode,
            parallelNode,
            taskNode(parentUuid = Some(rootNodeUuid)),
            scriptNode(parentUuid = Some(rootNodeUuid)),
            decisionNode(parentUuid = Some(rootNodeUuid))
          )
        )
      )

      When("it is converted to a workflow view")
      val result = WorkflowViewConverter.fromWorkflow(from)

      Then("each node has the corresponding node type")
      getViewNode(result, rootNodeUuid).nodeType shouldBe WorkflowNodeType.SERIAL
      getViewNode(result, parallelNodeUuid).nodeType shouldBe WorkflowNodeType.PARALLEL
      getViewNode(result, taskNodeUuid).nodeType shouldBe WorkflowNodeType.TASK
      getViewNode(result, scriptNodeUuid).nodeType shouldBe WorkflowNodeType.SCRIPT
      getViewNode(result, decisionNodeUuid).nodeType shouldBe WorkflowNodeType.DECISION
    }

    it("maps fields common to all node types") {
      Given("a node with all common fields populated")
      val from = WorkflowViewConverter.toWorkflow(
        workflow(
          List(
            node(
              uuid = rootNodeUuid,
              nodeType = WorkflowNodeType.SERIAL,
              id = 42L,
              childIndex = 2,
              name = Some(nameBundle),
              rejectPoint = true
            )
          )
        )
      )
      val expected = getNode(from, rootNodeUuid)

      When("it is converted to a workflow view")
      val actual = getViewNode(WorkflowViewConverter.fromWorkflow(from), rootNodeUuid)

      Then("the common node fields are mapped")
      expected should matchNode(actual)
    }

    it("references each node's parent by UUID") {
      Given("a workflow with a child node of the root")
      val childNodeUuid = "child"
      val from          = WorkflowViewConverter.toWorkflow(
        workflow(List(rootNode, taskNode(uuid = childNodeUuid, parentUuid = Some(rootNodeUuid))))
      )

      When("it is converted to a workflow view")
      val result = WorkflowViewConverter.fromWorkflow(from)

      Then("the child references its parent by UUID")
      getViewNode(result, childNodeUuid).parentUuid shouldBe Some(rootNodeUuid)

      And("the root has no parent")
      getViewNode(result, rootNodeUuid).parentUuid shouldBe None
    }

    it("lists no nodes for a workflow which has none yet") {
      Given("a new workflow, whose nodes are null until its tree is first saved")
      val from = new Workflow()

      When("it is converted to a workflow view")
      val result = WorkflowViewConverter.fromWorkflow(from)

      Then("it has no nodes")
      result.nodes shouldBe empty
    }

    it("maps task fields") {
      Given("a workflow containing a fully populated task")
      val from = WorkflowViewConverter.toWorkflow(workflow(List(taskNode())))

      When("it is converted to a workflow view")
      val result = WorkflowViewConverter.fromWorkflow(from)

      Then("the task fields are mapped")
      getNodeAs[WorkflowItem](from, taskNodeUuid) should matchTask(
        getViewNode(result, taskNodeUuid).task.getOrElse(fail("The task fields were not mapped"))
      )
    }

    it("maps script fields") {
      Given("a workflow containing a fully populated script node")
      val from = WorkflowViewConverter.toWorkflow(workflow(List(scriptNode())))

      When("it is converted to a workflow view")
      val result = WorkflowViewConverter.fromWorkflow(from)

      Then("the script fields are mapped")
      getNodeAs[ScriptNode](from, scriptNodeUuid) should matchScript(
        getViewNode(result, scriptNodeUuid).script.getOrElse(
          fail("The script fields were not mapped")
        )
      )
    }

    it("maps decision fields") {
      Given("a workflow containing a fully populated decision node")
      val from = WorkflowViewConverter.toWorkflow(workflow(List(decisionNode())))

      When("it is converted to a workflow view")
      val result = WorkflowViewConverter.fromWorkflow(from)

      Then("the decision fields are mapped")
      getNodeAs[DecisionNode](from, decisionNodeUuid) should matchDecision(
        getViewNode(result, decisionNodeUuid).decision.getOrElse(
          fail("The decision fields were not mapped")
        )
      )
    }
  }

  // Finds the workflow node with the given UUID, failing the test if no such node exists.
  private def getNode(workflow: Workflow, uuid: String): WorkflowNode =
    workflow.getNodes.asScala
      .find(_.getUuid == uuid)
      .getOrElse(fail(s"No node with UUID '$uuid' was found in the workflow entity."))

  // Finds the view node with the given UUID, failing the test if no such node exists.
  private def getViewNode(workflow: WorkflowView, uuid: String): WorkflowNodeView =
    workflow.nodes
      .find(_.uuid == uuid)
      .getOrElse(fail(s"No node with UUID '$uuid' was found in the workflow view."))

  // As [[getNode]], but also asserts the entity type of the node so that type-specific fields can
  // be checked.
  private def getNodeAs[T <: WorkflowNode: ClassTag](workflow: Workflow, uuid: String): T =
    getNode(workflow, uuid) match {
      case node: T => node
      case other   =>
        fail(
          s"Expected node '$uuid' to be ${implicitly[ClassTag[T]].runtimeClass.getSimpleName}, " +
            s"but got ${other.getClass.getSimpleName}"
        )
    }

  // The UUIDs of a node's children, in the order the entity iterates them.
  private def childUuids(node: WorkflowNode): List[String] =
    node.iterateChildren().asScala.map(_.getUuid).toList

  private def matchTask(expected: WorkflowTaskView): Matcher[WorkflowItem] =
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
        mismatch("moveLive", actual.getMovelive.name, expected.moveLive.value),
        mismatch("priority", actual.getPriority, expected.priority),
        mismatch("autoAction", actual.getAutoAction.name, expected.autoAction.value),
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
      ).flatten ++ optionalLanguageBundleMismatches(
        "description",
        actual.getDescription,
        expected.description
      )
    }

  private def matchScript(expected: WorkflowScriptView): Matcher[ScriptNode] =
    fieldsMatcher[ScriptNode]("Script node") { actual =>
      List(
        nullableMismatch("script", actual.getScript, expected.script),
        mismatch("moveLive", actual.getMovelive.name, expected.moveLive.value),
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
      ).flatten ++ optionalLanguageBundleMismatches(
        "description",
        actual.getDescription,
        expected.description
      )
    }

  private def matchDecision(expected: WorkflowDecisionView): Matcher[DecisionNode] =
    fieldsMatcher[DecisionNode]("Decision node") { actual =>
      List(
        nullableMismatch("script", actual.getScript, expected.script),
        nullableMismatch("collectionUuid", actual.getCollectionUuid, expected.collectionUuid)
      ).flatten
    }

  private def matchNode(expected: WorkflowNodeView): Matcher[WorkflowNode] =
    fieldsMatcher[WorkflowNode]("Node") { actual =>
      List(
        mismatch("id", actual.getId, expected.id),
        mismatch("uuid", actual.getUuid, expected.uuid),
        mismatch("childIndex", actual.getChildIndex, expected.childIndex),
        mismatch("rejectPoint", actual.isRejectPoint, expected.rejectPoint)
      ).flatten ++ optionalLanguageBundleMismatches("name", actual.getName, expected.name)
    }

  // Compares an optional bundle, where `actual` is the entity's nullable Java value and `expected`
  // the view's Option.
  private def optionalLanguageBundleMismatches(
      field: String,
      actual: LanguageBundleEntity,
      expected: Option[LanguageBundleView]
  ): List[String] =
    expected match {
      case Some(bundle) => mismatchWithFieldPrefix(field, languageBundleMismatches(actual, bundle))
      case None         => Option(actual).map(_ => s"$field was present but expected none").toList
    }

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
