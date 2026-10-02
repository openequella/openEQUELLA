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
const JSDOMEnvironment = require("jest-environment-jsdom").default;

/**
 * Globals which a browser provides but jsdom either omits or supplies from its own realm, and
 * which are therefore taken from Node instead.
 *
 * React Router's data router needs them: it builds a `Request` for every navigation, and reaches
 * for the encoding APIs as it loads. They are taken as a set - overriding jsdom even where it does
 * supply one - because the fetch API classes validate each other's arguments, and a jsdom
 * `AbortSignal` handed to a Node `Request` is rejected as coming from the wrong realm.
 *
 * Every name here is one the suite is known to need. `fetch` itself is deliberately absent: jsdom
 * not implementing it is a useful backstop, since a test that reaches an unmocked endpoint then
 * fails immediately rather than making a real request and hanging.
 */
const GLOBALS_BORROWED_FROM_NODE = [
  "AbortController",
  "FormData",
  "ReadableStream",
  "Request",
  "Response",
  "TextDecoder",
  "TextEncoder",
];

/**
 * The stock jsdom environment, with the globals above borrowed from Node. Without them any
 * component rendered inside a data router fails as soon as it navigates.
 */
class OeqJsdomEnvironment extends JSDOMEnvironment {
  constructor(config, context) {
    super(config, context);

    Object.assign(
      this.global,
      Object.fromEntries(
        GLOBALS_BORROWED_FROM_NODE.filter(
          (name) => globalThis[name] !== undefined,
        ).map((name) => [name, globalThis[name]]),
      ),
    );
  }
}

module.exports = OeqJsdomEnvironment;
