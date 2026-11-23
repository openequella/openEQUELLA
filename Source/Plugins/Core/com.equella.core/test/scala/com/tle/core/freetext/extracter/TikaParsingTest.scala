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

package com.tle.core.freetext.extracter

import org.apache.tika.metadata.{Metadata, Office, TikaCoreProperties}
import org.apache.tika.sax.BodyContentHandler
import org.scalatest.GivenWhenThen
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import scala.util.chaining.scalaUtilChainingOps

class TikaParsingTest extends AnyFunSpec with Matchers with GivenWhenThen {
  private val WordFixture   = "/com/tle/core/freetext/extracter/standard/msword.doc"
  private val WordFileName  = "msword.doc"
  private val WordPageCount = "1"
  private val WordWordCount = "1"

  private def parseWithName(fixture: String, fileName: String): Metadata =
    new Metadata().tap { metadata =>
      metadata.set(TikaCoreProperties.RESOURCE_NAME_KEY, fileName)
      TikaParsing.parse(getClass.getResourceAsStream(fixture), new BodyContentHandler, metadata)
    }

  describe("parse") {
    it("collects the document properties used as attachment metadata") {
      When("a Word document recording its page and word counts is parsed with its file name")
      val metadata = parseWithName(WordFixture, WordFileName)

      Then("those counts are collected")
      metadata.get(Office.PAGE_COUNT) shouldBe WordPageCount
      metadata.get(Office.WORD_COUNT) shouldBe WordWordCount
      And("the supplied file name is kept")
      metadata.get(TikaCoreProperties.RESOURCE_NAME_KEY) shouldBe WordFileName
    }
  }
}
