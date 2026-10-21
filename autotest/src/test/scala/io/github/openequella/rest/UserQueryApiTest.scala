package io.github.openequella.rest

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import io.github.openequella.Asserts.{assertForbidden, assertNotFound, assertOk}
import io.github.openequella.AutoTestUsers
import io.github.openequella.Utils.buildUrl
import org.apache.commons.httpclient.methods.{GetMethod, PostMethod}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks._

import scala.jdk.CollectionConverters._

/** Tests for the `userquery` endpoints. */
class UserQueryApiTest extends AnyFunSpec with RestApiTestSuite with Matchers {
  private val AUTO_GROUP_ID      = "d72eb802-0ea6-4384-907a-341ee60628c0"
  private val OUT_GROUP_ID       = "33faa43a-fd68-4145-a022-7162215c70a2"
  private val DO_NOT_USE_USER_ID = "fc9629b0-8bb7-5099-edd3-cf7a42c350fa"

  private val SELECT_GROUP_0_ID = "276eaccc-59bf-4ac0-a50b-a007e0390ccd"
  private val SELECT_GROUP_1_ID = "dff74147-98b4-34d3-e193-d3eeada6d836"
  // A child of SelectGroup1.
  private val SELECT_SUB_GROUP_1_ID = "f975419d-4d58-4848-b3a5-fd85d1d08c41"

  // Both defined by the institution's role wrapper.
  private val TEST_ROLE_1_ID = "beeec3d7-94d1-4718-8e7e-d078d9fa469b"
  private val TEST_ROLE_2_ID = "c98d8989-6497-4bd3-b468-76cfccbe81e3"

  // A query of 'e' matches every user with an 'e' anywhere in their names.
  private val COMMON_QUERY = "e"

  // The entity types `search` and `lookup` deal in, named as in their parameters and results.
  private val ENTITY_TYPE_USERS  = "users"
  private val ENTITY_TYPE_GROUPS = "groups"
  private val ENTITY_TYPE_ROLES  = "roles"
  private val ENTITY_TYPES       = Seq(ENTITY_TYPE_USERS, ENTITY_TYPE_GROUPS, ENTITY_TYPE_ROLES)

  // The endpoints under test, relative to `userQueryEndpoint`.
  private val ENDPOINT_SEARCH          = "search"
  private val ENDPOINT_FILTERED        = "filtered"
  private val ENDPOINT_FILTERED_GROUPS = "filtered-groups"
  private val ENDPOINT_LOOKUP          = "lookup"
  private val ENDPOINT_TOKENS          = "tokens"

  private lazy val userQueryEndpoint = s"${session.institutionUrl}api/userquery"

  /** The values of `field` across an array of entities. */
  private def valuesOf(entities: JsonNode, field: String): Set[String] =
    entities.elements().asScala.map(_.get(field).asText).toSet

  private def idsOf(entities: JsonNode): Set[String] = valuesOf(entities, "id")

  /** Builds a GET request for `endpoint` with the given query parameters. A new one is needed for
    * each call, as a method can only be executed once.
    */
  private def getRequest(endpoint: String, params: Seq[(String, String)] = Seq.empty): GetMethod =
    new GetMethod(buildUrl(s"$userQueryEndpoint/$endpoint", params))

  /** Builds a request for `lookup`, to be executed with a body from [[lookupQuery]]. */
  private def lookupRequest: PostMethod = new PostMethod(s"$userQueryEndpoint/$ENDPOINT_LOOKUP")

  /** Searches the `search` endpoint for `q`, including only the given entity types. */
  private def search(q: String, types: Seq[String] = ENTITY_TYPES): JsonNode = {
    val excluded = ENTITY_TYPES.diff(types).map(_ -> "false")
    val result   = get(getRequest(ENDPOINT_SEARCH, ("q" -> q) +: excluded))
    assertOk(result.getStatusCode)
    toJsonNode(result)
  }

  /** Builds a filtered request with an optional group restriction. */
  private def filteredRequest(endpoint: String, q: String, byGroups: String*): GetMethod =
    getRequest(endpoint, ("q" -> q) +: byGroups.map("byGroups" -> _))

