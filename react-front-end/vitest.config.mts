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

import { defineConfig, mergeConfig } from "vitest/config";
import viteConfig from "./vite.config.mjs";

// Built on top of the Vite config so that the tests and the bundle go through the same transform
// pipeline, rather than each having its own to keep in step.
export default defineConfig((env) =>
  mergeConfig(viteConfig(env), {
    // Overwrite root value, since the build's root is entrypoint/, which suits finding the HTML entries but not the tests.
    root: import.meta.dirname,
    test: {
      // Provides `describe`, `it`, `expect` and `vi` without importing them, as Jest did.
      globals: true,
      // Happy DOM supplies the fetch API classes - `Request`, `AbortSignal` and the like - from a
      // single realm, which React Router's data router needs to build a `Request` on every
      // navigation.
      environment: "happy-dom",
      environmentOptions: {
        happyDOM: {
          url: "http://localhost/",
          settings: {
            // LegacyPortlet's tests need inline event handlers in legacy content to run, which
            // Happy DOM only does when asked.
            enableJavaScriptEvaluation: true,
            // The warning is about running untrusted code, and the tests run only our own.
            suppressInsecureJavaScriptEnvironmentWarning: true,
          },
        },
      },
      include: ["__tests__/**/*.test.{ts,tsx}"],
      setupFiles: ["./vitest.setup.ts"],
      // One worker per physical core on both the CI runners and a typical dev machine. This lives
      // here rather than on the `npm test` command line so that it also applies when Vitest is run
      // directly - from an IDE run configuration, for example - where a default of one worker per
      // logical core oversubscribes the machine badly enough to make tests time out.
      maxWorkers: "50%",
      // Tests here drive real component trees through a simulated DOM, which is slow enough that
      // the default of 5s left no headroom on CI runners roughly 3x slower per thread than a dev
      // machine. A single generous budget is deliberate: it replaces a scattering of per-file
      // timeouts that had been tuned by trial and error. Keep it well clear of `asyncUtilTimeout`
      // in `vitest.setup.ts`, so a failed `waitFor` reports its own much better error rather than
      // tripping this.
      testTimeout: 30000,
      // The defaults for every `vi.useFakeTimers()`.
      // Testing Library only advances fake timers itself when it finds Jest's global, so under
      // Vitest its waits never see time pass and tests hang. Keeping fake timers progressing with
      // real time works around that, at the cost of making timing-sensitive tests depend on how
      // fast they run. Revisit once Testing Library supports Vitest's fake timers:
      // https://github.com/testing-library/user-event/issues/1115
      fakeTimers: { shouldAdvanceTime: true },
    },
  }),
);
