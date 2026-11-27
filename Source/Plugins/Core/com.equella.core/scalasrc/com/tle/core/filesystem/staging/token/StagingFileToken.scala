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

import cats.syntax.either._

import java.time.{DateTimeException, Instant}
import java.util.regex.Pattern

/** A single file within a staging area.
  *
  * @param stagingUuid
  *   the UUID of the staging area
  * @param path
  *   the path of the file within the staging area
  */
final case class StagingFileRef(stagingUuid: String, path: String)

/** Everything a [[StagingFileToken]]'s signature covers: the file it grants access to, and when
  * that access ends.
  *
  * @param file
  *   the staging file the token grants access to
  * @param expiry
  *   when the token stops granting access, to whole-second precision. As every token is issued for
  *   the same lifetime, this also identifies the key that signed it - [[StagingTokenSigner]]
  *   explains how keys are managed.
  */
final case class StagingTokenPayload(file: StagingFileRef, expiry: Instant) {

  /** The content the signature is computed over.
    *
    * Each field is preceded by its length, so a reader always knows exactly where the field ends;
    * digits at the end of a field are counted as part of it, never mistaken for the next length.
    * That makes the encoding unambiguous whatever the fields contain, so no two different payloads
    * share the same content - and a token signed for one file can never verify for another.
    */
  private[token] def signedContent: String =
    Seq(file.stagingUuid, file.path, expiry.getEpochSecond.toString)
      .map(field => s"${field.length}:$field")
      .mkString
}

/** Grants a request access to one staging file without it holding the session that owns the staging
  * area. Issued and checked by [[StagingTokenSigner]].
  *
  * @param payload
  *   what the token grants
  * @param signature
  *   the URL-safe Base64 signature of the payload
  */
final case class StagingFileToken(payload: StagingTokenPayload, signature: String) {

  /** The token as it is carried in the [[StagingFileToken.PARAMETER]] query parameter. The file is
    * not included, as it is already identified by the URL the parameter is attached to.
    */
  def encoded: String =
    Seq(payload.expiry.getEpochSecond, signature)
      .mkString(StagingFileToken.SEPARATOR)
}

object StagingFileToken {

  /** The query parameter that carries an encoded token. Deliberately not `token`, which is the
    * parameter for shared secret single sign-on.
    */
  val PARAMETER = "stagingToken"

  private[token] val SEPARATOR = "."

  /** Rebuilds a token from its encoded form.
    *
    * @param file
    *   the staging file identified by the URL the token arrived on
    * @param encoded
    *   the value of the [[PARAMETER]] query parameter
    * @return
    *   the token, which has yet to be verified, or what is wrong with `encoded` if it is malformed.
    *   The problem never includes the value itself, which is whatever the caller chose to send, so
    *   it is safe to log.
    */
  private[staging] def decode(
      file: StagingFileRef,
      encoded: String
  ): Either[String, StagingFileToken] =
    encoded.split(Pattern.quote(SEPARATOR), -1) match {
      case Array(encodedExpiry, signature) =>
        parseExpiry(encodedExpiry).map(expiry =>
          StagingFileToken(StagingTokenPayload(file, expiry), signature)
        )
      case _ => Left("wrong number of fields")
    }

  private def parseExpiry(encoded: String): Either[String, Instant] =
    encoded.toLongOption
      .toRight("expiry is not a number")
      .flatMap(seconds =>
        Either
          .catchOnly[DateTimeException](Instant.ofEpochSecond(seconds))
          .leftMap(_ => "expiry is out of range")
      )
}
