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
 * │   └── jquery-ui/
 * │       ├── ui/                     split ES-module sources (locale packs in ui/i18n)
 * │       └── dist/themes/smoothness/ upstream Smoothness theme
 * └── target/
 *     ├── build/                      TypeScript output from tsc
 *     └── assembled/
 *         └── web/                    copied into the server's web resources by sbt
 *             ├── jquerylib/          assembled legacy JavaScript
 *             │   └── i18n/           datepicker locale packs
 *             └── css/themes/equella/ theme CSS and images
 *
 * `import.meta.dirname` is the emitted script's location (target/build), so the project root
 * is two levels up. Keep the `../..` below in sync with `outDir` in tsconfig.json.
 */

/** This subproject's root (jquery/), which every path below is derived from. */
const projectDir = path.resolve(import.meta.dirname, "../..");

/** Locates the installed jQuery UI package used as the assembly source. */
const uiPackageDir = path.join(projectDir, "node_modules", "jquery-ui");

/** Assembly output root; cleaned at the start of every run. */
export const assemblyOutputDir: string = path.join(
  projectDir,
  "target",
  "assembled",
);

/** jQuery UI's split ES-module source root (node_modules/jquery-ui/ui). */
export const uiSourceDir: string = path.join(uiPackageDir, "ui");

/** Upstream Smoothness theme directory (CSS + images). */
export const themeSourceDir: string = path.join(
  uiPackageDir,
  "dist",
  "themes",
  "smoothness",
);

/** Mirrors the server's web layout so sbt can rebase the whole subtree in one copy. */
const webOutputDir = path.join(assemblyOutputDir, "web");

/** Flat legacy JS output dir (web/jquerylib). */
export const jsOutputDir: string = path.join(webOutputDir, "jquerylib");

/** Datepicker i18n locale-pack output dir (web/jquerylib/i18n). */
export const i18nOutputDir: string = path.join(jsOutputDir, "i18n");

/** Theme output dir under the legacy Equella runtime path (web/css/themes/equella). */
export const themeOutputDir: string = path.join(
  webOutputDir,
  "css",
  "themes",
  "equella",
);
