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

import com.tle.beans.Institution
import com.tle.common.institution.CurrentInstitution
import com.tle.common.usermanagement.user.CurrentUser
import com.tle.core.item.standard.operations.CurrentUserFixture
import com.tle.exceptions.AccessDeniedException
import com.tle.web.sections.SectionInfo
import org.mockito.Mockito.{mock, never, verify}
import org.scalatest.funspec.AnyFunSpec
import org.scalatest.matchers.should.Matchers

class InstitutionSectionTest extends AnyFunSpec with Matchers with CurrentUserFixture {

  override def afterEach(): Unit =
    try super.afterEach()
    finally CurrentInstitution.remove()

  /** Runs the guard as for a request on the admin site, returning the request's SectionInfo. */
  private def checkSystem(): SectionInfo = {
    val info = mock(classOf[SectionInfo])
    new InstitutionSection().checkSystem(info)
    info
  }

  describe("checkSystem") {
    it("drops the queued events of an anonymous caller") {
      asGuest()

      verify(checkSystem()).clearEventQueue()
    }

    it("drops the queued events of an authenticated user who is not the system user") {
      asOrdinaryUser()
      CurrentUser.getUserState.setAuthenticated(true)

      verify(checkSystem()).clearEventQueue()
    }

    it("drops the queued events of a system user who has not authenticated") {
      asSystemUser()
      // A system user is authenticated on creation, so this state has to be made by hand.
      CurrentUser.getUserState.setAuthenticated(false)

      verify(checkSystem()).clearEventQueue()
    }

    it("lets the events of the system user run") {
      asSystemUser()

      verify(checkSystem(), never()).clearEventQueue()
    }

    it("refuses any request made within an institution") {
      asSystemUser()
      CurrentInstitution.set(new Institution())

      an[AccessDeniedException] should be thrownBy checkSystem()
    }
  }
}
