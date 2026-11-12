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

package io.github.openequella.graphql.test.behaviours

import io.github.openequella.graphql.test.GraphQLApiSpec

/** The shared behaviours for the query operations of a base entity API, for its `*QueriesTest`
  * suite.
  *
  * Each behaviour only registers tests when called, so a suite can mix in the whole group and use
  * just the behaviours its API supports.
  */
trait BaseEntityQueryBehaviours
    extends ExportTestBehaviours
    with CrossInstitutionTestBehaviours
    with SystemEntityListingTestBehaviours {
  self: GraphQLApiSpec =>
}

/** The shared behaviours for the mutation operations of a base entity API, for its `*MutationsTest`
  * suite.
  *
  * Each behaviour only registers tests when called, so a suite can mix in the whole group and use
  * just the behaviours its API supports.
  */
trait BaseEntityMutationBehaviours
    extends DeleteTestBehaviours
    with CloneTestBehaviours
    with ImportTestBehaviours
    with EditTestBehaviours
    with CreateTestBehaviours {
  self: GraphQLApiSpec =>
}
