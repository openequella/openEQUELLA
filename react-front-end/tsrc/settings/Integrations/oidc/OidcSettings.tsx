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
import { Card, CardContent, Divider, Grid } from "@mui/material";
import { flow, identity, pipe } from "fp-ts/function";
import * as T from "fp-ts/Task";
import {
  memo,
  useCallback,
  useContext,
  useEffect,
  useState,
  useReducer,
} from "react";
import { CustomRolesMappings } from "../../../components/CustomRoleHelper";
import CustomRolesMappingControl from "../../../components/CustomRolesMappingControl";
import {
  GeneralDetailField,
  GeneralDetailsSection,
} from "../../../components/generaldetailssection/GeneralDetailsSection";
import { checkValidations } from "../../../components/generaldetailssection/GeneralDetailsHelper";
import SettingPageTemplate from "../../../components/SettingPageTemplate";
import SettingsList from "../../../components/SettingsList";
import SpinnerOverlay from "../../../components/SpinnerOverlay";
import { AppContext } from "../../../mainui/App";
import { routes } from "../../../mainui/routes";
import {
  templateDefaults,
  TemplateUpdateProps,
} from "../../../mainui/Template";
import {
  getOidcSettings,
  updateOidcSettings,
} from "../../../modules/OidcModule";
import { languageStrings } from "../../../util/langstrings";
import * as OEQ from "@openequella/rest-api-client";
import * as TE from "../../../util/TaskEither.extended";
import * as E from "fp-ts/Either";
import SelectRoleControl from "../../../components/SelectRoleControl";
import { isNonEmptyString } from "../../../util/validation";
import {
  generateGeneralDetails,
  generateApiDetails,
  generatePlatform,
  oeqDetailsList,
  platformFieldKey,
} from "./OidcSettingsHelper";
import * as O from "fp-ts/Option";
import * as RNEA from "fp-ts/ReadonlyNonEmptyArray";
import * as R from "fp-ts/Record";
import * as S from "fp-ts/string";
import { initialState, reducer } from "./OidcSettingsReducer";

const {
  name,
  generalDetails: { title: generalDetailsTitle },
  apiDetails: { title: apiDetailsTitle, desc: apiDetailsDesc },
  mappings: {
    title: mappingsTitle,
    defaultRole: defaultRoleTitle,
    defaultRoleDesc,
    roleClaim: roleClaimTitle,
    roleClaimDesc,
    customRoleDialog: customRoleDialogStrings,
    userIdAttributeLabel,
    userIdAttributeDesc,
  },
} = languageStrings.settings.integration.oidc;
const { edit: editLabel } = languageStrings.common.action;
const { checkForm } = languageStrings.common.result;

/**
 * Typing in any field re-renders this whole page on every keystroke. Memoising these two controls
 * lets React skip them each time, which is safe because none of their props change while a field
 * is being edited.
 */
const MemoSelectRoleControl = memo(SelectRoleControl);
const MemoCustomRolesMappingControl = memo(CustomRolesMappingControl);

export type OidcSettingsProps = TemplateUpdateProps;

