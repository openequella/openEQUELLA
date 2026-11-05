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
import { waitForElementToBeRemoved } from "@testing-library/react";
import * as E from "fp-ts/Either";
import { sprintf } from "sprintf-js";
import {
  basicPortlet,
  emptyDashboardDetails,
  minimisedPortlet,
  privatePortlet,
  publicHtmlPortlet,
} from "../../../__mocks__/Dashboard.mock";
import { systemUser } from "../../../__mocks__/UserModule.mock";
import { languageStrings } from "../../../tsrc/util/langstrings";
import { clickButton } from "../MuiTestHelpers";
import {
  getPortletContent,
  mockDashboardPageApis,
  openConfirmDialog,
  queryPortletContent,
  renderDashboardPage,
} from "./DashboardPageTestHelper";

const {
  nonSystemUser: { hintForOeq: hintForOeqText },
} = languageStrings.dashboard.welcomeDesc;
const {
  maximise: maximiseText,
  minimise: minimiseText,
  close: closeText,
  delete: deleteText,
  cancel: cancelText,
  ok: okText,
} = languageStrings.common.action;
const {
  close: closeAlertTitle,
  delete: deleteAlertTitle,
  closeAlert,
  deleteAlert,
} = languageStrings.dashboard.portlets.dialog;
const { editDashboard: editDashboardLabel, title: dashboardEditorTitle } =
  languageStrings.dashboard.editor;

const {
  mockGetDashboardDetails,
  mockUpdatePortletPreference,
  mockDeletePortlet,
  mockGetCreatePortletAcl,
  mockGetCreatablePortlets,
} = mockDashboardPageApis();

// A formatted text portlet fetches no data of its own, so tests about the page rather than the
// portlets need no mocks for portlet data. Rendering each portlet type is covered by
// PortletContainer.test.tsx.
const dashboardWithPortlet: OEQ.Dashboard.DashboardDetails = {
  portlets: [publicHtmlPortlet],
};

// Returns a copy of the portlet with its `isMinimised` preference set, as the server returns it
// once that preference is saved.
const withMinimised = (
  portlet: OEQ.Dashboard.BasicPortlet,
  isMinimised: boolean,
): OEQ.Dashboard.BasicPortlet => ({
  ...portlet,
  commonDetails: { ...portlet.commonDetails, isMinimised },
});

