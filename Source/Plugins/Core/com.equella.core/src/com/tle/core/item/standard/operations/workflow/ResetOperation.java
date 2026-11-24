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

package com.tle.core.item.standard.operations.workflow;

import com.tle.beans.item.ItemStatus;
import com.tle.common.security.Privilege;
import com.tle.common.usermanagement.user.CurrentUser;
import com.tle.common.workflow.Workflow;
import com.tle.core.i18n.CoreStrings;
import com.tle.core.security.TLEAclManager;
import com.tle.core.security.impl.SecureItemStatus;
import com.tle.exceptions.AccessDeniedException;
import com.tle.exceptions.PrivilegeRequiredException;
import javax.inject.Inject;

/**
 * A user-requested reset of an item's workflow, as made through the REST {@code action/reset}
 * endpoint or Manage Resources. It performs the same reset as {@link InsecureResetOperation}, but
 * first checks that the current user may do so:
 *
 * <ul>
 *   <li>If the collection has a workflow, the user needs {@code MANAGE_WORKFLOW} on that workflow,
 *       because a reset discards approvals already given in it. The privilege is granted on the
 *       workflow entity rather than the item, so this is an explicit check rather than
 *       {@code @SecureOnCall}.
 *   <li>If the collection has no workflow, only the system user may reset. Without a workflow a
 *       reset simply makes the item live, which for an item still in moderation or review means
 *       publishing it without approval. The system user needs this so that {@code
 *       WorkflowChangeFilter} can release items left in moderation when a collection's workflow is
 *       removed.
 * </ul>
 */
@SecureItemStatus({ItemStatus.MODERATING, ItemStatus.REVIEW, ItemStatus.LIVE})
public class ResetOperation extends InsecureResetOperation {
  private final TLEAclManager aclManager;

  @Inject
  public ResetOperation(TLEAclManager aclManager) {
    this.aclManager = aclManager;
  }

  @Override
  public boolean execute() {
    ensureMayReset();
    return super.execute();
  }

  private void ensureMayReset() {
    switch (getWorkflow()) {
      case null -> ensureSystemUser();
      case Workflow workflow -> ensureMayManage(workflow);
    }
  }

  /** Same refusal as {@link ReviewOperation}, but the system user is exempt (see class Javadoc). */
  private void ensureSystemUser() {
    if (!CurrentUser.getUserState().isSystem()) {
      throw new AccessDeniedException(CoreStrings.text("error.noworkflow"));
    }
  }

  /** The ACL manager grants the system user every privilege, so it needs no exemption here. */
  private void ensureMayManage(Workflow workflow) {
    if (!aclManager.hasPrivilege(workflow, Privilege.MANAGE_WORKFLOW)) {
      throw new PrivilegeRequiredException(Privilege.MANAGE_WORKFLOW.name());
    }
  }
}
