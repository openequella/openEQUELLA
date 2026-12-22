/*
 * Licensed to The Apereo Foundation under one or more contributor license
 * agreements. See the NOTICE file distributed with this work for additional
 * information regarding copyright ownership.
 *
 * The Apereo Foundation licenses this file to you under the Apache License,
 * Version 2.0, (the "License"); you may not use this file except in compliance
 * with the License. You may obtain a copy of the License at:
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.tle.core.filesystem.staging.token

import com.tle.core.filesystem.staging.StagingFileRef
import com.tle.core.filesystem.staging.token.StagingTokenSigner._
import com.tle.core.guice.Bind
import com.tle.core.replicatedcache.ReplicatedCacheService
import com.tle.core.replicatedcache.ReplicatedCacheService.ReplicatedCache

import java.nio.charset.StandardCharsets.UTF_8
import java.security.{MessageDigest, SecureRandom}
import java.time.temporal.ChronoUnit
import java.time.{Clock, Duration, Instant}
import java.util.Base64
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.inject.{Inject, Singleton}
import scala.jdk.OptionConverters._
import scala.util.{Failure, Success, Try}

/** Signs and verifies [[StagingFileToken]]s, which let a request read one staging file without
  * holding the session that owns the staging area. The harvester relies on them, as it downloads
  * files with no session at all.
  *
  * ==Keys==
  *
  * Tokens are signed with HMAC-SHA256. Time is divided into fixed [[KEY_PERIOD]]s, numbered by the
  * count of whole periods since the epoch (see [[getKeyPeriod]]), and each institution has one
  * random key per period. The keys live in a [[ReplicatedCache]], so every node in a cluster shares
  * them.
  *
  * A period's key is created when the first token of that period is signed. Tokens do not record
  * their period: every token is issued for exactly [[MAX_TOKEN_LIFETIME]], so verification works it
  * out from the expiry.
  *
  * A key is kept for [[KEY_PERIOD]] plus [[MAX_TOKEN_LIFETIME]] from its creation, so a token
  * signed at the very end of a period can still be verified early in the next. Around each period
  * boundary there are therefore two live keys: the new period's, which signs, and the previous
  * period's, which only verifies the tokens it has already signed. Every token a key signed has
  * expired by the time the key does, so keys rotate as the cache expires them, with no further
  * work.
  *
  * Losing a key early - such as when a single node restarts - only invalidates the tokens it
  * signed, and those are short-lived anyway.
  *
  * Two cluster nodes can both find a period's key missing and each create one. If their writes
  * overlap, the cache's uniqueness constraint fails the second, and that node adopts the key that
  * was stored instead. If one write completes before the other starts, though, the second replaces
  * the first, and the tokens already signed with the first fail verification. Preventing that would
  * need an atomic compare-and-set, which [[ReplicatedCache]] does not offer, and it can only affect
  * the first tokens of a period.
  */
@Bind
@Singleton
class StagingTokenSigner @Inject() (replicatedCacheService: ReplicatedCacheService, clock: Clock) {
  private val keys: ReplicatedCache[String] = replicatedCacheService.getCache[String](
    CACHE_ID,
    MAX_LOCAL_KEYS,
    KEY_LIFETIME.toSeconds,
    TimeUnit.SECONDS
  )

  private val random = new SecureRandom()

  /** Signs a token granting access to `file` for the next [[MAX_TOKEN_LIFETIME]].
    *
    * @param file
    *   the staging file to grant access to
    * @return
    *   a signed token for `file`
    */
  def sign(file: StagingFileRef): StagingFileToken = {
    val expiry    = clock.instant().plus(MAX_TOKEN_LIFETIME).truncatedTo(ChronoUnit.SECONDS)
    val payload   = StagingTokenPayload(file, expiry)
    val keyPeriod = getSigningKeyPeriod(expiry)
    val key       = keyFor(keyPeriod)
    val signature = signWithKey(payload, key)

    StagingFileToken(payload, signature)
  }

  /** Checks that a token was signed by this server and has not expired.
    *
    * Verifying never creates a key, and only looks up a key for a token whose expiry is within
    * [[MAX_TOKEN_LIFETIME]] of now - the only expiries this server issues. That is why the lifetime
    * is checked before the signature: the cache remembers a missed lookup as an empty entry, and on
    * a single node enough of those for made-up periods would evict real keys.
    *
    * @param token
    *   the token to check
    * @return
    *   `true` if the token is genuine and current
    */
  def verify(token: StagingFileToken): Boolean =
    isWithinLifetime(token.payload.expiry, clock.instant()) && hasValidSignature(token)

