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
import { AppConfig } from "../../tsrc/AppConfig";

export const defaultBaseUrl = "http://localhost:8080/vanilla/";

const originalBaseUrl = AppConfig.baseUrl;

/**
 * Set the base URL of the application.
 *
 * The configuration itself is updated, rather than `getBaseUrl` being mocked, because AppConfig
 * also calls `getBaseUrl` from within itself - in `getRelativeUrl` for example - where a mock could
 * not reach.
 *
 * @param url The base URL to use, which must end in '/'.
 */
export const updateMockGetBaseUrl = (url: string = defaultBaseUrl) => {
  AppConfig.baseUrl = url;
};

/**
 * Restore the base URL changed by `updateMockGetBaseUrl`.
 */
export const restoreBaseUrl = () => {
  AppConfig.baseUrl = originalBaseUrl;
};
