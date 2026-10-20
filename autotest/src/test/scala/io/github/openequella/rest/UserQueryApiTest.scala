package io.github.openequella.rest

import com.fasterxml.jackson.databind.JsonNode
import com.fasterxml.jackson.databind.node.ObjectNode
import io.github.openequella.Asserts.{assertForbidden, assertNotFound}
import io.github.openequella.Utils.buildUrl
import org.apache.commons.httpclient.HttpStatus
import org.apache.commons.httpclient.methods.{GetMethod, PostMethod}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks._

import scala.jdk.CollectionConverters._

/** Tests for the `userquery` endpoints. */
class UserQueryApiTest extends AnyFunSpec with RestApiTestSuite with Matchers {
  private val AutoGroupId    = "d72eb802-0ea6-4384-907a-341ee60628c0"
  private val OutGroupId     = "33faa43a-fd68-4145-a022-7162215c70a2"
  private val DoNotUseUserId = "fc9629b0-8bb7-5099-edd3-cf7a42c350fa"

  private val SelectGroup0Id = "276eaccc-59bf-4ac0-a50b-a007e0390ccd"
  private val SelectGroup1Id = "dff74147-98b4-34d3-e193-d3eeada6d836"
  // A child of SelectGroup1.
  private val SelectSubGroup1Id = "f975419d-4d58-4848-b3a5-fd85d1d08c41"

  // Both defined by the institution's role wrapper.
  private val TestRole1Id = "beeec3d7-94d1-4718-8e7e-d078d9fa469b"
  private val TestRole2Id = "c98d8989-6497-4bd3-b468-76cfccbe81e3"

  // A query of 'e' matches every user with an 'e' anywhere in their names.
  private val CommonQuery = "e"

  // The entity types `search` and `lookup` deal in, named as in their parameters and results.
  private val EntityTypes = Seq("users", "groups", "roles")

  private lazy val userQueryEndpoint = s"${session.institutionUrl}api/userquery"

  /** The values of `field` across an array of entities. */
  private def valuesOf(entities: JsonNode, field: String): Set[String] =
    entities.elements().asScala.map(_.get(field).asText).toSet

  private def idsOf(entities: JsonNode): Set[String] = valuesOf(entities, "id")

  /** Executes a request expecting success, returning the parsed response body. */
  private def executeForJson(method: GetMethod): JsonNode = {
    session.execute(method) shouldBe HttpStatus.SC_OK
    session.mapper.readTree(method.getResponseBodyAsStream)
  }

  /** Searches the `search` endpoint for `q`, including only the given entity types. */
  private def search(q: String, types: Seq[String] = EntityTypes): JsonNode = {
    val excluded = EntityTypes.diff(types).map(_ -> "false")
    executeForJson(new GetMethod(buildUrl(s"$userQueryEndpoint/search", ("q" -> q) +: excluded)))
  }

  /** Searches one of the filtered endpoints (`filtered` for users, `filtered-groups` for groups)
    * for entities matching `q`, limited by `byGroups` if any are given.
    */
  private def searchFiltered(endpoint: String, q: String, byGroups: String*): GetMethod = {
    val params = ("q" -> q) +: byGroups.map("byGroups" -> _)
    new GetMethod(buildUrl(s"$userQueryEndpoint/$endpoint", params))
  }

  private def filteredUserIds(q: String, byGroups: String*): Set[String] =
    idsOf(executeForJson(searchFiltered("filtered", q, byGroups: _*)))

  private def filteredGroupIds(q: String, byGroups: String*): Set[String] =
    idsOf(executeForJson(searchFiltered("filtered-groups", q, byGroups: _*)))

  /** Builds the body for `lookup`. */
  private def lookupQuery(
      users: Seq[String] = Seq.empty,
      groups: Seq[String] = Seq.empty,
      roles: Seq[String] = Seq.empty
  ): ObjectNode = {
    val query = session.mapper.createObjectNode()
    EntityTypes.zip(Seq(users, groups, roles)).foreach { case (entityType, ids) =>
      val array = query.putArray(entityType)
      ids.foreach(id => array.add(id))
    }
    query
  }

  /** Looks up entities by ID, expecting success and returning the parsed response body. */
  private def lookup(query: ObjectNode): JsonNode = {
    val method = new PostMethod(s"$userQueryEndpoint/lookup")
    session.executeWithEntity(method, query) shouldBe HttpStatus.SC_OK
    session.mapper.readTree(method.getResponseBodyAsStream)
  }

  /** Queries a search endpoint as the low privileged user, returning the HTTP status. */
  private def searchAsLowPrivilegeUser(endpoint: String): Int =
    withLowPrivilegeUser {
      session.execute(new GetMethod(buildUrl(s"$userQueryEndpoint/$endpoint", Seq("q" -> "*"))))
    }