const OidcSettings = ({ updateTemplate }: OidcSettingsProps) => {
  const { appErrorHandler } = useContext(AppContext);
  const [showSnackBar, setShowSnackBar] = useState(false);
  const [showValidationErrors, setShowValidationErrors] = useState(false);

  const [state, dispatch] = useReducer(reducer, initialState);
  const { status, config, initialConfig, serverHasConfig, isConfigChanged } =
    state;

  useEffect(() => {
    updateTemplate((tp) => ({
      ...templateDefaults(name)(tp),
      backRoute: routes.Settings.to,
    }));
  }, [updateTemplate]);

  // Fetch OIDC settings from the server.
  useEffect(() => {
    if (status !== "initialising") return;

    // Get the OIDC settings from the server and for the 404 error only indicates the settings are not set yet,
    // thus return None, otherwise for other error throw it.
    const getOidcSettingsFromServer = (): Promise<
      O.Option<OEQ.Oidc.IdentityProvider>
    > =>
      pipe(
        TE.tryCatch(getOidcSettings, identity),
        TE.fold(
          (error) =>
            OEQ.Errors.isApiError(error) && error.status === 404
              ? T.of(O.none)
              : T.fromIO(() => {
                  throw error;
                }),
          (result) => T.of(O.some(result)),
        ),
      )();

    pipe(
      TE.tryCatch(() => getOidcSettingsFromServer(), String),
      TE.match(
        (e) => {
          appErrorHandler(e);
          dispatch({ type: "init-complete", serverHasConfig: false });
        },
        flow(O.toUndefined, (idp) => {
          dispatch({
            type: "init-complete",
            initialConfig: idp,
            serverHasConfig: idp !== undefined,
          });
        }),
      ),
    )();
  }, [appErrorHandler, status]);

  // ==== ON CHANGE HANDLERS  ====
  // Every control on this page is memoised on a shallow comparison of its props,
  // so each of the handlers below has to keep the same identity across renders. Dispatching an
  // action that carries only what changed is what lets them: there is nothing for them to close
  // over.

  // Update the corresponding value in idpConfigurations state based on the provided key.
  const onPlainConfigChange = useCallback(
    (key: string, value: unknown) =>
      dispatch({ type: "configure-plain-field", key, value }),
    [],
  );

  // The role claim decides whether there is any role configuration at all, so it gets its own
  // action rather than going through `onPlainConfigChange`. The field key is unused, and the value
  // of a text field is always a string - the guard is for the types.
  const onRoleClaimChange = useCallback(
    (_key: string, roleClaim: string | boolean) =>
      S.isString(roleClaim) &&
      dispatch({ type: "configure-role-claim", roleClaim }),
    [],
  );

  // Switching platform swaps the API detail values over as well, so it gets its own action rather
  // than going through `onPlainConfigChange`.
  const onPlatformChange = useCallback(
    (value: string | boolean) =>
      pipe(
        value,
        O.fromPredicate(OEQ.Codec.Oidc.IdentityProviderPlatformCodec.is),
        O.fold(
          () => appErrorHandler(`Unsupported platform ${value}`),
          (platform) => dispatch({ type: "configure-platform", platform }),
        ),
      ),
    [appErrorHandler],
  );

  const onApiDetailsChange = useCallback(
    (key: string, value: string | boolean) =>
      key === platformFieldKey
        ? onPlatformChange(value)
        : onPlainConfigChange(key, value),
    [onPlainConfigChange, onPlatformChange],
  );

  const onDefaultRolesChange = useCallback(
    (roles: ReadonlySet<string>) =>
      dispatch({
        type: "configure-plain-field",
        key: "defaultRoles",
        value: roles,
      }),
    [],
  );

  const onCustomRolesChange = useCallback(
    (customRoles: CustomRolesMappings) =>
      dispatch({ type: "configure-custom-roles", customRoles }),
    [],
  );

  // ==== END OF ON CHANGE HANDLERS  ====

  const generalDetailsRenderOptions = generateGeneralDetails(
    config,
    serverHasConfig,
  );

  const apiDetailsRenderOptions = generateApiDetails(
    config,
    // OKTA platform doesn't have client secret field which means there is no secret configuration in the server.
    serverHasConfig && initialConfig.platform !== "OKTA",
  );

  /**
   * Validates the form and, if it passes, saves it to the server.
   *
   * Saving is an event, so it lives here rather than in an effect keyed on the saving status. An
   * effect would have to declare the render options it validates against as dependencies, and
   * those are rebuilt every render - so any re-render mid-request ran it again and saved twice
   * (OEQ-3048).
   */
  const handleSave = async (): Promise<void> => {
    dispatch({ type: "submit" });
    setShowValidationErrors(true);

    const validateEachField = (): TE.TaskEither<string, void> =>
      pipe(
        checkValidations(
          generalDetailsRenderOptions,
          R.fromEntries(Object.entries(config)),
        ) &&
          checkValidations(
            apiDetailsRenderOptions,
            R.fromEntries(Object.entries(config)),
          )
          ? TE.right(undefined)
          : TE.left(checkForm),
      );

    const validateStructure = (): TE.TaskEither<
      string,
      OEQ.Oidc.IdentityProvider
    > =>
      pipe(
        config,
        E.fromPredicate(
          OEQ.Codec.Oidc.IdentityProviderCodec.is,
          () => `Validation for the structure of OIDC configuration failed.`,
        ),
        TE.fromEither,
      );

    const submit = (
      oidcValue: OEQ.Oidc.IdentityProvider,
    ): TE.TaskEither<string, void> =>
      TE.tryCatch(() => updateOidcSettings(oidcValue), String);

    await pipe(
      validateEachField(),
      TE.chain(validateStructure),
      TE.chain(submit),
      TE.match(
        (e) => {
          appErrorHandler(e);
          dispatch({ type: "save-failed" });
        },
        () => {
          // Reset the initial values since user has saved the settings.
          dispatch({
            type: "reset",
          });
          setShowSnackBar(true);
        },
      ),
    )();
  };

  return (
    <SettingPageTemplate
      onSave={handleSave}
      preventNavigation={isConfigChanged}
      saveButtonDisabled={
        status === "saving" ||
        status === "initialising" ||
        (status === "configuring" && !isConfigChanged)
      }
      snackBarOnClose={() => setShowSnackBar(false)}
      snackbarOpen={showSnackBar}
    >
      <Card sx={{ position: "relative" }}>
        {/*Display a loading spinner when the page is initialising.*/}
        {(state.status === "initialising" || status === "saving") && (
          <SpinnerOverlay />
        )}
        <CardContent>
          {/* General details section. */}
          <Grid>
            <GeneralDetailsSection
              title={generalDetailsTitle}
              fields={generalDetailsRenderOptions}
              onChange={onPlainConfigChange}
              showValidationErrors={showValidationErrors}
            />
          </Grid>

          <Divider variant="middle" />

          {/* reuse GeneralDetailsSection to display the Platform selector and the API details section. */}
          <Grid sx={{ mt: 2 }}>
            <GeneralDetailsSection
              title={apiDetailsTitle}
              desc={apiDetailsDesc}
              fields={pipe(
                generatePlatform(config.platform),
                RNEA.concat(apiDetailsRenderOptions),
              )}
              onChange={onApiDetailsChange}
              showValidationErrors={showValidationErrors}
            />
          </Grid>

          <Divider variant="middle" />

          {/* Role mappings section. */}
          <Grid sx={{ mt: 2 }}>
            <SettingsList subHeading={mappingsTitle}>
              <MemoSelectRoleControl
                ariaLabel={`${editLabel} ${defaultRoleTitle}`}
                primaryText={defaultRoleTitle}
                secondaryText={defaultRoleDesc}
                value={config.defaultRoles}
                onChange={onDefaultRolesChange}
              />

              <GeneralDetailField
                kind="text"
                label={roleClaimTitle}
                desc={roleClaimDesc}
                required
                fieldKey="roleClaim"
                value={config.roleConfig?.roleClaim}
                disabled={false}
                onChange={onRoleClaimChange}
                showValidationErrors={showValidationErrors}
              />

              {pipe(
                config.roleConfig?.roleClaim,
                O.fromPredicate(isNonEmptyString),
                O.map(() => (
                  <MemoCustomRolesMappingControl
                    initialMappings={
                      config.roleConfig?.customRoles ?? new Map()
                    }
                    onChange={onCustomRolesChange}
                    strings={customRoleDialogStrings}
                  />
                )),
                O.toUndefined,
              )}

              <GeneralDetailField
                kind="text"
                label={userIdAttributeLabel}
                desc={userIdAttributeDesc}
                required={false}
                fieldKey="userIdAttribute"
                value={config.userIdAttribute}
                disabled={false}
                onChange={onPlainConfigChange}
                showValidationErrors={showValidationErrors}
              />
            </SettingsList>
          </Grid>
        </CardContent>
      </Card>

      <Card>
        <CardContent>{oeqDetailsList}</CardContent>
      </Card>
    </SettingPageTemplate>
  );
};

export default OidcSettings;
