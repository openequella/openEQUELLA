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
import { AxiosError } from "axios";
import { use, useCallback, useEffect, useRef, useState } from "react";
import {
  generateFromError,
  generateNewErrorID,
  isAxiosError,
} from "../api/errors";
import { AppContext } from "../mainui/App";
import SettingPageTemplate from "../components/SettingPageTemplate";
import { routes } from "../mainui/routes";
import { templateDefaults, TemplateUpdateProps } from "../mainui/Template";
import { strings } from "../modules/LoginNoticeModule";
import { languageStrings } from "../util/langstrings";
import { LoginNoticeConfiguratorHandle } from "./LoginNoticeConfigurator";
import PostLoginNoticeConfigurator from "./PostLoginNoticeConfigurator";
import PreLoginNoticeConfigurator from "./PreLoginNoticeConfigurator";

const stringsCommonResults = languageStrings.common.result;

/**
 * Settings page for the notices shown to users before and after they log in.
 */
const LoginNoticeConfigPage = ({ updateTemplate }: TemplateUpdateProps) => {
  const { appErrorHandler } = use(AppContext);
  const [notificationOpen, setNotificationOpen] = useState(false);
  const [preventNav, setPreventNav] = useState(false);
  const preLoginNoticeConfiguratorRef =
    useRef<LoginNoticeConfiguratorHandle>(null);
  const postLoginNoticeConfiguratorRef =
    useRef<LoginNoticeConfiguratorHandle>(null);

  useEffect(() => {
    updateTemplate((tp) => ({
      ...templateDefaults(strings.title)(tp),
      backRoute: routes.Settings.to,
    }));
  }, [updateTemplate]);

  const handleError = useCallback(
    (error: AxiosError | Error) => {
      let errResponse;
      if (isAxiosError(error) && error.response !== undefined) {
        switch (error.response.status) {
          case 400:
            errResponse = generateNewErrorID(strings.scheduling.endbeforestart);
            break;
          case 422:
            errResponse = generateNewErrorID(strings.errors.disallowedContent);
            break;
          case 403:
            errResponse = generateNewErrorID(strings.errors.permissions);
            break;
          case 404:
            //do nothing, this simply means that there is no current login notice
            return;
        }
      } else {
        errResponse = generateFromError(error);
      }
      if (errResponse) {
        appErrorHandler(errResponse.error_description ?? errResponse.error);
      }
    },
    [appErrorHandler],
  );

  const save = async () => {
    try {
      await preLoginNoticeConfiguratorRef.current?.save();
      await postLoginNoticeConfiguratorRef.current?.save();
      setNotificationOpen(true);
      setPreventNav(false);
    } catch (error) {
      handleError(
        isAxiosError(error) || error instanceof Error
          ? error
          : new Error(stringsCommonResults.fail),
      );
    }
  };

  return (
    <SettingPageTemplate
      onSave={save}
      snackbarOpen={notificationOpen}
      snackBarOnClose={() => setNotificationOpen(false)}
      saveButtonDisabled={!preventNav}
      preventNavigation={preventNav}
    >
      <PreLoginNoticeConfigurator
        handleError={handleError}
        ref={preLoginNoticeConfiguratorRef}
        preventNav={setPreventNav}
      />
      <PostLoginNoticeConfigurator
        handleError={handleError}
        ref={postLoginNoticeConfiguratorRef}
        preventNav={setPreventNav}
      />
    </SettingPageTemplate>
  );
};

export default LoginNoticeConfigPage;
