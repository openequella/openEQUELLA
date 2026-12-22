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
import com.tle.core.security.impl.SecureItemStatus;

/**
 * Restarts an item's workflow from its root, using the workflow currently configured on the item's
 * collection, or makes the item live if that collection has no workflow.
 *
 * <p>Performs no privilege check of its own. Use it only where the caller has already been
 * authorised by other means, such as {@code MoveDirectOperation}, whose reset is a consequence of
 * moving an item that the user holds {@code MOVE_ITEM} on into a collection they hold {@code
 * CREATE_ITEM} on. For a reset requested directly by a user, use {@link ResetOperation}.
 */
@SecureItemStatus({ItemStatus.MODERATING, ItemStatus.REVIEW, ItemStatus.LIVE})
public class InsecureResetOperation extends TaskOperation {
  @Override
  public boolean execute() {
    setState(ItemStatus.MODERATING);
    resetWorkflow();
    updateModeration();
    return true;
  }
}
