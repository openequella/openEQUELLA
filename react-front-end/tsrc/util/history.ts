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

/**
 * The key React Router stores a location's state under, within the browser History state.
 */
const ROUTER_STATE_KEY = "usr";

/**
 * Merge `update` into the state recorded against the current History entry, so that returning to
 * this page - with the browser's Back button, for example - can restore it.
 *
 * React Router's `navigate` can carry state, but using it for this would be wrong: on a data
 * router every navigation runs the full route matching and loading pipeline. That is wasted work
 * for what is only bookkeeping, and it leaves the page unable to act on what the user does next.
 * Writing through the History API updates the entry in place and re-renders nothing. React Router
 * reads a location's state back out of this same key, so Back and Forward still restore it.
 *
 * Merging against what is already stored - rather than against a `useLocation()` value - matters
 * because these writes are deliberately invisible to React, so a Location read during render can
 * be behind. Pages contributing different parts of the state therefore do not overwrite each
 * other.
 *
 * @param update The properties to record. Pages read the result back from `useLocation().state`
 *               when they are next entered.
 */
export const updateHistoryState = <T>(update: Partial<T>): void => {
  const current = window.history.state ?? {};
  const recorded = current[ROUTER_STATE_KEY];

  // Location state may be any value - `navigate(to, { state: "anything" })` is legal - so only
  // merge into what is already there when it is something that can be merged with.
  const mergeInto =
    typeof recorded === "object" && recorded !== null ? recorded : {};

  window.history.replaceState(
    { ...current, [ROUTER_STATE_KEY]: { ...mergeInto, ...update } },
    "",
  );
};
