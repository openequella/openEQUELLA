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

import path from "node:path";

/**
 * Directory layout used by this build:
 *
 * jquery/
 * ├── node_modules/
 * │   ├── jquery/dist/                prebuilt jQuery core
 * │   ├── jquery-migrate/dist/        prebuilt jQuery Migrate
 * │   ├── jquery-ui/
 * │   │   ├── ui/                     split ES-module sources (locale packs in ui/i18n)
 * │   │   └── dist/themes/smoothness/ upstream Smoothness theme
 * │   ├── select2/dist/               prebuilt Select2 JS and CSS
 * │   ├── jquery.scrollto/            prebuilt ScrollTo
 * │   └── jquery-mousewheel/          prebuilt Mousewheel
 * └── target/
 *     ├── build/                      TypeScript output from tsc
 *     └── assembled/
 *         └── web/                    copied into the server's web resources by sbt
 *             ├── jquerycore/         jQuery core and Migrate, copied verbatim
 *             ├── jquerylib/          assembled legacy JavaScript including ScrollTo
 *             │   └── i18n/           datepicker locale packs
 *             ├── js/                 Select2
 *             ├── scripts/            Mousewheel
 *             └── css/                Select2 stylesheets
 *                 └── themes/equella/ theme CSS and images
 *
 * `import.meta.dirname` is the emitted script's location (target/build), so the project root
 * is two levels up. Keep the `../..` below in sync with `outDir` in tsconfig.json.
 */

/** This subproject's root (jquery/), which every path below is derived from. */
const projectDir = path.resolve(import.meta.dirname, "../..");

/** Joins path segments onto this subproject's root (jquery/). */
const fromProject = (...parts: string[]): string =>
  path.join(projectDir, ...parts);

/** Assembly output root; cleaned at the start of every run. */
export const assemblyOutputDir: string = fromProject("target", "assembled");

/** jQuery UI's split ES-module source root (node_modules/jquery-ui/ui). */
export const uiSourceDir: string = fromProject(
  "node_modules",
  "jquery-ui",
  "ui",
);

/** Mirrors the server's web layout so sbt can rebase the whole subtree in one copy. */
const webOutputDir = path.join(assemblyOutputDir, "web");

/** Flat legacy JS output dir (web/jquerylib). */
export const jquerylibOutputDir: string = path.join(webOutputDir, "jquerylib");

/** Datepicker i18n locale-pack output dir (web/jquerylib/i18n). */
export const i18nOutputDir: string = path.join(jquerylibOutputDir, "i18n");

/** Every directory the assembly writes into; created up front by the build. */
export const outputDirs: string[] = [
  assemblyOutputDir,
  jquerylibOutputDir,
  i18nOutputDir,
];
