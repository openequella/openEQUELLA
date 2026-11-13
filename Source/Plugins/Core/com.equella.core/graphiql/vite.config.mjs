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
import react from "@vitejs/plugin-react";
import { defineConfig } from "vite";
import $monacoEditorPlugin from "vite-plugin-monaco-editor";

const monacoEditorPlugin = $monacoEditorPlugin.default ?? $monacoEditorPlugin;

// See example from https://github.com/graphql/graphiql/blob/main/examples/graphiql-vite/vite.config.mjs
export default defineConfig(({ mode }) => ({
  base: "./",
  build: {
    outDir:
      mode === "development"
        ? "../target/scala-2.13/classes/graphql-ui"
        : "dist",
    // Sized just above monaco-editor (~2.8MB), the largest chunk. GraphiQL is
    // a developer tool page and ships Monaco whole, so warning about it is
    // noise - but anything bigger still gets flagged.
    chunkSizeWarningLimit: 3000,
    rolldownOptions: {
      // Since rolldown 1.2.9 every module-level directive other than
      // "use strict" is reported, because a directive only applies to the top
      // of its own file and is lost once modules are concatenated into a
      // chunk. graphiql depends on react-compiler-runtime, which starts with
      // React Compiler's "use no memo". That directive only matters when the
      // compiler runs over source, which our build does not do, so dropping it
      // is harmless.
      checks: { moduleLevelDirective: false },
    },
  },
  plugins: [
    react(),
    monacoEditorPlugin({
      languageWorkers: ["editorWorkerService", "json"],
      customWorkers: [
        {
          label: "graphql",
          entry: "monaco-graphql/esm/graphql.worker.js",
        },
      ],
    }),
  ],
}));
