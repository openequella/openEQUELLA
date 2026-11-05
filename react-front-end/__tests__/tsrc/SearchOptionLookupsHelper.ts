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
import * as CollectionsModuleMock from "../../__mocks__/getCollectionsResp";
import * as MimeTypeFilterMock from "../../__mocks__/MimeTypeFilter.mock";
import * as UserModuleMock from "../../__mocks__/UserModule.mock";
import * as CollectionsModule from "../../tsrc/modules/CollectionsModule";
import * as SearchFilterSettingsModule from "../../tsrc/modules/SearchFilterSettingsModule";
import * as UserModule from "../../tsrc/modules/UserModule";

/**
 * Mock the lookups used to resolve owner, collection, and MIME type filters in search options,
 * such as those loaded from a query string or a favourite search.
 *
 * These lookups call their module's REST wrappers internally, making them
 * difficult to intercept with spies. Instead, mock the lookups directly.
 *
 * Collection and MIME type filters are resolved from fixtures, matching the real lookup behaviour.
 * For the owner, always use the first fixture user, since the owner IDs in the test search options do not exist in the fixtures.
 */
export const mockSearchOptionLookups = () => {
  vi.spyOn(UserModule, "findUserById").mockResolvedValue(
    UserModuleMock.users[0],
  );
  vi.spyOn(CollectionsModule, "findCollectionsByUuids").mockImplementation(
    CollectionsModuleMock.findCollectionsByUuids,
  );
  vi.spyOn(
    SearchFilterSettingsModule,
    "getMimeTypeFiltersById",
  ).mockImplementation(MimeTypeFilterMock.getMimeTypeFiltersById);
};
