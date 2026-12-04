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

package com.tle.core.institution

import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.{mock, when}

import java.net.URI

/** Builders for unit testing code that makes URLs absolute through an [[InstitutionService]]. */
object InstitutionServiceFixtures {

  /** The URL of the institution that [[mockInstitutionService]] stands in for. */
  val INSTITUTION_URL = "https://institution.example/inst/"

  /** An institution service for an institution at [[INSTITUTION_URL]]. It gives that URL as the
    * institution's URI, and institutionalises a path by appending it to that URL.
    */
  def mockInstitutionService(): InstitutionService = {
    val institutionService = mock(classOf[InstitutionService])
    when(institutionService.institutionalise(any[String]()))
      .thenAnswer(invocation => INSTITUTION_URL + invocation.getArgument[String](0))
    when(institutionService.getInstitutionUri).thenReturn(URI.create(INSTITUTION_URL))
    institutionService
  }
}
