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

package io.github.openequella

/** The users the test institutions provide for the tests to log in as.
  */
object AutoTestUsers {
  val USERNAME  = "AutoTest"
  val USER_UUID = "adfcaf58-241b-4eca-9740-6a26d1c3dd58"
  // The low privileged user shares AutoTest's password.
  val LOW_PRIVILEGE_USERNAME = "AutoTest_Low_Privileged"
  val PASSWORD               = "automated"
}
