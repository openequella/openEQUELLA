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
exports.getCollectionsResp = {
  start: 0,
  length: 10,
  available: 17,
  results: [
    {
      uuid: "77279582-ce3f-97ee-84c3-66de5af5a4c5",
      name: "SYSTEM: HTML Document",
      nameStrings: {
        en: "SYSTEM: HTML Document",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/77279582-ce3f-97ee-84c3-66de5af5a4c5",
      },
    },
    {
      uuid: "2869da6f-e43a-586d-2ad9-ff055e32cb33",
      name: "Plan",
      nameStrings: {
        en: "Plan",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/2869da6f-e43a-586d-2ad9-ff055e32cb33",
      },
    },
    {
      uuid: "ef19a911-0b3c-85ed-efd9-a56e56edcf37",
      name: "Generic Testing Collection",
      nameStrings: {
        en: "Generic Testing Collection",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/ef19a911-0b3c-85ed-efd9-a56e56edcf37",
      },
    },
    {
      uuid: "855f6055-5271-1e13-ceae-336e70cf5110",
      name: "SYSTEM: Audio",
      nameStrings: {
        en: "SYSTEM: Audio",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/855f6055-5271-1e13-ceae-336e70cf5110",
      },
    },
    {
      uuid: "16815372-d700-0aa8-83d6-cf9906f5a0ef",
      name: "SYSTEM: Video",
      nameStrings: {
        en: "SYSTEM: Video",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/16815372-d700-0aa8-83d6-cf9906f5a0ef",
      },
    },
    {
      uuid: "5ac082d2-3015-aba1-a749-cd928a5c6e9c",
      name: "SYSTEM: Generic Items",
      nameStrings: {
        en: "SYSTEM: Generic Items",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/5ac082d2-3015-aba1-a749-cd928a5c6e9c",
      },
    },
    {
      uuid: "0bf140ee-f88a-9a3f-9160-90bd67b6b440",
      name: "Generic Wizard Collection",
      nameStrings: {
        en: "Generic Wizard Collection",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/0bf140ee-f88a-9a3f-9160-90bd67b6b440",
      },
    },
    {
      uuid: "4e7e6433-2783-42a6-973a-6fc0e3bc3978",
      name: "DRM Test Collection (no preview)",
      nameStrings: {
        en: "DRM Test Collection (no preview)",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/4e7e6433-2783-42a6-973a-6fc0e3bc3978",
      },
    },
    {
      uuid: "8e3caf16-f3cb-b3dd-d403-e5eb8d545fff",
      name: "DRM Test Collection",
      nameStrings: {
        en: "DRM Test Collection",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/8e3caf16-f3cb-b3dd-d403-e5eb8d545fff",
      },
    },
    {
      uuid: "e8f050dd-f6c0-4cec-559f-e54d7ef19836",
      name: "SYSTEM: Snippets",
      nameStrings: {
        en: "SYSTEM: Snippets",
      },
      readonly: {
        granted: ["LIST_COLLECTION"],
      },
      links: {
        self: "http://localhost:8080/vanilla/api/collection/e8f050dd-f6c0-4cec-559f-e54d7ef19836",
      },
    },
  ],
};

exports.BASIC_ITEM = {
  uuid: "8e3caf16-f3cb-b3dd-d403-e5eb8d545ffg",
  name: "Basic Items",
};

exports.BOOKS = { uuid: "8e3caf16-f3cb-b3dd-d403-e5eb8d545ffa", name: "Books" };

exports.VIDEOS = {
  uuid: "8e3caf16-f3cb-b3dd-d403-e5eb8d545ffb",
  name: "Videos",
};

exports.getCollectionMap = [
  exports.BASIC_ITEM,
  exports.BOOKS,
  { uuid: "8e3caf16-f3cb-b3dd-d403-e5eb8d545fff", name: "DRM Test Collection" },
  {
    uuid: "8e3caf16-f3cb-b3dd-d403-e5eb8d545ffe",
    name: "Generic Testing Collection",
  },
  exports.VIDEOS,
];

/**
 * Mock of `findCollectionsByUuids` which finds Collections in `getCollectionMap`.
 *
 * @param {string[]} collectionUuids UUIDs of the Collections to find.
 * @returns The matching Collections, or `undefined` if none could be found.
 */
exports.findCollectionsByUuids = async (collectionUuids) => {
  const found = exports.getCollectionMap.filter(({ uuid }) =>
    collectionUuids.includes(uuid),
  );
  return found.length > 0 ? found : undefined;
};
