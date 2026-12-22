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

package io.github.openequella.graphql.client

import caliban.client._
import caliban.client.__Value._

final case class DynaCollectionInput(
    details: EntityDetailsInput,
    usageIds: List[String] = Nil,
    freetextQuery: scala.Option[String] = None,
    collectionScripts: List[EntityScriptInput] = Nil,
    schemaScripts: List[EntityScriptInput] = Nil,
    virtualisationId: scala.Option[String] = None,
    virtualisationPath: scala.Option[String] = None
)
object DynaCollectionInput {
  implicit val encoder: ArgEncoder[DynaCollectionInput] = new ArgEncoder[DynaCollectionInput] {
    override def encode(value: DynaCollectionInput): __Value =
      __ObjectValue(
        List(
          "details"  -> implicitly[ArgEncoder[EntityDetailsInput]].encode(value.details),
          "usageIds" -> __ListValue(
            value.usageIds.map(value => implicitly[ArgEncoder[String]].encode(value))
          ),
          "freetextQuery" -> value.freetextQuery.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "collectionScripts" -> __ListValue(
            value.collectionScripts.map(value =>
              implicitly[ArgEncoder[EntityScriptInput]].encode(value)
            )
          ),
          "schemaScripts" -> __ListValue(
            value.schemaScripts.map(value =>
              implicitly[ArgEncoder[EntityScriptInput]].encode(value)
            )
          ),
          "virtualisationId" -> value.virtualisationId.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          ),
          "virtualisationPath" -> value.virtualisationPath.fold(__NullValue: __Value)(value =>
            implicitly[ArgEncoder[String]].encode(value)
          )
        )
      )
  }
}
