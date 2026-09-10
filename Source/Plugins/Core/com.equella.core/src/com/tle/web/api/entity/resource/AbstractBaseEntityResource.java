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

package com.tle.web.api.entity.resource;

import com.dytech.edge.common.LockedException;
import com.google.common.collect.ListMultimap;
import com.google.common.collect.Lists;
import com.tle.annotation.Nullable;
import com.tle.beans.entity.BaseEntity;
import com.tle.beans.entity.EntityLock;
import com.tle.beans.security.AccessEntry;
import com.tle.common.beans.exception.InvalidDataException;
import com.tle.common.beans.exception.NotFoundException;
import com.tle.common.security.PrivilegeTree;
import com.tle.common.security.PrivilegeTree.Node;
import com.tle.common.security.SecurityConstants;
import com.tle.common.security.TargetList;
import com.tle.common.security.TargetListEntry;
import com.tle.common.usermanagement.user.CurrentUser;
import com.tle.core.entity.service.AbstractEntityService;
import com.tle.core.entity.service.EntityLockingService;
import com.tle.core.i18n.CoreStrings;
import com.tle.core.security.TLEAclManager;
import com.tle.core.security.impl.RequiresPrivilege;
import com.tle.exceptions.AccessDeniedException;
import com.tle.web.api.baseentity.serializer.BaseEntitySerializer;
import com.tle.web.api.entity.PagedResults;
import com.tle.web.api.interfaces.BaseEntityResource;
import com.tle.web.api.interfaces.beans.*;
import com.tle.web.api.interfaces.beans.security.BaseEntitySecurityBean;
import com.tle.web.api.interfaces.beans.security.TargetListEntryBean;
import com.tle.web.remoting.rest.service.RestImportExportHelper;
import com.tle.web.remoting.rest.service.UrlLinkService;
import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import javax.inject.Inject;
import javax.ws.rs.core.Response;
import javax.ws.rs.core.Response.Status;
import javax.ws.rs.core.UriInfo;
import org.springframework.transaction.annotation.Transactional;

/**
 * FIXME: I'm not sure about having all these Transactionals in the REST resource...
 *
 * @author Aaron
 * @param <BE> Base Entity type
 * @param <SB> Security Bean type
 * @param <B> Serialized bean type
 */
