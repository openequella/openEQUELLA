package com.tle.core.filesystem.staging.service

import com.tle.beans.Staging
import com.tle.common.beans.exception.NotFoundException
import com.tle.common.filesystem.handle.StagingFile
import com.tle.common.usermanagement.user.{AnonymousUserState, CurrentUser, DefaultUserState}
import com.tle.core.filesystem.staging.dao.StagingDao
import com.tle.core.filesystem.staging.service.StagingAccessServiceImpl.NOT_FOUND
import com.tle.core.filesystem.staging.{StagingFileRef, StagingFileUrl}
import com.tle.core.filesystem.staging.token.{StagingFileToken, StagingTokenSigner}
import com.tle.core.institution.InstitutionServiceFixtures.{INSTITUTION_URL, mockInstitutionService}
import com.tle.core.item.standard.operations.CurrentUserFixture
import com.tle.core.replicatedcache.{ReplicatedCacheService, TrieMapCache}
import com.tle.exceptions.AccessDeniedException
import org.mockito.ArgumentMatchers.{any, anyLong, anyString}
import org.mockito.Mockito.{mock, verifyNoInteractions, when}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks.forAll
import org.scalatest.prop.Tables.Table

import java.net.URI
import java.time.{Clock, Instant, ZoneOffset}
import java.util.UUID
import java.util.concurrent.TimeUnit
import scala.util.chaining._

class StagingAccessServiceImplTest extends AnyFunSpec with Matchers with CurrentUserFixture {
  private val FILE            = StagingFileRef(UUID.randomUUID().toString, "folder/page.html")
  private val STAGING_AREA    = new StagingFile(FILE.stagingUuid)
  private val OWNER_SESSION   = "owner-session"
  private val OTHER_SESSION   = "other-session"
  private val NOW             = Instant.parse("2026-11-26T10:15:30Z")
  private val MALFORMED_TOKEN = "not-a-token"

  private type Arrangement = Fixture => Unit

  /** The service over mocked staging storage, with a real signer so that tokens are genuinely
    * signed, decoded and verified.
    */
  private class Fixture {
    val stagingService: StagingService = mock(classOf[StagingService])
    val stagingDao: StagingDao         = mock(classOf[StagingDao])
    val signer: StagingTokenSigner     = newSigner()
    val service                        =
      new StagingAccessServiceImpl(stagingService, stagingDao, signer, mockInstitutionService())

    when(stagingService.getStagingFile(FILE.stagingUuid)).thenReturn(STAGING_AREA)

    def stagingAreaOwnedBy(session: String): Unit =
      when(stagingDao.findById(FILE.stagingUuid)).thenReturn(new Staging().tap { staging =>
        staging.setStagingID(FILE.stagingUuid)
        staging.setUserSession(session)
      })

    def tokenFor(file: StagingFileRef): String = signer.sign(file).encoded

    private def newSigner(): StagingTokenSigner = {
      val cacheService = mock(classOf[ReplicatedCacheService])
      when(cacheService.getCache[String](anyString(), anyLong(), anyLong(), any[TimeUnit]()))
        .thenReturn(new TrieMapCache[String])
      new StagingTokenSigner(cacheService, Clock.fixed(NOW, ZoneOffset.UTC))
    }
  }

  private def asUserInSession(session: String): Unit =
    CurrentUser.setUserState(new DefaultUserState().tap(_.setSessionID(session)))

  private def asGuestInSession(session: String): Unit =
    CurrentUser.setUserState(new AnonymousUserState().tap(_.setSessionID(session)))

  private def withNoUser(): Unit = CurrentUser.setUserState(null)

  private def encodedTokenIn(url: URI): String =
    url.getQuery.stripPrefix(s"${StagingFileToken.PARAMETER}=")

