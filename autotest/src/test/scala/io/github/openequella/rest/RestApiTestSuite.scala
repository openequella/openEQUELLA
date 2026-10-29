package io.github.openequella.rest

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import equellatests.GlobalConfig
import io.github.openequella.AutoTestUsers
import org.apache.commons.httpclient.methods.{GetMethod, PostMethod}
import org.apache.commons.httpclient.{HttpMethod, HttpStatus}
import org.scalatest.{BeforeAndAfterAll, TestSuite}

/** ScalaTest counterpart of [[AbstractRestApiTest]]: gives each suite its own [[RestApiSession]],
  * logged in as the default test user before the first test and logged out after the last.
  *
  * Mix into a suite style, e.g. `class MyApiTest extends AnyFunSuite with RestApiTestSuite`. To run
  * individual tests as the low privileged user, wrap them in [[withLowPrivilegeUser]]; to run the
  * whole suite as that user, override `beforeAll` and call [[loginAsLowPrivilegeUser]] after
  * `super.beforeAll()`.
  */
trait RestApiTestSuite extends TestSuite with BeforeAndAfterAll {

  /** Short name of the institution the suite runs against. */
  protected def institution: String = "rest"

  protected lazy val session = new RestApiSession(
    GlobalConfig.testConfig.getInstitutionUrl(institution)
  )

  /** Logs in as the default test user, who holds every privilege the tests need. */
  protected def login(): Unit = loginAs(AutoTestUsers.USERNAME)

  /** Logs in as a user lacking most privileges, for checking that endpoints are protected. */
  protected def loginAsLowPrivilegeUser(): Unit = loginAs(AutoTestUsers.LOW_PRIVILEGE_USERNAME)

  protected def logout(): Unit = session.logout()

  /** Runs `f` as the low privileged user, then logs back in as the default test user, so that
    * suites mixing privileged and unprivileged tests stay independent of test order.
    */
  protected def withLowPrivilegeUser[T](f: => T): T = {
    loginAsLowPrivilegeUser()
    try f
    finally login()
  }

  /** Executes a GET request, returning the method to read the status and response from. */
  protected def get(method: GetMethod): GetMethod = {
    session.execute(method)
    method
  }

  /** Executes a POST request with a JSON body, returning the method to read the status and response
    * from.
    */
  protected def post(method: PostMethod, body: ObjectNode): PostMethod = {
    session.executeWithEntity(method, body)
    method
  }

  /** Parses the response body of an executed request as JSON. */
  protected def toJsonNode(method: HttpMethod): JsonNode =
    session.mapper.readTree(method.getResponseBodyAsStream)

  private def loginAs(username: String): Unit = {
    val status = session.login(username, AutoTestUsers.PASSWORD)
    assert(status == HttpStatus.SC_OK, s"Failed to log in as $username")
  }

  override protected def beforeAll(): Unit = {
    super.beforeAll()
    login()
  }

  override protected def afterAll(): Unit =
    try logout()
    finally super.afterAll()
}
