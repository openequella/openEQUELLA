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
import { ReactNode, useRef, useState } from "react";
import {
  createMemoryRouter,
  InitialEntry,
  Location,
  RouterProvider,
  useLocation,
} from "react-router";

/**
 * An arbitrary origin, needed only because the `URL` constructor requires one to resolve a
 * relative path. The value itself is irrelevant - only the pathname, search and hash are kept.
 */
const TEST_ORIGIN = "http://localhost";

/**
 * Build a `Location` for tests of helpers which read one, but which do not render a Router.
 *
 * @param url A relative URL, such as `/page/myresources?myResourcesType=Published`.
 * @param state Optional History state to attach.
 */
export const buildLocation = <S,>(
  url: string,
  state?: S,
): Location<S | null> => {
  const { pathname, search, hash } = new URL(url, TEST_ORIGIN);

  return {
    pathname,
    search,
    hash,
    state: state ?? null,
    key: "default",
  };
};

/**
 * Records where a component under test has navigated to. Created per test, and filled in by
 * rendering `<TrackLocation>` inside the Router.
 */
export interface LocationTracker {
  location?: Location;
}

export const newLocationTracker = (): LocationTracker => ({});

/**
 * Copies the current `Location` into `tracker` as it changes, so that a test can assert on where
 * the component under test has navigated to. Render alongside the component, inside the Router.
 */
export const TrackLocation = ({ tracker }: { tracker: LocationTracker }) => {
  tracker.location = useLocation();
  return null;
};

export interface DataMemoryRouterProps {
  children: ReactNode;
  /**
   * The path pattern the children are mounted at. Defaults to matching anything, which suits a
   * component that does not read route parameters.
   */
  path?: string;
  initialEntries?: InitialEntry[];
}

/**
 * Renders `children` inside an in-memory data router.
 *
 * Needed by any component which reaches `useBlocker` - anything built on `SettingPageTemplate`,
 * for example - because that hook is unavailable under the declarative `MemoryRouter`.
 */
export const DataMemoryRouter = ({
  children,
  path = "*",
  initialEntries,
}: DataMemoryRouterProps) => {
  // The router is built once, as rebuilding it would discard the navigation state under test. The
  // route renders whatever `children` currently are, rather than the ones captured when it was
  // built, so that re-renders of the caller still reach the component under test.
  const childrenRef = useRef(children);
  childrenRef.current = children;

  const [router] = useState(() =>
    createMemoryRouter([{ path, Component: () => childrenRef.current }], {
      initialEntries,
    }),
  );

  return <RouterProvider router={router} />;
};
