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

import {
  cssOutputDir,
  fromNodeModules,
  jquerylibOutputDir,
  jsOutputDir,
  scriptsOutputDir,
} from "./assembly-paths.js";
import { AssemblyFile, copyAssemblyFile } from "./utils.js";

/** One package source directory and the output dir its files are copied to. */
interface AssemblyGroup {
  sourceDir: string;
  outputDir: string;
  names: string[];
}

/**
 * jQuery plugin JS and CSS grouped by their shared source and output directories.
 *
 * Empty until the first plugin is migrated; each plugin adds its own group alongside the
 * npm dependency it is assembled from.
 */
const PLUGIN_GROUPS: AssemblyGroup[] = [
  {
    sourceDir: fromNodeModules("select2/dist/js/"),
    outputDir: jsOutputDir,
    names: ["select2.js", "select2.min.js"],
  },
  {
    sourceDir: fromNodeModules("select2/dist/css/"),
    outputDir: cssOutputDir,
    names: ["select2.css", "select2.min.css"],
  },
  {
    sourceDir: fromNodeModules("jquery.scrollto/"),
    outputDir: jquerylibOutputDir,
    names: ["jquery.scrollTo.js", "jquery.scrollTo.min.js"],
  },
  {
    sourceDir: fromNodeModules("jquery-mousewheel/"),
    outputDir: scriptsOutputDir,
    names: ["jquery.mousewheel.js"],
  },
];

/** Flattens each group into one AssemblyFile per filename. */
const PLUGIN_FILES: AssemblyFile[] = PLUGIN_GROUPS.flatMap(
  ({ sourceDir, outputDir, names }) =>
    names.map((name) => ({ name, sourceDir, outputDir })),
);

/** Publish the jQuery plugins exactly as their packages ship them. */
export const assembleJQLibraries = (): void => {
  PLUGIN_FILES.forEach(copyAssemblyFile);
};
