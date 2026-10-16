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
import type {
  AjaxFileEntry,
  NewUploadResponse,
  UpdateEntry,
  UploadFailed,
} from "../tsrc/modules/FileUploaderModule";

export const uploadedFileEntry: AjaxFileEntry = {
  id: crypto.randomUUID(),
  name: "test2.png",
  link: "https://localhost:8080/test/upload/test2",
  preview: true,
  editable: true,
  children: [],
};

export const successfulUploadResponse: UpdateEntry = {
  entry: uploadedFileEntry,
  attachmentDuplicateInfo: {
    displayWarningMessage: true,
    warningMessageWebId: "P0C0",
  },
  response: "updateentry",
};

export const failedUploadResponse: UploadFailed = {
  reason: "File is too large",
  response: "uploadfailed",
};

export const files = [
  new File(["test1"], "test1.png"),
  new File(["test2"], "test2.png"),
];

/** Response to a `newupload` command, giving where to send the file. */
export const newUploadResponse: NewUploadResponse = {
  response: "newuploadresponse",
  uploadUrl: "https://localhost:8080/test/upload/file",
  id: "upload-id",
  name: "upload-name",
};

/** Whether the body of an upload request is a `newupload` command, rather than a file. */
export const isNewUploadCommand = (data: unknown): boolean =>
  (data as { command?: string }).command === "newupload";

/**
 * Mock of the server's side of an upload, for `Axios.post`. An upload is two requests: a
 * `newupload` command which returns where to send the file, and then the file itself. Both
 * succeed, and each uploaded file gets its own ID.
 */
export const respondToUploadRequest = async (_url: string, data: unknown) => ({
  data: isNewUploadCommand(data)
    ? newUploadResponse
    : {
        ...successfulUploadResponse,
        entry: { ...uploadedFileEntry, id: crypto.randomUUID() },
      },
});
