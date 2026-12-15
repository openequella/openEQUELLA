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

package com.tle.common.applet.client;

import com.tle.admin.service.AdminCollectionDefinitionService;
import com.tle.admin.service.AdminSchemaService;
import com.tle.beans.NameId;
import com.tle.beans.entity.BaseEntityLabel;
import com.tle.common.Format;
import com.tle.core.remoting.RemotePowerSearchService;
import com.tle.i18n.BundleCache;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Provides cached access to common entities - item definitions, schemas and power searches. */
public class EntityCache {
  private static final Logger LOGGER = LoggerFactory.getLogger(EntityCache.class);

  private Map<Long, NameId> schemas;
  private Map<Long, NameId> itemDefinitions;
  private Map<Long, NameId> powerSearches;
  private Map<Long, String> schemaUuids;
  private Map<Long, String> itemDefinitionUuids;

  /**
   * Construct the cache, loading all entities from the server.
   *
   * @param clientService the client service
   */
  public EntityCache(ClientService clientService) {
    LOGGER.debug("Loading entity cache ⌛");

    loadCollections(clientService);
    loadPowerSearches(clientService);
    loadSchemas(clientService);

    LOGGER.debug("Entity cache loaded ✅");
  }

  public Map<Long, NameId> getItemDefinitionMap() {
    LOGGER.debug("Retrieving item definition map from entity cache");

    return itemDefinitions;
  }

  public Map<Long, NameId> getSchemaMap() {
    LOGGER.debug("Retrieving schema map from entity cache");

    return schemas;
  }

  public Collection<NameId> getPowerSearches() {
    LOGGER.debug("Retrieving power searches from entity cache");

    return powerSearches.values();
  }

  /** The UUIDs of the item definitions, keyed by ID. */
  public Map<Long, String> getItemDefinitionUuids() {
    return itemDefinitionUuids;
  }

  /** The UUIDs of the schemas, keyed by ID. */
  public Map<Long, String> getSchemaUuids() {
    return schemaUuids;
  }

  private void loadCollections(ClientService clientService) {
    List<BaseEntityLabel> labels =
        clientService.getService(AdminCollectionDefinitionService.class).listAll();
    itemDefinitions = toIdNameIdMap(labels);
    itemDefinitionUuids = toIdUuidMap(labels);
  }

  private void loadPowerSearches(ClientService clientService) {
    powerSearches =
        toIdNameIdMap(clientService.getService(RemotePowerSearchService.class).listAll());
  }

  private void loadSchemas(ClientService clientService) {
    List<BaseEntityLabel> labels = clientService.getService(AdminSchemaService.class).listAll();
    schemas = toIdNameIdMap(labels);
    schemaUuids = toIdUuidMap(labels);
  }

  private static Map<Long, NameId> toIdNameIdMap(List<BaseEntityLabel> labels) {
    List<NameId> ids = BundleCache.getNameIds(labels);
    ids.sort(Format.NAME_ID_COMPARATOR);

    Map<Long, NameId> results = new LinkedHashMap<>(ids.size());
    for (NameId ni : ids) {
      results.put(ni.getId(), ni);
    }

    return Collections.unmodifiableMap(results);
  }

  private static Map<Long, String> toIdUuidMap(List<BaseEntityLabel> labels) {
    return labels.stream()
        .collect(
            Collectors.collectingAndThen(
                Collectors.toMap(BaseEntityLabel::getId, BaseEntityLabel::getUuid),
                Collections::unmodifiableMap));
  }
}