  /** Builds a request for `filtered`, searching for users matching `q`. */
  private def filteredUsersRequest(q: String, byGroups: String*): GetMethod =
    filteredRequest(ENDPOINT_FILTERED, q, byGroups: _*)

  /** Builds a request for `filtered-groups`, searching for groups matching `q`. */
  private def filteredGroupsRequest(q: String, byGroups: String*): GetMethod =
    filteredRequest(ENDPOINT_FILTERED_GROUPS, q, byGroups: _*)

  private val tokensRequest = getRequest(ENDPOINT_TOKENS)

  /** Returns the IDs from a successful filtered request. */
  private def filteredIds(request: GetMethod): Set[String] = {
    val result = get(request)
    assertOk(result.getStatusCode)
    idsOf(toJsonNode(result))
  }

  private def filteredUserIds(q: String, byGroups: String*): Set[String] =
    filteredIds(filteredUsersRequest(q, byGroups: _*))

  private def filteredGroupIds(q: String, byGroups: String*): Set[String] =
    filteredIds(filteredGroupsRequest(q, byGroups: _*))

  /** Builds the body for `lookup`. */
  private def lookupQuery(
      users: Seq[String] = Seq.empty,
      groups: Seq[String] = Seq.empty,
      roles: Seq[String] = Seq.empty
  ): ObjectNode = {
    val query = session.mapper.createObjectNode()
    ENTITY_TYPES.zip(Seq(users, groups, roles)).foreach { case (entityType, ids) =>
      val array = query.putArray(entityType)
      ids.foreach(id => array.add(id))
    }
    query
  }

  /** Looks up entities by ID, expecting success and returning the parsed response body. */
  private def lookup(query: ObjectNode): JsonNode = {
    val result = post(lookupRequest, query)
    assertOk(result.getStatusCode)
    toJsonNode(result)
  }

  /** Queries a search endpoint as the low privileged user, returning the HTTP status. */
  private def searchAsLowPrivilegeUser(endpoint: String): Int =
    withLowPrivilegeUser {
      get(getRequest(endpoint, Seq("q" -> "*"))).getStatusCode
    }

  describe("search") {
    it("includes users, groups and roles by default") {
      val result = search(COMMON_QUERY)

      idsOf(result.get(ENTITY_TYPE_USERS)) should contain(AutoTestUsers.USER_UUID)
      idsOf(result.get(ENTITY_TYPE_GROUPS)) should contain(SELECT_GROUP_1_ID)
      idsOf(result.get(ENTITY_TYPE_ROLES)) should contain(TEST_ROLE_1_ID)
    }

    it("includes only the requested type when the others are excluded") {
      val singleTypeSearches = Table(
        ("entityType", "q", "expectedIds"),
        (ENTITY_TYPE_USERS, "AutoTest", Set(AutoTestUsers.USER_UUID)),
        (
          ENTITY_TYPE_GROUPS,
          "Select",
          Set(SELECT_GROUP_0_ID, SELECT_GROUP_1_ID, SELECT_SUB_GROUP_1_ID)
        ),
        (ENTITY_TYPE_ROLES, "test-role", Set(TEST_ROLE_1_ID, TEST_ROLE_2_ID))
      )

      forEvery(singleTypeSearches) { (entityType, q, expectedIds) =>
        val result = search(q, Seq(entityType))

        idsOf(result.get(entityType)) should contain allElementsOf expectedIds
        ENTITY_TYPES.filterNot(_ == entityType).foreach { other =>
          withClue(s"$other: ")(idsOf(result.get(other)) shouldBe empty)
        }
      }
    }

    it("never includes the logged-in user and guest roles") {
      val roleIds = idsOf(search("*", Seq(ENTITY_TYPE_ROLES)).get(ENTITY_TYPE_ROLES))

      roleIds should not be empty
      roleIds should contain noneOf ("TLE_LOGGED_IN_USER_ROLE", "TLE_GUEST_USER_ROLE")
    }

    it("is forbidden without the LIST_USERS privilege") {
      assertForbidden(searchAsLowPrivilegeUser(ENDPOINT_SEARCH))
    }
  }

