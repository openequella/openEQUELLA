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

  /** Describes a base entity type whose full serialisation contains a secret.
    *
    * @param path
    *   the entity path under `api/`
    * @param secretField
    *   the secret field that must never appear in a listing
    * @param fullOnlyField
    *   a field present only in full serialisation, used to verify that `full=true` took effect
    */
  private case class SecretBearingEntity(
      path: String,
      secretField: String,
      fullOnlyField: String
  ) {
    override def toString: String = path
  }

  private val SecretBearingEntities = Seq(
    SecretBearingEntity("oauth", "clientSecret", "clientId"),
    SecretBearingEntity("lti/consumer", "consumerSecret", "modifiedDate")
  )

  @DataProvider(name = "secretBearingEntities")
  def secretBearingEntities(): Array[Array[AnyRef]] =
    SecretBearingEntities.map(entity => Array[AnyRef](entity)).toArray

  @Test(
    dataProvider = "secretBearingEntities",
    description = "Listings do not return secrets"
  )
  def listDoesNotExposeSecret(entity: SecretBearingEntity): Unit =
    listEntitiesForTest(entity).foreach(assertFieldAbsent(_, entity.secretField))

  @Test(
    dataProvider = "secretBearingEntities",
    description = "Full listings return details but not secrets"
  )
  def fullListDoesNotExposeSecret(entity: SecretBearingEntity): Unit =
    listEntitiesForTest(entity, full = true).foreach { result =>
      assertTrue(
        result.hasNonNull(entity.fullOnlyField),
        s"$entity ${result.path("uuid").asText("<unknown>")} was not fully serialised"
      )

      assertFieldAbsent(result, entity.secretField)
    }

  /** Lists the given entity type and ensures the test fixture contains at least one result. */
  private def listEntitiesForTest(
      entity: SecretBearingEntity,
      full: Boolean = false
  ): List[JsonNode] = {
    val results = listEntities(entity.path, full)

    assertFalse(
      results.isEmpty,
      s"Expected at least one $entity in the REST test institution"
    )

    results
  }

  protected def assertFieldAbsent(entity: JsonNode, field: String): Unit =
    assertFalse(
      entity.has(field),
      s"$field was returned for ${entity.path("uuid").asText("<unknown>")}"
    )
}
