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
import { FormControl, Select } from "@mui/material";
import * as React from "react";
import { languageStrings } from "../../util/langstrings";
import { ControlProps } from "./GeneralDetailsHelper";

const { select: selectLabel } = languageStrings.common.action;

/**
 * The control a `GeneralDetailsSection` renders for a field of kind `select`. Built for that
 * section rather than for general use: its props are a field descriptor plus the wiring the
 * section supplies, so reach for MUI's `Select` directly outside of one.
 */
export const GeneralDetailsSelect = ({
  label,
  value,
  options,
  disabled,
  fieldKey,
  onChange,
}: ControlProps<"select">): React.JSX.Element => (
  <FormControl size="small" fullWidth disabled={disabled}>
    <Select
      aria-label={`${selectLabel} ${label}`}
      value={value}
      onChange={(event) => onChange(fieldKey, event.target.value)}
      variant="outlined"
    >
      {options}
    </Select>
  </FormControl>
);
