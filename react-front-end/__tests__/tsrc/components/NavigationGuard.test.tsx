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
import { render } from "@testing-library/react";
import * as NavigationGuardModule from "../../../tsrc/components/NavigationGuard";
import { createMemoryRouter, RouterProvider } from "react-router";

const mockBlockNavigationWithBrowser = jest.spyOn(
  NavigationGuardModule,
  "blockNavigationWithBrowser",
);

describe("<NavigationGuard />", () => {
  // The guard now restores whatever handler it found, so each test needs a known starting point.
  afterEach(() => {
    window.onbeforeunload = null;
  });

  // 'useBlocker' only works inside a data router, so the guard is rendered within one.
  const renderComponent = (when: boolean) => {
    const router = createMemoryRouter([
      {
        path: "*",
        element: <NavigationGuardModule.NavigationGuard when={when} />,
      },
    ]);

    return render(<RouterProvider router={router} />);
  };

  it("should call blockNavigationWithBrowser once when the component first mounts", () => {
    renderComponent(true);
    expect(mockBlockNavigationWithBrowser).toHaveBeenCalledTimes(1);
  });

  it("should set 'window.onbeforeunload' to null when the component unmounts", () => {
    const component = renderComponent(true);
    component.unmount();
    expect(window.onbeforeunload).toBeNull();
  });
});
