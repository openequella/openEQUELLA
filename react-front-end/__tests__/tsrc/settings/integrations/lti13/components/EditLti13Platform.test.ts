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
import { findByText } from "@testing-library/react";
import userEvent from "@testing-library/user-event";
import * as A from "fp-ts/Array";
import { pipe } from "fp-ts/function";

import { platforms } from "../../../../../../__mocks__/Lti13PlatformsModule.mock";

import { generateWarnMsgForMissingIds } from "../../../../../../tsrc/components/securityentitydialog/SecurityEntityHelper";
import { languageStrings } from "../../../../../../tsrc/util/langstrings";
import { mockRoleAndGroupApis } from "../../../../components/securityentitydialog/SelectEntityDialogTestHelper";
import { savePlatform } from "./CreateLti13PlatformTestHelper";
import {
  commonEditLti13PlatformProps,
  renderEditLti13Platform,
} from "./EditLti13PlatformTestHelper";

const {
  security: { rotateKeyPair: rotateKeyPairLabel },
} = languageStrings.settings.integration.lti13PlatformsSettings.editPage;
const { unknownUserHandlingCreate } =
  languageStrings.settings.integration.lti13PlatformsSettings.createPage
    .accessControl;
const { title: generalDetailsTitle } =
  languageStrings.settings.integration.lti13PlatformsSettings.createPage
    .generalDetails;
const { ok: okLabel } = languageStrings.common.action;

mockRoleAndGroupApis();

describe("EditLti13Platform", () => {
  it("loads the existing platform by platformID from URL", async () => {
    const expectedPlatform = platforms[2];
    const updatePlatform = vi.fn();

    const renderResult = await renderEditLti13Platform(
      {
        ...commonEditLti13PlatformProps,
        updatePlatformProvider: updatePlatform,
      },
      // http://blackboard:8200
      "aHR0cDovL2JsYWNrYm9hcmQ6ODIwMA==",
    );
    const { container, findByDisplayValue, findByText } = renderResult;

    // check the UI if it displays the correct value for platform
    const generalDetailsChecks = pipe(
      [
        expectedPlatform.name,
        expectedPlatform.authUrl,
        expectedPlatform.clientId,
        expectedPlatform.keysetUrl,
        expectedPlatform.usernameClaim!,
        expectedPlatform.platformId,
      ],
      A.map(async (expectedValue) =>
        expect(await findByDisplayValue(expectedValue)).toBeInTheDocument(),
      ),
    );
    // other text which are not displayed in input, textarea, or select element
    const otherChecks = pipe(
      [
        //unknown user handling option,
        unknownUserHandlingCreate,
        // ACL Expression
        "Racheal Carlyle [user200]",
      ],
      A.map(async (expectedValue) =>
        expect(await findByText(expectedValue)).toBeInTheDocument(),
      ),
    );
    const uiChecks = [...generalDetailsChecks, ...otherChecks];
    await Promise.all(uiChecks);

    // click save button to see if it can still generate the correct result from initial platform
    await savePlatform(container);

    const result = updatePlatform.mock.lastCall![0];

    expect(result).toEqual(expectedPlatform);
  });

  it.each<[string, "role" | "group", Set<string>]>([
    [
      "UnknownUserDefaultGroups",
      "group",
      new Set(["deletedGroup1", "deletedGroup2"]),
    ],
    ["InstructorRoles", "role", new Set(["deletedRole1"])],
    ["UnknownRoles", "role", new Set(["deletedRole2"])],
  ])(
    "shows warning messages for %s if any %s has been deleted but still selected in platform",
    async (_, entityType, missingIds) => {
      const renderResult = await renderEditLti13Platform(
        commonEditLti13PlatformProps,
        // http://localhost:8100
        "aHR0cDovL2xvY2FsaG9zdDo4MTAw",
      );
      const { findByText } = renderResult;
      const expectedWarnMsg = generateWarnMsgForMissingIds(
        missingIds,
        entityType,
      );

      // The warning only appears once the selected entities have been looked up, so wait for it.
      expect(await findByText(expectedWarnMsg)).toBeInTheDocument();
    },
  );

  it("execute rotateKeyPair function if user confirm the rotate key pair action", async () => {
    const rotateKeyPair = vi.fn();

    const { getByText, getByRole } = await renderEditLti13Platform(
      {
        ...commonEditLti13PlatformProps,
        rotateKeyPairProvider: rotateKeyPair,
      },
      // http://blackboard:8200
      "aHR0cDovL2JsYWNrYm9hcmQ6ODIwMA==",
    );

    // click rotate key pair button
    await userEvent.click(getByText(rotateKeyPairLabel));

    const dialog = getByRole("dialog");
    const okButton = await findByText(dialog, okLabel);
    // click ok button
    await userEvent.click(okButton);

    expect(rotateKeyPair).toHaveBeenCalled();
  });

  it.each([
    [
      "a plain ASCII platform ID",
      "aHR0cHM6Ly9sbXMuZWR1L2E_eA",
      "https://lms.edu/a?x",
    ],
    [
      "a non-Latin-1 platform ID",
      "aHR0cHM6Ly_mtYvor5UuZXhhbXBsZQ",
      "https://测试.example",
    ],
  ])(
    "decodes %s from the URL and renders the edit page",
    async (_, encodedPlatformId, expectedPlatformId) => {
      const getPlatform = vi.fn().mockResolvedValue(platforms[0]);

      const { findByText } = await renderEditLti13Platform(
        {
          ...commonEditLti13PlatformProps,
          getPlatformProvider: getPlatform,
        },
        encodedPlatformId,
      );

      // A failed decode is reported to the error handler and the fetch never runs, so being
      // called at all means the ID was decoded successfully.
      expect(getPlatform).toHaveBeenCalledWith(expectedPlatformId);
      expect(await findByText(generalDetailsTitle)).toBeInTheDocument();
    },
  );
});