public abstract class AbstractBaseEntityResource<
        BE extends BaseEntity, SB extends BaseEntitySecurityBean, B extends BaseEntityBean>
    implements BaseEntityResource<B, SB> {

  /**
   * The nodes whose ACLs this resource's {@code /acl} endpoint manages. All of them are institution
   * wide bands - rules set against them apply to every entity at once - as opposed to the per
   * entity node an individual entity's own ACLs hang off.
   *
   * <p>Examples of what implementations return:
   *
   * <ul>
   *   <li>collection - {@code List.of(Node.ALL_COLLECTIONS, Node.GLOBAL_ITEM_STATUS)}
   *   <li>workflow - {@code List.of(Node.ALL_WORKFLOWS)}
   *   <li>report - {@code List.of(Node.ALL_REPORTS)}
   * </ul>
   *
   * <p>The first element should be this entity type's own node, which is what {@link
   * #getEntityGlobalPrivilegeNode()} returns. Any further elements are additional bands the
   * endpoint reports on - collection is the only one with a second, {@code GLOBAL_ITEM_STATUS},
   * holding the item ACLs that apply across every collection rather than within one.
   *
   * <p>Every element must be a virtual node. {@link
   * TLEAclManager#getExistingEntriesForVirtualNodes} rejects anything else at runtime, so a per
   * entity node here fails the {@code /acl} endpoint outright.
   *
   * @return this entity type's global nodes, its own first
   */
  protected abstract List<Node> getGlobalPrivilegeNodes();

  /**
   * The node an individual entity's own ACLs hang off, so rules set here apply to one specific
   * entity. It is the non-virtual half of the pair with {@link #getEntityGlobalPrivilegeNode()}.
   *
   * <p>Examples of what implementations return, and the privileges the security tree registers on
   * each:
   *
   * <ul>
   *   <li>collection - {@code Node.COLLECTION}, holding {@code EDIT_COLLECTION}, {@code
   *       DELETE_COLLECTION}, {@code SEARCH_COLLECTION}, {@code CREATE_ITEM}, {@code
   *       EXPORT_SEARCH_RESULT}
   *   <li>workflow - {@code Node.WORKFLOW}, holding {@code EDIT_WORKFLOW}, {@code DELETE_WORKFLOW},
   *       {@code MANAGE_WORKFLOW}
   *   <li>report - {@code Node.REPORT}, holding {@code EDIT_REPORT}, {@code DELETE_REPORT}, {@code
   *       EXECUTE_REPORT}, {@code VIEW_REPORT}
   * </ul>
   *
   * <p>ACLs targeted at this node are stored against the individual entity ({@code B:<id>}) at
   * {@code PRIORITY_OBJECT_INSTANCE}. {@code AbstractBaseEntitySerializer#getNonVirtualNode()} is
   * the same node, hardcoded per serializer.
   *
   * @return the per entity node for this entity type, or null if it opts out of entity level
   *     security
   */
  @Nullable
  protected final Node getEntityPrivilegeNode() {
    return getEntityService().getPrivilegeNode();
  }

  /**
   * The node representing this entity type as a whole, so rules set here apply to every entity of
   * the type at once. It is the virtual half of the pair with {@link #getEntityPrivilegeNode()}.
   *
   * <p>Examples of what implementations return, and the privileges the security tree registers on
   * each:
   *
   * <ul>
   *   <li>collection - {@code Node.ALL_COLLECTIONS}, holding {@code LIST_COLLECTION}, {@code
   *       VIEW_COLLECTION}, {@code CREATE_COLLECTION}
   *   <li>workflow - {@code Node.ALL_WORKFLOWS}, holding those same three plus {@code
   *       APPROVE_BULK_TASKS} and {@code REJECT_BULK_TASKS}
   *   <li>report - {@code Node.ALL_REPORTS}, holding those same three plus {@code DESIGN_REPORT}
   * </ul>
   *
   * <p>ACLs targeted at this node are stored against {@code TARGET_EVERYTHING} at the node's own
   * priority band, which is how a single rule covers every entity of the type.
   *
   * <p>By convention {@link #getGlobalPrivilegeNodes()} returns it first, so this is simply that
   * list's first element. Reaching for it at each call site reads as an accident of ordering, hence
   * this method: the intent is "the global node for this entity type", not "whichever node happens
   * to be first".
   *
   * @return the {@code ALL_*} node for this entity type
   */
  protected final Node getEntityGlobalPrivilegeNode() {
    return getGlobalPrivilegeNodes().getFirst();
  }

  protected abstract SB createAllSecurityBean();

  public abstract AbstractEntityService<?, BE> getEntityService();

  protected abstract BaseEntitySerializer<BE, B> getSerializer();

  protected abstract Class<?> getResourceClass();

  public String getPrivilegeType() {
    return getEntityService().getPrivilegeType();
  }

  /**
   * The privileges this entity type accepts in the {@code ?privilege=} query parameter of its list
   * endpoint - {@code GET /api/collection/}, {@code GET /api/workflow/} and so on. That parameter
   * narrows the listing to the entities the caller holds one of the given privileges on.
   *
   * <p>Examples of what implementations return:
   *
   * <ul>
   *   <li>collection - {@code CREATE_}/{@code LIST_}/{@code VIEW_}/{@code EDIT_}/{@code
   *       DELETE_COLLECTION}, plus {@code SEARCH_COLLECTION}, {@code CREATE_ITEM} and {@code
   *       EXPORT_SEARCH_RESULT}
   *   <li>workflow - the same five {@code _WORKFLOW} ones, plus {@code MANAGE_WORKFLOW}, {@code
   *       APPROVE_BULK_TASKS} and {@code REJECT_BULK_TASKS}
   * </ul>
   *
   * <p>{@link PagedResults} intersects whatever the caller supplied with this set, so that an
   * unrelated privilege they happen to hold on TARGET_EVERYTHING - DASHBOARD_PAGE is granted to
   * every logged in user by default - cannot stand in for LIST_&lt;TYPE&gt; and expose the whole
   * institution. If that leaves nothing, there is nothing to match on and the listing comes back
   * empty; only an absent parameter falls back to the LIST_&lt;TYPE&gt; default.
   *
   * @return the privileges accepted in the list endpoint's {@code privilege} query parameter
   */
  public Set<String> getEntityFilterPrivileges() {
    // Both entity and global entity nodes, because an entity type's privileges are split across
    // them and PrivilegeTree.getPrivilegesForNode returns only what is registered directly on the
    // node it is given. Taking collection as the example: the global node alone would drop
    // SEARCH_COLLECTION and empty the New UI collection picker, while the per entity node alone
    // would drop VIEW_COLLECTION.
    final Set<String> privileges =
        new HashSet<>(PrivilegeTree.getPrivilegesForNode(getEntityGlobalPrivilegeNode()));

    // That it does not recurse matters just as much. Node.ITEM sits under Node.COLLECTION, and item
    // ACLs are stored against a collection too - VIEW_ITEM appears as target B:<id> exactly as
    // EDIT_COLLECTION does. Only the priority band tells them apart: registered directly on the
    // node means "this rule is about the collection", inherited from a child node means "this rule
    // is about the items inside the collection". ACL evaluation ignores the band, so asking whether
    // the caller holds VIEW_ITEM on a collection wrongly answers yes. Recursing would therefore
    // admit VIEW_ITEM, granted institution wide by default, and hand back every collection.
    //
    // CREATE_ITEM is the deliberate exception: it is checked against a collection rather than an
    // item - there is no item yet when creating one - so it belongs on Node.COLLECTION, and is what
    // the contribution wizard filters by.
    Optional.ofNullable(getEntityPrivilegeNode())
        .map(PrivilegeTree::getPrivilegesForNode)
        .ifPresent(privileges::addAll);

    return privileges;
  }

  @Inject protected TLEAclManager aclManager;
  @Inject private EntityLockingService lockingService;
  @Inject private UrlLinkService urlLinkService;

  protected SB serializeAcls() {
    if (aclManager
        .filterNonGrantedPrivileges("VIEW_SECURITY_TREE", "EDIT_SECURITY_TREE")
        .isEmpty()) {
      throw new AccessDeniedException(getString("error.acls.viewpriv"));
    }

    ListMultimap<String, AccessEntry> entries =
        aclManager.getExistingEntriesForVirtualNodes(
            getGlobalPrivilegeNodes().toArray(Node[]::new));
    SB securityBean = createAllSecurityBean();

    List<AccessEntry> list =
        entries.get(aclManager.getKeyForVirtualNode(getEntityGlobalPrivilegeNode(), null));

    List<TargetListEntryBean> entryBeans = Lists.newLinkedList();
    for (AccessEntry accessEntry : list) {
      TargetListEntryBean entryBean = new TargetListEntryBean();
      entryBean.setGranted(accessEntry.isGrantRevoke() == SecurityConstants.GRANT);
      entryBean.setWho(accessEntry.getExpression().getExpression());
      entryBean.setPrivilege(accessEntry.getPrivilege());
      entryBean.setOverride(accessEntry.getAclPriority() > 0);
      entryBeans.add(entryBean);
    }

    securityBean.setRules(entryBeans);
    return securityBean;
  }

  @RequiresPrivilege(priv = "EDIT_SECURITY_TREE")
  @Transactional
  public void updateAcls(SB securityBean) {
    List<TargetListEntry> entries = new ArrayList<>();
    List<TargetListEntryBean> rules = securityBean.getRules();
    for (TargetListEntryBean rule : rules) {
      entries.add(
          new TargetListEntry(
              rule.isGranted(), rule.isOverride(), rule.getPrivilege(), rule.getWho()));
    }
    aclManager.setTargetList(getEntityGlobalPrivilegeNode(), null, new TargetList(entries));
  }

  @Transactional
  public PagingBean<B> list(
      UriInfo uriInfo,
      String q,
      List<String> privilege,
      String resumption,
      int length,
      boolean full) {
    final boolean isExport = RestImportExportHelper.isExport(uriInfo);
    return PagedResults.pagedResults(
        this, q, privilege, resumption, length, full | isExport, isExport, true);
  }

  public B serialize(BE entity, Object data, boolean heavy) {
    B bean = getSerializer().serialize(entity, data, heavy);
    final Map<String, String> links =
        Collections.singletonMap("self", getGetUri(entity.getUuid()).toString());
    bean.set("links", links);
    return bean;
  }

  public SB getAcls(UriInfo uriInfo) {
    return serializeAcls();
  }

  public Response editAcls(UriInfo uriInfo, SB security) {
    updateAcls(security);
    return Response.ok().build();
  }

  /**
   * Implementation for various entity endpoints.
   *
   * @param uriInfo
   * @param uuid
   * @return
   */
  public Response getLock(UriInfo uriInfo, String uuid) {
    final BE entity = getEntityService().getByUuid(uuid);
    if (entity == null) {
      throw entityNotFound(uuid);
    }
    final EntityLock lock = lockingService.getLockUnbound(entity);
    if (lock == null) {
      throw new NotFoundException(getString("error.entity.notlocked"));
    }
    return Response.ok().entity(convertLock(lock, entity)).build();
  }

  /**
   * Implementation for various entity endpoints.
   *
   * @param uriInfo
   * @param uuid
   * @return
   */
  public Response lock(UriInfo uriInfo, String uuid) {
    try {
      BE entity = getEntityService().getByUuid(uuid);
      if (entity == null) {
        throw entityNotFound(uuid);
      }
      final EntityLock lock = lockingService.lockEntity(entity);
      return Response.status(Status.CREATED).entity(convertLock(lock, entity)).build();
    } catch (LockedException ex) {
      throw processLocked(ex);
    }
  }

  /**
   * Implementation for various entity endpoints.
   *
   * @param uuid
   * @return
   */
  public Response unlock(UriInfo uriInfo, String uuid) {
    try {
      BE entity = getEntityService().getByUuid(uuid);
      if (entity == null) {
        throw new NotFoundException(getString("error.entity.notlocked"));
      }
      lockingService.unlockEntity(entity, true);
    } catch (LockedException ex) {
      throw processLocked(ex);
    }
    // Should be 'no content'??
    return Response.noContent().build();
  }

  private LockedException processLocked(LockedException ex) {
    if (CurrentUser.getUserID().equals(ex.getUserID())) {
      return new LockedException(
          getString("error.entity.lockeddifferentsession"),
          ex.getUserID(),
          ex.getSessionID(),
          ex.getEntityId());
    } else {
      return new LockedException(
          getString("error.entity.lockeddifferentuser", ex.getUserID()),
          ex.getUserID(),
          ex.getSessionID(),
          ex.getEntityId());
    }
  }

  private EntityLockBean convertLock(EntityLock lock, BE entity) {
    final EntityLockBean lockBean = new EntityLockBean();
    lockBean.setOwner(new UserBean(lock.getUserID()));
    lockBean.setUuid(lock.getUserSession());
    final Map<String, String> links = new HashMap<>();
    final String lockUrl =
        urlLinkService
            .getMethodUriBuilder(getResourceClass(), "getLock")
            .build(entity.getUuid())
            .toString();
    links.put("self", lockUrl);
    lockBean.setLinks(links);
    return lockBean;
  }

  /**
   * Implementation for various entity endpoints.
   *
   * @param uriInfo
   * @param uuid
   * @return
   */
  @Transactional
  public B get(UriInfo uriInfo, String uuid) {
    final AbstractEntityService<?, BE> entityService = getEntityService();
    final BE entity = entityService.getByUuid(uuid);
    if (entity == null) {
      throw entityNotFound(uuid);
    }
    if (!entityService.canViewOrEdit(entity)) {
      throw new AccessDeniedException(getString("error.entity.viewpriv"));
    }
    return serialize(entity, null, true);
  }

  /**
   * Implementation for various entity endpoints.
   *
   * @param uuid
   * @return
   */
  public Response delete(UriInfo uriInfo, String uuid) {
    final AbstractEntityService<?, BE> entityService = getEntityService();
    BE entity = entityService.getByUuid(uuid);
    if (entity == null) {
      throw entityNotFound(uuid);
    }
    entityService.delete(entity, true);
    return Response.noContent().build();
  }

  /**
   * Implementation for various entity endpoints.
   *
   * @param bean
   * @param stagingUuid
   * @return
   */
  public Response create(UriInfo uriInfo, B bean, String stagingUuid) {
    validate(bean.getUuid(), bean, true);
    BE entity =
        getSerializer().deserializeNew(bean, stagingUuid, RestImportExportHelper.isImport(uriInfo));
    String uuid = entity.getUuid();
    return Response.created(getGetUri(uuid)).build();
  }

  public Response edit(
      UriInfo uriInfo, String uuid, B bean, String stagingUuid, String lockId, boolean keepLocked) {
    validate(uuid, bean, false);
    BE entity =
        getSerializer()
            .deserializeEdit(
                uuid,
                bean,
                stagingUuid,
                lockId,
                keepLocked,
                RestImportExportHelper.isImport(uriInfo));
    if (entity == null) {
      throw entityNotFound(uuid);
    }
    return Response.ok().location(getGetUri(uuid)).build();
  }

  /**
   * No-op by default, rely on entityService to validate. You may need to override this for checking
   * uniqueness before Hibernate bullshit comes into play
   *
   * @param uuid
   * @param bean
   */
  protected void validate(String uuid, B bean, boolean isNew) throws InvalidDataException {
    // Empty
  }

  protected URI getGetUri(String uuid) {
    return urlLinkService.getMethodUriBuilder(getResourceClass(), "get").build(uuid);
  }

  protected boolean isLocked(BE entity) {
    return lockingService.isEntityLocked(entity, CurrentUser.getUserID(), null);
  }

  protected NotFoundException entityNotFound(String uuid) {
    return new NotFoundException(getString("error.entity.notfound", uuid));
  }

  protected String getString(String keyPart, Object... params) {
    return CoreStrings.lookup().getString(keyPart, params);
  }
}
