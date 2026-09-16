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
import org.apache.commons.httpclient.methods.GetMethod
import org.apache.commons.httpclient.{HttpStatus, NameValuePair}
import org.testng.Assert.{assertEquals, assertFalse, assertTrue}

import scala.jdk.CollectionConverters._

/** Shared test utilities for base entity REST endpoints. */
abstract class AbstractBaseEntityTest extends AbstractRestApiTest {
  // Large enough to keep test results on a single page
  private val MaxPageSize = 100

  /** Lists entities of the given type in a single page.
    *
    * The requested page size is larger than the number of entities in the test institution, so
    * callers do not need to follow resumption tokens. Pagination itself is covered by
    * `BaseEntityAPITest`.
    *
    * @param entityType
    *   the entity path under `api/`
    * @param full
    *   whether to request full entity representations; this only takes effect when the caller has
    *   the required `VIEW_<TYPE>` or `EDIT_<TYPE>` privilege
    * @param privileges
    *   privilege filters to apply. If empty, no `privilege` parameter is sent and the endpoint
    *   falls back to `LIST_<TYPE>`. A set is used because ordering and duplicates have no meaning.
    */
  protected def listEntities(
      entityType: String,
      full: Boolean = false,
      privileges: Set[String] = Set.empty
  ): List[JsonNode] = {
    val endpoint = s"${getTestConfig.getInstitutionUrl}api/$entityType"
    val request  = new GetMethod(endpoint)

    val queryParams =
      privileges.toSeq.map(new NameValuePair("privilege", _)) ++ Seq(
        new NameValuePair("length", MaxPageSize.toString),
        new NameValuePair("full", full.toString)
      )

    request.setQueryString(queryParams.toArray)

    assertEquals(makeClientRequest(request), HttpStatus.SC_OK, endpoint)

    mapper.readTree(request.getResponseBodyAsStream).get("results").asScala.toList
  }
}
