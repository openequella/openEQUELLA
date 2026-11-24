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
import * as React from "react";

/**
 * What a login notice configurator exposes to `LoginNoticeConfigPage`, which saves all the
 * configurators together from its one Save button.
 */
export interface LoginNoticeConfiguratorHandle {
  /**
   * Save the notice currently being edited.
   */
  save: () => Promise<void>;
}

export interface LoginNoticeConfiguratorProps {
  /**
   * Handler for errors from loading the notice.
   */
  handleError: (axiosError: AxiosError) => void;
  /**
   * Report whether the notice has unsaved changes.
   */
  preventNav: (prevNav: boolean) => void;
  /**
   * Ref to expose the configurator's handle on.
   */
  ref?: React.Ref<LoginNoticeConfiguratorHandle>;
}
