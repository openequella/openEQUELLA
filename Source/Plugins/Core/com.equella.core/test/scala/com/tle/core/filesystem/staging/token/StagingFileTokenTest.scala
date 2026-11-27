package com.tle.core.filesystem.staging.token

import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks.forAll
import org.scalatest.prop.Tables.Table

import java.time.Instant
import java.util.UUID

class StagingFileTokenTest extends AnyFunSpec with Matchers {
  private val FILE      = StagingFileRef(UUID.randomUUID().toString, "folder/page.html")
  private val EXPIRY    = Instant.parse("2026-11-26T10:15:30Z")
  private val SIGNATURE = "c2lnbmF0dXJl"
  private val TOKEN     = StagingFileToken(StagingTokenPayload(FILE, EXPIRY), SIGNATURE)

  private def encodedFrom(fields: Any*): String = fields.mkString(StagingFileToken.SEPARATOR)

  describe("decode") {
    it("restores an encoded token") {
      StagingFileToken.decode(FILE, TOKEN.encoded) shouldBe Right(TOKEN)
    }

    it("reports malformed values as problems") {
      val expirySeconds = EXPIRY.getEpochSecond
      val malformed     = Table(
        "encoded",
        "",
        encodedFrom(SIGNATURE),
        encodedFrom(expirySeconds, SIGNATURE, SIGNATURE),
        encodedFrom("expiry", SIGNATURE),
        encodedFrom(Long.MaxValue, SIGNATURE)
      )

      forAll(malformed) { encoded =>
        StagingFileToken.decode(FILE, encoded).isLeft shouldBe true
      }
    }
  }
}