  describe("search") {
    it("includes users, groups and roles by default") {
      val result = search(CommonQuery)

      idsOf(result.get("users")) should contain(RestApiSession.UserUuid)
      idsOf(result.get("groups")) should contain(SelectGroup1Id)
      idsOf(result.get("roles")) should contain(TestRole1Id)
    }

    it("includes only the requested type when the others are excluded") {
      val singleTypeSearches = Table(
        ("entityType", "q", "expectedIds"),
        ("users", "AutoTest", Set(RestApiSession.UserUuid)),
        ("groups", "Select", Set(SelectGroup0Id, SelectGroup1Id, SelectSubGroup1Id)),
        ("roles", "test-role", Set(TestRole1Id, TestRole2Id))
      )

      forEvery(singleTypeSearches) { (entityType, q, expectedIds) =>
        val result = search(q, Seq(entityType))

        idsOf(result.get(entityType)) should contain allElementsOf expectedIds
        EntityTypes.filterNot(_ == entityType).foreach { other =>
          withClue(s"$other: ")(idsOf(result.get(other)) shouldBe empty)
        }
      }
    }

    it("never includes the logged-in user and guest roles") {
      val roleIds = idsOf(search("*", Seq("roles")).get("roles"))

      roleIds should not be empty
      roleIds should contain noneOf ("TLE_LOGGED_IN_USER_ROLE", "TLE_GUEST_USER_ROLE")
    }

    it("is forbidden without the LIST_USERS privilege") {
      assertForbidden(searchAsLowPrivilegeUser("search"))
    }
  }

  describe("filtered") {
    it("returns all matching users when no group filter is given") {
      filteredUserIds(CommonQuery) should have size 11
    }

    it("limits results to members of a single group") {
      filteredUserIds(CommonQuery, AutoGroupId) shouldBe Set(RestApiSession.UserUuid)
    }

    it("limits results to members of any of several groups") {
      filteredUserIds(CommonQuery, AutoGroupId, OutGroupId) shouldBe
        Set(RestApiSession.UserUuid, DoNotUseUserId)
    }

    it("returns 404 when no user matches") {
      assertNotFound(
        session.execute(searchFiltered("filtered", "This user could never possibly exist"))
      )
    }

    it("is forbidden without the LIST_USERS privilege") {
      assertForbidden(searchAsLowPrivilegeUser("filtered"))
    }
  }

  describe("filtered-groups") {
    it("returns all matching groups when no group filter is given") {
      filteredGroupIds("Select") shouldBe Set(SelectGroup0Id, SelectGroup1Id, SelectSubGroup1Id)
    }

    it("limits results to subgroups of the given group") {
      filteredGroupIds("Select", SelectGroup1Id) shouldBe Set(SelectSubGroup1Id)
    }

    it("returns 404 when no group matches") {
      assertNotFound(
        session.execute(searchFiltered("filtered-groups", "This group could never possibly exist"))
      )
    }

    it("is forbidden without the LIST_USERS privilege") {
      assertForbidden(searchAsLowPrivilegeUser("filtered-groups"))
    }
  }

  describe("lookup") {
    it("returns the details of the requested users, groups and roles") {
      val result = lookup(
        lookupQuery(
          users = Seq(RestApiSession.UserUuid),
          groups = Seq(AutoGroupId),
          roles = Seq(TestRole1Id)
        )
      )

      idsOf(result.get("users")) shouldBe Set(RestApiSession.UserUuid)
      valuesOf(result.get("users"), "username") shouldBe Set(RestApiSession.Username)
      idsOf(result.get("groups")) shouldBe Set(AutoGroupId)
      valuesOf(result.get("groups"), "name") shouldBe Set("AutoGroup1")
      idsOf(result.get("roles")) shouldBe Set(TestRole1Id)
      valuesOf(result.get("roles"), "name") shouldBe Set("test-role-1")
    }

    it("omits IDs that match nothing") {
      def unknownId = Seq("unknown")
      val result    = lookup(lookupQuery(users = unknownId, groups = unknownId, roles = unknownId))

      EntityTypes.foreach { entityType =>
        withClue(s"$entityType: ")(idsOf(result.get(entityType)) shouldBe empty)
      }
    }

    it("is forbidden without the LIST_USERS privilege") {
      val query = lookupQuery(users = Seq(RestApiSession.UserUuid))

      withLowPrivilegeUser {
        assertForbidden(
          session.executeWithEntity(new PostMethod(s"$userQueryEndpoint/lookup"), query)
        )
      }
    }
  }
}
