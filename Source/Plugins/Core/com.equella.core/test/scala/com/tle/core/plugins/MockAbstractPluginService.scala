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

package com.tle.core.plugins

import com.tle.core.plugins.impl.PluginServiceImpl
import org.mockito.Mockito.{RETURNS_DEEP_STUBS, mock}

/** A shared mock [[PluginService]] for tests that use the global AbstractPluginService.thisService.
  *
  * Since this field is JVM-wide mutable state and if sbt runs suites in parallel, installing
  * separate mocks can cause suites to overwrite each other's service.
  */
object MockAbstractPluginService {
  lazy val instance: PluginService = mock(classOf[PluginServiceImpl], RETURNS_DEEP_STUBS)

  def install(): Unit = AbstractPluginService.thisService = instance
}
