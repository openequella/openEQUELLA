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
const template = require("@babel/template").default;

/**
 * `import.meta` has no CommonJS equivalent, so `@babel/preset-env` leaves it in place even when
 * transpiling a module to CommonJS. A single reference is then enough to make the whole file
 * unparseable - "Cannot use 'import.meta' outside a module" - which is what react-router's one
 * use of `import.meta.hot`, a Vite HMR check, would otherwise do to our Jest run.
 *
 * The published `babel-plugin-transform-import-meta` does not cover this: it rewrites only
 * `import.meta.url` and `import.meta.dirname`, leaving any other member access untouched. This
 * replaces the whole `import.meta` object, so `url` keeps working and anything else - `hot`
 * included - reads as `undefined`, which is correct outside a bundler.
 */
const buildImportMeta = template.expression(
  `({ url: require("node:url").pathToFileURL(__filename).href })`,
);

module.exports = function importMetaToObject() {
  return {
    name: "import-meta-to-object",
    visitor: {
      MetaProperty(path) {
        if (path.node.meta.name === "import") {
          path.replaceWith(buildImportMeta());
        }
      },
    },
  };
};
