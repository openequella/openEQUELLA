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
import { MenuItem } from "@mui/material";
import * as RNEA from "fp-ts/ReadonlyNonEmptyArray";
import * as S from "fp-ts/string";
import type { Meta, StoryFn } from "@storybook/react-vite";
import {
  GeneralDetailsSection,
  GeneralDetailsSectionProps,
} from "../../tsrc/components/generaldetailssection/GeneralDetailsSection";
import { FieldDescriptor } from "../../tsrc/components/generaldetailssection/GeneralDetailsHelper";

// Built once at module level, as the `select` kind asks for.
const countryOptions = ["England", "Scotland", "Wales"].map((country) => (
  <MenuItem key={country} value={country}>
    {country}
  </MenuItem>
));

const defaultDetails: RNEA.ReadonlyNonEmptyArray<FieldDescriptor> = [
  {
    kind: "text",
    label: "firstname",
    desc: "This is a required input",
    required: true,
    fieldKey: "firstname",
    value: "James",
  },
  {
    kind: "text",
    label: "lastname",
    required: false,
    fieldKey: "lastname",
    value: "Bond",
  },
  {
    kind: "text",
    label: "Email",
    desc: "This is an input with validation: length > 5",
    required: false,
    validate: (value: unknown) => S.isString(value) && value.length > 5,
    fieldKey: "email",
    value: "input",
    errorMessage: "Must be longer than 5 characters",
  },
  {
    kind: "text",
    label: "Description",
    desc: "This is a disabled input",
    required: false,
    fieldKey: "description",
    value: "Some descriptions",
    disabled: true,
  },
  {
    kind: "switch",
    label: "Gender",
    desc: "This is a Switch",
    required: true,
    fieldKey: "gender",
    checked: true,
  },
  {
    kind: "select",
    label: "Country",
    desc: "This is a Select",
    required: false,
    fieldKey: "country",
    value: "England",
    options: countryOptions,
  },
];

export default {
  title: "component/GeneralDetailsSection",
  component: GeneralDetailsSection,
  argTypes: {
    onChange: { action: "onChange" },
  },
} as Meta<GeneralDetailsSectionProps>;

export const Standard: StoryFn<GeneralDetailsSectionProps> = (args) => (
  <GeneralDetailsSection {...args} />
);
Standard.args = {
  title: "General Details",
  desc: "This is description",
  fields: defaultDetails,
  showValidationErrors: false,
};

/**
 * The same form once the user has tried to submit: every field whose `validate` fails - here the
 * too-short Email - shows its error.
 */
export const ShowingValidationErrors: StoryFn<GeneralDetailsSectionProps> = (
  args,
) => <GeneralDetailsSection {...args} />;
ShowingValidationErrors.args = {
  ...Standard.args,
  showValidationErrors: true,
};
