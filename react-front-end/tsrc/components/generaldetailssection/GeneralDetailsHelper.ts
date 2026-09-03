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
import * as A from "fp-ts/Array";
import { pipe } from "fp-ts/function";
import * as O from "fp-ts/Option";
import * as R from "fp-ts/Record";
import * as React from "react";

// unicode: U+2022 bullet
export const passwordMask = "••••••••••";

/**
 * What every field of a general details section says about itself, regardless of the kind of
 * control it is edited with.
 */
interface FieldBasics {
  /** The label shown on the left hand side of the row, and used as the control's aria-label. */
  label: string;
  /** The secondary text shown under the label. */
  desc?: string;
  /** `true` if the field must have a non-empty value. */
  required: boolean;
  /** `true` if the field cannot be edited. */
  disabled?: boolean;
  /** Function to check whether the value meets certain requirements. */
  validate?: (value: unknown) => boolean;
  /** Identifies the field within the form, and is handed back to `onChange`. */
  fieldKey: string;
}

/**
 * A field of a general details section, described as data rather than as a pre-built element.
 *
 * The section renders each descriptor as a memoised row, so typing in one field leaves every
 * other field untouched. That only works because a descriptor is plain, flat values, which
 * `React.memo`'s shallow comparison can check one by one: a pre-built element would be a new
 * object on every render of the form - even when nothing about the field changed - and no row
 * could ever be skipped. The same reasoning is why the values must stay at the top level (a
 * nested "props" object would be a new object each render too) and why reference-typed members
 * such as `validate` and `options` must be module-level constants or memoised.
 */
export type FieldDescriptor = FieldBasics &
  (
    | {
        /** A single-line input, shown masked when `password`. */
        kind: "text" | "password";
        /** The current value of the field. */
        value: string | undefined;
        /** The error message to show under the field when `validate` fails. */
        errorMessage?: string;
        /** The placeholder to show while the field is empty. */
        placeholder?: string;
      }
    | {
        kind: "switch";
        /** Whether the switch is on. */
        checked: boolean;
      }
    | {
        kind: "select";
        /** The currently selected option. */
        value: string;
        /**
         * The options to choose from, as `MenuItem`s.
         *
         * Build these once - at module level, or in a `useMemo` when they depend on props. Fields
         * are skipped based on a shallow comparison of their descriptor, and an array rebuilt on
         * every render is a new object every time even when its contents are identical, so this
         * field would silently be re-rendered on every keystroke anywhere in the form.
         */
        options: React.JSX.Element[];
      }
  );

/**
 * What the section supplies to every one of its fields.
 */
export interface FieldWiring {
  /**
   * Called when the user edits any field: `fieldKey` says which one, `value` is what they entered.
   * A typical handler updates that one entry of the form state:
   *
   * ```ts
   * const onChange = useCallback(
   *   (key: string, value: string | boolean) =>
   *     setForm((current) => ({ ...current, [key]: value })),
   *   [],
   * );
   * ```
   *
   * The example is the recommended shape: one `useCallback` with an empty dependency array,
   * updating state through the functional form of `setState` (a reducer `dispatch` works just as
   * well).
   *
   * Passing a plain function instead - `onChange={(key, v) => setForm({ ...form, [key]: v })}` -
   * still works, but silently loses the performance the fields are built for: it is a new
   * function object on every render, so the `React.memo` around each field sees a changed prop
   * every time, and all fields re-render on every keystroke instead of only the edited one.
   *
   * The functional `setState` in the example is what keeps the dependency array empty: the
   * handler never touches `form` itself - React passes the latest state in - so there is nothing
   * for `useCallback` to depend on.
   */
  onChange: (fieldKey: string, value: string | boolean) => void;
  /**
   * Whether the form has entered its show-errors mode - typically flipped to `true` when the user
   * first tries to submit, so that a freshly opened form is not covered in errors for fields they
   * have not touched yet. Which fields then actually show an error is decided per field, by its
   * `validate` against its current value.
   */
  showValidationErrors: boolean;
}

/**
 * Everything one field row needs: what the field says about itself (its descriptor) plus what the
 * form supplies to every field (the shared change handler and the show-errors flag). Within a
 * `GeneralDetailsSection` the wiring half is filled in automatically; supply it yourself when
 * using `GeneralDetailField` on its own.
 */
export type GeneralDetailFieldProps = FieldDescriptor & FieldWiring;

/** The props of one specific kind of field, plus the wiring the section supplies. */
export type ControlProps<K extends FieldDescriptor["kind"]> = Extract<
  GeneralDetailFieldProps,
  { kind: K }
>;

/**
 * Check each field in the record to see if they are valid through the validate function.
 *
 * @param renderOptions The descriptor for each field, which contains the validation function.
 * @param values Current value for each field.
 */
export const checkValidations = (
  renderOptions: Record<string, { validate?: (value: unknown) => boolean }>,
  values: Record<string, unknown>,
): boolean =>
  pipe(
    renderOptions,
    R.toEntries,
    A.every(([key, data]) => {
      const fieldValue = pipe(values, R.lookup(key), O.toUndefined);
      return data.validate?.(fieldValue) ?? true;
    }),
  );
