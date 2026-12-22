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

package io.github.openequella.pages.search

import com.tle.webtests.framework.PageContext
import org.openqa.selenium.By

/** Represents the new Search page in the UI. */
class NewSearchPage(context: PageContext) extends AbstractSearchPage[NewSearchPage](context) {
  private val TITLE = "Search"

  loadedBy = By.xpath(s"//h5[text()='$TITLE']")

  override protected def loadUrl(): Unit = {
    driver.get(context.getBaseUrl + NewSearchPage.Path)
  }
}

object NewSearchPage {

  /** The path of the New UI search page, relative to the institution URL. */
  final val Path = "page/search"
}
