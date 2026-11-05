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
import { act, render, RenderResult } from "@testing-library/react";
import { findGroupsByIds } from "../../../../../../__mocks__/GroupModule.mock";
import UnknownUserHandlingControl, {
  UnknownUserHandlingControlProps,
} from "../../../../../../tsrc/settings/Integrations/lti13/components/UnknownUserHandlingControl";

export const commonUnknownUserHandlingControlProps: UnknownUserHandlingControlProps =
  {
    selection: "ERROR",
    onChange: vi.fn(),
    findGroupsByIdsProvider: findGroupsByIds,
  };

/***
 * Helper to render UnknownHandlingControl.
 *
 * The control fetches its initial groups on mount and stores them in state. Rendering inside an
 * async `act` lets that fetch settle first.
 */
export const renderUnknownUserHandlingControl = async (
  props: UnknownUserHandlingControlProps = commonUnknownUserHandlingControlProps,
): Promise<RenderResult> =>
  act(async () => render(<UnknownUserHandlingControl {...props} />));
