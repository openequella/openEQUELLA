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
import { Blocker } from "react-router";

/**
 * Whether a navigation is currently held up waiting on the user, which is the only state in which
 * a `Blocker`'s `proceed` and `reset` are available.
 *
 * React Router types `Blocker` as a discriminated union but does not export the individual
 * members, hence narrowing to the state rather than to a named type.
 */
export const isBlocked = (
  blocker: Blocker,
): blocker is Extract<Blocker, { state: "blocked" }> =>
  blocker.state === "blocked";
