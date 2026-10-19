package io.github.openequella.rest

import io.github.openequella.Utils.{assertForbidden, buildUrl}
import org.apache.commons.httpclient.methods.{GetMethod, PostMethod}
import org.testng.annotations.{AfterMethod, BeforeMethod, DataProvider, Test}

/** Checks that the `userquery` endpoints are protected by the `LIST_USERS` privilege. */
class UserQueryApiPrivilegeTest extends AbstractRestApiTest {
  private val USERQUERY_ENDPOINT = s"${getTestConfig.getInstitutionUrl}api/userquery"

  @BeforeMethod
  def switchToLowPrivilegeUser(): Unit = loginAsLowPrivilegeUser()

  @AfterMethod(alwaysRun = true)
  def switchBackToUser(): Unit = login()

  @DataProvider(name = "searchEndpoints")
  def searchEndpoints: Array[String] = Array("search", "filtered", "filtered-groups")

  @Test(
    dataProvider = "searchEndpoints",
    description = "Search users, groups or roles without the LIST_USERS privilege"
  )
  def searchEndpointsRequireListUsers(endpoint: String): Unit = {
    val url = buildUrl(s"$USERQUERY_ENDPOINT/$endpoint", Seq("q" -> "*"))
    assertForbidden(makeClientRequest(new GetMethod(url)))
  }

  @Test(description = "Look up users, groups and roles without the LIST_USERS privilege")
  def lookupRequiresListUsers(): Unit = {
    val query = mapper.createObjectNode()
    query.putArray("users").add(AbstractRestApiTest.USER_UUID)
    query.putArray("groups")
    query.putArray("roles")

    assertForbidden(
      makeClientRequestWithEntity(new PostMethod(s"$USERQUERY_ENDPOINT/lookup"), query)
    )
  }
}
