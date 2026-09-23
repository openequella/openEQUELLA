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
import { isEmpty } from "fp-ts/string";
import * as React from "react";
import { useContext, useLayoutEffect } from "react";
import ReactGA from "react-ga4";
import {
  createBrowserRouter,
  Navigate,
  Route,
  RouterProvider,
  Routes,
  useBlocker,
  useLocation,
  useNavigate,
} from "react-router";
import { shallowEqual } from "shallow-equal-object";
import { ErrorResponse } from "../api/errors";
import { getRenderData, getRouterBaseName, LEGACY_CSS_URL } from "../AppConfig";
import { LEGACY_PORTLET_CLASS } from "../dashboard/portlet/LegacyPortlet";
import { LegacyContent } from "../legacycontent/LegacyContent";
import { isLegacyAdvancedSearchLocation } from "../modules/AdvancedSearchModule";
import { LegacyBrowseHierarchyLiteral } from "../modules/LegacyContentModule";
import { isSelectionSessionOpen } from "../modules/LegacySelectionSessionModule";
import {
  hasAuthenticated,
  isDashboardACLGranted,
  isHierarchyPageACLGranted,
  isSearchPageACLGranted,
  isViewHierarchyTopicACLGranted,
  RequiredPermissionCheck,
} from "../modules/SecurityModule";
import { AppContext } from "./App";
import ErrorPage from "./ErrorPage";
import ProtectedPage from "./ProtectedPage";
import {
  BaseOEQRouteComponentProps,
  isNewUIRoute,
  NEW_DASHBOARD_PATH,
  OEQRouteNewUI,
  OLD_DASHBOARD_PATH,
  OLD_HIERARCHY_PATH,
  OLD_MY_RESOURCES_PATH,
  OLD_SEARCH_PATH,
  OLD_SETTINGS_PATH,
  routes,
} from "./routes";
import { Template, TemplateProps, TemplateUpdate } from "./Template";

const SearchPage = React.lazy(() => import("../search/SearchPage"));
const AdvancedSearchPage = React.lazy(
  () => import("../search/AdvancedSearchPage"),
);
const RootHierarchyPage = React.lazy(
  () => import("../hierarchy/RootHierarchyPage"),
);
const BrowseHierarchyPage = React.lazy(
  () => import("../hierarchy/BrowseHierarchyPage"),
);
const MyResourcesPage = React.lazy(
  () => import("../myresources/MyResourcesPage"),
);
const Dashboard = React.lazy(() => import("../dashboard/Dashboard"));

const renderData = getRenderData();

if (renderData?.analyticsId != null) {
  ReactGA.initialize(renderData.analyticsId);
}

const removeLegacyCss = (): void => {
  const head = document.getElementsByTagName("head")[0];
  const legacyCss = window.document.querySelector(
    `link[href="${LEGACY_CSS_URL}"]`,
  );
  if (legacyCss) {
    head.removeChild(legacyCss);
  }
};

const hasLegacyPortlet = () =>
  document.querySelector(`.${LEGACY_PORTLET_CLASS}`) !== null;

interface RoutePageProps {
  /**
   * The New UI specific props every oEQ page receives.
   */
  newUIProps: BaseOEQRouteComponentProps;
}

interface LegacyRouteProps extends RoutePageProps {
  onError: (error: ErrorResponse) => void;
}

/**
 * Render the current location with the Legacy UI.
 */
const LegacyRoute = ({ newUIProps, onError }: LegacyRouteProps) => {
  const location = useLocation();

  return (
    <LegacyContent
      {...newUIProps}
      search={location.search}
      pathname={location.pathname}
      locationKey={location.key}
      onError={onError}
    />
  );
};

interface NewUIRouteProps extends RoutePageProps {
  component: React.ComponentType<BaseOEQRouteComponentProps>;
  permissionChecks?: RequiredPermissionCheck[];
  isAuthenticated: boolean;
}

/**
 * Render a New UI page, having dropped the Legacy stylesheet. The stylesheet must be kept when a
 * Legacy portlet is present, otherwise the portlet's styles become incorrect.
 */
const NewUIRoute = ({
  newUIProps,
  component,
  permissionChecks,
  isAuthenticated,
}: NewUIRouteProps) => {
  const location = useLocation();

  useLayoutEffect(() => {
    if (!hasLegacyPortlet()) {
      removeLegacyCss();
    }
  }, []);

  return (
    <ProtectedPage
      permissionChecks={permissionChecks}
      path={location.pathname}
      Page={component}
      newUIProps={newUIProps}
      isAuthenticated={isAuthenticated}
    />
  );
};

interface LegacyOrNewUIRouteProps extends LegacyRouteProps {
  isAuthenticated: boolean;
}

/**
 * The Legacy Search path, which is served by the New Search UI unless that has been disabled.
 */
const SearchRoute = (props: LegacyOrNewUIRouteProps) => {
  const newSearchEnabled = renderData?.newSearch ?? false;

  return newSearchEnabled ? (
    <NewUIRoute
      {...props}
      component={
        isLegacyAdvancedSearchLocation(window.location)
          ? AdvancedSearchPage
          : SearchPage
      }
      permissionChecks={[isSearchPageACLGranted]}
    />
  ) : (
    <LegacyRoute {...props} />
  );
};

/**
 * The Legacy My Resources path, which is served by the New UI outside of Selection Session.
 */
const MyResourcesRoute = (props: LegacyOrNewUIRouteProps) =>
  isSelectionSessionOpen() ? (
    <LegacyRoute {...props} />
  ) : (
    <NewUIRoute {...props} component={MyResourcesPage} />
  );

/**
 * The Legacy Hierarchy path. Outside of Selection Session this is served by the New UI, browsing
 * all topics unless the legacy 'topic' query parameter names a specific one.
 */
