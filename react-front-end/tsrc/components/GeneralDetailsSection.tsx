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
import { ListItem, ListItemText, Typography } from "@mui/material";
import { absurd, pipe } from "fp-ts/function";
import * as R from "fp-ts/Record";
import * as React from "react";
import { memo } from "react";
import {
  FieldDescriptor,
  FieldWiring,
  GeneralDetailFieldProps,
} from "./generaldetailssection/GeneralDetailsHelper";
import { GeneralDetailsSelect } from "./generaldetailssection/GeneralDetailsSelect";
import { GeneralDetailsSwitch } from "./generaldetailssection/GeneralDetailsSwitch";
import { GeneralDetailsTextField } from "./generaldetailssection/GeneralDetailsTextField";
import SettingsList from "./SettingsList";
import SettingsListControl from "./SettingsListControl";
import { languageStrings } from "../util/langstrings";
import { OrdAsIs } from "../util/Ord";

export interface GeneralDetailsSectionProps extends FieldWiring {
  /**
   * The title of the general details section.
   */
  title: string;
  /**
   * The description of the section.
   */
  desc?: string;
  /**
   * A record that contains the descriptor for each general detail field.
   */
  fields: Record<string, FieldDescriptor>;
}

/**
 * The control a descriptor asks for.
 */
const fieldControl = (props: GeneralDetailFieldProps): React.JSX.Element => {
  switch (props.kind) {
    case "text":
    case "password":
      return <GeneralDetailsTextField {...props} />;
    case "switch":
      return <GeneralDetailsSwitch {...props} />;
    case "select":
      return <GeneralDetailsSelect {...props} />;
    default:
      return absurd(props);
  }
};

/**
 * One row of a general details section: the label and description on the left, the control the
 * descriptor asks for on the right. Also usable on its own for a field that sits outside a
 * `GeneralDetailsSection`.
 *
 * Memoised so that editing one field of a form does not re-render every other field on it. All of
 * a descriptor's properties are plain values, so the default shallow comparison is enough - which
 * is the point of describing fields as data.
 */
export const GeneralDetailField = memo((props: GeneralDetailFieldProps) => (
  <SettingsListControl
    primaryText={
      <>
        {props.label}
        {props.required ? " *" : ""}
      </>
    }
    secondaryText={props.desc}
    control={fieldControl(props)}
  />
));

/**
 * This component is used to display and edit different types of input details in a form view.
 */
const GeneralDetailsSection = ({
  title,
  desc,
  fields,
  onChange,
  showValidationErrors,
}: GeneralDetailsSectionProps) => (
  <SettingsList subHeading={title}>
    {desc && (
      <ListItem>
        <ListItemText>{desc}</ListItemText>
      </ListItem>
    )}
    {pipe(
      fields,
      R.collect(OrdAsIs)((key, field) => (
        <GeneralDetailField
          key={key}
          {...field}
          onChange={onChange}
          showValidationErrors={showValidationErrors}
        />
      )),
    )}
    <Typography variant="caption" color="textSecondary">
      {languageStrings.common.required}
    </Typography>
  </SettingsList>
);

export default GeneralDetailsSection;
