package io.github.openequella.rest

import equellatests.GlobalConfig
import org.apache.commons.httpclient.HttpStatus
import org.scalatest.{BeforeAndAfterAll, TestSuite}

/** ScalaTest counterpart of [[AbstractRestApiTest]]: gives each suite its own [[RestApiSession]],
  * logged in as the default test user before the first test and logged out after the last.
  *
  * Mix into a suite style, e.g. `class MyApiTest extends AnyFunSuite with RestApiTestSuite`. To run
  * as the low privileged user instead, override `beforeAll` and call [[loginAsLowPrivilegeUser]]
  * after `super.beforeAll()`.
  */
trait RestApiTestSuite extends TestSuite with BeforeAndAfterAll {

  /** Short name of the institution the suite runs against. */
  protected def institution: String = "rest"

  protected lazy val session = new RestApiSession(
    GlobalConfig.testConfig.getInstitutionUrl(institution)
  )

  /** Logs in as the default test user, who holds every privilege the tests need. */
  protected def login(): Unit = loginAs(RestApiSession.Username)

  /** Logs in as a user lacking most privileges, for checking that endpoints are protected. */
  protected def loginAsLowPrivilegeUser(): Unit = loginAs(RestApiSession.LowPrivilegeUsername)

  protected def logout(): Unit = session.logout()

  private def loginAs(username: String): Unit = {
    val status = session.login(username, RestApiSession.Password)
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