const HierarchyRoute = (props: LegacyOrNewUIRouteProps) => {
  const location = useLocation();

  if (isSelectionSessionOpen()) {
    return <LegacyRoute {...props} />;
  }

  const topic = new URLSearchParams(location.search).get("topic");

  return topic === null || LegacyBrowseHierarchyLiteral.is(topic) ? (
    <NewUIRoute
      {...props}
      component={BrowseHierarchyPage}
      permissionChecks={[isHierarchyPageACLGranted]}
    />
  ) : (
    <NewUIRoute
      {...props}
      component={RootHierarchyPage}
      permissionChecks={[
        isHierarchyPageACLGranted,
        isViewHierarchyTopicACLGranted,
      ]}
    />
  );
};

/**
 * The Legacy Dashboard path, which falls back to the Legacy UI when the Legacy UI needs to action
 * the request - either in Selection Session or when the request carries Legacy action parameters.
 */
const DashboardRoute = (props: LegacyOrNewUIRouteProps) => {
  const location = useLocation();
  const legacyContentNeeded =
    !isEmpty(location.search) || isSelectionSessionOpen();

  return legacyContentNeeded ? (
    <LegacyRoute {...props} />
  ) : (
    <NewUIRoute
      {...props}
      component={Dashboard}
      permissionChecks={[isDashboardACLGranted]}
    />
  );
};

const newUIRoutes = (): OEQRouteNewUI[] =>
  Object.keys(routes)
    .map<OEQRouteNewUI | undefined>((name) => {
      // @ts-expect-error:  Element implicitly has an 'any' type because expression of type 'string' can't be used to index type 'Routes'
      // eslint-disable-next-line @typescript-eslint/no-explicit-any
      const maybeRoute: any = routes[name];
      return isNewUIRoute(maybeRoute) ? maybeRoute : undefined;
    })
    .filter((maybeRoute): maybeRoute is OEQRouteNewUI => !!maybeRoute);

/**
 * Holds the state shared by the whole New UI and renders the matched page. Lives inside the
 * router so that it can reach `useBlocker`, which requires a data router, to clear a full page
 * error as the user navigates away from it.
 */
function IndexPageShell() {
  const { currentUser } = useContext(AppContext);
  const navigate = useNavigate();
  const [fullPageError, setFullPageError] = React.useState<ErrorResponse>();
  const errorShowing = React.useRef(false);

  const [templateProps, setTemplateProps] = React.useState<TemplateProps>({
    title: "",
    fullscreenMode: "NO", // Match default on the server to avoid superfluous template updates
    children: [],
  });

  const blocker = useBlocker(errorShowing.current);

  // A blocked navigation away from a full page error is always allowed to proceed; the error is
  // simply cleared on the way past.
  React.useEffect(() => {
    if (blocker.state === "blocked" && errorShowing.current) {
      errorShowing.current = false;
      setFullPageError(undefined);
      blocker.proceed?.();
    }
  }, [blocker]);

  const updateTemplate = React.useCallback((edit: TemplateUpdate) => {
    setTemplateProps((tp) => {
      const edited = edit(tp);
      return shallowEqual(edited, tp) ? tp : edited;
    });
  }, []);

  const newUIProps: BaseOEQRouteComponentProps = React.useMemo(
    () => ({
      updateTemplate,
      redirect: navigate,
      isReloadNeeded: !renderData?.newUI, // Indicate that new UI is displayed but not enabled.
    }),
    [navigate, updateTemplate],
  );

  const errorCallback = React.useCallback((err: ErrorResponse) => {
    errorShowing.current = true;
    setFullPageError(err);
  }, []);

  const isAuthenticated = React.useMemo(() => {
    const isNotGuest = currentUser !== undefined && currentUser.id !== "guest";

    return isNotGuest || hasAuthenticated;
  }, [currentUser]);

  const routeProps: LegacyOrNewUIRouteProps = {
    newUIProps,
    onError: errorCallback,
    isAuthenticated,
  };

  return (
    <Template {...templateProps}>
      <React.Suspense fallback={<>loading</>}>
        {fullPageError ? (
          <ErrorPage error={fullPageError} updateTemplate={updateTemplate} />
        ) : (
          <Routes>
            <Route
              path="/"
              element={<Navigate to={NEW_DASHBOARD_PATH} replace />}
            />
            {newUIRoutes().map((oeqRoute) => (
              <Route
                key={oeqRoute.path}
                path={oeqRoute.path}
                element={
                  <NewUIRoute
                    {...routeProps}
                    component={oeqRoute.component}
                    permissionChecks={oeqRoute.permissionChecks}
                  />
                }
              />
            ))}
            <Route
              path={OLD_SEARCH_PATH}
              element={<SearchRoute {...routeProps} />}
            />
            <Route
              path={OLD_MY_RESOURCES_PATH}
              element={<MyResourcesRoute {...routeProps} />}
            />
            <Route
              path={OLD_HIERARCHY_PATH}
              element={<HierarchyRoute {...routeProps} />}
            />
            <Route
              path={OLD_DASHBOARD_PATH}
              element={<DashboardRoute {...routeProps} />}
            />
            <Route
              path={OLD_SETTINGS_PATH}
              element={
                <NewUIRoute
                  {...routeProps}
                  component={routes.Settings.component}
                  permissionChecks={routes.Settings.permissionChecks}
                />
              }
            />
            <Route path="*" element={<LegacyRoute {...routeProps} />} />
          </Routes>
        )}
      </React.Suspense>
    </Template>
  );
}

const router = createBrowserRouter(
  [{ path: "*", element: <IndexPageShell /> }],
  { basename: getRouterBaseName() },
);

export default function IndexPage() {
  return <RouterProvider router={router} />;
}
