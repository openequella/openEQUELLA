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
import * as esbuild from "esbuild";
import { rmSync } from "fs";

// Clean the target directory
try {
  rmSync("target", { recursive: true, force: true });
} catch (err) {
  console.error(err);
}

const entryPoints = [
  "vendor/fancybox/jquery.fancybox.js",
  "vendor/fancybox/jquery.fancybox.css",
  "vendor/stylish-select/jquery.stylish-select.js",
  "vendor/stylish-select/jquery.stylish-select.css",
  "vendor/bootstrap/js/bootstrap.js",
  "vendor/bootstrap/css/bootstrap.css",
  "vendor/stars/jquery.stars.js",
  "vendor/hint/jquery.hint.js",
  "vendor/timer/jquery.timer.js",
  "vendor/tablesorter/jquery.tablesorter.js",
  "vendor/idtabs/jquery.idTabs.js",
];

// Run the esbuild compilation
esbuild
  .build({
    entryPoints: entryPoints,
    outbase: "vendor",
    outdir: "target/vendor",
    outExtension: {
      ".js": ".min.js",
      ".css": ".min.css",
    },
    minify: true,
    target: "es5",
    logOverride: { "css-syntax-error": "silent" },
  })
  .then(() => console.log("Build complete! Files minified successfully."))
  .catch(() => process.exit(1));
