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

import com.tle.admin.graphql.conversion.CollectionDisplayNodeViewConverter.{
  fromDisplayNode,
  toDisplayNode
}
import com.tle.beans.entity.itemdef.SearchDetails
import io.github.openequella.graphql.api.views.CollectionSearchDetailsView

import scala.util.chaining.scalaUtilChainingOps

object CollectionSearchDetailsViewConverter {
  def toSearchDetails(view: CollectionSearchDetailsView): SearchDetails =
    new SearchDetails().tap { sd =>
      sd.setAttDisplay(view.attDisplay.orNull)
      sd.setDisableThumbnail(view.disableThumbnail)
      sd.setStandardOpen(view.standardOpen)
      sd.setIntegrationOpen(view.integrationOpen)
      sd.setDisplayNodes(view.displayNodes.map(toDisplayNode).asArrayList)
    }

  def fromSearchDetails(searchDetails: SearchDetails): CollectionSearchDetailsView =
    CollectionSearchDetailsView(
      attDisplay = Option(searchDetails.getAttDisplay),
      disableThumbnail = searchDetails.isDisableThumbnail,
      standardOpen = searchDetails.isStandardOpen,
      integrationOpen = searchDetails.isIntegrationOpen,
      displayNodes = NullSafeCollection(searchDetails.getDisplayNodes) convert fromDisplayNode
    )
}
