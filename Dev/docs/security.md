# Authentication and security

Early on in openEQUELLA request processing a couple of servlet filters run to determine two things:

- Which institution the request is for (if any). `com.tle.web.institution.InstitutionFilter`
- If the request contains information about the current user. `com.tle.web.core.filter.TleSessionFilter`

After those two filters have run the current request thread will contain two thread locals which give you access to this information:

```java
UserState user = CurrentUser.getUserState();
Institution inst = CurrentInstitution.get();
```

**NOTE:** The use of thread locals is an anti-pattern because it means that your code
must be run on a thread which contains those thread locals.
It is best to just use these in the very top level code, such as the REST API resource and just pass
`UserState` and `Institution` around explicitly in any service/DAO code.

---

The `UserState` holds some important information about the user, such as:

- Is the user actually logged in? - `user.isGuest()`
- Is the user the TLE_ADMINISTRATOR? - `user.isSystem()`
- What is the user's id/username/name/email address? - `user.getUserBean()`

## Privileges

Rather than using `isGuest()` and `isSystem()` for access control, you will want to instead check if the current user has
a given privilege, such as `DISCOVER_ITEM` or `CREATE_COLLECTION`.

Individual privileges are assigned to a particular entity such as an individual Schema or Collection (`ItemDefinition`) object
or virtual entity such as "All Collections" or "All Items with the LIVE status".

The various different places at which a privilege can be assigned form a tree structure, with the `Institution` level being the root of the tree and the actual entity itself being at leaf.

The old architecture favoured aspect oriented programming (e.g. annotations that do magic interception) to check privileges.

New code should however explicitly make calls to check privileges, depending on if you're using Java or Scala there are different ways to achieve this.

Java code should use `TLEAclManager` to check privileges. It is responsible for determining, given a domain object, which parts of the tree need to be checked for the privilege and querying just those places. For example if given a Schema object it will check - Schema, All Schemas and Institution.
Some of the useful methods in [TLEAclManager](../../Source/Plugins/Security/com.tle.core.security/src/com/tle/core/security/TLEAclManager.java):

```java
/* For filtering out a list of objects for which you don't have ALL the privileges for */
<T> Collection<T> filterNonGrantedObjects(Collection<String> privileges, Collection<T> domainObjs);

/* Checking privileges against a single domain object */
boolean hasPrivilege(Object domainObj, Privilege... privilege);

/* Checking privileges which don't apply to a particular object, e.g. CREATE_COLLECTION */
boolean hasPrivilege(Collection<String> privileges, boolean includePossibleOwnerAcls);

/* When you need to know exactly which privileges are available for a list of objects */
<T> Map<T, Map<String, Boolean>> getPrivilegesForObjects(Collection<String> privileges, Collection<T> domainObjs);

/* Filters out privileges the user does not have for any domain object */
Set<String> filterNonGrantedPrivileges(Collection<String> privileges, boolean includePossibleOwnerAcls);
```

**The boolean semantics are not consistent between these, so read carefully:** `filterNonGrantedObjects` keeps only the objects for which **all** of the supplied privileges are granted, whereas both `hasPrivilege` overloads return `true` if **any** one of them is granted.

Scala code can use [ACLChecks](../../Source/Plugins/Core/com.equella.core/scalasrc/com/tle/core/security/ACLChecks.scala) to check "top level" privileges - those which don't apply to a particular domain object:

```scala
def hasAcl(privilege: String, includePossibleOwnerAcls: Boolean = false): Boolean

def hasAclOrThrow(privilege: String, includePossibleOwnerAcls: Boolean = false): Unit
```

Both delegate to `TLEAclManager` through `LegacyGuice`. There is no Scala wrapper for the
domain-object check; existing code reaches `LegacyGuice.aclManager.hasPrivilege` directly, as
`ACLChecks` itself does, but new code should inject `TLEAclManager` - see
[Injection style](guice.md#injection-style).

For worked examples in current code, see:

- `scalasrc/com/tle/web/api/institution/AclResource.scala` - top level checks from a REST resource.
- `scalasrc/com/tle/web/api/entity/PagedResults.scala` - filtering a result set by privilege.
- `scalasrc/com/tle/web/remoting/graphql/provider/CollectionProvider.scala` - the
  `@SecureEntity` / `@RequiresPrivilege` annotations, which are the legacy AOP mechanism still in
  use for the [GraphQL providers](graphql.md#authorisation).

(All paths relative to `Source/Plugins/Core/com.equella.core/`.)

## The AOP annotations, and what they don't do

Much existing code, including every GraphQL provider, is still secured by the annotations that
`MethodSecurityInterceptor` enforces. They are easy to over-trust. Each of the following has been
the root of a real bug.

- **`@RequiresPrivilege` is a coarse gate.** It asks whether the user holds the privilege at _any_
  scope, and never sees the method's arguments - so it cannot tell which entity an `id` refers to.
- **`@SecureOnReturn` is what filters per entity**, by checking the returned objects against their
  ACLs. It applies to service methods through Guice AOP. A class that only calls a service - a
  GraphQL provider, say - cannot add per-entity filtering of its own, so when you switch which
  service method it calls, check the new one carries the same `@SecureOnReturn` as the old. Two
  listing methods that differ in name by one word can differ in security too.
- **Neither annotation scopes to an institution.** `TLEAclManagerImpl.getLabelsForTarget` always
  seeds the target set with `TARGET_EVERYTHING` (`"*"`), and an institution-wide grant such as
  `EDIT_COLLECTION` on "All collections" is stored against `"*"`, so it matches an entity from
  _any_ institution. Entity IDs are unique across institutions, so a by-id lookup must filter on
  institution in the query itself - see [Persistence](persistence.md#filter-institution-in-the-query).
- **An unregistered target class fails open.** When no security target handler recognises the
  object, the labels are just `"*"` and the check silently degrades to an institution-wide
  privilege check, ignoring per-object revokes. It never throws. Only hand registered types to a
  security check. (`EntityPack` _is_ registered: `BaseEntitySecurityTargetHandler` declares
  `handlesTransformationOf` and unwraps the pack to the entity it holds.)
- **`TLE_ADMINISTRATOR` bypasses all of it.** That user's `isSystem()` is `true`, and the
  interceptor short-circuits for system users before any check. So privilege behaviour cannot be
  validated as `TLE_ADMINISTRATOR` - use an ordinary user. The converse is useful: to prove a
  cross-institution lookup is filtered, run it as the _other_ institution's `TLE_ADMINISTRATOR`,
  because then the institution filter is the only thing that can produce a not-found.
- **Guice AOP is subclass based, so self-calls are intercepted** - unlike Spring's proxy AOP. A
  secured method calling another secured method on the same service runs both checks.
- **A class-level `@SecureEntity` is required for the `*_VIRTUAL_BASE` privileges.** A privilege
  such as `EDIT_VIRTUAL_BASE` is resolved against the entity type named by `@SecureEntity`. Code
  serving every entity type has no single type to name, and a virtual-base privilege without one
  fails when the Guice injector is created - at server startup, not on first call. Such code uses
  `@RequiresLogin` and relies on the concrete service it delegates to for the ACL checks. Say so in
  its documentation, because it otherwise looks unsecured.