  /** Whether a token with this expiry is current: it has not expired, and its expiry is no later
    * than one this server would issue now.
    */
  private def isWithinLifetime(expiry: Instant, now: Instant): Boolean = {
    val notYetExpired     = now.isBefore(expiry)
    val withinMaxLifetime = !expiry.isAfter(now.plus(MAX_TOKEN_LIFETIME))

    notYetExpired && withinMaxLifetime
  }

  private def hasValidSignature(token: StagingFileToken): Boolean = {
    val keyPeriod = getSigningKeyPeriod(token.payload.expiry)
    existingKey(keyPeriod).exists(isSignedWith(token, _))
  }

  private def isSignedWith(token: StagingFileToken, key: String): Boolean =
    MessageDigest.isEqual(
      signWithKey(token.payload, key).getBytes(UTF_8),
      token.signature.getBytes(UTF_8)
    )

  // Synchronised so that two threads on this node cannot each create a key for the same period.
  private def keyFor(keyPeriod: Long): String = synchronized {
    existingKey(keyPeriod).getOrElse(storeNewKey(keyPeriod))
  }

  /** Stores a new key for the period and returns it - unless another node got there first, in which
    * case its key is returned instead.
    */
  private def storeNewKey(keyPeriod: Long): String = {
    val key = newKey()

    Try(keys.put(keyPeriod.toString, key)) match {
      case Success(_)            => key
      case Failure(writeFailure) =>
        // When two nodes' writes overlap, the cache's uniqueness constraint rejects the second.
        existingKey(keyPeriod).getOrElse(throw writeFailure)
    }
  }

  private def existingKey(keyPeriod: Long): Option[String] =
    keys.get(keyPeriod.toString).toJavaUtil.toScala

  private def newKey(): String = {
    val key = new Array[Byte](KEY_BYTES)
    random.nextBytes(key)
    Base64.getEncoder.encodeToString(key)
  }
}

object StagingTokenSigner {

  /** How long each signing key is used for before the next period's key takes over. */
  val KEY_PERIOD: Duration = Duration.ofHours(1)

  /** How long a token grants access for after it is signed. */
  val MAX_TOKEN_LIFETIME: Duration = Duration.ofMinutes(10)

  /** How long a key is kept for: long enough to verify every token signed with it, even one signed
    * at the very end of its period.
    */
  private val KEY_LIFETIME: Duration = KEY_PERIOD.plus(MAX_TOKEN_LIFETIME)

  private val CACHE_ID = "staging-token-keys"

  /** How many keys each institution holds in memory. Only the current and previous periods' keys
    * can verify a token, but a key is held until [[KEY_LIFETIME]] after it was written, so the key
    * before those may still be held too. The fourth slot is headroom: on a single node the cache is
    * the only copy of a key, so evicting one still in use would reject its tokens.
    */
  private val MAX_LOCAL_KEYS = 4
  private val KEY_BYTES      = 32
  private val HMAC_ALGORITHM = "HmacSHA256"

  /** The key period an instant falls in. */
  def getKeyPeriod(instant: Instant): Long = instant.getEpochSecond / KEY_PERIOD.getSeconds

  /** The key period a token was signed in, which follows from its expiry as every token is issued
    * for exactly [[MAX_TOKEN_LIFETIME]].
    */
  private def getSigningKeyPeriod(expiry: Instant): Long =
    getKeyPeriod(expiry.minus(MAX_TOKEN_LIFETIME))

  private def signWithKey(payload: StagingTokenPayload, key: String): String = {
    val hmacKey   = createHmacKey(key)
    val signature = computeSignature(hmacKey, payload.signedContent)

    encodeSignature(signature)
  }

  /** Keys are stored in standard Base64, as `newKey` writes them. */
  private def createHmacKey(key: String): SecretKeySpec =
    new SecretKeySpec(Base64.getDecoder.decode(key), HMAC_ALGORITHM)

  private def computeSignature(hmacKey: SecretKeySpec, content: String): Array[Byte] = {
    val mac = Mac.getInstance(HMAC_ALGORITHM)
    mac.init(hmacKey)
    mac.doFinal(content.getBytes(UTF_8))
  }

  /** URL-safe and unpadded, as the signature travels in a query parameter. */
  private def encodeSignature(signature: Array[Byte]): String =
    Base64.getUrlEncoder.withoutPadding.encodeToString(signature)
}