  describe("filtered") {
    it("returns all matching users when no group filter is given") {
      filteredUserIds(COMMON_QUERY) should have size 11
    }

    it("limits results to members of a single group") {
      filteredUserIds(COMMON_QUERY, AUTO_GROUP_ID) shouldBe Set(AutoTestUsers.USER_UUID)
    }

    it("limits results to members of any of several groups") {
      filteredUserIds(COMMON_QUERY, AUTO_GROUP_ID, OUT_GROUP_ID) shouldBe
        Set(AutoTestUsers.USER_UUID, DO_NOT_USE_USER_ID)
    }

    it("returns 404 when no user matches") {
      val result = get(filteredUsersRequest("This user could never possibly exist"))

      assertNotFound(result.getStatusCode)
    }

    it("is forbidden without the LIST_USERS privilege") {
      assertForbidden(searchAsLowPrivilegeUser(ENDPOINT_FILTERED))
    }
  }

  describe("filtered-groups") {
    it("returns all matching groups when no group filter is given") {
      filteredGroupIds("Select") shouldBe Set(
        SELECT_GROUP_0_ID,
        SELECT_GROUP_1_ID,
        SELECT_SUB_GROUP_1_ID
      )
    }

    it("limits results to subgroups of the given group") {
      filteredGroupIds("Select", SELECT_GROUP_1_ID) shouldBe Set(SELECT_SUB_GROUP_1_ID)
    }

    it("returns 404 when no group matches") {
      val result = get(filteredGroupsRequest("This group could never possibly exist"))

      assertNotFound(result.getStatusCode)
    }

    it("is forbidden without the LIST_USERS privilege") {
      assertForbidden(searchAsLowPrivilegeUser(ENDPOINT_FILTERED_GROUPS))
    }
  }

  describe("lookup") {
    it("returns the details of the requested users, groups and roles") {
      val result = lookup(
        lookupQuery(
          users = Seq(AutoTestUsers.USER_UUID),
          groups = Seq(AUTO_GROUP_ID),
          roles = Seq(TEST_ROLE_1_ID)
        )
      )

      idsOf(result.get(ENTITY_TYPE_USERS)) shouldBe Set(AutoTestUsers.USER_UUID)
      valuesOf(result.get(ENTITY_TYPE_USERS), "username") shouldBe Set(AutoTestUsers.USERNAME)
      idsOf(result.get(ENTITY_TYPE_GROUPS)) shouldBe Set(AUTO_GROUP_ID)
      valuesOf(result.get(ENTITY_TYPE_GROUPS), "name") shouldBe Set("AutoGroup1")
      idsOf(result.get(ENTITY_TYPE_ROLES)) shouldBe Set(TEST_ROLE_1_ID)
      valuesOf(result.get(ENTITY_TYPE_ROLES), "name") shouldBe Set("test-role-1")
    }

    it("omits IDs that match nothing") {
      def unknownId = Seq("unknown")
      val result    = lookup(lookupQuery(users = unknownId, groups = unknownId, roles = unknownId))

      ENTITY_TYPES.foreach { entityType =>
        withClue(s"$entityType: ")(idsOf(result.get(entityType)) shouldBe empty)
      }
    }

    it("is forbidden without the LIST_USERS privilege") {
      val query = lookupQuery(users = Seq(AutoTestUsers.USER_UUID))

      withLowPrivilegeUser {
        assertForbidden(post(lookupRequest, query).getStatusCode)
      }
    }
  }

  describe("tokens") {
    it("returns the IDs of the institution's shared secrets") {
      val result = get(tokensRequest)
      toJsonNode(result).elements().asScala.map(_.asText).toList shouldBe List("token", "moodle")
    }

    it("is forbidden without the LIST_USERS privilege") {
      withLowPrivilegeUser {
        assertForbidden(get(tokensRequest).getStatusCode)
      }
    }
  }
}
