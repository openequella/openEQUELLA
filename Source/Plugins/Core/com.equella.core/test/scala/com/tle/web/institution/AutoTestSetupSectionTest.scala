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

package com.tle.web.institution

import com.tle.core.item.standard.operations.CurrentUserFixture
import com.tle.exceptions.AccessDeniedException
import com.tle.web.sections.SectionInfo
import org.mockito.Mockito.mock
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class AutoTestSetupSectionTest extends AnyFunSpec with Matchers with CurrentUserFixture {

  private def clearData(): Unit =
    new AutoTestSetupSection().clearData(mock(classOf[SectionInfo]))

  // Unit tests run without -Dequella.autotest, so it runs in the production configuration.
  describe("clearData") {
    it("refuses the server administrator outside auto test mode") {
      asSystemUser()

      an[AccessDeniedException] should be thrownBy clearData()
    }
  }
}
