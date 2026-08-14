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
import { minify_sync } from "terser";
import { i18nOutputDir, jsOutputDir, uiSourceDir } from "./assembly-paths.js";

/** A single assembled output and the upstream sources it is built from. */
interface OutputSpec {
  /** Flat legacy filename the Sections wrappers expect, e.g. jquery.ui.tabs.js. */
  name: string;
  /** Upstream ui/ sources to concatenate, in dependency order. */
  sources: string[];
  /** Optional transform applied to the concatenated result. */
  transform?: (code: string) => string;
}

/** The assembled JavaScript in both unminified and minified forms. */
interface AssembledOutput {
  /** Assembled JavaScript before minification. */
  unminified: string;

  /** Minified form of the assembled JavaScript. */
  minified: string;
}

/** Assemble the individual core modules because upstream ui/core.js is only a deprecated AMD aggregator. */
const CORE_MODULES = [
  "version.js",
  "jquery-patch.js",
  "data.js",
  "disable-selection.js",
  "focusable.js",
  "form.js",
  "ie.js",
  "keycode.js",
  "labels.js",
  "plugin.js",
  "safe-active-element.js",
  "safe-blur.js",
  "scroll-parent.js",
  "tabbable.js",
  "unique-id.js",
];

/** Widgets built from a single upstream ui/widgets/<name>.js, copied to jquery.ui.<name>.js. */
const SINGLE_SOURCE_WIDGETS = [
  "menu",
  "autocomplete",
  "accordion",
  "datepicker",
  "draggable",
  "droppable",
  "sortable",
  "resizable",
  "slider",
];

/** Effects the runtime can request (the 13 JQueryUIEffects constants), each from a single source file. */
const SINGLE_SOURCE_EFFECTS = [
  "blind",
  "bounce",
  "clip",
  "drop",
  "explode",
  "fade",
  "fold",
  "highlight",
  "pulsate",
  "shake",
  "slide",
  "transfer",
];

/** Read a source file relative to node_modules/jquery-ui/ui/. Fails loudly if missing. */
const readUiSource = (fileName: string): string => {
  const p = path.join(uiSourceDir, fileName);
  if (!fs.existsSync(p)) {
    throw new Error(
      `Expected jQuery UI source file not found: ${fileName} (looked in ${p})`,
    );
  }
  return fs.readFileSync(p, "utf8");
};

/** Concatenate several ui/ source files, in order, into one string. */
const concatSources = (sources: string[]): string =>
  sources.map(readUiSource).join("\n");

/**
 * Make `_isLocal` prefix-match instead of comparing for exact equality.
 *
 * Tab anchors are bare fragments (`#tab-0`), but the pages carry a `<base href>` pointing at the
 * institution root, so the browser resolves them against that base rather than the current URL.
 * Under upstream's exact-equality test every tab therefore looks like a remote link: the widget
 * builds an empty panel and AJAX-fetches the base URL into it instead of switching to the panel
 * already on the page, leaving the viewer blank.
 *
 * The guard fails the build if upstream ever rewrites the comparison, rather than silently
 * shipping an unpatched tabs.js.
 */
const patchTabs = (src: string): string => {
  const upstreamComparison =
    "return anchor.hash.length > 1 && anchorUrl === locationUrl;";
  const patchedComparison =
    "return anchor.hash.length > 1 && locationUrl.substr( 0, anchorUrl.length ) === anchorUrl;";
  if (!src.includes(upstreamComparison)) {
    throw new Error(
      "Tabs _isLocal patch failed: expected comparison not found in upstream tabs.js. " +
        "Re-verify the patch against the installed jquery-ui version.",
    );
  }
  return src.replace(upstreamComparison, patchedComparison);
};

/** Maps each legacy output filename to its ordered upstream sources and optional transform. */
const OUTPUT_SPECS: OutputSpec[] = [
  { name: "jquery.ui.core.js", sources: CORE_MODULES },
  { name: "jquery.ui.widget.js", sources: ["widget.js"] },
  { name: "jquery.ui.position.js", sources: ["position.js"] },
  { name: "jquery.ui.mouse.js", sources: ["widgets/mouse.js"] },
  ...SINGLE_SOURCE_WIDGETS.map((w) => ({
    name: `jquery.ui.${w}.js`,
    sources: [`widgets/${w}.js`],
  })),
  {
    name: "jquery.ui.tabs.js",
    sources: ["widgets/tabs.js"],
    transform: patchTabs,
  },
  { name: "jquery.ui.button.js", sources: ["widgets/button.js"] },
  { name: "jquery.ui.effect.js", sources: ["effect.js"] },
  ...SINGLE_SOURCE_EFFECTS.map((e) => ({
    name: `jquery.ui.effect-${e}.js`,
    sources: [`effects/effect-${e}.js`],
  })),
  {
    name: "jquery.ui.effect-scale.js",
    sources: ["effects/effect-size.js", "effects/effect-scale.js"],
  },
];

/** Produce an output's final content: concatenate its sources, then apply its transform if present. */
const buildOutputContent = (spec: OutputSpec): string => {
  const code = concatSources(spec.sources);
  return spec.transform ? spec.transform(code) : code;
};

/** Concatenates and transforms an output's sources, then creates its Terser-minified form. */
const buildAssembledOutput = (spec: OutputSpec): AssembledOutput => {
  const fileName = spec.name;
  const unminified = buildOutputContent(spec);
  const { code } = minify_sync(
    { [fileName]: unminified },
    { format: { comments: false } },
  );

  if (typeof code !== "string") {
    throw new Error(`Terser produced no output for ${fileName}`);
  }

  return { unminified, minified: code };
};

/** Writes the unminified form and derives the `.min.js` filename for its minified counterpart. */
const writeAssembledOutput = (
  fileName: string,
  { unminified, minified }: AssembledOutput,
): void => {
  const unminifiedPath = path.join(jsOutputDir, fileName);
  const minifiedPath = path.join(
    jsOutputDir,
    `${fileName.slice(0, -3)}.min.js`,
  );

  fs.writeFileSync(unminifiedPath, unminified, "utf8");
  fs.writeFileSync(minifiedPath, minified, "utf8");
};

/** Builds and writes the unminified and minified files for one legacy output specification. */
const assemble = (spec: OutputSpec): void => {
  const output = buildAssembledOutput(spec);
  writeAssembledOutput(spec.name, output);
};

/**
 * Datepicker locale packs are served raw (the langpack wrapper has no .hasMin()):
 * ui/i18n/datepicker-<lang>.js -> i18n/jquery.ui.datepicker-<lang>.js.
 */
const copyDatepickerLocales = (): void => {
  const localePattern = /^datepicker-.+\.js$/;

  const srcI18n = path.join(uiSourceDir, "i18n");
  const localeFiles = fs
    .readdirSync(srcI18n)
    .filter((file) => localePattern.test(file));

  if (localeFiles.length === 0) {
    throw new Error(
      `No jQuery UI datepicker locale files found in: ${srcI18n}`,
    );
  }

  for (const file of localeFiles) {
    fs.copyFileSync(
      path.join(srcI18n, file),
      path.join(i18nOutputDir, `jquery.ui.${file}`),
    );
  }
};

/** Assemble the legacy JavaScript bundles and datepicker locale packs from jQuery UI sources. */
export const assembleUi = (): void => {
  fs.mkdirSync(jsOutputDir, { recursive: true });
  fs.mkdirSync(i18nOutputDir, { recursive: true });

  for (const spec of OUTPUT_SPECS) {
    assemble(spec);
  }
  copyDatepickerLocales();
};
