package io.github.openequella.rest

import com.fasterxml.jackson.databind.ObjectMapper
import com.fasterxml.jackson.databind.node.ObjectNode
import org.apache.commons.httpclient.methods.{EntityEnclosingMethod, GetMethod, StringRequestEntity}
import org.apache.commons.httpclient.{HttpClient, HttpMethod, HttpStatus}

/** A cookie-based session against one institution's REST API.
  *
  * @param institutionUrl
  *   The institution's base URL, with a trailing slash.
  */
class RestApiSession(val institutionUrl: String) {
  val httpClient = new HttpClient
  val mapper     = new ObjectMapper
  val authHelper = new AuthHelper(institutionUrl)

  /** Logs in through `api/auth/login`, returning the HTTP status. */
  def login(username: String, password: String): Int =
    execute(authHelper.buildLoginMethod(username, password))

  /** Logs out through `api/auth/logout`, returning the HTTP status. */
  def logout(): Int = execute(authHelper.buildLogoutMethod())

  /** Executes a request within this session, returning the HTTP status. */
  def execute(method: HttpMethod): Int = httpClient.executeMethod(method)

  /** Executes a request with a JSON body, returning the HTTP status. The body is only attached to
    * methods that can carry one, such as POST and PUT.
    */
  def executeWithEntity(method: HttpMethod, entity: ObjectNode): Int = {
    method match {
      case m: EntityEnclosingMethod =>
        m.setRequestEntity(new StringRequestEntity(entity.toString, "application/json", "UTF-8"))
      case _ =>
    }
    execute(method)
  }

  /** Whether this session belongs to a logged-in user rather than the guest user. */
  def hasAuthenticatedSession: Boolean = {
    val method = new GetMethod(s"${institutionUrl}api/content/currentuser")
    val status = execute(method)
    if (status != HttpStatus.SC_OK) {
      throw new RuntimeException(
        s"Failed to check authentication status, HTTP response code: $status"
      )
    }
    !method.getResponseBodyAsString.contains("\"id\":\"guest\"")
  }
}

object RestApiSession {
  val Username = "AutoTest"
  val UserUuid = "adfcaf58-241b-4eca-9740-6a26d1c3dd58"
  // The low privileged user shares AutoTest's password.
  val LowPrivilegeUsername = "AutoTest_Low_Privileged"
  val Password             = "automated"
}
