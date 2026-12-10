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

package com.tle.core.security.guice

import com.google.inject.AbstractModule
import com.google.inject.matcher.{Matcher, Matchers}
import com.tle.core.security.impl.{SecureOnCallSystem, SystemOnlyInterceptor}

import java.lang.reflect.Method

/** Enforces `@SecureOnCallSystem` for the plugin that installs this module.
  *
  * Register this before any transaction module (such as `HibernateModule`) so unauthorized callers
  * are rejected before opening a database transaction.
  */
class SystemOnlySecurityModule extends AbstractModule {
  import SystemOnlySecurityModule.SECURED_METHODS

  override protected def configure(): Unit =
    bindInterceptor(Matchers.any(), SECURED_METHODS, new SystemOnlyInterceptor)
}

object SystemOnlySecurityModule {
  // Skip compiler-generated bridge methods so the check does not run twice.
  private val SECURED_METHODS: Matcher[Method] = (method: Method) =>
    !method.isSynthetic && method.isAnnotationPresent(classOf[SecureOnCallSystem])
}
