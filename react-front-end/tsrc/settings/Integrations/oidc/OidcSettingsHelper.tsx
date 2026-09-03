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
import * as O from "fp-ts/Option";
import { isEqual } from "lodash";
import { getBaseUrl } from "../../../AppConfig";
import {
  FieldDescriptor,
  passwordMask,
} from "../../../components/generaldetailssection/GeneralDetailsHelper";
import { ListItem, ListItemText, MenuItem } from "@mui/material";
import { absurd, constTrue, pipe } from "fp-ts/function";
import SettingsList from "../../../components/SettingsList";
import SettingsListConfiguration from "../../../components/SettingsListConfiguration";
import { keysetUrlDetails } from "../../../modules/Lti13PlatformsModule";
import { languageStrings } from "../../../util/langstrings";
import { isNonEmptyString, isValidURL } from "../../../util/validation";
import * as OEQ from "@openequella/rest-api-client";
import * as A from "fp-ts/Array";
import * as M from "fp-ts/Map";
import * as S from "fp-ts/string";
import * as RNEA from "fp-ts/ReadonlyNonEmptyArray";
import * as R from "fp-ts/Record";

const {
  enable: enableLabel,
  issuer: issuerLabel,
  issuerDesc,
  authCodeClientId: authCodeClientIdLabel,
  authCodeClientSecret: authCodeClientSecretLabel,
  authUrl: authUrlLabel,
  authUrlDesc,
  keysetUrl: keysetUrlLabel,
  keysetUrlDesc,
  tokenUrl: tokenUrlLabel,
  tokenUrlDesc,
  usernameClaim: usernameClaimLabel,
  usernameClaimDesc,
  seamlessSso: seamlessSsoLabel,
  seamlessSsoDesc,
} = languageStrings.settings.integration.oidc.generalDetails;
const {
  platform: platformLabel,
  generic: {
    apiUrl: apiUrlLabel,
    apiUrlDesc,
    apiClientId: apiClientIdLabel,
    apiClientIdDesc,
    apiClientSecret: apiClientSecretLabel,
    apiClientSecretDesc,
  },
} = languageStrings.settings.integration.oidc.apiDetails;
const { missingValue, invalidUrl } = languageStrings.error;
const {
  title: oeqDetailsTitle,
  desc: oeqDetailsDesc,
  redirect: redirectTitle,
} = languageStrings.settings.integration.oidc.oeqDetails;

const baseUrl = getBaseUrl();

export const platforms = new Map<OEQ.Oidc.IdentityProviderPlatform, string>([
  ["ENTRA_ID", "Entra ID"],
  ["AUTH0", "Auth0"],
  ["OKTA", "Okta"],
]);

export const defaultApiDetails: OEQ.Oidc.RestApiDetails = {
  apiUrl: "",
  apiClientId: "",
};

/**
 * Because Entra ID is selected by default, use the default Entra ID API values for apiDetails.
 */
export const defaultConfig: OEQ.Oidc.IdentityProvider = {
  enabled: false,
  platform: "ENTRA_ID",
  issuer: "",
  authCodeClientId: "",
  authCodeClientSecret: "",
  authUrl: "",
  keysetUrl: "",
  tokenUrl: "",
  defaultRoles: new Set(),
  seamlessSso: false,
  ...defaultApiDetails,
};

// Built once, since the options never change.
const platformOptions = pipe(
  platforms,
  M.toArray(S.Ord),
  A.map(([platform, label]) => (
    <MenuItem key={platform} value={platform}>
      {label}
    </MenuItem>
  )),
);

/**
 * Build the field descriptors for the general details section. Pure data: the change handler and
 * the validation display flag are supplied where the section is rendered.
 *
 * @param fields Contains value of each field.
 * @param isConfigured Whether the server already has the general details.
 */
export const generateGeneralDetails = (
  {
    enabled,
    issuer,
    authCodeClientId,
    authCodeClientSecret,
    authUrl,
    keysetUrl,
    tokenUrl,
    usernameClaim,
    seamlessSso,
  }: OEQ.Oidc.IdentityProvider,
  isConfigured: boolean,
): RNEA.ReadonlyNonEmptyArray<FieldDescriptor> => [
  {
    kind: "switch",
    label: enableLabel,
    required: true,
    fieldKey: "enabled",
    checked: enabled,
  },
  {
    kind: "text",
    label: issuerLabel,
    desc: issuerDesc,
    required: true,
    validate: isNonEmptyString,
    fieldKey: "issuer",
    value: issuer,
    errorMessage: missingValue,
  },
  {
    kind: "text",
    label: authCodeClientIdLabel,
    required: true,
    validate: isNonEmptyString,
    fieldKey: "authCodeClientId",
    value: authCodeClientId,
    errorMessage: missingValue,
  },
  {
    kind: "password",
    label: authCodeClientSecretLabel,
    required: true,
    // Validation is not required for updating but required for the initial creation.
    validate: isConfigured ? constTrue : isNonEmptyString,
    fieldKey: "authCodeClientSecret",
    value: authCodeClientSecret,
    placeholder: isConfigured ? passwordMask : undefined,
    errorMessage: missingValue,
  },
  {
    kind: "text",
    label: authUrlLabel,
    desc: authUrlDesc,
    required: true,
    validate: isValidURL,
    fieldKey: "authUrl",
    value: authUrl,
    errorMessage: invalidUrl,
  },
  {
    kind: "text",
    label: keysetUrlLabel,
    desc: keysetUrlDesc,
    required: true,
    validate: isValidURL,
    fieldKey: "keysetUrl",
    value: keysetUrl,
    errorMessage: invalidUrl,
  },
  {
    kind: "text",
    label: tokenUrlLabel,
    desc: tokenUrlDesc,
    required: true,
    validate: isValidURL,
    fieldKey: "tokenUrl",
    value: tokenUrl,
    errorMessage: invalidUrl,
  },
  {
    kind: "text",
    label: usernameClaimLabel,
    desc: usernameClaimDesc,
    required: false,
    fieldKey: "usernameClaim",
    value: usernameClaim,
  },
  {
    kind: "switch",
    label: seamlessSsoLabel,
    desc: seamlessSsoDesc,
    required: false,
    fieldKey: "seamlessSso",
    checked: seamlessSso,
  },
];

