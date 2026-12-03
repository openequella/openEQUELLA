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

package com.tle.core.item.standard.operations

import com.dytech.devlib.PropBagEx
import com.tle.beans.entity.itemdef.ItemDefinition
import com.tle.beans.item.{Item, ItemPack, ItemStatus}
import com.tle.common.security.Privilege
import com.tle.common.usermanagement.user.valuebean.DefaultUserBean
import com.tle.common.usermanagement.user.{
  AnonymousUserState,
  CurrentUser,
  DefaultUserState,
  SystemUserState,
  UserState
}
import com.tle.common.workflow.Workflow
import com.tle.core.item.operations.{
  ItemOperationParams,
  ItemOperationParamsImpl,
  WorkflowOperation
}
import com.tle.core.security.TLEAclManager
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{mock, when}
import org.scalatest.{BeforeAndAfterEach, Suite}

import java.util.UUID
import scala.util.chaining.scalaUtilChainingOps

/** Builders for unit testing item operations outside the plugin framework: items, collections, ACLs
  * and the params an operation runs against.
  *
  * Only the primitives live here - scenario specific arrangements (e.g. "a collection with an empty
  * workflow") belong with the test that gives them meaning.
  */
object ItemOperationFixtures {

  /** An ACL manager granting exactly the given privileges, on any target. */
  def aclGranting(privileges: Privilege*): TLEAclManager =
    mock(classOf[TLEAclManager]).tap { acl =>
      when(acl.hasPrivilege(any[Object](), any[Privilege]()))
        .thenAnswer(invocation => privileges.contains(invocation.getArgument[Privilege](1)))
    }

  /** An ACL manager granting every privilege, as for an all-powerful user. */
  def aclGrantingEverything: TLEAclManager = aclGranting(Privilege.values().toSeq: _*)

  /** A collection with the given workflow, or none. */
  def collection(workflow: Option[Workflow]): ItemDefinition =
    new ItemDefinition().tap { collection =>
      collection.setUuid(UUID.randomUUID().toString)
      workflow.foreach(collection.setWorkflow)
    }

  /** An item in the given collection and status, flagged as moderating when it is in moderation. */
  def itemIn(collection: ItemDefinition, status: ItemStatus): Item =
    new Item().tap { item =>
      item.setUuid(UUID.randomUUID().toString)
      item.setItemDefinition(collection)
      item.setStatus(status)
      item.setModerating(status == ItemStatus.MODERATING)
    }

  /** Gives the operation fresh params holding the item, as the operation runner would. */
  def runningOn[O <: WorkflowOperation](item: Item)(operation: O): O = {
    // Typed as the interface, as the implementation overloads setItemPack ambiguously for Scala.
    val params: ItemOperationParams = new ItemOperationParamsImpl()
    params.setItemPack(new ItemPack[Item](item, new PropBagEx(), null))
    operation.tap(_.setParams(params))
  }
}

/** Lets each test choose who the current user is, restoring the original user afterwards. */
trait CurrentUserFixture extends BeforeAndAfterEach { this: Suite =>
  private var originalUserState: UserState = _

  override def beforeEach(): Unit = {
    originalUserState = CurrentUser.getUserState
    super.beforeEach()
  }

  override def afterEach(): Unit =
    try super.afterEach()
    finally CurrentUser.setUserState(originalUserState)

  /** A logged-in, non-system user. Operations record history against them, so they need an id. */
  def asOrdinaryUser(): Unit =
    CurrentUser.setUserState(new DefaultUserState().tap { user =>
      user.setLoggedInUser(new DefaultUserBean("user-id", "user", "Ordinary", "User", null))
    })

  def asSystemUser(): Unit = CurrentUser.setUserState(new SystemUserState(null))

  /** The guest user, as for a request that has not logged in. */
  def asGuest(): Unit = CurrentUser.setUserState(new AnonymousUserState())
}
