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

package com.tle.admin.helper

import com.tle.admin.helper.GraphQLQueryHelper._
import com.tle.admin.service.ClientRequestException
import com.tle.common.beans.exception.NotFoundException
import io.github.openequella.graphql.api.{AccessDeniedError, ApiError, GraphQlError, NotFoundError}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.{GivenWhenThen, OptionValues}
import org.slf4j.{Logger, LoggerFactory}

/** Tests for the lookup helpers in GraphQLQueryHelper, which decide how an absent entity reaches
  * the Admin Console's Swing code.
  *
  * The distinction under test is between an entity the API says is not there - which these helpers
  * translate into `None` or a `NotFoundException`, matching the legacy remoting contracts the
  * facades still present to Java - and a call that failed, which must surface as a
  * `ClientRequestException` rather than being mistaken for absence.
  */
class GraphQLQueryHelperSpec extends AnyFunSpec with Matchers with GivenWhenThen with OptionValues {

  private implicit val LOGGER: Logger = LoggerFactory.getLogger(classOf[GraphQLQueryHelperSpec])

  private val Label      = "Test entity [by id]"
  private val Identifier = 42L
  private val Entity     = "the entity"

  private val notFound     = List[ApiError](NotFoundError("no such entity"))
  private val otherFailure = List[ApiError](GraphQlError("the server fell over"))

  private def found[E](entity: E): Long => Either[List[ApiError], E] = _ => Right(entity)

  private def failing[E](errors: List[ApiError]): Long => Either[List[ApiError], E] =
    _ => Left(errors)

  describe("isNotFound") {
    it("is true when every error is a NotFoundError") {
      isNotFound(notFound) shouldBe true
    }

    it("is false when any error is something else") {
      Given("a NotFoundError accompanied by an unrelated failure")
      isNotFound(notFound ++ otherFailure) shouldBe false
    }
  }

  describe("getEntityOrNoneOnNotFound") {
    it("returns the entity when the call succeeds") {
      getEntityOrNoneOnNotFound(Label, Identifier, found(Entity)).value shouldBe Entity
    }

    it("returns None when the API reports it as not found") {
      getEntityOrNoneOnNotFound(Label, Identifier, failing[String](notFound)) shouldBe None
    }

    it("throws ClientRequestException for any other failure") {
      a[ClientRequestException] should be thrownBy
        getEntityOrNoneOnNotFound(Label, Identifier, failing[String](otherFailure))
    }
  }

  describe("getOptionalEntityOrNoneOnNotFound") {
    it("returns the entity when the call succeeds with a value") {
      getOptionalEntityOrNoneOnNotFound(Label, Identifier, found(Option(Entity))).value shouldBe
        Entity
    }

    it("returns None when the call succeeds without a value") {
      Given("a successful call whose result is legitimately absent")
      getOptionalEntityOrNoneOnNotFound(Label, Identifier, found(Option.empty[String])) shouldBe
        None
    }

    it("returns None when the API reports it as not found") {
      getOptionalEntityOrNoneOnNotFound(
        Label,
        Identifier,
        failing[Option[String]](notFound)
      ) shouldBe None
    }

    it("throws ClientRequestException for any other failure") {
      a[ClientRequestException] should be thrownBy
        getOptionalEntityOrNoneOnNotFound(Label, Identifier, failing[Option[String]](otherFailure))
    }
  }

  describe("getEntityOrNotFound") {
    it("returns the entity when the call succeeds") {
      getEntityOrNotFound(Label, Identifier, found(Entity)) shouldBe Entity
    }

    it("throws NotFoundException when the API reports it as not found") {
      Then("the facade's legacy contract is preserved, rather than a ClientRequestException")
      a[NotFoundException] should be thrownBy
        getEntityOrNotFound(Label, Identifier, failing[String](notFound))
    }

    it("throws ClientRequestException for any other failure") {
      a[ClientRequestException] should be thrownBy
        getEntityOrNotFound(Label, Identifier, failing[String](otherFailure))
    }
  }

  describe("getOptionalEntityOrNotFound") {
    it("returns the entity when the call succeeds with a value") {
      getOptionalEntityOrNotFound(Label, Identifier, found(Option(Entity))) shouldBe Entity
    }

    it("throws NotFoundException when the call succeeds without a value") {
      a[NotFoundException] should be thrownBy
        getOptionalEntityOrNotFound(Label, Identifier, found(Option.empty[String]))
    }

    it("throws NotFoundException when the API reports it as not found") {
      Then("a NOT_FOUND error and an absent value are indistinguishable to the caller, by design")
      a[NotFoundException] should be thrownBy
        getOptionalEntityOrNotFound(Label, Identifier, failing[Option[String]](notFound))
    }

    it("throws ClientRequestException for any other failure") {
      a[ClientRequestException] should be thrownBy
        getOptionalEntityOrNotFound(Label, Identifier, failing[Option[String]](otherFailure))
    }
  }

  describe("isAccessDenied") {
    it("is true for a ClientRequestException carrying an AccessDeniedError") {
      val ex = new ClientRequestException("denied", List(AccessDeniedError("nope")))

      isAccessDenied(ex) shouldBe true
    }

    it("is false for a ClientRequestException carrying anything else") {
      isAccessDenied(new ClientRequestException("broken", otherFailure)) shouldBe false
    }

    it("is false for an unrelated exception") {
      isAccessDenied(new IllegalStateException("unrelated")) shouldBe false
    }
  }
}
