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

package com.tle.core.freetext.extracter.standard

import com.tle.core.plugins.MockAbstractPluginService
import org.scalatest.{BeforeAndAfterAll, GivenWhenThen}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

import scala.util.Using
import scala.util.chaining.scalaUtilChainingOps

/** Covers the extracters that delegate to Apache Tika, using small real documents. */
class TikaExtractersTest
    extends AnyFunSpec
    with Matchers
    with GivenWhenThen
    with BeforeAndAfterAll {
  private val UnlimitedSize       = Int.MaxValue
  private val ParseDurationMillis = 30000L

  private val WordFixture   = "msword.doc"
  private val WordMime      = "application/msword"
  private val WordContent   = "msword"
  private val ExcelFixture  = "msexcel.xls"
  private val ExcelMime     = "application/vnd.ms-excel"
  private val ExcelContent  = "msexcel"
  private val PdfFixture    = "quokka.pdf"
  private val PdfMime       = "application/pdf"
  private val PdfContent    = "The quokka is a small marsupial found in Western Australia"
  private val TruncatedSize = 10

  override def beforeAll(): Unit = MockAbstractPluginService.install()

  private def extract(
      extracter: AbstractTextExtracterExtension,
      fixture: String,
      mimeType: String,
      maxSize: Int = UnlimitedSize
  ): String =
    Using.resource(getClass.getResourceAsStream(fixture)) { input =>
      new java.lang.StringBuilder()
        .tap(extracter.extractText(mimeType, input, _, maxSize, ParseDurationMillis))
        .toString
    }

  describe("MsWordExtracter") {
    it("extracts the body text of a Word 97-2003 document") {
      extract(new MsWordExtracter, WordFixture, WordMime) should include(WordContent)
    }
  }

  describe("MsExcelExtracter") {
    it("extracts the cell text of an Excel 97-2003 workbook") {
      extract(new MsExcelExtracter, ExcelFixture, ExcelMime) should include(ExcelContent)
    }
  }

  describe("PdfExtracter") {
    it("extracts the text of a PDF") {
      extract(new PdfExtracter, PdfFixture, PdfMime) should include(PdfContent)
    }

    it("truncates to the maximum size rather than failing when the text is longer") {
      Given(s"a PDF whose text is longer than $TruncatedSize characters")
      PdfContent.length should be > TruncatedSize

      When("the text is extracted with that maximum size")
      val text = extract(new PdfExtracter, PdfFixture, PdfMime, TruncatedSize)

      Then("only that many characters come back")
      text.length shouldBe TruncatedSize
      And("they are the start of the document's text")
      PdfContent should startWith(text.trim)
    }
  }
}
