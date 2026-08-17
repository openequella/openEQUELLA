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
import path from "node:path";
import {
  coreDistDir,
  coreOutputDir,
  migrateDistDir,
} from "./assembly-paths.js";

/** A served file and the package distribution it is copied from. */
interface CoreFile {
  /** Filename, identical upstream and in web/jquerycore. */
  name: string;
  /** The package's prebuilt dist directory. */
  sourceDir: string;
}

/** The prebuilt files copied into web/jquerycore. */
const CORE_FILES: CoreFile[] = [
  { name: "jquery.js", sourceDir: coreDistDir },
  { name: "jquery-migrate.js", sourceDir: migrateDistDir },
];

/** Copy one prebuilt file into web/jquerycore. Fails loudly if the package layout changed. */
const copyDistFile = ({ name, sourceDir }: CoreFile): void => {
  const src = path.join(sourceDir, name);
  if (!fs.existsSync(src)) {
    throw new Error(
      `Expected prebuilt jQuery file not found: ${name} (looked in ${src})`,
    );
  }
  fs.copyFileSync(src, path.join(coreOutputDir, name));
};

/** Publish jQuery core and jQuery Migrate exactly as their packages ship them. */
export const assembleCore = (): void => {
  fs.mkdirSync(coreOutputDir, { recursive: true });
  CORE_FILES.forEach(copyDistFile);
};
