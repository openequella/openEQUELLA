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

package com.tle.web.remoting.graphql.provider

import com.tle.common.beans.exception.NotFoundException
import com.tle.web.remoting.graphql.ErrorCode
import org.scalatest.EitherValues
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class ProviderPackageObjectTest extends AnyFunSpec with Matchers with EitherValues {

  private val NotFoundDescription = "Widget with ID 123 not found"

  describe("provider.idForUuid") {
    it("returns Some(id) when identify returns a non-zero id") {
      val expectedId               = 123L
      val identify: String => Long = _ => expectedId

      idForUuid("some-uuid", identify) shouldBe Some(expectedId)
    }

    it("returns None when identify returns 0") {
      val identify: String => Long = _ => 0L

      idForUuid("missing-uuid", identify) shouldBe None
    }
  }

  describe("provider.errorIfNotFound") {
    it("returns the value when the lookup succeeds") {
      val value = "found"

      errorIfNotFound(NotFoundDescription)(value).value shouldBe value
    }

    it("returns a NOT_FOUND error when the lookup returns null") {
      val result = errorIfNotFound(NotFoundDescription)(null: String)

      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
      result.left.value.message shouldBe NotFoundDescription
    }

    it("returns a NOT_FOUND error when the lookup throws NotFoundException") {
      val result = errorIfNotFound(NotFoundDescription)(throw new NotFoundException("gone"))

      result.left.value.cause shouldBe ErrorCode.NOT_FOUND.toString
      result.left.value.message shouldBe NotFoundDescription
    }

    it("lets any other exception propagate") {
      a[IllegalStateException] should be thrownBy
        errorIfNotFound(NotFoundDescription)(throw new IllegalStateException("boom"))
    }
  }
}
