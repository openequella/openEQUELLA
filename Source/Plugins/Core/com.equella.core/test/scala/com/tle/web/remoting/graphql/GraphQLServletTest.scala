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

package com.tle.web.remoting.graphql

import caliban.schema.ArgBuilder.auto._
import caliban.schema.Schema.auto._
import caliban.{GraphQL, GraphQLRequest, RootResolver, graphQL}
import com.github.plokhotnyuk.jsoniter_scala.core.{ReaderConfig, readFromString, writeToString}
import com.tle.web.remoting.graphql.GraphQLServlet.JsonReaderConfig
import com.tle.web.remoting.graphql.GraphQLServletTest.TestApi
import com.tle.web.remoting.graphql.schema.Schema
import org.mockito.Mockito.{mock, when}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.GivenWhenThen

import java.io.{ByteArrayInputStream, PrintWriter, StringWriter}
import java.nio.charset.StandardCharsets
import javax.servlet.http.{HttpServletRequest, HttpServletResponse}
import javax.servlet.{ReadListener, ServletInputStream}
import javax.ws.rs.core.MediaType
import scala.util.Try

class GraphQLServletTest extends AnyFunSpec with Matchers with GivenWhenThen {

  private def servlet = {
    val schema = mock(classOf[Schema])
    when(schema.getFullApi).thenReturn(TestApi)
    new GraphQLServlet(schema, false, false)
  }

  // A response mock which captures what is written to it.
  private class CapturedResponse {
    val mockResponse: HttpServletResponse = mock(classOf[HttpServletResponse])
    private val body                      = new StringWriter()
    when(mockResponse.getWriter).thenReturn(new PrintWriter(body, true))

    def message: String = body.toString
  }

  private def postRequest(body: String) = {
    val request = mock(classOf[HttpServletRequest])
    when(request.getHeader("Content-Type")).thenReturn(MediaType.APPLICATION_JSON)
    when(request.getInputStream).thenReturn(servletInputStream(body))
    request
  }

  private def servletInputStream(body: String): ServletInputStream = {
    val in = new ByteArrayInputStream(body.getBytes(StandardCharsets.UTF_8))
    new ServletInputStream {
      override def read(): Int                            = in.read()
      override def isFinished: Boolean                    = in.available() == 0
      override def isReady: Boolean                       = true
      override def setReadListener(l: ReadListener): Unit = ()
    }
  }

  private def post(request: HttpServletRequest): CapturedResponse = {
    val response = new CapturedResponse
    servlet.doPost(request, response.mockResponse)
    response
  }

  describe("GraphQLServlet.doPost") {

    it("returns the reason in the error message when the request cannot be processed") {
      Given("a request whose body is not valid JSON")
      val body           = "this is not json"
      val expectedDetail =
        Try(readFromString[GraphQLRequest](body, JsonReaderConfig)).failed.get.getMessage

      When("it is posted")
      val response = post(postRequest(body))

      Then("the error message carries the underlying reason")
      response.message should include(expectedDetail)
    }

    it("processes a request whose query is longer than jsoniter's default maxCharBufSize") {
      Given("a query with an argument inlined, making it longer than the default limit")
      val text  = "x" * (ReaderConfig.maxCharBufSize + 1)
      val query = s"""{ length(text: "$text") }"""
      val body  = writeToString(GraphQLRequest(query = Some(query)))

      When("it is posted")
      val response = post(postRequest(body))

      Then("the query is executed")
      response.message shouldBe s"""{"data":{"length":${text.length}}}"""
    }
  }

}

object GraphQLServletTest {
  case class LengthArgs(text: String)
  case class Queries(length: LengthArgs => Int)

  /** A minimal GraphQL API used for testing: `length(text)` returns the length of `text`. */
  val TestApi: GraphQL[Any] = graphQL(RootResolver(Queries(args => args.text.length)))
}
