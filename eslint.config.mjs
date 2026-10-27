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
import { defineConfig } from "eslint/config";
import typescriptEslint from "@typescript-eslint/eslint-plugin";
import notice from "eslint-plugin-notice";
import unusedImports from "eslint-plugin-unused-imports";
import globals from "globals";
import tsParser from "@typescript-eslint/parser";
import path from "node:path";
import { fileURLToPath } from "node:url";
import js from "@eslint/js";
import { FlatCompat } from "@eslint/eslintrc";
import reactHooks from "eslint-plugin-react-hooks";
import jsxA11y from "eslint-plugin-jsx-a11y";
import vitest from "@vitest/eslint-plugin";

const __filename = fileURLToPath(import.meta.url);
const __dirname = path.dirname(__filename);
const compat = new FlatCompat({
  baseDirectory: __dirname,
  recommendedConfig: js.configs.recommended,
  allConfig: js.configs.all,
});

export default defineConfig([
  {
    extends: compat.extends(
      "eslint:recommended",
      "plugin:@typescript-eslint/eslint-recommended",
      "plugin:@typescript-eslint/recommended",
      "plugin:react/recommended",
      // Matches tsconfig's `"jsx": "react-jsx"` - the automatic runtime injects
      // the JSX factory itself, so React no longer needs to be in scope.
      "plugin:react/jsx-runtime",
      "plugin:jsx-a11y/recommended",
      "plugin:prettier/recommended",
    ),

    plugins: {
      "@typescript-eslint": typescriptEslint,
      notice,
      "unused-imports": unusedImports,
      "react-hooks": reactHooks,
      "jsx-a11y": jsxA11y,
    },

    languageOptions: {
      globals: {
        ...globals.node,
        ...globals.browser,
        ...globals.jquery,
      },
      parserOptions: {
        ecmaFeatures: {
          jsx: true,
        },
      },
      parser: tsParser,
    },

    settings: {
      react: {
        version: "19",
      },
    },

    rules: {
      "no-eval": "error",
      // Some legacy code uses require() to import modules.
      "@typescript-eslint/no-require-imports": "off",
      "@typescript-eslint/no-unused-vars": [
        "error",
        {
          // Ignore args whose names start with "_".
          argsIgnorePattern: "^_",
          ignoreRestSiblings: true,
        },
      ],
      "@typescript-eslint/no-unused-expressions": "off",
      "jsx-a11y/no-autofocus": "off",
      "notice/notice": [
        "error",
        {
          templateFile: "licenseHeader.js",
        },
      ],
      "no-restricted-syntax": [
        "error",
        {
          selector:
            "ImportDeclaration[source.value='react'] :matches(ImportDefaultSpecifier)",
          message: "Use namespace import to import React",
        },
      ],
      "react/display-name": "off",
      "react/jsx-key": "off",
      "react/jsx-boolean-value": "error",
      "react/jsx-curly-brace-presence": "error",
      "react/jsx-fragments": "error",
      "react/jsx-no-useless-fragment": "error",
      "react/prefer-stateless-function": "error",
      "react-hooks/exhaustive-deps": "error",
      "unused-imports/no-unused-imports": "error",
      "react/no-unescaped-entities": "off",
    },
  },
  // Overrides for files in react-front-end.
  {
    files: [
      "react-front-end/tsrc/**/*.{ts,tsx}",
      "react-front-end/__tests__/**/*.{ts,tsx}",
      "react-front-end/__stories__/**/*.{ts,tsx}",
      "react-front-end/__mocks__/**/*.{ts,tsx}",
    ],
    languageOptions: {
      parserOptions: {
        project: "react-front-end/tsconfig.json",
      },
    },
    rules: {
      "no-var": "error",
      "prefer-const": "error",
      "@typescript-eslint/consistent-type-definitions": ["error", "interface"],
      "@typescript-eslint/no-explicit-any": "error",
      "@typescript-eslint/no-inferrable-types": "error",
      "@typescript-eslint/no-non-null-assertion": "error",
      "@typescript-eslint/no-unnecessary-type-assertion": "error",
      "@typescript-eslint/prefer-optional-chain": "error",
    },
  },
  // The New UI's tests run under Vitest.
  {
    files: [
      "react-front-end/__tests__/**/*.{ts,tsx}",
      "react-front-end/vitest.setup.ts",
    ],
    // `vitest.configs.env` declares the Vitest globals: `vitest.config.mts` turns on `globals`, so
    // tests use `describe`, `expect` and `vi` unimported.
    extends: [vitest.configs.recommended, vitest.configs.env],
    rules: {
      // It is useful in tests to be able to use non-null-assertions - especially for values
      // which will then be checked with expect matchers.
      "@typescript-eslint/no-non-null-assertion": "off",
      // Disable this rule since we import a lot of variables and functions from mock file and pass it to the render function.
      "vitest/no-mocks-import": "off",
      "vitest/expect-expect": [
        "warn",
        {
          assertFunctionNames: ["expect*"],
        },
      ],
    },
  },
  // The REST client's tests run under Vitest. The REST client lints with its own config, but
  // lint-staged runs from the root and ESLint 9 looks up the config from the working directory, so
  // applies this one. This block mirrors the test rules in oeq-ts-rest-api/eslint.config.mjs.
  // ESLint 10 looks the config up from each file instead, after which this block can go.
  {
    files: ["oeq-ts-rest-api/test/**/*.test.ts"],
    extends: [vitest.configs.recommended, vitest.configs.env],
    rules: {
      // Several tests assert through helpers named `expect...`, such as `expectResultHasSearch`.
      "vitest/expect-expect": ["error", { assertFunctionNames: ["expect*"] }],
      // It is useful in tests to be able to use non-null-assertions - especially for values
      // which will then be checked with expect matchers.
      "@typescript-eslint/no-non-null-assertion": "off",
    },
  },
  // The legacy JavaScript tests still run under Jest.
  {
    files: [
      "Source/Plugins/Core/com.equella.core/test/javascript/**/*.{js,ts}",
    ],
    extends: compat.extends("plugin:jest/recommended", "plugin:jest/style"),
    settings: {
      jest: {
        version: 29,
      },
    },
    rules: {
      "jest/no-mocks-import": "off",
      "jest/expect-expect": [
        "warn",
        {
          assertFunctionNames: ["expect*"],
        },
      ],
    },
  },
  {
    ignores: [
      "**/node_modules",
      "**/target",
      "**/output",
      // Institution fixtures for the autotests. These contain third-party content, such as the
      // JavaScript inside SCORM packages, which must be preserved byte-for-byte rather than linted
      // or reformatted.
      "autotest/institutions/**",
    ],
  },
]);
