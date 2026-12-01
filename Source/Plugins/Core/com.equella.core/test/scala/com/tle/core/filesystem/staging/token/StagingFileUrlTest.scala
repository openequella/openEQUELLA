package com.tle.core.filesystem.staging.token

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import java.net.URI
import java.time.Instant
import java.util.UUID

class StagingFileUrlTest extends AnyFunSpec with Matchers {
  private val STAGING_UUID = UUID.randomUUID().toString
  private val EXPIRY       = Instant.parse("2026-11-26T10:15:30Z")
  private val SIGNATURE    = "c2lnbmF0dXJl"
  private val INSTITUTION  = URI.create("https://institution.example/inst/")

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

  describe("getSignedPath") {
    it("names the token's file and carries the token") {
      val token = tokenFor("folder/page.html")

      StagingFileUrl.getSignedPath(token) shouldBe
        s"file/$STAGING_UUID/$$/folder/page.html?stagingToken=${token.encoded}"
    }

    it("encodes the file's path, keeping its folders") {
      val token = tokenFor("my folder/page #1.html")

      StagingFileUrl.getSignedPath(token) should startWith(
        s"file/$STAGING_UUID/$$/my%20folder/page%20%231.html?"
      )
    }

    it("gives a URL whose token decodes for the file the URL requests") {
      val token = tokenFor("my folder/page #1.html")

      val url = resolve(StagingFileUrl.getSignedPath(token))

      StagingFileToken.decode(requestedFile(url), encodedTokenIn(url)) shouldBe Right(token)
    }
  }
}
