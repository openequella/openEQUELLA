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

package com.tle.core.entity.service;

import com.dytech.edge.common.LockedException;
import com.thoughtworks.xstream.XStream;
import com.tle.annotation.NonNull;
import com.tle.annotation.NonNullByDefault;
import com.tle.annotation.Nullable;
import com.tle.beans.entity.BaseEntity;
import com.tle.beans.entity.BaseEntityLabel;
import com.tle.common.EntityPack;
import com.tle.common.beans.exception.InvalidDataException;
import com.tle.common.filesystem.handle.TemporaryFileHandle;
import com.tle.common.security.PrivilegeTree;
import com.tle.common.security.TargetList;
import com.tle.core.entity.EntityEditingBean;
import com.tle.core.entity.EntityEditingSession;
import com.tle.core.entity.EnumerateOptions;
import com.tle.core.entity.dao.AbstractEntityDao;
import com.tle.core.institution.convert.ConverterParams;
import com.tle.core.remoting.RemoteAbstractEntityService;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;

@NonNullByDefault
public interface AbstractEntityService<B extends EntityEditingBean, T extends BaseEntity>
    extends RemoteAbstractEntityService<T> {
  /**
   * Only use this in the REST entity deserializer
   *
   * @param uuid
   * @return
   */
  T getForRestEdit(String uuid);

  Class<T> getEntityClass();

  /**
   * Used by BaseEntityXmlConverter via the EntityRegistry. Handles deserialiazation of classes
   * (e.g. you have multiple subclasses of T)
   *
   * @return
   */
  @Nullable
  List<Class<? extends T>> getAdditionalEntityClasses();

  String getEditPrivilege();

  String getPrivilegeType();

  /**
   * The security tree node this entity type's instances are targeted by - for example {@code
   * Node.COLLECTION}. Null for the handful of services which opt out of entity level security
   * altogether.
   *
   * @return the node instances of this entity type hang off, or null if there is none
   */
  @Nullable
  PrivilegeTree.Node getPrivilegeNode();

  T getWithNoSecurity(long id);

  T getForComparison(long id, @Nullable ComparisonEntityInitialiser<T> init);

  void delete(T entity, boolean checkReferences);

  // No security??
  void archive(T entity);

  // No security??
  void unarchive(T entity);

  void toggleEnabled(String uuid);

  /**
   * As per {@link RemoteAbstractEntityService#listEditable()}, but the result also includes 'system
   * type' entities - which are otherwise hidden. Callers assigning ACLs (such as the Admin Console
   * Security Manager) need them, as the "My Content" collection and schema used for Scrapbook items
   * are both system type.
   *
   * @return a list of all entities the current user can edit, including system type entities
   */
  List<BaseEntityLabel> listEditableIncludingSystem();

  List<T> enumerate();

  List<T> query(EnumerateOptions options);

  long countAll(EnumerateOptions options);

  EntityPack<T> startEdit(T entity);

  <S extends EntityEditingSession<B, T>> void validate(S session, T entity)
      throws InvalidDataException;

  <S extends EntityEditingSession<B, T>> S cloneIntoSession(String entityUuid);

  byte[] exportEntity(T entity, boolean withSecurity);

  Set<String> getReferencedUsers();

  AbstractEntityDao<T> getEntityDao();

  void prepareDelete(T entity, ConverterParams params);

  void prepareExport(TemporaryFileHandle staging, T entity, ConverterParams params);

  void prepareImport(TemporaryFileHandle importFolder, T entity, ConverterParams params);

  // @Transactional(propagation = Propagation.MANDATORY)
  void afterImport(TemporaryFileHandle importFolder, T entity, ConverterParams params);

  List<T> getByIds(Collection<Long> ids);

  List<T> getByStringIds(Collection<String> ids);

  List<T> getByUuids(Collection<String> uuids);

  List<Long> convertUuidsToIds(Collection<String> uuids);

  Collection<String> convertToUuids(Collection<T> entities);

  String getExportImportFolder();

  XStream getXStream();

  // No security
  List<T> search(String query, boolean allowArchived, int offset, int perPage);

  /**
   * For REST calls or anything not using some sort of "session". Takes the entity lock for the
   * duration of the save and releases it afterwards.
   *
   * @param entity
   * @throws LockedException if another session holds the lock on an existing entity
   */
  void save(
      T entity,
      @Nullable TargetList targetList,
      @Nullable Map<Object, TargetList> otherTargetLists,
      @Nullable String stagingUuid)
      throws LockedException;

  /**
   * @param entity A brand spanking new entity
   * @return session
   */
  <S extends EntityEditingSession<B, T>> S startNewSession(T entity);

  /**
   * @param entityUuid The uuid of the entity to be loaded up for editing
   * @return session
   */
  <S extends EntityEditingSession<B, T>> S startEditingSession(String entityUuid);

  /**
   * @param sessionId
   */
  <S extends EntityEditingSession<B, T>> S loadSession(String sessionId);

  /**
   * @param session
   */
  void saveSession(EntityEditingSession<B, T> session);

  void commitSessionId(String sessionId);

  void commitSession(EntityEditingSession<B, T> session);

  void cancelSessionId(String sessionId);

  void cancelSession(EntityEditingSession<B, T> session);

  boolean canCreate();

  boolean canEdit(BaseEntityLabel entity);

  boolean canEdit(T entity);

  boolean canDelete(BaseEntityLabel entity);

  boolean canDelete(T entity);

  boolean canView(T entity);

  boolean canViewOrEdit(T entity);

  class ComparisonEntityInitialiser<T> {
    public void preUnlink(T t) {
      // To be overridden
    }

    public void postUnlink(T t) {
      // To be overridden
    }
  }

  void afterAdd(EntityPack<T> pack);

  /**
   * Checks if an entity with the specified UUID exists in the current institution.
   *
   * @param uuid The UUID of the entity to check.
   * @return true if the entity exists, false otherwise.
   */
  boolean existsByUuid(@NonNull String uuid);
}
