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

import { ThemeProvider } from "@mui/material";

import * as OEQ from "@openequella/rest-api-client";
import { pipe } from "fp-ts/function";
import * as React from "react";
import { ReactNode, useCallback, useEffect, useState } from "react";
import { createBrowserRouter, RouterProvider } from "react-router";
import { getRouterBaseName } from "../AppConfig";
import MessageInfo from "../components/MessageInfo";
import { getOeqTheme } from "../modules/ThemeModule";
import { getCurrentUserDetails } from "../modules/UserModule";
import { startHeartbeat } from "../util/heartbeat";
import { simpleMatch } from "../util/match";
import type { EntryPage } from "./index";

const SettingsPage = React.lazy(() => import("../settings/SettingsPage"));
const SearchPage = React.lazy(() => import("../search/SearchPage"));
const AdvancedSearchPage = React.lazy(
  () => import("../search/AdvancedSearchPage"),
);
const IndexPage = React.lazy(() => import("./IndexPage"));
const MyResourcesPage = React.lazy(
  () => import("../myresources/MyResourcesPage"),
);
const RootHierarchyPage = React.lazy(
  () => import("../hierarchy/RootHierarchyPage"),
);
const HierarchyBrowsePage = React.lazy(
  () => import("../hierarchy/BrowseHierarchyPage"),
);
const FavouritesPage = React.lazy(() => import("../favourites/FavouritesPage"));

interface NewPageProps {
  /**
   * A New UI page such as SearchPage.tsx.
   */
  children: ReactNode;
}

/**
 * A wrapper component which is typically used in the environment where Old UI and New UI pages
 * are mixed.
 */
/**
 * Supplies the page an entry point is showing to the route below, so that the router itself can be
 * built once and never rebuilt.
 */
const NewPageContent = React.createContext<ReactNode>(null);

/**
 * The router for an Old UI entry page, created on first use and reused thereafter.
 *
 * It deliberately does not live in a ref or in state. `createBrowserRouter` initialises the router
 * as it builds it, which subscribes it to `popstate`; React may discard a render without ever
 * committing it - these pages are lazy, so the first render suspends - and anything built during
 * that render would be thrown away while still listening. Holding it here means at most one is
 * ever made, whichever renders are discarded along the way.
 */
let entryPageRouter: ReturnType<typeof createBrowserRouter> | undefined;

const getEntryPageRouter = () =>
  (entryPageRouter ??= createBrowserRouter(
    [{ path: "*", Component: () => React.useContext(NewPageContent) }],
    { basename: getRouterBaseName() },
  ));

const NewPage = ({ children }: NewPageProps) => (
  <ThemeProvider theme={getOeqTheme()}>
    <NewPageContent.Provider value={children}>
      <RouterProvider router={getEntryPageRouter()} />
    </NewPageContent.Provider>
  </ThemeProvider>
);

interface AppProps {
  entryPage: EntryPage;
}

const nop = () => {};

export interface AppContextProps {
  /**
   * Function to handle a variety of unknown errors thrown from any component of the APP.
   */
  appErrorHandler: (error: Error | string) => void;
  /**
   * Details of the current user.
   */
  currentUser: OEQ.LegacyContent.CurrentUserDetails | undefined;
  /**
   * Function to refresh the current user.
   */
  refreshUser: () => Promise<void>;
}

/**
 * This is the very top level Context and it provides
 * 1. An error handler for the whole APP.
 * 2. Details of the current user.
 * 3. Function to refresh the current user.
 */
export const AppContext = React.createContext<AppContextProps>({
  appErrorHandler: nop,
  currentUser: undefined,
  refreshUser: () => Promise.resolve(),
});

/**
 * HOC function to inject what AppContext provides to a component. Typically used with a class component.
 * For functional components, use `useContext` to access the Context.
 *
 * @param Page A class component
 */
export const withAppContext =
  <T,>(
    Page: React.ComponentType<T & AppContextProps>,
  ): ((props: T) => React.JSX.Element) =>
  (props: T) => (
    <AppContext.Consumer>
      {(appContextProps) => <Page {...props} {...appContextProps} />}
    </AppContext.Consumer>
  );

const App = ({ entryPage }: AppProps): React.JSX.Element => {
  console.debug("START: <App!!>");

  const [currentUser, setCurrentUser] =
    React.useState<OEQ.LegacyContent.CurrentUserDetails>();

  const refreshUser = useCallback(
    async () => await getCurrentUserDetails().then(setCurrentUser),
    [],
  );

  const [error, setError] = useState<Error | string | undefined>();
  const appErrorHandler = useCallback(
    (error: Error | string) => setError(error),
    [],
  );

  useEffect(() => {
    (async () => await refreshUser())();
  }, [refreshUser]);

  const appContent = () =>
    pipe(
      entryPage,
      simpleMatch<React.JSX.Element>({
        mainDiv: () => {
          startHeartbeat();
          return (
            <ThemeProvider theme={getOeqTheme()}>
              <IndexPage />
            </ThemeProvider>
          );
        },
        myResourcesPage: () => (
          <NewPage>
            <MyResourcesPage updateTemplate={nop} />
          </NewPage>
        ),
        searchPage: () => (
          <NewPage>
            <SearchPage updateTemplate={nop} />
          </NewPage>
        ),
        advancedSearchPage: () => (
          <NewPage>
            <AdvancedSearchPage updateTemplate={nop} />
          </NewPage>
        ),
        settingsPage: () => (
          <NewPage>
            <SettingsPage
              updateTemplate={nop}
              isReloadNeeded={false}
              useFullPageLinks
            />
          </NewPage>
        ),
        hierarchyPage: () => (
          <NewPage>
            <RootHierarchyPage updateTemplate={nop} />
          </NewPage>
        ),
        hierarchyBrowsePage: () => (
          <NewPage>
            <HierarchyBrowsePage updateTemplate={nop} />
          </NewPage>
        ),
        favouritesPage: () => (
          <NewPage>
            <FavouritesPage updateTemplate={nop} />
          </NewPage>
        ),
        _: (s: string | number) => {
          throw new TypeError(`Unknown entry page target: ${s}`);
        },
      }),
    );

  return (
    <AppContext.Provider value={{ appErrorHandler, currentUser, refreshUser }}>
      {error && (
        <MessageInfo
          open
          onClose={() => setError(undefined)}
          variant="error"
          title={typeof error === "string" ? error : error.message}
        />
      )}
      {appContent()}
    </AppContext.Provider>
  );
};

export default App;
