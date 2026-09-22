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

import fs from "node:fs";
import { assemblyOutputDir, outputDirs } from "./assembly-paths.js";
import { assembleCore } from "./core-assembly.js";
import { assembleJQLibraries } from "./plugin-assembly.js";
import { assembleTheme } from "./theme-assembly.js";
import { assembleUi } from "./ui-assembly.js";
import { prepareOutputDirs } from "./utils.js";

/** Discard any previous run's output and recreate the empty directory tree. */
const resetOutputTree = (): void => {
  fs.rmSync(assemblyOutputDir, { recursive: true, force: true });
  prepareOutputDirs(outputDirs);
};

/** Clears and rebuilds the complete legacy jQuery output tree. */
const buildJqueryAssets = (): void => {
  resetOutputTree();
  assembleCore();
  assembleUi();
  assembleTheme();
  assembleJQLibraries();
  console.info("Successfully assembled jquery and jquery-ui files.");
};

try {
  buildJqueryAssets();
} catch (err) {
  console.error(err);
  process.exit(1);
}
