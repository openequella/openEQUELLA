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
  private val UNLIMITED_SIZE        = Int.MaxValue
  private val PARSE_DURATION_MILLIS = 30000L

  private val WORD_FIXTURE   = "msword.doc"
  private val WORD_MIME      = "application/msword"
  private val WORD_CONTENT   = "msword"
  private val EXCEL_FIXTURE  = "msexcel.xls"
  private val EXCEL_MIME     = "application/vnd.ms-excel"
  private val EXCEL_CONTENT  = "msexcel"
  private val PDF_FIXTURE    = "quokka.pdf"
  private val PDF_MIME       = "application/pdf"
  private val PDF_CONTENT    = "The quokka is a small marsupial found in Western Australia"
  private val TRUNCATED_SIZE = 10

  override def beforeAll(): Unit = MockAbstractPluginService.install()

  private def extract(
      extracter: AbstractTextExtracterExtension,
      fixture: String,
      mimeType: String,
      maxSize: Int = UNLIMITED_SIZE
  ): String =
    Using.resource(getClass.getResourceAsStream(fixture)) { input =>
      new java.lang.StringBuilder()
        .tap(extracter.extractText(mimeType, input, _, maxSize, PARSE_DURATION_MILLIS))
        .toString
    }

  describe("MsWordExtracter") {
    it("extracts the body text of a Word 97-2003 document") {
      extract(new MsWordExtracter, WORD_FIXTURE, WORD_MIME) should include(WORD_CONTENT)
    }
  }

  describe("MsExcelExtracter") {
    it("extracts the cell text of an Excel 97-2003 workbook") {
      extract(new MsExcelExtracter, EXCEL_FIXTURE, EXCEL_MIME) should include(EXCEL_CONTENT)
    }
  }

  describe("PdfExtracter") {
    it("extracts the text of a PDF") {
      extract(new PdfExtracter, PDF_FIXTURE, PDF_MIME) should include(PDF_CONTENT)
    }

    it("truncates to the maximum size rather than failing when the text is longer") {
      Given(s"a PDF whose text is longer than $TRUNCATED_SIZE characters")
      PDF_CONTENT.length should be > TRUNCATED_SIZE

      When("the text is extracted with that maximum size")
      val text = extract(new PdfExtracter, PDF_FIXTURE, PDF_MIME, TRUNCATED_SIZE)

      Then("only that many characters come back")
      text.length shouldBe TRUNCATED_SIZE
      And("they are the start of the document's text")
      PDF_CONTENT should startWith(text.trim)
    }
  }
}
