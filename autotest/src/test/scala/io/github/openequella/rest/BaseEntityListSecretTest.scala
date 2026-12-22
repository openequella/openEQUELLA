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

package io.github.openequella.rest

import com.fasterxml.jackson.databind.JsonNode
import org.testng.Assert.{assertFalse, assertTrue}
import org.testng.annotations.{DataProvider, Test}

/** Verifies that base entity listings never expose shared secrets, even when full serialisation is
  * requested.
  */
class BaseEntityListSecretTest extends AbstractBaseEntityTest {

  /** Each row describes a base entity type whose full serialisation contains a secret: the entity
    * path under `api/`, the secret field that must never appear in a listing, and a field present
    * only in full serialisation to verify that `full=true` took effect.
    */
  @DataProvider(name = "secretBearingEntities")
  def secretBearingEntities(): Array[Array[AnyRef]] =
    Array(
      Array[AnyRef]("oauth", "clientSecret", "clientId"),
      Array[AnyRef]("lti/consumer", "consumerSecret", "modifiedDate")
    )

  @Test(
    dataProvider = "secretBearingEntities",
    description = "Listings do not return secrets"
  )
  def listDoesNotExposeSecret(path: String, secretField: String, fullOnlyField: String): Unit =
    listEntitiesForTest(path).foreach(assertFieldAbsent(_, secretField))

  @Test(
    dataProvider = "secretBearingEntities",
    description = "Full listings return details but not secrets"
  )
  def fullListDoesNotExposeSecret(path: String, secretField: String, fullOnlyField: String): Unit =
    listEntitiesForTest(path, full = true).foreach { result =>
      assertTrue(
        result.hasNonNull(fullOnlyField),
        s"$path ${result.path("uuid").asText("<unknown>")} was not fully serialised"
      )

      assertFieldAbsent(result, secretField)
    }

  /** Lists the given entity type and ensures the test fixture contains at least one result. */
  private def listEntitiesForTest(path: String, full: Boolean = false): List[JsonNode] = {
    val results = listEntities(path, full)

    assertFalse(
      results.isEmpty,
      s"Expected at least one $path in the REST test institution"
    )

    results
  }

  protected def assertFieldAbsent(entity: JsonNode, field: String): Unit =
    assertFalse(
      entity.has(field),
      s"$field was returned for ${entity.path("uuid").asText("<unknown>")}"
    )
}
