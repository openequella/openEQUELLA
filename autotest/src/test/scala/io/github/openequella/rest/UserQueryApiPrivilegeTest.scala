package io.github.openequella.rest

import io.github.openequella.Asserts.assertForbidden
import io.github.openequella.Utils.buildUrl
import org.apache.commons.httpclient.methods.{GetMethod, PostMethod}
import org.scalatest.funsuite.AnyFunSuite

/** Checks that the `userquery` endpoints are protected by the `LIST_USERS` privilege. */
class UserQueryApiPrivilegeTest extends AnyFunSuite with RestApiTestSuite {
  override protected def beforeAll(): Unit = {
    super.beforeAll()
    loginAsLowPrivilegeUser()
  }

  private lazy val userQueryEndpoint = s"${session.institutionUrl}api/userquery"

  Seq("search", "filtered", "filtered-groups").foreach { endpoint =>
    test(s"$endpoint is forbidden without the LIST_USERS privilege") {
      val url = buildUrl(s"$userQueryEndpoint/$endpoint", Seq("q" -> "*"))
      assertForbidden(session.execute(new GetMethod(url)))
    }
  }

  test("lookup is forbidden without the LIST_USERS privilege") {
    val query = session.mapper.createObjectNode()
    query.putArray("users").add(RestApiSession.UserUuid)
    query.putArray("groups")
    query.putArray("roles")

    assertForbidden(session.executeWithEntity(new PostMethod(s"$userQueryEndpoint/lookup"), query))
  }
}