describe("<DashboardPage/>", () => {
  beforeEach(() => {
    vi.clearAllMocks();
  });

  it("shows a special welcome message for system user", async () => {
    const partOfWelcomeMessage =
      "To modify or delete Dashboard portlets seen by non-admin openEQUELLA users";

    const { getByText } = await renderDashboardPage(systemUser);
    expect(
      getByText(partOfWelcomeMessage, { exact: false }),
    ).toBeInTheDocument();
  });

  it("shows welcome message if no portlets are configured for non-system users", async () => {
    mockGetDashboardDetails.mockResolvedValueOnce(emptyDashboardDetails);
    mockGetCreatePortletAcl.mockResolvedValueOnce(E.right(false));

    const { getByText } = await renderDashboardPage();
    expect(getByText(hintForOeqText)).toBeInTheDocument();
  });

  it("shows an enhanced welcome message if no portlets are configured for non-system users with CREATE_PORTLET permission", async () => {
    mockGetDashboardDetails.mockResolvedValueOnce(emptyDashboardDetails);

    const { getByText } = await renderDashboardPage();
    expect(
      getByText("add portlets to your dashboard", { exact: false }),
    ).toBeInTheDocument();
  });

  it("displays portlet container when portlets are configured", async () => {
    mockGetDashboardDetails.mockResolvedValueOnce(dashboardWithPortlet);
    const { container } = await renderDashboardPage();

    const portletContainer = container.querySelector(
      "#dashboard-portlet-container",
    );
    expect(portletContainer).toBeInTheDocument();
  });

  it("performs the initial API request", async () => {
    mockGetDashboardDetails.mockResolvedValueOnce(dashboardWithPortlet);
    await renderDashboardPage();

    expect(mockGetDashboardDetails).toHaveBeenCalledTimes(1);
    expect(mockGetCreatablePortlets).toHaveBeenCalledTimes(1);
  });

  it("updates portlet preference when a user maximizes a portlet", async () => {
    mockGetDashboardDetails
      .mockResolvedValueOnce({ portlets: [minimisedPortlet] })
      // The refresh after saving the preference returns the portlet as now maximised.
      .mockResolvedValueOnce({
        portlets: [withMinimised(minimisedPortlet, false)],
      });

    const { container } = await renderDashboardPage();
    const { uuid, isClosed, order, column } = minimisedPortlet.commonDetails;

    // A minimised portlet's content is not initially visible.
    expect(queryPortletContent(container, uuid)).not.toBeInTheDocument();

    await clickButton(container, maximiseText);

    expect(mockUpdatePortletPreference).toHaveBeenCalledWith(uuid, {
      isMinimised: false,
      isClosed,
      order,
      column,
    });
    expect(mockGetDashboardDetails).toHaveBeenCalledTimes(2);
    // After maximising, the content becomes visible.
    expect(getPortletContent(container, uuid)).toBeInTheDocument();
  });

  it("updates portlet preference when a user minimizes a portlet", async () => {
    mockGetDashboardDetails
      .mockResolvedValueOnce({ portlets: [basicPortlet] })
      // The refresh after saving the preference returns the portlet as now minimised.
      .mockResolvedValueOnce({ portlets: [withMinimised(basicPortlet, true)] });

    const { container } = await renderDashboardPage();
    const { uuid, isClosed, order, column } = basicPortlet.commonDetails;

    // A maximised portlet's content is initially visible.
    expect(getPortletContent(container, uuid)).toBeInTheDocument();

    await clickButton(container, minimiseText);

    expect(mockUpdatePortletPreference).toHaveBeenCalledWith(
      basicPortlet.commonDetails.uuid,
      { isMinimised: true, isClosed, order, column },
    );
    expect(mockGetDashboardDetails).toHaveBeenCalledTimes(2);
    // After minimising, the content becomes hidden.
    expect(queryPortletContent(container, uuid)).not.toBeInTheDocument();
  });

  it.each([
    [
      closeText,
      publicHtmlPortlet,
      { title: closeAlertTitle, desc: closeAlert },
    ],
    [
      deleteText,
      privatePortlet,
      { title: deleteAlertTitle, desc: deleteAlert },
    ],
  ])(
    "should open a confirmation dialog with expected title and description when user clicks on '%s' portlet button",
    async (buttonText, mockportlet, dialogDetails) => {
      mockGetDashboardDetails.mockResolvedValueOnce({
        portlets: [mockportlet],
      });

      const page = await renderDashboardPage();
      const { name } = mockportlet.commonDetails;
      const { title, desc } = dialogDetails;

      const dialog = await openConfirmDialog(page, buttonText);
      const dialogTitle = dialog.querySelector("#alert-dialog-title");
      const dialogDesc = dialog.querySelector("#alert-dialog-description");

      expect(dialog).toBeInTheDocument();
      expect(dialogTitle).toHaveTextContent(title);
      expect(dialogDesc).toHaveTextContent(sprintf(desc, name));
    },
  );

  it.each([
    [closeText, publicHtmlPortlet, mockUpdatePortletPreference],
    [deleteText, privatePortlet, mockDeletePortlet],
  ])(
    "should dismiss the %s portlet confirmation dialog when a user clicks on 'Cancel' button",
    async (buttonText, mockPortlet, mockApi) => {
      mockGetDashboardDetails.mockResolvedValueOnce({
        portlets: [mockPortlet],
      });

      const page = await renderDashboardPage();

      const dialog = await openConfirmDialog(page, buttonText);
      await clickButton(dialog, cancelText);
      await waitForElementToBeRemoved(() => page.getByRole("dialog"));

      expect(page.queryByRole("dialog")).not.toBeInTheDocument();
      expect(mockApi).not.toHaveBeenCalled();
      expect(mockGetDashboardDetails).toHaveBeenCalledTimes(1);
    },
  );

  const { uuid, order, column, isMinimised } = publicHtmlPortlet.commonDetails;
  const closeArgs: [string, OEQ.Dashboard.PortletPreference] = [
    uuid,
    {
      order,
      column,
      isMinimised,
      isClosed: true,
    },
  ];
  const deleteArgs: [string] = [privatePortlet.commonDetails.uuid];

  it.each([
    [closeText, mockUpdatePortletPreference, publicHtmlPortlet, closeArgs],
    [deleteText, mockDeletePortlet, privatePortlet, deleteArgs],
  ])(
    "should execute the '%s' action with correct arguments and refresh the dashboard when 'Ok' is clicked",
    async (buttonText, mockApi, portlet, expectedArgs) => {
      mockGetDashboardDetails
        .mockResolvedValueOnce({ portlets: [portlet] })
        // A closed or deleted portlet is no longer part of the refreshed dashboard.
        .mockResolvedValueOnce(emptyDashboardDetails);

      const page = await renderDashboardPage();

      const dialog = await openConfirmDialog(page, buttonText);
      await clickButton(dialog, okText);

      expect(mockApi).toHaveBeenCalledWith(...expectedArgs);
      expect(mockGetDashboardDetails).toHaveBeenCalledTimes(2);
    },
  );

  it("shows 'Edit dashboard' button for non-system user", async () => {
    const { getByRole } = await renderDashboardPage();

    expect(
      getByRole("button", { name: editDashboardLabel }),
    ).toBeInTheDocument();
  });

  it("hides 'Edit dashboard' button for system user", async () => {
    const { queryByRole } = await renderDashboardPage(systemUser);

    expect(
      queryByRole("button", { name: editDashboardLabel }),
    ).not.toBeInTheDocument();
  });

  it("should open Dashboard editor when user clicks on 'Edit dashboard' button", async () => {
    const { container, findByText } = await renderDashboardPage();

    await clickButton(container, editDashboardLabel);
    const editorTitleElement = await findByText(dashboardEditorTitle);

    expect(editorTitleElement).toBeInTheDocument();
  });
});
