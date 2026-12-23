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

import com.tle.beans.entity.BaseEntity
import com.tle.beans.entity.itemdef.ItemDefinition
import com.tle.beans.item.ItemStatus
import com.tle.common.security.{
  ItemMetadataTarget,
  ItemStatusTarget,
  TargetList,
  WorkflowTaskTarget
}
import com.tle.web.remoting.graphql.schema.conversion.TargetListEntryConverter.toTargetList
import com.tle.web.remoting.graphql.schema.types.{OtherTargetList, OtherTargetListType}

import scala.util.Try

/** Converts GraphQL target lists back to the legacy map read by [[OtherTargetList.fromMap]].
  *
  * Status and metadata keys are built against the entity being saved, so the map can be used as it
  * is. The collection must not be null, as `ItemMetadataTarget.equals` would throw.
  */
object OtherTargetListConverter {

  /** Builds a mutable ACL map keyed against `entity`. An empty input yields an empty map.
    *
    * @throws java.lang.IllegalArgumentException
    *   if a list is missing the identifier its `targetType` requires, names an unknown item status,
    *   or is an item status or metadata rule list for an entity which is not a collection
    */
  def toTargetListMap(
      from: List[OtherTargetList],
      entity: BaseEntity
  ): java.util.Map[Object, TargetList] =
    from.iterator
      .map(list => toTarget(list, entity) -> (list.entries convert toTargetList))
      .toMap
      .asHashMap

  private def toTarget(from: OtherTargetList, entity: BaseEntity): Object = {
    def requiredKey(key: Option[String], name: String): String = key.getOrElse {
      throw new IllegalArgumentException(s"${from.targetType} target list is missing its $name")
    }

    def owningCollection: ItemDefinition = entity match {
      case collection: ItemDefinition => collection
      case other                      =>
        throw new IllegalArgumentException(
          s"${from.targetType} target lists only apply to collections, not to ${other.getClass.getSimpleName}"
        )
    }

    from.targetType match {
      case OtherTargetListType.ITEM_STATUS =>
        val status     = requiredKey(from.itemStatus, "itemStatus")
        val itemStatus = Try(ItemStatus.valueOf(status)).getOrElse {
          throw new IllegalArgumentException(s"Unknown item status '$status'")
        }
        new ItemStatusTarget(itemStatus, owningCollection)
      case OtherTargetListType.ITEM_METADATA =>
        new ItemMetadataTarget(requiredKey(from.metadataRuleId, "metadataRuleId"), owningCollection)
      case OtherTargetListType.WORKFLOW_TASK =>
        new WorkflowTaskTarget(entity.getId, requiredKey(from.taskId, "taskId"))
    }
  }
}