/**
 * The API fields shared across platforms, keyed by name so that `generateApiDetails` can pick out
 * the ones its platform asks for. Not the shape a section renders - that is an array, in the order
 * the fields should appear.
 */
const apiDetails = (
  { apiUrl, apiClientId, apiClientSecret }: OEQ.Oidc.IdentityProvider,
  isSecretConfigured: boolean,
): Record<"apiUrl" | "apiClientId" | "apiClientSecret", FieldDescriptor> => {
  return {
    apiUrl: {
      kind: "text",
      label: apiUrlLabel,
      desc: apiUrlDesc,
      required: true,
      validate: isValidURL,
      fieldKey: "apiUrl",
      value: apiUrl,
      errorMessage: invalidUrl,
    },
    apiClientId: {
      kind: "text",
      label: apiClientIdLabel,
      desc: apiClientIdDesc,
      required: true,
      validate: isNonEmptyString,
      fieldKey: "apiClientId",
      value: apiClientId,
      errorMessage: missingValue,
    },
    apiClientSecret: {
      kind: "password",
      label: apiClientSecretLabel,
      desc: apiClientSecretDesc,
      required: true,
      // Validation is not required for updating but required for the initial creation.
      validate: isSecretConfigured ? constTrue : isNonEmptyString,
      fieldKey: "apiClientSecret",
      value: apiClientSecret,
      placeholder: isSecretConfigured ? passwordMask : undefined,
      errorMessage: missingValue,
    },
  };
};

/**
 * The `fieldKey` of the platform selector. The page routes this field's changes to a dedicated
 * action - switching platform swaps the API detail values over as well - so it needs to recognise
 * the key that `generatePlatform` hands out.
 */
export const platformFieldKey = "platform";

/**
 * Generate the descriptor for the platform selector.
 *
 * @param platform Current selected platform.
 */
export const generatePlatform = (
  platform: OEQ.Oidc.IdentityProviderPlatform,
): RNEA.ReadonlyNonEmptyArray<FieldDescriptor> => [
  {
    kind: "select",
    label: platformLabel,
    required: true,
    validate: isNonEmptyString,
    fieldKey: platformFieldKey,
    value: platform,
    options: platformOptions,
  },
];

/**
 * Generate the field descriptors for the API configuration of the selected identity providers.
 *
 * @param idpDetails Contains the value of the platform specific details.
 * @param isSecretConfigured Whether the server already has the API secrete.
 */
export const generateApiDetails = (
  idpDetails: OEQ.Oidc.IdentityProvider,
  isSecretConfigured: boolean,
): RNEA.ReadonlyNonEmptyArray<FieldDescriptor> => {
  const platform = idpDetails.platform;

  const { apiUrl, apiClientId, apiClientSecret } = apiDetails(
    idpDetails,
    isSecretConfigured,
  );

  switch (platform) {
    case "AUTH0":
      return [apiUrl, apiClientId, apiClientSecret];
    case "ENTRA_ID":
      return [apiClientId, apiClientSecret];
    case "OKTA":
      return [apiUrl, apiClientId];
    default:
      return absurd(platform);
  }
};

const oeqDetails = {
  redirect: {
    name: redirectTitle,
    value: `${baseUrl}oidc/callback`,
  },
  keysetUrl: keysetUrlDetails,
};

/*** A list of OEQ details for the OIDC settings. **/
export const oeqDetailsList = (
  <SettingsList subHeading={oeqDetailsTitle}>
    <ListItem>
      <ListItemText>{oeqDetailsDesc}</ListItemText>
    </ListItem>
    {pipe(
      oeqDetails,
      R.toEntries,
      A.map(([key, { name, value }]) => (
        <SettingsListConfiguration key={key} title={name} value={value} />
      )),
    )}
  </SettingsList>
);

/**
 * Compare the initial and current details to see if the configuration has changed.
 * In order to handle the secret field,
 * It will consider the configuration is not changed if the current value is an empty string and the initial value is missing.
 */
export const hasConfigurationChanged = (
  initialDetails: OEQ.Oidc.IdentityProvider,
  currentDetails: OEQ.Oidc.IdentityProvider,
): boolean => {
  // Helper function to check if a field has changed compared to the initial value.
  const hasKeyChanged = (key: string, currentValue: unknown): boolean =>
    pipe(
      Object.entries(initialDetails),
      R.fromEntries,
      R.lookup(key),
      O.fold(
        // If the key is missing in initialDetails, consider it changed if currentValue is a non-empty string.
        // For secret values which are absent in the initial details, if the current value is a non-empty string, it's considered changed;
        // For other values do a normal comparison.
        // Because there is a case user might input some value and then delete it, then the value will become empty string.
        () => S.isString(currentValue) && !S.isEmpty(currentValue),
        // If the key is present in initialDetails, check for equality
        (initialValue) => !isEqual(initialValue, currentValue),
      ),
    );

  return pipe(
    Object.entries(currentDetails),
    // Check if any key-value pair in currentDetails indicates a change
    A.some(([key, currentValue]) => hasKeyChanged(key, currentValue)),
  );
};
