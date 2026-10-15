# Persistence

Working rules for writing DAO and service code against Hibernate. For how persistence fits into the
system - entity registration, the three supported databases, migrations - see
[the architecture overview](architecture.md#84-persistence-and-schema-evolution).

The DAO base class is `AbstractHibernateDao` in `com.equella.serverbase`; its JavaDoc is the
detailed reference for the helpers named below.

## Use the bound session

`HibernateFilter` binds one Hibernate session per request (open-session-in-view). Queries built on
that session return _managed_ entities: lazy associations can be initialised, and a later load of
the same row returns the same instance.

- **`withSession`** with **`criteriaQuery`**, **`uniqueResult`** or **`findUnique`** runs on the
  bound session. Use these for anything that returns entities.
- **`queryWithEntityManager`** does not. `createEntityManager` ignores the session it is handed
  and creates an `EntityManager` with its own persistence context, so the entities it returns are
  _detached_. Keep it for projections such as counts, where there is no entity to manage.

## Know which reads hit the database

Within one session, only `session.get` (and `load`) reads the persistence context. A criteria or
HQL query always issues SQL, because Hibernate cannot evaluate a `WHERE` clause against the
entities it already holds - though it still returns the managed instance, so identity is
unaffected.

`AbstractEntityServiceImpl.get(id)` is institution filtered, which makes it a query. Two lookups of
the same entity in one request are therefore two `SELECT`s. That is usually cheap, but it is worth
knowing before assuming a second lookup is free.

## Filter institution in the query

Every institution-owned entity has an `institution` property, and `CurrentInstitution` provides
predicates for it:

- `CurrentInstitution.equalityPredicate(builder, root)` for JPA `CriteriaBuilder` queries
- `CurrentInstitution.equalityCriteria()` for legacy Hibernate `Criteria`

Put the predicate in the query rather than comparing afterwards. `BaseEntity.institution` is a lazy
proxy, and `Institution.equals` reads its `uniqueId` field directly - which is `0` on an
uninitialised proxy. A comparison in code is both unreliable and an extra `SELECT`.

**By-id lookups must be filtered.** Entity IDs are unique across the whole database, so an
unfiltered by-id lookup can hand over another institution's entity. UUIDs are only unique within an
institution, so UUID lookups have always had to filter - it is the by-id ones that are easy to miss.
The method security annotations do not cover this; see
[Using security](security.md#the-aop-annotations-and-what-they-dont-do).

## Unwrap proxies before looking up by class

`EntityRegistry.getServiceForClass` is an exact-class map lookup. An entity loaded lazily may be a
Hibernate proxy subclass, which is not in the map, so an entity that exists reads as having no
service. Unwrap it first with `Hibernate.getClass(entity)` - `BaseEntityServiceImpl` shows the
pattern.

## Criteria, then HQL, then SQL

Write queries in the first of these that can express them. Each step down catches mistakes later:

1. **Criteria.** The compiler checks the query's structure, parameter types and result type, so a
   mistake fails the build. Only attribute names are strings (there is no generated metamodel), and
   Hibernate checks those when it builds the query.
2. **HQL.** A string, so nothing is checked until Hibernate parses it against the mappings at run
   time - but it still fails before reaching the database, and stays portable across the three
   supported databases. Results need an unchecked cast.
3. **SQL.** The last resort. Nothing checks it until the database executes it, and it must be
   written and tested for each of PostgreSQL, SQL Server and Oracle.

Much existing code uses HQL where criteria would do. It is legacy, not the pattern to follow: new
queries use criteria, and an HQL query you are already changing is worth converting.
`findAllByCriteria(Restrictions.in("id", ids), CurrentInstitution.equalityCriteria())`, for
example, replaces HQL string building, a parameter array and a cast.

The one place HQL can still be the better choice is a scalar projection (`SELECT DISTINCT t.type`).
`criteriaQuery` and `findUnique` select entity instances, and a legacy `Criteria` projection needs
`setProjection` and alias plumbing. Where the criteria form is genuinely more convoluted, HQL is
acceptable.

## Counting the queries a request makes

When a change introduces a new data access shape, count the statements it issues:

1. Uncomment the `org.hibernate.SQL` logger in `Dev/learningedge-config/learningedge-log4j.yaml`.
   The file is not committed, so back it up and restore it afterwards.
2. Restart the server and make a single request.
3. Diff `oeq.log` around that request. The rolling file appender captures the statements even when
   the server was started detached from a console.

Background work - the thumbnail request poller, for one - writes unrelated statements into the same
window, so identify those before drawing conclusions.
