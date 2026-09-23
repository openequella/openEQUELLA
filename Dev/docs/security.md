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