  describe("getOwnedStagingArea") {
    it("gives the owning session its staging area") {
      val fixture = new Fixture
      fixture.stagingAreaOwnedBy(OWNER_SESSION)
      asUserInSession(OWNER_SESSION)

      fixture.service.getOwnedStagingArea(FILE.stagingUuid) shouldBe STAGING_AREA
    }

    it("refuses everyone else as not found, all with the same message") {
      val refusals = Table[String, Arrangement](
        ("requester", "arrangement"),
        (
          "another session",
          fixture => {
            fixture.stagingAreaOwnedBy(OWNER_SESSION)
            asUserInSession(OTHER_SESSION)
          }
        ),
        (
          "a guest, even in the owning session",
          fixture => {
            fixture.stagingAreaOwnedBy(OWNER_SESSION)
            asGuestInSession(OWNER_SESSION)
          }
        ),
        (
          "anyone, for a staging area with no owning session",
          fixture => {
            fixture.stagingAreaOwnedBy(null)
            asUserInSession(OWNER_SESSION)
          }
        ),
        ("anyone, for an unknown staging area", _ => asUserInSession(OWNER_SESSION))
      )

      forAll(refusals) { (_, arrange) =>
        val fixture = new Fixture
        arrange(fixture)

        val refusal = the[NotFoundException] thrownBy
          fixture.service.getOwnedStagingArea(FILE.stagingUuid)

        refusal.getMessage shouldBe NOT_FOUND
      }
    }

    it("denies a request with no user before looking anything up") {
      val fixture = new Fixture
      withNoUser()

      an[AccessDeniedException] should be thrownBy fixture.service.getOwnedStagingArea(
        FILE.stagingUuid
      )
      verifyNoInteractions(fixture.stagingDao)
    }
  }

  describe("getStagingFileWithToken") {
    it("gives anyone holding a valid token that one file, even a guest") {
      val fixture = new Fixture
      asGuestInSession(OTHER_SESSION)

      fixture.service.getStagingFileWithToken(FILE, fixture.tokenFor(FILE)) shouldBe
        AuthorisedStagingFile(STAGING_AREA, FILE.path)
    }

    it("refuses a malformed token as not found") {
      val fixture = new Fixture

      a[NotFoundException] should be thrownBy fixture.service.getStagingFileWithToken(
        FILE,
        MALFORMED_TOKEN
      )
    }

    it("refuses a token for another file as not found") {
      val fixture               = new Fixture
      val tokenForDifferentFile = fixture.tokenFor(FILE.copy(path = "other.html"))

      a[NotFoundException] should be thrownBy fixture.service.getStagingFileWithToken(
        FILE,
        tokenForDifferentFile
      )
    }

    it("ignores the session, regardless of token validity") {
      val fixture = new Fixture
      fixture.stagingAreaOwnedBy(OWNER_SESSION)
      asUserInSession(OWNER_SESSION)

      a[NotFoundException] should be thrownBy fixture.service.getStagingFileWithToken(
        FILE,
        MALFORMED_TOKEN
      )
    }

    it("refuses a valid token for a staging area that no longer exists as not found") {
      val fixture = new Fixture
      val removed = FILE.copy(stagingUuid = UUID.randomUUID().toString)
      when(fixture.stagingService.getStagingFile(removed.stagingUuid))
        .thenThrow(new NotFoundException(removed.stagingUuid))

      a[NotFoundException] should be thrownBy fixture.service.getStagingFileWithToken(
        removed,
        fixture.tokenFor(removed)
      )
    }
  }

  describe("getSignedStagingFileUrl") {
    it("gives the file's URL in the institution, signed for that file") {
      val fixture = new Fixture

      fixture.service.getSignedStagingFileUrl(FILE) shouldBe
        URI.create(INSTITUTION_URL + StagingFileUrl.getSignedPath(fixture.signer.sign(FILE)))
    }

    it("gives a URL whose token grants access to the file") {
      val fixture = new Fixture
      val token   = encodedTokenIn(fixture.service.getSignedStagingFileUrl(FILE))

      fixture.service.getStagingFileWithToken(FILE, token) shouldBe
        AuthorisedStagingFile(STAGING_AREA, FILE.path)
    }
  }
}
