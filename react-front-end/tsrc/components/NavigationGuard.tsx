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
import { useEffect } from "react";
import { useBlocker } from "react-router";
import { commonString } from "../util/commonstrings";
import { languageStrings } from "../util/langstrings";
import { isBlocked } from "../util/router";
import ConfirmDialog from "./ConfirmDialog";

/**
 * Prevent navigations triggered by Browsers' behaviours when this's required.
 */
export const blockNavigationWithBrowser = (preventNavigation: boolean) => {
  window.onbeforeunload = () => {
    if (preventNavigation) {
      return true;
    }
    return;
  };
};

export interface NavigationGuardProps {
  /**
   * Show a dialog if true, when route is going to change.
   */
  when: boolean;
}

/**
 * Block navigation away from the current page while `when` is set, showing a 'ConfirmDialog' so
 * the user can choose whether to discard their changes. Navigations triggered by the browser
 * itself, such as closing the tab, are prevented separately.
 *
 * Must be rendered inside a data router, as that is what `useBlocker` requires.
 */
export const NavigationGuard = ({ when }: NavigationGuardProps) => {
  const { message, title } = languageStrings.navigationguard;
  const blocker = useBlocker(when);

  /**
   * Handle 'beforeunload' event when preventing navigation is required.
   * Do not handle this event when this component will unmount.
   */
  useEffect(() => {
    const previousHandler = window.onbeforeunload;
    blockNavigationWithBrowser(when);

    return () => {
      window.onbeforeunload = previousHandler;
    };
  }, [when]);

  return (
    <ConfirmDialog
      title={title}
      onConfirm={() => blocker.proceed?.()}
      onCancel={() => blocker.reset?.()}
      open={isBlocked(blocker)}
      confirmButtonText={commonString.action.ok}
    >
      {message}
    </ConfirmDialog>
  );
};
