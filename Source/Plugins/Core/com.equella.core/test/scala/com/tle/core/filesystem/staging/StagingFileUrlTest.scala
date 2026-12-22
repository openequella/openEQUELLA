package com.tle.core.filesystem.staging

import com.tle.core.filesystem.staging.token.{StagingFileToken, StagingTokenPayload}
import com.tle.core.institution.InstitutionServiceFixtures.INSTITUTION_URL
import com.tle.core.services.FileSystemService
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import java.net.URI
import java.time.Instant
import java.util.UUID

class StagingFileUrlTest extends AnyFunSpec with Matchers {
  private val STAGING_UUID = UUID.randomUUID().toString
  private val EXPIRY       = Instant.parse("2026-11-26T10:15:30Z")
  private val SIGNATURE    = "c2lnbmF0dXJl"
  private val INSTITUTION  = URI.create(INSTITUTION_URL)
  private val PLAIN_PATH   = "folder/page.html"

  private val THUMBNAIL_EXTENSION = FileSystemService.THUMBNAIL_EXTENSION

  /** A path with characters that must be encoded in a URL, including a `#`. */
  private val AWKWARD_PATH = "my folder/page #1.html"

  private def tokenFor(path: String): StagingFileToken =
    StagingFileToken(StagingTokenPayload(StagingFileRef(STAGING_UUID, path), EXPIRY), SIGNATURE)

  private def resolve(signedPath: String): URI = INSTITUTION.resolve(signedPath)

  /** The staging file a request for `url` asks for, read as the file servlet reads it. */
  private def requestedFile(url: URI): StagingFileRef = {
    val stagingPrefix = s"${INSTITUTION.getPath}file/$STAGING_UUID/$$/"
    StagingFileRef(STAGING_UUID, url.getPath.stripPrefix(stagingPrefix))
  }

  private def encodedTokenIn(url: URI): String =
    url.getQuery.stripPrefix(s"${StagingFileToken.PARAMETER}=")

  describe("isStagingVersion") {
    it("recognises the version that marks a staging file") {
      StagingFileUrl.isStagingVersion("$") shouldBe true
    }

    it("rejects an item version") {
      StagingFileUrl.isStagingVersion("1") shouldBe false
    }
  }

  describe("getPath") {
    it("names the staging area and the file") {
      val file = StagingFileRef(STAGING_UUID, PLAIN_PATH)

      StagingFileUrl.getPath(file) shouldBe s"file/$STAGING_UUID/$$/$PLAIN_PATH"
    }

    it("encodes the file's path, keeping its folders") {
      val file = StagingFileRef(STAGING_UUID, AWKWARD_PATH)

      StagingFileUrl.getPath(file) shouldBe s"file/$STAGING_UUID/$$/my%20folder/page%20%231.html"
    }
  }

  describe("getThumbnailPath") {
    it("names the staging area and the file, with the thumbnail extension") {
      val file = StagingFileRef(STAGING_UUID, PLAIN_PATH)

      StagingFileUrl.getThumbnailPath(file) shouldBe
        s"thumbs/$STAGING_UUID/$$/$PLAIN_PATH$THUMBNAIL_EXTENSION"
    }

    it("encodes the file's path, keeping its folders") {
      val file = StagingFileRef(STAGING_UUID, AWKWARD_PATH)

      StagingFileUrl.getThumbnailPath(file) shouldBe
        s"thumbs/$STAGING_UUID/$$/my%20folder/page%20%231.html$THUMBNAIL_EXTENSION"
    }
  }

  describe("getSignedPath") {
    it("names the token's file and carries the token") {
      val token = tokenFor(PLAIN_PATH)

      StagingFileUrl.getSignedPath(token) shouldBe
        s"file/$STAGING_UUID/$$/$PLAIN_PATH?stagingToken=${token.encoded}"
    }

    it("gives a URL whose token decodes for the file the URL requests") {
      val token = tokenFor(AWKWARD_PATH)

      val url = resolve(StagingFileUrl.getSignedPath(token))

      StagingFileToken.decode(requestedFile(url), encodedTokenIn(url)) shouldBe Right(token)
    }
  }
}
