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

package com.tle.web.remoting.graphql.schema.conversion

import com.tle.beans.entity.{
  BaseEntity,
  LanguageBundle => LanguageBundleEntity,
  LanguageString => LanguageStringEntity
}
import com.tle.web.remoting.graphql.schema.types.{EntityDetails, LanguageBundle, LanguageString}
import org.scalatest.matchers.{MatchResult, Matcher}

import scala.jdk.CollectionConverters._

/** Custom matchers for checking that GraphQL representations were converted onto Base Entities, for
  * example `entity should matchBaseEntityDetails(expected)`.
  */
trait BaseEntityMatchers {

  /** Matches a Base Entity carrying every field `EntityDetailsConverter.populateBaseEntity` writes.
    */
  def matchBaseEntityDetails(expected: EntityDetails): Matcher[BaseEntity] =
    fieldsMatcher("Base Entity")(baseEntityMismatches(_, expected))

  /** Matches a language bundle entity carrying every string of the expected GraphQL bundle. */
  def matchLanguageBundle(
      expected: LanguageBundle
  ): Matcher[LanguageBundleEntity] =
    fieldsMatcher("Language bundle")(languageBundleMismatches(_, expected))

  /** Builds a matcher which succeeds when `mismatches` finds no differences, and otherwise lists
    * them all in its failure message.
    */
  protected def fieldsMatcher[A](description: String)(mismatches: A => List[String]): Matcher[A] =
    new Matcher[A] {
      override def apply(actual: A): MatchResult = {
        val found = mismatches(actual)
        MatchResult(
          found.isEmpty,
          s"$description did not match: ${found.mkString("; ")}",
          s"$description matched, but was expected not to"
        )
      }
    }

  /** Describes how `field` differs, or `None` if the actual and expected values are equal. */
  protected def mismatch[A](field: String, actual: A, expected: A): Option[String] =
    Option.when(actual != expected)(s"$field was <$actual> but expected <$expected>")

  /** As [[mismatch]], but ignores order while still counting duplicates, as `theSameElementsAs`
    * does - for Java collections such as sets, whose order is not preserved.
    */
  protected def unorderedMismatch(
      field: String,
      actual: java.util.Collection[String],
      expected: List[String]
  ): Option[String] =
    mismatch(field, actual.asScala.toList.sorted, expected.sorted)

  /** As [[mismatch]], but treats a null actual value as `None`, for nullable Java getters. */
  protected def nullableMismatch[A](field: String, actual: A, expected: Option[A]): Option[String] =
    mismatch(field, Option(actual), expected)

  /** Prefixes each of the mismatches found within a nested value with the name of its field. */
  protected def mismatchWithFieldPrefix(field: String, mismatches: List[String]): List[String] =
    mismatches.map(m => s"$field: $m")

  protected def languageBundleMismatches(
      actual: LanguageBundleEntity,
      expected: LanguageBundle
  ): List[String] =
    actual match {
      case null   => List("bundle was null")
      case bundle =>
        // First the bundle itself, then each expected string looked up by its locale.
        List(
          mismatch("id", bundle.getId, expected.id),
          mismatch("strings.size", bundle.getStrings.size, expected.strings.size)
        ).flatten ++
          expected.strings.flatMap { expectedString =>
            languageStringMismatches(bundle.getStrings.get(expectedString.locale), expectedString)
          }
    }

  private def languageStringMismatches(
      actual: LanguageStringEntity,
      expected: LanguageString
  ): List[String] =
    mismatchWithFieldPrefix(
      s"language strings for locale ${expected.locale}]",
      actual match {
        case null   => List("string was null")
        case string =>
          List(
            mismatch("id", string.getId, expected.id),
            mismatch("priority", string.getPriority, expected.priority),
            mismatch("locale", string.getLocale, expected.locale),
            mismatch("text", string.getText, expected.text)
          ).flatten
      }
    )

  private def baseEntityMismatches(actual: BaseEntity, expected: EntityDetails): List[String] =
    List(
      mismatch("id", actual.getId, expected.id),
      mismatch("uuid", actual.getUuid, expected.uuid),
      mismatch("owner", actual.getOwner, expected.owner),
      mismatch("disabled", actual.isDisabled, expected.disabled),
      mismatch("attributes", actual.getAttributes.asScala.toMap, expected.attributes)
    ).flatten ++
      expected.nameBundle.toList.flatMap(b =>
        mismatchWithFieldPrefix("name", languageBundleMismatches(actual.getName, b))
      ) ++
      expected.descriptionBundle.toList.flatMap(b =>
        mismatchWithFieldPrefix("description", languageBundleMismatches(actual.getDescription, b))
      )
}
