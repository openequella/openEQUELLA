package com.tle.core.filesystem.staging.token

import com.tle.core.filesystem.staging.StagingFileRef
import com.tle.core.filesystem.staging.token.StagingTokenSigner.{
  KEY_PERIOD,
  MAX_TOKEN_LIFETIME,
  getKeyPeriod
}
import com.tle.core.replicatedcache.{ReplicatedCacheService, TrieMapCache}
import org.mockito.ArgumentMatchers.{any, anyLong, anyString}
import org.mockito.Mockito.{
  clearInvocations,
  doAnswer,
  doThrow,
  mock,
  never,
  spy,
  times,
  verify,
  when
}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers
import org.scalatest.prop.TableDrivenPropertyChecks.forAll
import org.scalatest.prop.Tables.Table

import java.time.{Clock, Duration, Instant, ZoneOffset}
import java.util.UUID
import java.util.concurrent.TimeUnit

class StagingTokenSignerTest extends AnyFunSpec with Matchers {
  private val FILE       = StagingFileRef(UUID.randomUUID().toString, "folder/page.html")
  private val SIGNED_AT  = Instant.parse("2026-11-26T10:15:30Z")
  private val ONE_SECOND = Duration.ofSeconds(1)

  private val WRITE_FAILURE = new IllegalStateException("Duplicate key")

  private type Tampering = StagingFileToken => StagingFileToken

  /** A key store standing in for one institution's replicated cache, with signers created at any
    * instant all sharing it - as the nodes of a cluster, or one node over time, would.
    */
  private class KeyStore {
    val keys: TrieMapCache[String] = spy(new TrieMapCache[String])

    private def signerAt(instant: Instant): StagingTokenSigner = {
      val cacheService = mock(classOf[ReplicatedCacheService])
      when(cacheService.getCache[String](anyString(), anyLong(), anyLong(), any[TimeUnit]()))
        .thenReturn(keys)
      new StagingTokenSigner(cacheService, Clock.fixed(instant, ZoneOffset.UTC))
    }

    def signedAt(instant: Instant): StagingFileToken = signerAt(instant).sign(FILE)

    def verifiedAt(instant: Instant, token: StagingFileToken): Boolean =
      signerAt(instant).verify(token)

    /** Makes the next key write fail because another node, signing at `instant`, has just stored
      * its own key - as the cache's uniqueness constraint does when two nodes' writes overlap.
      */
    def loseNextWriteToNodeSigningAt(instant: Instant): Unit =
      doAnswer { _ =>
        signedAt(instant)
        throw WRITE_FAILURE
      }.doCallRealMethod().when(keys).put(anyString(), anyString())

    def failWrites(): Unit = doThrow(WRITE_FAILURE).when(keys).put(anyString(), anyString())
  }

  private def startOfPeriod(keyPeriod: Long): Instant =
    Instant.ofEpochSecond(keyPeriod * KEY_PERIOD.getSeconds)

  private def withPayload(change: StagingTokenPayload => StagingTokenPayload): Tampering =
    token => token.copy(payload = change(token.payload))

  private def withFile(change: StagingFileRef => StagingFileRef): Tampering =
    withPayload(payload => payload.copy(file = change(payload.file)))

  describe("verify") {
    it("accepts a token it signed") {
      val store = new KeyStore
      val token = store.signedAt(SIGNED_AT)

      store.verifiedAt(SIGNED_AT, token) shouldBe true
    }

    it("accepts a token until it expires") {
      val store = new KeyStore
      val token = store.signedAt(SIGNED_AT)

      store.verifiedAt(token.payload.expiry.minus(ONE_SECOND), token) shouldBe true
    }

    it("rejects a token once it has expired") {
      val store = new KeyStore
      val token = store.signedAt(SIGNED_AT)

      store.verifiedAt(token.payload.expiry, token) shouldBe false
    }

    it("accepts a token signed at the end of one key period once the next has begun") {
      val nextPeriodStart = startOfPeriod(getKeyPeriod(SIGNED_AT) + 1)
      val store           = new KeyStore
      val token           = store.signedAt(nextPeriodStart.minus(ONE_SECOND))

      store.verifiedAt(nextPeriodStart.plus(ONE_SECOND), token) shouldBe true
    }

    it("rejects a token whose key has been lost") {
      val store = new KeyStore
      val token = store.signedAt(SIGNED_AT)
      store.keys.clear()

      store.verifiedAt(SIGNED_AT, token) shouldBe false
    }

    it("rejects a token signed with a different key") {
      val store = new KeyStore
      store.signedAt(SIGNED_AT)
      val foreignToken = new KeyStore().signedAt(SIGNED_AT)

      store.verifiedAt(SIGNED_AT, foreignToken) shouldBe false
    }

    it("rejects a token that has been tampered with") {
      val tamperings = Table[String, Tampering](
        ("changed", "tampering"),
        ("signature", token => token.copy(signature = token.signature.reverse)),
        ("staging UUID", withFile(_.copy(stagingUuid = UUID.randomUUID().toString))),
        ("path", withFile(_.copy(path = "other.html"))),
        ("expiry", withPayload(payload => payload.copy(expiry = payload.expiry.minus(ONE_SECOND))))
      )
      val store = new KeyStore
      val token = store.signedAt(SIGNED_AT)

      forAll(tamperings) { (_, tampering) =>
        store.verifiedAt(SIGNED_AT, tampering(token)) shouldBe false
      }
    }

    it("never creates a key") {
      val store        = new KeyStore
      val foreignToken = new KeyStore().signedAt(SIGNED_AT)

      store.verifiedAt(SIGNED_AT, foreignToken)

      verify(store.keys, never()).put(anyString(), anyString())
    }

    it("does not look up a key for a token claiming more than the maximum lifetime") {
      val store         = new KeyStore
      val overlongToken =
        withPayload(payload => payload.copy(expiry = payload.expiry.plus(ONE_SECOND)))(
          store.signedAt(SIGNED_AT)
        )
      clearInvocations(store.keys)

      store.verifiedAt(SIGNED_AT, overlongToken)

      verify(store.keys, never()).get(anyString())
    }
  }

  describe("sign") {
    it("uses one key for every token in a key period") {
      val store = new KeyStore

      store.signedAt(SIGNED_AT)
      store.signedAt(SIGNED_AT.plus(MAX_TOKEN_LIFETIME))

      verify(store.keys, times(1)).put(anyString(), anyString())
    }

    it("uses a new key in each key period") {
      val store = new KeyStore

      store.signedAt(SIGNED_AT)
      store.signedAt(SIGNED_AT.plus(KEY_PERIOD))

      verify(store.keys, times(2)).put(anyString(), anyString())
    }

    it("adopts the key another node stored when that node's write beats its own") {
      val store = new KeyStore
      store.loseNextWriteToNodeSigningAt(SIGNED_AT)

      val token = store.signedAt(SIGNED_AT)

      store.verifiedAt(SIGNED_AT, token) shouldBe true
    }

    it("fails when its key cannot be stored and no other key was") {
      val store = new KeyStore
      store.failWrites()

      the[IllegalStateException] thrownBy store.signedAt(SIGNED_AT) shouldBe WRITE_FAILURE
    }
  }
}
