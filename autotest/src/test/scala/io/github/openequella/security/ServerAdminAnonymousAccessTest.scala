package io.github.openequella.security

import equellatests.GlobalConfig
import io.github.openequella.Asserts.assertOk
import org.apache.commons.httpclient.methods.{GetMethod, PostMethod}
import org.apache.commons.httpclient.{HttpClient, NameValuePair}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import java.util.UUID

/** Regression test ensuring the Server Administration event handlers cannot be invoked without
  * logging in as the server administrator.
  */
class ServerAdminAnonymousAccessTest extends AnyFunSpec with Matchers {

  private val INSTITUTIONS_URL = s"${GlobalConfig.testConfig.getAdminUrl}institutions.do"

  // The session id, and therefore the XSRF token, of an anonymous admin site visitor.
  private val ANONYMOUS_XSRF = "guest"

  // The first database schema, which uses the system database.
  private val SCHEMA_ID = "1"

  // Element id of the table listing the databases, present only once logged in.
  private val DATABASES_TABLE_ID = "isdt_table"

  // Element id of the Server Administration login button, as ServerAdminLogonPage finds it.
  private val LOGIN_BUTTON_ID = "islm_loginButton"

  /** Sends a Sections event as an anonymous visitor, from a fresh client with no cookie.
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
    val params = Seq(
      "event__" -> event,
      "__xsrf"  -> ANONYMOUS_XSRF
    ) ++ eventArgs.zipWithIndex.map { case (arg, i) => s"eventp__$i" -> arg } ++ values

    val method = new GetMethod(INSTITUTIONS_URL)
    method.setQueryString(toNameValuePairs(params))
    new HttpClient().executeMethod(method)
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

  // Logs in as the server administrator and returns the admin Databases page.
  private def getAuthenticatedDatabasesPage(): String = {
    val page = openDatabasesTab(loginThroughAdminPage())

    // Without this, a failed login would hide the database being looked for.
    page should include(s"""id="$DATABASES_TABLE_ID"""")

    page
  }

  describe("An anonymous visitor to Server Administration") {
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
      getAuthenticatedDatabasesPage() should not include description
    }

    it("cannot open the database dialog to read connection details") {
      val method = anonymousEvent("isdt_ded.open", eventArgs = Seq(SCHEMA_ID))

      assertOk(method.getStatusCode)
      method.getResponseBodyAsString should not include "jdbc:"
    }

    it("cannot log in with the password as a request parameter") {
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

    it("can still load an institution badge") {
      // An unknown institution gets the default badge.
      val method = anonymousEvent("is.badge", eventArgs = Seq("0"))

      assertOk(method.getStatusCode)
      method.getResponseHeader("Content-Type").getValue should startWith("image/jpeg")
    }
  }
}
