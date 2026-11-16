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
import { readFileSync } from "node:fs";
import { createContext, runInContext } from "node:vm";
import * as mockData from "./__mocks__/versioncheck_mock_data";

// versioncheck.js is a plain browser script with no exports.
// Load the browser script in a VM context to access its global functions.
// eslint-disable-next-line @eslint-react/naming-convention-context-name -- node:vm context, not a React context
const context = createContext({ console });
const script = readFileSync(
  new URL("../../resources/web/js/versioncheck.js", import.meta.url),
  "utf8",
);
runInContext(script, context);
const { createCheckResult } = context;

describe("versioncheck", () => {
  describe("createCheckResult", () => {
    it("should support major updates", () => {
      const checkResult = createCheckResult("2018.1.0", mockData.mockReleases);
      expect(checkResult.newer).toBe(true);
      expect(checkResult.newerReleases.majorUpdate.major).toBe("2022");
    });

    it("should support minor updates", () => {
      const checkResult = createCheckResult("2019.1.1", mockData.mockReleases);
      expect(checkResult.newer).toBe(true);

      const minorUpdateRelease = checkResult.newerReleases.minorUpdate;
      expect(minorUpdateRelease.major).toBe("2019");
      expect(minorUpdateRelease.minor).toBe("2");
    });

    it("should support patch updates", () => {
      const checkResult = createCheckResult("2019.2.0", mockData.mockReleases);
      expect(checkResult.newer).toBe(true);

      const patchUpdateRelease = checkResult.newerReleases.patchUpdate;
      expect(patchUpdateRelease.major).toBe("2019");
      expect(patchUpdateRelease.minor).toBe("2");
      expect(patchUpdateRelease.patch).toBe("6");
    });

    it("should do nothing when there are no updates", () => {
      const checkResult = createCheckResult("2022.1.0", mockData.mockReleases);
      expect(checkResult.newer).toBe(false);

      expect(checkResult.newerReleases.majorUpdate).toBeNull();
      expect(checkResult.newerReleases.minorUpdate).toBeNull();
      expect(checkResult.newerReleases.patchUpdate).toBeNull();
    });
  });
});
