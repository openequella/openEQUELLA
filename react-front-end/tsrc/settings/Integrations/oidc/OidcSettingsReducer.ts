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
import { absurd } from "fp-ts/function";
import {
  hasConfigurationChanged,
  defaultApiDetails,
  defaultConfig,
} from "./OidcSettingsHelper";
import * as OEQ from "@openequella/rest-api-client";
import { CustomRolesMappings } from "../../../components/CustomRoleHelper";
import { isNonEmptyString } from "../../../util/validation";

export type Action =
  | {
      type: "init-complete";
      initialConfig?: OEQ.Oidc.IdentityProvider;
      serverHasConfig: boolean;
    }
  | {
      /**
       * Set one top-level field of the configuration, with no derivation - as opposed to
       * `configure-platform` and `configure-role`, which have to consult the current
       * configuration to work out what the new one should be.
       *
       * Carrying just the edited field, rather than a whole configuration, is what lets the page
       * hand out change handlers that capture nothing but `dispatch`.
       */
      type: "configure-plain-field";
      key: string;
      value: unknown;
    }
  | {
      type: "configure-platform";
      platform: OEQ.Oidc.IdentityProviderPlatform;
    }
  | {
      type: "configure-role-claim";
      roleClaim: string;
    }
  | {
      type: "configure-custom-roles";
      customRoles: CustomRolesMappings;
    }
  | {
      type: "submit";
    }
  | {
      /** The save request failed, so return the page to the state it was in before submitting. */
      type: "save-failed";
    }
  | {
      type: "reset";
    };

interface CommonState {
  /**
   * Initial configuration retrieved from server, but before the config is returned,
   * use the defaults values of each state listed above.
   */
  initialConfig: OEQ.Oidc.IdentityProvider;
  /**
   * Whether the server has configuration.
   */
  serverHasConfig: boolean;
  /**
   * The values of the OIDC configuration.
   */
  config: OEQ.Oidc.IdentityProvider;
}

export type State =
  | ({
      status: "initialising";
      isConfigChanged: false;
    } & CommonState)
  | ({
      status: "configuring";
      // Whether the configuration has changed by user.
      isConfigChanged: boolean;
    } & CommonState)
  | ({
      status: "saving";
      isConfigChanged: true;
    } & CommonState);

/**
 * Because Entra ID is selected by default, use the default Entra ID API values for apiDetails.
 */
export const initialState: State = {
  status: "initialising",
  initialConfig: defaultConfig,
  serverHasConfig: false,
  config: defaultConfig,
  isConfigChanged: false,
};

/**
 * Apply an edited configuration: store it, put the page back into "configuring", and re-derive
 * whether it now differs from what the server holds.
 *
 * Every action that edits the configuration goes through here, so the dirty flag can never drift
 * out of step with the values it describes.
 */
const updateConfig = (
  state: State,
  config: OEQ.Oidc.IdentityProvider,
): State => ({
  ...state,
  status: "configuring",
  isConfigChanged: hasConfigurationChanged(state.initialConfig, config),
  config,
});

/**
 * It handles the following actions:
 *
 * 1. init-complete:
 * this is when it gets the initial configuration from the server, and overrides the default values.
 * Also, it will change the page status to "configuring".
 *
 * 2. configure-plain-field, configure-platform, configure-role-claim, configure-custom-roles:
 * these are the ways the user changes the configuration.
 *
 * 3. submit:
 * this is when the user submits the configuration, and it sets the status to "saving".
 *
 * 4. save-failed:
 * this is when the save request failed, and it returns the page from "saving" to "configuring".
 *
 * 5. reset:
 * this is when the user successfully save the configuration, it will reset the initialConfig value
 * and it sets the status to "configuring".
 */
export const reducer = (state: State, action: Action): State => {
  switch (action.type) {
    case "init-complete":
      return {
        status: "configuring",
        // If the initialConfig is not provided, keep use the previous(default) values.
        initialConfig: action.initialConfig ?? state.initialConfig,
        serverHasConfig: action.serverHasConfig,
        isConfigChanged: false,
        // If the initialConfig is not provided, keep use the previous(default) values.
        config: action.initialConfig ?? state.config,
      };
    case "configure-plain-field":
      return updateConfig(state, {
        ...state.config,
        [action.key]: action.value,
      });
    case "configure-platform": {
      // If user switch back to the initial platform, show the initial API details.
      const apiDetails: OEQ.Oidc.RestApiDetails =
        action.platform === state.initialConfig.platform
          ? {
              apiUrl: state.initialConfig.apiUrl,
              apiClientId: state.initialConfig.apiClientId,
            }
          : defaultApiDetails;

      return updateConfig(state, {
        ...state.config,
        platform: action.platform,
        ...apiDetails,
      });
    }
    case "configure-role-claim": {
      const roleClaim = action.roleClaim;

      return updateConfig(state, {
        ...state.config,
        // An empty role claim means there is no role configuration at all - the custom role
        // mappings are keyed off the claim, so they cannot stand on their own. A claim that is
        // merely edited keeps whatever mappings have already been made.
        roleConfig: isNonEmptyString(roleClaim)
          ? {
              roleClaim: roleClaim,
              customRoles: state.config.roleConfig?.customRoles ?? new Map(),
            }
          : undefined,
      });
    }
    case "configure-custom-roles": {
      const roleClaim = state.config.roleConfig?.roleClaim;

      // custom roles make sense only once a role claim has been entered.
      return roleClaim === undefined
        ? state
        : updateConfig(state, {
            ...state.config,
            roleConfig: { roleClaim, customRoles: action.customRoles },
          });
    }
    case "submit":
      return {
        ...state,
        status: "saving",
        isConfigChanged: true,
      };
    case "save-failed":
      return { ...state, status: "configuring" };
    case "reset":
      return {
        ...state,
        status: "configuring",
        initialConfig: state.config,
        isConfigChanged: false,
        serverHasConfig: true,
      };
    default:
      return absurd(action);
  }
};
