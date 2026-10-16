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
import { updateHistoryState } from "../../../tsrc/util/history";

/**
 * The key React Router reads a location's state back from. Restated here rather than exported from
 * the implementation, so that these tests fail if the two ever disagree - that key is the contract
 * `updateHistoryState` relies on, and it is not part of React Router's documented API.
 */
const ROUTER_STATE_KEY = "usr";

const recordedState = () => window.history.state?.[ROUTER_STATE_KEY];

/**
 * State updates as the pages record them, one per page so that they can be combined to show how
 * the writes interact.
 */
const searchOptions = { searchPageOptions: { rowsPerPage: 10 } };
const favouritesTab = { customData: { favouritesType: "searches" } };
const myResourcesPublished = { customData: { myResourcesType: "Published" } };
const myResourcesArchive = { customData: { myResourcesType: "Archive" } };

/**
 * The rest of a History entry, which React Router maintains for its own use.
 */
const routerHistoryEntry = { key: "b4d1e7", idx: 4 };

describe("updateHistoryState", () => {
  beforeEach(() => window.history.replaceState(null, ""));

  it("records the update where React Router reads location state from", () => {
    updateHistoryState(searchOptions);

    expect(recordedState()).toEqual(searchOptions);
  });

  it("merges with what is already recorded, so that pages do not clobber each other", () => {
    // Search records its options, and Favourites then records which tab is showing.
    updateHistoryState(searchOptions);
    updateHistoryState(favouritesTab);

    expect(recordedState()).toEqual({ ...searchOptions, ...favouritesTab });
  });

  it("replaces a property it has already recorded", () => {
    updateHistoryState(myResourcesPublished);
    updateHistoryState(myResourcesArchive);

    expect(recordedState()).toEqual(myResourcesArchive);
  });

  it("preserves the rest of the History state, which React Router also uses", () => {
    window.history.replaceState(routerHistoryEntry, "");

    updateHistoryState(searchOptions);

    expect(window.history.state).toEqual({
      ...routerHistoryEntry,
      [ROUTER_STATE_KEY]: searchOptions,
    });
  });

  it("replaces recorded state that cannot be merged into", () => {
    // Location state may be any value, so what is already there is not necessarily an object.
    window.history.replaceState({ [ROUTER_STATE_KEY]: "not an object" }, "");

    updateHistoryState(favouritesTab);

    expect(recordedState()).toEqual(favouritesTab);
  });

  it("copes with there being no History state yet", () => {
    updateHistoryState(myResourcesArchive);

    expect(recordedState()).toEqual(myResourcesArchive);
  });
});
