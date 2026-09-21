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
  coreDistDir,
  coreOutputDir,
  migrateDistDir,
} from "./assembly-paths.js";
import { AssemblyFile, copyAssemblyFile } from "./utils.js";

/** The prebuilt files copied into web/jquerycore. */
const CORE_FILES: AssemblyFile[] = [
  { name: "jquery.js", sourceDir: coreDistDir, outputDir: coreOutputDir },
  {
    name: "jquery-migrate.js",
    sourceDir: migrateDistDir,
    outputDir: coreOutputDir,
  },
];

/** Publish jQuery core and jQuery Migrate exactly as their packages ship them. */
export const assembleCore = (): void => {
  CORE_FILES.forEach(copyAssemblyFile);
};
