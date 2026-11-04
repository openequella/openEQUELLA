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

package io.github.openequella.graphql.api.views.conversions

import io.github.openequella.graphql.api.views.{
  DynaCollectionEditView,
  DynaCollectionView,
  EntityScriptView
}
import io.github.openequella.graphql.client.{
  DynaCollectionInput,
  EditableEntityDynaCollectionInput,
  EntityScriptInput
}
import io.scalaland.chimney.Transformer
import io.scalaland.chimney.dsl._

/** Provides Chimney transformers and conversion functions for dynamic collection types.
  *
  * This object contains:
  *   - Implicit transformers for dynamic collection specific types
  *   - Explicit conversion functions for use in the DynaCollectionApi
  */
object DynaCollectionConversions {
  import CommonConversions._

  /** Transformer for EntityScriptView to EntityScriptInput. */
  implicit val entityScriptViewToInput: Transformer[EntityScriptView, EntityScriptInput] =
    Transformer.derive[EntityScriptView, EntityScriptInput]

  /** Transformer for DynaCollectionView to DynaCollectionInput. */
  implicit val dynaCollectionViewToInput: Transformer[DynaCollectionView, DynaCollectionInput] =
    Transformer.derive[DynaCollectionView, DynaCollectionInput]

  /** Transformer for DynaCollectionEditView to EditableEntityDynaCollectionInput. */
  implicit val dynaCollectionEditViewToInput
      : Transformer[DynaCollectionEditView, EditableEntityDynaCollectionInput] =
    Transformer
      .define[DynaCollectionEditView, EditableEntityDynaCollectionInput]
      .withFieldRenamed(_.dynaCollection, _.entity)
      .buildTransformer

  /** Converts a DynaCollectionEditView to an EditableEntityDynaCollectionInput.
    *
    * This function provides an explicit conversion for use in the DynaCollectionApi, encapsulating
    * the transformation logic and keeping the API code clean.
    *
    * @param view
    *   The DynaCollectionEditView to convert.
    * @return
    *   The corresponding EditableEntityDynaCollectionInput.
    */
  def toInput(view: DynaCollectionEditView): EditableEntityDynaCollectionInput =
    view.transformInto[EditableEntityDynaCollectionInput]
}
