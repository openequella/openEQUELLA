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

import com.tle.admin.graphql.conversion.CollectionSummarySectionConfigViewConverter.{
  fromSummarySectionConfig,
  toSummarySectionConfig
}
import com.tle.beans.entity.itemdef.SummaryDisplayTemplate
import io.github.openequella.graphql.api.views.CollectionSummaryDisplayTemplateView

import scala.util.chaining.scalaUtilChainingOps

object CollectionSummaryDisplayTemplateViewConverter {
  def toSummaryDisplayTemplate(
      view: CollectionSummaryDisplayTemplateView
  ): SummaryDisplayTemplate =
    new SummaryDisplayTemplate().tap { sdt =>
      sdt.setConfigList(view.configList.map(toSummarySectionConfig).asArrayList)
      sdt.setHideOwner(view.hideOwner)
      sdt.setHideCollaborators(view.hideCollaborators)
    }

  def fromSummaryDisplayTemplate(
      template: SummaryDisplayTemplate
  ): CollectionSummaryDisplayTemplateView =
    CollectionSummaryDisplayTemplateView(
      configList = NullSafeCollection(template.getConfigList) convert fromSummarySectionConfig,
      hideOwner = template.isHideOwner,
      hideCollaborators = template.isHideCollaborators
    )
}
