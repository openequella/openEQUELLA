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
import { themeOutputDir, themeSourceDir } from "./assembly-paths.js";

/** Theme stylesheets copied verbatim from the Smoothness distribution. */
const THEME_CSS_FILES: string[] = ["jquery-ui.css", "jquery-ui.min.css"];

const IMAGE_URL_PATTERN = /url\(\s*["']?(images\/[^)"']+)["']?\s*\)/g;

const requireExisting = (target: string, label: string): string => {
  if (!fs.existsSync(target)) throw new Error(`${label}: ${target}`);
  return target;
};

const copyCss = (file: string): string => {
  const src = requireExisting(
    path.join(themeSourceDir, file),
    "Expected jQuery UI Smoothness CSS not found",
  );
  const dest = path.join(themeOutputDir, file);
  fs.copyFileSync(src, dest);
  return dest;
};

const copyImages = () => {
  const src = requireExisting(
    path.join(themeSourceDir, "images"),
    "Expected jQuery UI Smoothness images not found",
  );
  fs.cpSync(src, path.join(themeOutputDir, "images"), { recursive: true });
};

const verifyImageRefs = (cssPath: string): void => {
  const css = fs.readFileSync(cssPath, "utf8");
  for (const [, ref] of css.matchAll(IMAGE_URL_PATTERN)) {
    requireExisting(
      path.join(themeOutputDir, ref),
      `${path.basename(cssPath)} references a missing Smoothness image`,
    );
  }
};

/**
 * Copy the Smoothness CSS and its images into the legacy Equella runtime path. Each CSS image
 * reference is re-checked after copying, so a package-layout change fails the build rather than
 * shipping dangling url() references.
 */
export const assembleTheme = (): void => {
  fs.mkdirSync(themeOutputDir, { recursive: true });
  copyImages();
  for (const file of THEME_CSS_FILES) {
    verifyImageRefs(copyCss(file));
  }
};
