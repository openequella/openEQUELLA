package io.github.openequella.security

import io.github.openequella.Asserts.{assertNotFound, assertOk}
import io.github.openequella.AutoTestUsers
import io.github.openequella.rest.{RestApiSession, RestApiTestSuite}
import org.apache.commons.httpclient.HttpStatus
import org.apache.commons.httpclient.methods.{GetMethod, PostMethod, PutMethod, StringRequestEntity}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.prop.TableDrivenPropertyChecks._

/** Regression test for OEQS-744. A file uploaded to a staging area must be served only to the
  * session that owns the staging area, so that a link to it can't run a script in anyone else's
  * session.
  */
class StagingFileAccessSecurityTest extends AnyFunSpec with RestApiTestSuite {

  private val STAGING_ENDPOINT  = "api/staging/"
  private val STAGING_ID_HEADER = "x-eps-stagingid"
  private val SCRIPT_FILENAME   = "x.html"
  private val SCRIPT            = "<script>alert(document.cookie)</script>"
  private val HTML_CONTENT_TYPE = "text/html"
  private val CHARSET           = "UTF-8"

  /** What stands in place of an item version in a staging file's URL. */
  private val STAGING_VERSION = "$"

  /** Where the moderation dialog used to link a moderator's uploads, before they moved to the file
    * servlet.
    */
  private val OLD_MODERATION_PREVIEW_PATH = s"workflow/message/$STAGING_VERSION/"

  /** What ThumbServlet expects after a staging file's name in a thumbnail URL. */
  private val THUMBNAIL_SUFFIX = ".jpeg"

  // Another user needs their own session: logging in replaces the session's user, and the owner's
  // staging areas are removed with it.
  private lazy val otherUserSession = new RestApiSession(session.institutionUrl)
  private lazy val guestSession     = new RestApiSession(session.institutionUrl)

  // Created by the default test user, whose session owns it.
  private lazy val stagingUuid = createStagingArea()

  private lazy val stagingUrls = Table(
    ("resource", "url"),
    ("a staging file", s"file/$stagingUuid/$STAGING_VERSION/$SCRIPT_FILENAME"),
    (
      "a staging thumbnail",
      s"thumbs/$stagingUuid/$STAGING_VERSION/$SCRIPT_FILENAME$THUMBNAIL_SUFFIX"
    )
  )

  override protected def beforeAll(): Unit = {
    super.beforeAll()
    uploadScript(stagingUuid)
    loginOtherUser()
  }

  // Logging out removes the staging areas the session owns.
  override protected def afterAll(): Unit =
    try otherUserSession.logout()
    finally super.afterAll()

  private def createStagingArea(): String = {
    val create = new PostMethod(session.institutionUrl + STAGING_ENDPOINT)
    assertResult(HttpStatus.SC_CREATED, "Expected a staging area")(session.execute(create))
    create.getResponseHeader(STAGING_ID_HEADER).getValue
  }

  private def uploadScript(uuid: String): Unit = {
    val upload = new PutMethod(s"${session.institutionUrl}$STAGING_ENDPOINT$uuid/$SCRIPT_FILENAME")
    upload.setRequestEntity(new StringRequestEntity(SCRIPT, HTML_CONTENT_TYPE, CHARSET))
    assertOk(session.execute(upload))
  }

  private def loginOtherUser(): Unit = {
    val status =
      otherUserSession.login(AutoTestUsers.LOW_PRIVILEGE_USERNAME, AutoTestUsers.PASSWORD)
    assertOk(status)
  }

  private def getStatus(requester: RestApiSession, url: String): Int =
    requester.execute(new GetMethod(requester.institutionUrl + url))

  describe("A staging area") {
    it("serves its files to the session that owns it") {
      forEvery(stagingUrls)((_, url) => assertOk(getStatus(session, url)))
    }

    it("hides its files from another logged-in user") {
      forEvery(stagingUrls)((_, url) => assertNotFound(getStatus(otherUserSession, url)))
    }

    it("hides its files from a guest") {
      forEvery(stagingUrls)((_, url) => assertNotFound(getStatus(guestSession, url)))
    }

    it("hides its files from another logged-in user at the old moderation preview URL") {
      val url = s"$OLD_MODERATION_PREVIEW_PATH$stagingUuid/$SCRIPT_FILENAME"
      assertNotFound(getStatus(otherUserSession, url))
    }
  }
}
