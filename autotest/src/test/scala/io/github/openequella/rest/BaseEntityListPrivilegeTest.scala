package io.github.openequella.rest

import org.apache.commons.httpclient.methods.GetMethod
import org.apache.commons.httpclient.{HttpStatus, NameValuePair}
import org.testng.Assert.{assertEquals, assertTrue}
import org.testng.annotations.{DataProvider, Test}

/** The `?privilege=` query parameter of the shared entity list endpoints used to authorise callers
  * in place of the entity's own `LIST_<TYPE>` privilege: whatever was passed replaced the
  * `LIST_<TYPE>` default, and inclusion was then decided per entity by
  * `filterNonGrantedPrivileges(entity, privilege)`.
  *
  * That check passes on any ACL grant of the privilege whose target matches the entity, so a
  * privilege held on `TARGET_EVERYTHING` matched every one of them - and `SEARCH_PAGE`,
  * `DASHBOARD_PAGE`, `HIERARCHY_PAGE` and `VIEW_PORTLET` are granted to `TLE_LOGGED_IN_USER_ROLE`
  * on `TARGET_EVERYTHING` by default. Any authenticated user could therefore enumerate every entity
  * of every type. Supplied privileges are now intersected with the set the privilege tree defines
  * for the entity type, which is what these check.
  */
class BaseEntityListPrivilegeTest extends AbstractRestApiTest {

  /** An entity type with a list endpoint backed by `AbstractBaseEntityResource`.
    *
    * @param path
    *   the path under `api/`
    * @param editPrivilege
    *   this type's `EDIT_<TYPE>` - on its own privilege tree node, and so a legitimate filter, and
    *   granted to the AutoTest account throughout the REST institution. Not derivable from the
    *   path: `course` is `EDIT_COURSE_INFO`, `oauth` is `EDIT_OAUTH_CLIENT`.
    */
  private case class ListEndpoint(path: String, editPrivilege: String) {
    override def toString: String = path
  }

  private val Endpoints = List(
    ListEndpoint("collection", "EDIT_COLLECTION"),
    ListEndpoint("schema", "EDIT_SCHEMA"),
    ListEndpoint("taxonomy", "EDIT_TAXONOMY"),
    ListEndpoint("course", "EDIT_COURSE_INFO"),
    ListEndpoint("workflow", "EDIT_WORKFLOW"),
    ListEndpoint("lti/consumer", "EDIT_LTI_CONSUMER"),
    ListEndpoint("report", "EDIT_REPORT"),
    ListEndpoint("oauth", "EDIT_OAUTH_CLIENT")
  )

  /** Privileges granted to `TLE_LOGGED_IN_USER_ROLE` on `TARGET_EVERYTHING` by default. None
    * belongs to any entity type, so all must be ignored.
    */
  private val PrivilegesGrantedOnEverything =
    List("SEARCH_PAGE", "DASHBOARD_PAGE", "HIERARCHY_PAGE", "VIEW_PORTLET")

  @DataProvider(name = "listEndpoints")
  def listEndpoints(): Array[Array[AnyRef]] = Endpoints.map(e => Array[AnyRef](e)).toArray

  @Test(
    dataProvider = "listEndpoints",
    description = "Every endpoint has entities to list, so that an empty result proves something"
  )
  def everyEndpointHasEntitiesToLeak(endpoint: ListEndpoint): Unit =
    assertTrue(
      listEntities(endpoint.path) > 0,
      s"$endpoint has nothing to list, so its bypass assertions prove nothing"
    )

  @Test(
    dataProvider = "listEndpoints",
    description = "A list endpoint accepts no privilege from outside its own entity type"
  )
  def endpointAcceptsNoOutOfScopePrivilege(endpoint: ListEndpoint): Unit =
    PrivilegesGrantedOnEverything.foreach { privilege =>
      assertEquals(
        listEntitiesWithPrivileges(endpoint.path, privilege),
        0,
        s"$endpoint leaked entities for $privilege"
      )
    }

  @Test(
    dataProvider = "listEndpoints",
    description = "Several out of scope privileges at once do not widen the result either"
  )
  def sprayingOutOfScopePrivilegesIsIgnored(endpoint: ListEndpoint): Unit =
    assertEquals(
      listEntitiesWithPrivileges(endpoint.path, PrivilegesGrantedOnEverything: _*),
      0,
      s"$endpoint leaked entities for a spray of ${PrivilegesGrantedOnEverything.mkString(", ")}"
    )

  @Test(
    dataProvider = "listEndpoints",
    description = "A low privilege user cannot enumerate entities with a globally held privilege"
  )
  def lowPrivilegeUserCannotBypassListPrivilege(endpoint: ListEndpoint): Unit = {
    loginAsLowPrivilegeUser()
    try
      PrivilegesGrantedOnEverything.foreach { privilege =>
        assertEquals(
          listEntitiesWithPrivileges(endpoint.path, privilege),
          0,
          s"$endpoint leaked entities to the low privilege user for $privilege"
        )
      }
    finally
      // Restore the session for the remaining tests in this class.
      login()
  }

  @Test(
    dataProvider = "listEndpoints",
    description = "An unrecognised privilege matches nothing rather than falling back"
  )
  def unrecognisedPrivilegeMatchesNothing(endpoint: ListEndpoint): Unit =
    assertEquals(
      listEntitiesWithPrivileges(endpoint.path, "NOT_A_PRIVILEGE"),
      0,
      s"$endpoint leaked entities for a privilege that does not exist"
    )

  @Test(
    dataProvider = "listEndpoints",
    description = "A privilege belonging to the entity type still filters as before"
  )
  def inScopePrivilegeStillFilters(endpoint: ListEndpoint): Unit =
    assertTrue(
      listEntitiesWithPrivileges(endpoint.path, endpoint.editPrivilege) > 0,
      s"$endpoint returned nothing for its own ${endpoint.editPrivilege}"
    )

  @Test(description = "A mix of in and out of scope privileges keeps only the in scope ones")
  def mixedPrivilegesKeepOnlyTheInScopeOnes(): Unit = {
    val searchable = listEntitiesWithPrivileges("collection", "SEARCH_COLLECTION")
    assertTrue(searchable > 0)
    // Adding an out of scope privilege must neither widen the result set nor empty it.
    assertEquals(
      listEntitiesWithPrivileges("collection", "SEARCH_COLLECTION", "DASHBOARD_PAGE"),
      searchable
    )
  }

  /** List an entity type with no `privilege` parameter, so the `LIST_<TYPE>` default applies. */
  private def listEntities(entity: String): Int = listEntitiesWithPrivileges(entity)

  /** List an entity type filtered by the given privileges.
    *
    * Asks for one page far larger than anything the REST institution holds, so there are no
    * resumption tokens to follow. What these tests are about is which privileges the filter
    * accepts; paging is covered by `BaseEntityAPITest`.
    *
    * @return
    *   the number of entities returned
    */
  private def listEntitiesWithPrivileges(entity: String, privileges: String*): Int = {
    val MAX_PAGE_SIZE = 100 // Large enough to avoid pagination in tests
    val endpoint      = s"${getTestConfig.getInstitutionUrl}api/$entity"

    val request = new GetMethod(endpoint)
    request.setQueryString(
      (privileges.map(new NameValuePair("privilege", _))
        :+ new NameValuePair("length", MAX_PAGE_SIZE.toString)).toArray
    )
    assertEquals(makeClientRequest(request), HttpStatus.SC_OK, endpoint)

    mapper.readTree(request.getResponseBodyAsStream).get("results").size()
  }
}
