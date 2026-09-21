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

/** A served file and the package distribution it is copied from. */
export interface AssemblyFile {
  /** Filename, identical upstream and in web/jquerycore. */
  name: string;
  /** Source directory under node_modules: a package root or its dist subdirectory. */
  sourceDir: string;
  /** Destination under target/assembled/web; must already exist when the copy runs. */
  outputDir: string;
}

/** Returns `target` unchanged, throwing `<label>: <target>` if nothing exists at that path. */
export const requireExisting = (target: string, label: string): string => {
  if (!fs.existsSync(target)) throw new Error(`${label}: ${target}`);
  return target;
};

/** Creates each directory, including any missing parents. */
export const prepareOutputDirs = (dirs: string[]): void =>
  dirs.forEach((dir) => fs.mkdirSync(dir, { recursive: true }));

/**
 * Copies one packaged file into the assembly output, keeping its filename unchanged.
 *
 * Throws if the source is missing, so a renamed package or a changed dist layout fails the
 * build instead of silently producing an incomplete assembly. `outputDir` must already exist;
 * build.ts creates every output directory before assembly runs.
 */
export const copyAssemblyFile = ({
  name,
  sourceDir,
  outputDir,
}: AssemblyFile): void => {
  const src = requireExisting(
    path.join(sourceDir, name),
    `Expected ${name} file not found`,
  );
  fs.copyFileSync(src, path.join(outputDir, name));
};
