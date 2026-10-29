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
/**
 * Name of the global which the legacy Selection Session page defines.
 */
const courseListGlobal = "CourseList";

/**
 * The `CourseList` provided by `updateMockGlobalCourseList` by default, whose functions are mocks.
 */
export const mockCourseList = {
  updateCourseList: vi.fn(),
  prepareDraggableAndBind: vi.fn(),
  newSearchPageItemClass: "SearchPage-Item",
  newSearchPageAttachmentClass: "SearchPage-Attachment",
};

/**
 * Provide the `CourseList` global which the legacy Selection Session page defines.
 */
export const updateMockGlobalCourseList = (courseList = mockCourseList) =>
  Object.assign(globalThis, { [courseListGlobal]: courseList });

/**
 * Remove the `CourseList` global provided by `updateMockGlobalCourseList`. Only that global is
 * removed - unlike `vi.unstubAllGlobals`, which would also undo any other global a test has stubbed.
 * Tests have no `CourseList` of their own, so there is nothing to put back.
 */
export const restoreGlobalCourseList = () => {
  Reflect.deleteProperty(globalThis, courseListGlobal);
};
