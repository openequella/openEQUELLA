package io.github.openequella.security

import equellatests.GlobalConfig
import io.github.openequella.Asserts.assertOk
import org.apache.commons.httpclient.methods.{GetMethod, PostMethod}
import org.apache.commons.httpclient.{HttpClient, NameValuePair}
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import java.util.UUID

/** Regression test ensuring the Server Administration event handlers cannot be invoked without
  * logging in as the server administrator. And the password cannot be passed as a request parameter
  * instead.
  */
class ServerAdminSecurityTest extends AnyFunSpec with Matchers with GivenWhenThen {

  private val INSTITUTIONS_URL = s"${GlobalConfig.testConfig.getAdminUrl}institutions.do"

  // The fixed session id, and therefore XSRF token, every anonymous visitor used to share.
  private val SHARED_GUEST_XSRF = "guest"

  // Finds the XSRF token the page's form submits, as the hidden "__xsrf" input.
  private val XSRF_INPUT      = """<input[^>]*name="__xsrf"[^>]*>""".r
  private val VALUE_ATTRIBUTE = """value="([^"]*)"""".r

  // The first database schema, which uses the system database.
  private val SCHEMA_ID = "1"

  // Element id of the table listing the databases, present only once logged in.
  private val DATABASES_TABLE_ID = "isdt_table"

  // Element id of the Server Administration login button, as ServerAdminLogonPage finds it.
  private val LOGIN_BUTTON_ID = "islm_loginButton"

  /** Opens the Server Administration login page with the given client and returns the XSRF token
    * the page's form submits.
    *
    * @return
    *   The XSRF token, which is the session id of the client's visitor.
    */
  private def getXsrfTokenFromLoginPage(client: HttpClient): String = {
    val page = new GetMethod(INSTITUTIONS_URL)
    page.setQueryString(toNameValuePairs(Seq("method" -> "admin")))
    client.executeMethod(page)
    assertOk(page.getStatusCode)

    val token = for {
      input <- XSRF_INPUT.findFirstIn(page.getResponseBodyAsString)
      value <- VALUE_ATTRIBUTE.findFirstMatchIn(input)
    } yield value.group(1)
    token.getOrElse(fail("The login page has no XSRF token"))
  }

  /** Sends a Sections event as an anonymous visitor, from a fresh client. The visitor first opens
    * the login page to get its own XSRF token, as a real visitor would. Then, if the guard on
    * Server Administration were missing, the event would run rather than be stopped by the XSRF
    * check.
    *
    * @param event
    *   The event, as the section id and its event handler method.
    * @param eventArgs
    *   The event handler's arguments.
    * @param values
    *   Component values to send with the event, by request parameter name.
    * @return
    *   The executed request.
    */
  private def anonymousEvent(
      event: String,
      eventArgs: Seq[String] = Seq.empty,
      values: Map[String, String] = Map.empty
  ): GetMethod = {
    val client = new HttpClient()
    val params = Seq(
      "event__" -> event,
      "__xsrf"  -> getXsrfTokenFromLoginPage(client)
    ) ++ eventArgs.zipWithIndex.map { case (arg, i) => s"eventp__$i" -> arg } ++ values

    val method = new GetMethod(INSTITUTIONS_URL)
    method.setQueryString(toNameValuePairs(params))
    client.executeMethod(method)
    method
  }

  // Converts request parameters, as name and value pairs, to the form HttpClient takes.
  private def toNameValuePairs(params: Seq[(String, String)]): Array[NameValuePair] =
    params.map { case (name, value) => new NameValuePair(name, value) }.toArray

  // Logs in through the Server Administration login form, as the logon page submits it.
  private def loginThroughAdminPage(): HttpClient = {
    val client = new HttpClient()

    val login = new PostMethod(INSTITUTIONS_URL)
    login.addParameters(
      toNameValuePairs(
        Seq(
          "method"        -> "admin",
          "event__"       -> "islm.checkPassword",
          "islm_password" -> GlobalConfig.testConfig.getAdminPassword
        )
      )
    )
    client.executeMethod(login)
    client
  }

  // Opens the admin Databases tab with the given client.
  private def openDatabasesTab(client: HttpClient): String = {
    val databases = new GetMethod(INSTITUTIONS_URL)
    databases.setQueryString(toNameValuePairs(Seq("is.admin" -> "true", "istabs.tab" -> "isdt")))
    client.executeMethod(databases)
    assertOk(databases.getStatusCode)
    databases.getResponseBodyAsString
  }

  describe("An anonymous visitor to Server Administration") {
    it("gets an XSRF token of its own") {
      Given("two visitors, each with their own session")
      val firstVisitor  = new HttpClient()
      val secondVisitor = new HttpClient()

      When("each of them opens the login page")
      val firstToken  = getXsrfTokenFromLoginPage(firstVisitor)
      val secondToken = getXsrfTokenFromLoginPage(secondVisitor)

      Then("neither gets the token all visitors used to share")
      firstToken should not be SHARED_GUEST_XSRF
      secondToken should not be SHARED_GUEST_XSRF

      And("they get different tokens")
      secondToken should not be firstToken
    }

    it("keeps the same XSRF token within its session") {
      Given("a visitor who has opened the login page")
      val visitor    = new HttpClient()
      val firstToken = getXsrfTokenFromLoginPage(visitor)

      When("the visitor opens the login page again in the same session")
      val secondToken = getXsrfTokenFromLoginPage(visitor)

      Then("the visitor gets the same token")
      secondToken shouldBe firstToken
    }

    it("cannot add a database") {
      val description = s"anonymous-${UUID.randomUUID()}"

      val method = anonymousEvent(
        "isdt_ded.save",
        eventArgs = Seq("false"),
        values = Map(
          "isdt_ded_url"         -> "jdbc:postgresql://127.0.0.1:1/anonymous",
          "isdt_ded_username"    -> "anonymous",
          "isdt_ded_password"    -> "anonymous",
          "isdt_ded_description" -> description
        )
      )

      assertOk(method.getStatusCode)

      val databasesPage = openDatabasesTab(loginThroughAdminPage())
      // Without this, a failed login would hide the database being looked for.
      databasesPage should include(s"""id="$DATABASES_TABLE_ID"""")
      databasesPage should not include description
    }

    it("cannot open the database dialog to read connection details") {
      val method = anonymousEvent("isdt_ded.open", eventArgs = Seq(SCHEMA_ID))

      assertOk(method.getStatusCode)
      method.getResponseBodyAsString should not include "jdbc:"
    }

    it("can still load an institution badge") {
      // An unknown institution gets the default badge.
      val method = anonymousEvent("is.badge", eventArgs = Seq("0"))

      assertOk(method.getStatusCode)
      method.getResponseHeader("Content-Type").getValue should startWith("image/jpeg")
    }
  }

  describe("Server Administration login") {
    it("does not accept the password as a request parameter") {
      val client = new HttpClient()
      val login  = new GetMethod(INSTITUTIONS_URL)
      login.setQueryString(
        toNameValuePairs(
          Seq("method" -> "admin", "password" -> GlobalConfig.testConfig.getAdminPassword)
        )
      )
      client.executeMethod(login)
      assertOk(login.getStatusCode)

      // Not logged in, so the Databases tab shows the login page.
      openDatabasesTab(client) should include(s"""id="$LOGIN_BUTTON_ID"""")
    }
  }
}
