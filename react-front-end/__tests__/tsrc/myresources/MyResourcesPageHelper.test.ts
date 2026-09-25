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
import * as OEQ from "@openequella/rest-api-client";
import { buildStorageKey } from "../../../tsrc/modules/BrowserStorageModule";
import { saveSearchPageOptions } from "../../../tsrc/modules/ScrapbookModule";
import {
  getMyResourcesTypeFromQueryParam,
  getSearchPageOptionsFromStorage,
  getSortOrderFromQueryParam,
  getSubStatusFromQueryParam,
  MyResourcesType,
} from "../../../tsrc/myresources/MyResourcesPageHelper";
import { defaultSearchPageOptions } from "../../../tsrc/search/SearchPageHelper";
import { buildLocation } from "../RouterTestHelper";

describe("MyResourcesPageHelper", () => {
  describe("support for Legacy query params", () => {
    it("gets My resources type from Legacy query param", () => {
      const location = buildLocation(
        "http://localhost:8080/fiveo/access/myresources.do?type=modqueue",
      );

      expect(getMyResourcesTypeFromQueryParam(location)).toBe<MyResourcesType>(
        "Moderation queue",
      );
    });

    it("gets Item status from Legacy query param", () => {
      const location = buildLocation(
        "http://localhost:8080/fiveo/access/myresources.do?type=modqueue&mstatus=moderating&status=live",
      );

      expect(getSubStatusFromQueryParam(location)).toStrictEqual<
        OEQ.Common.ItemStatus[]
      >(["MODERATING"]);
    });

    it("gets sort order from Legacy query param", () => {
      const location = buildLocation(
        "http://localhost:8080/fiveo/access/myresources.do?type=modqueue&modsort=lastmod&sort=title&sbsort=datecreated",
      );

      expect(getSortOrderFromQueryParam(location)).toBe<OEQ.Search.SortOrder>(
        "task_lastaction",
      );
    });
  });

  describe("support for New UI query params", () => {
    const baseUrl = "https://oeq/testing/page/myresources";

    it("determines My Resource type via myResourcesType", () => {
      const location = buildLocation(
        baseUrl + "?myResourcesType=All resources",
      );

      expect(getMyResourcesTypeFromQueryParam(location)).toBe<MyResourcesType>(
        "All resources",
      );
    });

    it("ignores unrecognised values for myResourcesType", () => {
      const location = buildLocation(baseUrl + "?myResourcesType=rubbishIn");

      expect(getMyResourcesTypeFromQueryParam(location)).toBeUndefined();
    });

    it("use the item statuses from searchOptions", () => {
      const location = buildLocation(
        baseUrl +
          '?myResourcesType=Moderation+queue&searchOptions={"rowsPerPage"%3A10%2C"currentPage"%3A0%2C"sortOrder"%3A"task_submitted"%2C"rawMode"%3Afalse%2C"status"%3A["MODERATING"%2C"REVIEW"]%2C"searchAttachments"%3Atrue%2C"query"%3A""%2C"collections"%3A[]%2C"lastModifiedDateRange"%3A{}%2C"owner"%3A{"id"%3A"TLE_ADMINISTRATOR"}%2C"mimeTypeFilters"%3A[]%2C"displayMode"%3A"list"%2C"dateRangeQuickModeEnabled"%3Atrue}',
      );

      expect(getSubStatusFromQueryParam(location)).toStrictEqual<
        OEQ.Common.ItemStatus[]
      >(["MODERATING", "REVIEW"]);
    });

    it("uses the sort order from searchOptions", () => {
      const location = buildLocation(
        baseUrl +
          '?myResourcesType=Scrapbook&searchOptions={"rowsPerPage"%3A10%2C"currentPage"%3A0%2C"sortOrder"%3A"datecreated"%2C"rawMode"%3Afalse%2C"status"%3A["PERSONAL"]%2C"searchAttachments"%3Atrue%2C"query"%3A""%2C"collections"%3A[]%2C"lastModifiedDateRange"%3A{}%2C"owner"%3A{"id"%3A"TLE_ADMINISTRATOR"}%2C"mimeTypeFilters"%3A[]%2C"displayMode"%3A"list"%2C"dateRangeQuickModeEnabled"%3Atrue}',
      );

      expect(getSortOrderFromQueryParam(location)).toBe<OEQ.Search.SortOrder>(
        "datecreated",
      );
    });
  });

  describe("interact with session storage", () => {
    const saveDefaultSearchPageOptions = () => {
      const uuid = saveSearchPageOptions(defaultSearchPageOptions);

      return {
        uuid,
        location: buildLocation(
          `http://localhost:8080/page/myresources?type=scrapbook&newUIStateId=${uuid}`,
        ),
      };
    };

    it("gets SearchPageOptions from session storage", () => {
      const { location } = saveDefaultSearchPageOptions();
      const searchPageOptions = getSearchPageOptionsFromStorage(location);

      // Do not compare the parsed object with `defaultSearchPageOptions` because they do have some acceptable differences.
      // Here we only need to check the parsed result is an object, and it has the mandatory field `dateRangeQuickModeEnabled`.
      expect(searchPageOptions).toBeInstanceOf(Object);
      expect(searchPageOptions?.["dateRangeQuickModeEnabled"]).toBeDefined();
    });

    it("logs an error for a failed MD5 hash checking", () => {
      const mockConsoleError = jest
        .spyOn(console, "error")
        .mockImplementationOnce(() => {});

      const { uuid, location } = saveDefaultSearchPageOptions();
      // Mock of data tampering.
      window.sessionStorage.setItem(buildStorageKey(uuid), "abc");

      getSearchPageOptionsFromStorage(location);

      expect(mockConsoleError).toHaveBeenLastCalledWith(
        "SearchPageOptions hash check failed",
      );
    });
  });
});
