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

/**
 * Stands in for `cookie-es`, which ships only as `.mjs` and so cannot be loaded by Jest's
 * CommonJS module registry at all - unlike an ESM `.js` dependency, no Babel transform can help.
 *
 * Nothing is lost by stubbing it: react-router pulls it in from `lib/server-runtime`, which
 * implements cookie and session handling for react-router's framework mode. The New UI uses
 * react-router purely for client-side routing and never reaches that code, so these throw rather
 * than return a plausible-looking wrong answer.
 */
/** @param {string} name */
const notUsedByNewUI = (name) => () => {
  throw new Error(
    `cookie-es.${name} was called, but it is stubbed for Jest. The New UI does not use ` +
      `react-router's server runtime - if that has changed, this stub needs a real implementation.`,
  );
};

module.exports = {
  parse: notUsedByNewUI("parse"),
  serialize: notUsedByNewUI("serialize"),
  splitSetCookieString: notUsedByNewUI("splitSetCookieString"),
};
