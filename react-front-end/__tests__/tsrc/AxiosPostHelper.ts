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
import Axios from "axios";

/**
 * Produce the data of the response to a POST, given the body of the request.
 */
export type PostHandler = (data: unknown) => unknown;

/**
 * Intercept the POST requests the New UI makes with axios, answering each with the handler for its
 * URL. A request to any other URL is rejected, so a missing handler fails the test rather than
 * going unnoticed.
 *
 * Use this where a module makes requests from within itself, where a spy on the function that
 * makes them cannot reach. It does not reach requests made through `@openequella/rest-api-client`,
 * which has its own copy of axios - mock that module instead.
 *
 * @param handlers Handlers keyed by the full URL they answer.
 * @returns The spy on `Axios.post`, to customise further responses or inspect the requests.
 */
export const mockAxiosPost = (handlers: Record<string, PostHandler>) =>
  vi.spyOn(Axios, "post").mockImplementation(async (url: string, data) => {
    const handler = handlers[url];
    if (!handler) {
      throw new Error(`Unmocked POST to ${url}`);
    }
    return { data: handler(data) };
  });

/**
 * The bodies of the requests intercepted by `mockAxiosPost` which were sent to the given URL.
 *
 * @param mockPost The spy returned by `mockAxiosPost`.
 * @param url The full URL the requests were sent to.
 */
export const postedTo = (
  mockPost: ReturnType<typeof mockAxiosPost>,
  url: string,
): unknown[] =>
  mockPost.mock.calls
    .filter(([requestUrl]) => requestUrl === url)
    .map(([, data]) => data);
