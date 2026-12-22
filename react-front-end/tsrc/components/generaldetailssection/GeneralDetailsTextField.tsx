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
import { TextField } from "@mui/material";
import * as React from "react";
import { ControlProps } from "./GeneralDetailsHelper";

/**
 * The control a `GeneralDetailsSection` renders for a field of kind `text` or `password`, shown
 * masked for the latter. Built for that section rather than for general use: its props are a field
 * descriptor plus the wiring the section supplies, so reach for MUI's `TextField` directly outside
 * of one.
 */
export const GeneralDetailsTextField = ({
  kind,
  label,
  value,
  disabled,
  required,
  fieldKey,
  onChange,
  showValidationErrors,
  validate,
  errorMessage,
  placeholder,
}: ControlProps<"text" | "password">): React.JSX.Element => {
  const showError = validate && showValidationErrors ? !validate(value) : false;

  return (
    <TextField
      fullWidth
      error={showError}
      aria-label={label}
      required={required}
      placeholder={placeholder}
      // Set a default empty string value to prevent uncontrolled input warning.
      value={value ?? ""}
      size="small"
      disabled={disabled}
      onChange={(event) => onChange(fieldKey, event.target.value)}
      helperText={showError ? errorMessage : undefined}
      type={kind}
    />
  );
};
