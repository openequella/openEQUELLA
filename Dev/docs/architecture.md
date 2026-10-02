# openEQUELLA — Architecture Overview

**Measured against** the `develop` lineage at version stream `2026.2.0-Alpha`, on 2026-08-24.
Re-verify before relying on a specific claim - see [section 12](#12-facts-most-likely-to-be-stale).

## 1. How to use this document

This is a descriptive map of openEQUELLA's architecture, written to support design review, change
planning and modernisation reasoning. It covers application structure and runtime topology. It
deliberately does **not** cover the SBT/JPF build internals, the frontend toolchain, CI pipelines,
release process, or the per-entity database schema. For the day-to-day "how do I add one of these"
guides, see the [other developer guides](README.md).

Three things to keep in mind while using it:

- **It describes, it does not prescribe.** Where it states a direction of travel, that is a
  statement about measured fact in the repository (churn, dual implementations, in-repo design
  notes), not a recommendation.
- **Named anchors are load-bearing, and they age.** Every file path, class name and extension-point
  id here was verified present at the measurement date. Before relying on one in a decision,
  confirm it still exists.
- **Section 12 lists the claims most likely to have gone stale.** Start there if the document
  disagrees with the code.

Because openEQUELLA's vocabulary is dense and much of it is non-obvious, section 10 is a glossary.
If a term in an earlier section is unfamiliar, it is defined there.

## 2. What openEQUELLA is

openEQUELLA is a digital repository platform for teaching and learning, research, media and library
content. It stores content as versioned **items** — metadata plus attachments — organised into
**collections** governed by **metadata schemas**, discoverable through full-text and faceted search,
and delivered both through its own web UI and into external learning management systems.

It is licensed to the Apereo Foundation and primarily developed and maintained by Edalex. It runs
on Java 21 inside an embedded Tomcat, supports Linux and Windows, and persists to one of
PostgreSQL, MS SQL Server or Oracle.

The single most consequential architectural property is **multi-tenancy by institution**. One
running server hosts many institutions, each with its own URL, users, content, configuration,
search index and filestore partition — and potentially its own database schema. Almost every
subsystem is institution-scoped, and almost every bug of consequence in this codebase is either a
tenancy leak, an authorisation gap, or a migration that did not account for one of the three
supported databases.

Deployment shapes: a standalone installer (`Installer/`), a Docker image (`docker/`), and a
ZooKeeper-coordinated cluster of application nodes sharing a database and filestore.

## 3. Composition: stock versus flow

Read this section before drawing conclusions about "what openEQUELLA is written in", because the
answer differs depending on whether you ask where the code _is_ or where the work _happens_.

Measured 2026-08-24. Stock is current file counts under `Source/`, `Platform/`,
`react-front-end/tsrc/` and `oeq-ts-rest-api/src/`. Flow is the trailing three years (since
2023-08-01); the repository itself spans 2017-04 to present.

| Language            | Stock (files) | Files added, 3y | Files deleted, 3y | Net lines, 3y |
| ------------------- | ------------- | --------------- | ----------------- | ------------- |
| Java                | 6,024         | 61              | 142               | **−23,908**   |
| Scala               | 424           | 259             | 23                | **+49,760**   |
| TypeScript + TSX    | 389           | 117             | 20                | **+27,178**   |
| Freemarker (`.ftl`) | 507           | 1               | 0                 | +64           |

Reproduce with `git log --since=2023-08-01 --diff-filter=A --name-only` and
`git log --since=2023-08-01 --numstat -- '*.<ext>'`.

The reading:

- **The mass is Java and Freemarker.** Any statistical guess about "where code lives" lands in
  legacy territory.
- **The flow is Scala and TypeScript.** New server-side work is overwhelmingly Scala — it accounts
  for the large majority of newly added server files despite being ~6% of the stock.
- **Java is net-shrinking**, by roughly 24,000 lines over three years, and more Java files are
  deleted than added. It is being displaced, not merely frozen.
- **Freemarker is effectively frozen**: one new template in three years, and net line change in the
  low double digits. The legacy UI is maintained, not extended.

The practical consequence for change planning: when adding server behaviour, the existing code you
will read is likely Java, and the code you should write is Scala. Those are different languages in
the same plugin, frequently in sibling directories (`src/` for Java, `scalasrc/` for Scala).

## 4. Runtime topology

openEQUELLA runs as **a single JVM process** hosting an embedded Tomcat, with a small number of
external processes and stores around it.

### Boot sequence

Entry point is `EQUELLAServer.startServer()`
(`Source/Server/equellaserver/src/com/tle/core/equella/runner/EQUELLAServer.java`):

1. Deletes the `equella.lock` resource if present, signalling that the server is starting. The lock
   file's presence marks an in-progress upgrade; its deletion marks the server as live.
2. Points Log4j2 at `learningedge-log4j.yaml`, then loads `mandatory-config.properties` and
   `optional-config.properties` from the classpath.
3. Chooses a JPF path resolver by mode: `StandardPathResolver` in dev mode (`equella.devmode`),
   `CleaningShadingPathResolver` otherwise. This is a genuine runtime behaviour difference, not
   just a build convenience.
4. Creates the JPF `PluginManager`, then `PluginScanner.scanForPlugins(...)`
   (`equellaserver/scalasrc/.../PluginScanner.scala`) walks `plugins.location`, parses each
   `plugin-jpf.xml`, and builds the dependency graph. Discovered locations are published to the
   manager.
5. Reflectively loads `com.tle.core.application.ApplicationStarter` **from the `com.equella.base`
   plugin's classloader** and invokes
   `start(PluginManager, Collection<Object[]>, Collection<String>)`. This reflective hop exists
   because the bootstrap classloader cannot see plugin classes directly.
6. `ApplicationStarter` initialises Prometheus metrics (`io.prometheus.client`, including a
   `version` info metric), builds a `PluginServiceImpl`, then runs startup beans registered against
   the `com.tle.core.application/onStartup` extension point — ordered by an `order` parameter, and
   executed in three sequential role passes: **`initial`, then `core`, then `web`**. Startup is
   deliberately serial; a comment records that a former concurrent implementation was replaced
   because the ordering is significant.

The upshot: nothing about application startup is configured centrally. What starts, and in what
order, is the sum of `onStartup` extensions declared across 100+ plugin descriptors.

### Processes and stores

| Process / store                      | Role                                                                             | How it is reached                                   | Configuration anchor                                        |
| ------------------------------------ | -------------------------------------------------------------------------------- | --------------------------------------------------- | ----------------------------------------------------------- |
| Application JVM                      | Embedded Tomcat, all plugins, all four request surfaces                          | HTTP(S)                                             | `mandatory-config.properties`, `optional-config.properties` |
| RDBMS (PostgreSQL / MS SQL / Oracle) | All structured state; one schema per institution is supported                    | JDBC via HikariCP pool                              | `hibernate.properties`, `hikari.properties`                 |
| Filestore                            | Attachments, staging areas, generated derivatives, theme and login-notice assets | Local or mounted filesystem via `FileSystemService` | `filestore.root` in mandatory config                        |
| Lucene indexes                       | Full-text and faceted search, with ACLs collapsed in                             | On-disk, per institution                            | `freetext.index.location` family                            |
| ZooKeeper                            | Cluster membership and coordination                                              | Client from `com.tle.core.zookeeper`                | Cluster config properties                                   |
| Conversion service                   | Document/office format conversion, as a separate process                         | Invoked out-of-process                              | `Source/Server/conversion`                                  |
| Admin Console                        | Swing desktop client, launched per-server                                        | GraphQL + REST over HTTP                            | `Source/Server/adminTool`                                   |
| ImageMagick / FFmpeg                 | Thumbnailing and video derivative generation                                     | External binaries                                   | Path settings in config                                     |

Dev-mode config templates live in `Dev/learningedge-config/`.

### Clustering

Application nodes are peers sharing the database, filestore and ZooKeeper ensemble. Three
mechanisms carry cross-node concerns:

- **`appServerExtension`** (`com.tle.core.zookeeper`) — ordered hooks participating in cluster
  lifecycle.
- **`clusterMessageHandler`** (`com.tle.core.cluster`) — point-to-point/broadcast messages between
  nodes, used to invalidate caches and propagate events.
- **Replicated cache** (`com.equella.serverbase/.../core/replicatedcache/`) — database-backed cache
  with cross-node invalidation, institution-scoped.

Search indexes are node-local on disk, which is why index rebuilds and `securityReindexHandler`
invalidations are cluster-messaged rather than simply written once.

## 5. The JPF plugin model

This is the organising principle of the entire server codebase, and it is the thing most likely to
mislead someone reasoning from directory structure alone.

The server is built from **107 JPF (Java Plugin Framework) plugins** — 104 under
`Source/Plugins/` across nine groups, plus 3 under `Platform/Plugins/` — each declared by a
`plugin-jpf.xml` descriptor. JPF is a customised fork; the descriptor is the source of truth for
what a plugin requires, what it exports, what extension points it declares, and what extensions it
contributes.

### Extension points versus extensions

- An **extension point** is a declared socket: an id plus typed `parameter-def`s. Declared in the
  descriptor of the plugin that _owns the contract_.
- An **extension** fills a socket: `<extension plugin-id="..." point-id="..." id="...">` with
  parameter values, usually including a `bean:` or class reference.
- At runtime, code obtains contributions through a **`PluginTracker`**, typically constructed with
  the owning plugin id, the point id, and a comparator over an `order` parameter. The tracker
  resolves `bean:` references through Guice.

There are **166 distinct extension points** declared across `Source/` and `Platform/` (159 under
`Source/` alone). Wiring is therefore radically
decentralised: to know what handles a concern, you find the extension point and enumerate its
extensions — you cannot read it off a central registry.

### The declaration-versus-implementation trap

Several plugins under `Source/Plugins/Extensions/` named `com.tle.core.*` contain **only** a
`plugin-jpf.xml` — no source at all. They exist to declare extension points; the implementations
live elsewhere, overwhelmingly in `com.equella.core`. Verified for:

`com.tle.core.freetext`, `com.tle.core.cluster`, `com.tle.core.zookeeper`,
`com.tle.core.migration`, `com.tle.core.institution.convert`.

So `com.tle.core.freetext` is where the _indexing contract_ is defined, while the indexing
_implementation_ is at `com.equella.core/src/com/tle/core/freetext/`. Searching for a subsystem by
plugin name will land you in an empty directory. Search for the extension-point id instead.

### The `com.equella.core` concentration

`Source/Plugins/Core/com.equella.core/plugin-jpf.xml` is **6,225 lines**. This one plugin holds the
bulk of business logic and the bulk of extension implementations across nearly every subsystem —
search, security, items, workflow, settings, LTI, OIDC, OAuth, REST resources, GraphQL, and most
Sections trees. Practical consequences:

- Its descriptor is the closest thing to a system-wide wiring index that exists. Grepping it for an
  extension point id is often the fastest way to enumerate handlers.
- Plugin boundaries do **not** reliably indicate module boundaries. Coupling inside
  `com.equella.core` is unconstrained by the plugin system.
- Its Java/Scala split (`src/` versus `scalasrc/`) is where the language transition of section 3 is
  most visible.

### Highest-leverage extension points

| Extension point                                               | Owning plugin                      | Plugging in lets you change                        |
| ------------------------------------------------------------- | ---------------------------------- | -------------------------------------------------- |
| `onStartup`                                                   | `com.tle.core.application`         | What runs at boot, in which role phase and order   |
| `webFilter`                                                   | `com.tle.web.core`                 | The request pipeline (see §7)                      |
| `webServlet`                                                  | `com.tle.web.core`                 | New URL-mapped endpoints outside the four surfaces |
| `userStateHook`                                               | `com.tle.web.core`                 | How a request's identity is established            |
| `threadLocal`                                                 | `com.tle.web.core`                 | Ambient per-request state                          |
| `sectionTree` / `section`                                     | `com.tle.web.sections`             | Legacy UI pages and their composition              |
| `resource`                                                    | `com.tle.web.remoting.rest`        | JAX-RS REST resources                              |
| `endpoint`                                                    | `com.tle.web.remoting.soap`        | SOAP services                                      |
| `migration`                                                   | `com.tle.core.migration`           | Database schema and data evolution                 |
| `converter` / `xmlmigration` / `postreadmigration`            | `com.tle.core.institution.convert` | Institution import/export                          |
| `freetextIndex` / `indexingExtension` / `indexFieldExtension` | `com.tle.core.freetext`            | What is indexed and how it is queried              |
| `securityReindexHandler`                                      | `com.tle.core.freetext`            | Reindexing triggered by ACL change                 |
| `clusterMessageHandler`                                       | `com.tle.core.cluster`             | Cross-node messaging                               |
| `appServerExtension`                                          | `com.tle.core.zookeeper`           | Cluster lifecycle participation                    |
| `domainObjects`                                               | `com.tle.core.hibernate`           | Registering Hibernate entities                     |
| `privilegeTreeProviders`                                      | `com.tle.core.security`            | What privileges exist and where they attach        |

### Dependency injection

**Guice** is the primary DI container, with a Guice module per plugin registered in that plugin's
descriptor (see the `class` parameters around line 188–221 of the core descriptor for examples such
as `RestEasyModule` and `GraphQLModule`). Spring is present in a supporting role in older code.
`bean:`-prefixed extension parameters resolve through Guice, which is how declarative XML wiring
meets programmatic injection.

## 6. Module map

| Path                                                | Contains                                                                                             | When you would touch it                  |
| --------------------------------------------------- | ---------------------------------------------------------------------------------------------------- | ---------------------------------------- |
| `Source/Plugins/Core/com.equella.core`              | The bulk of business logic, REST resources, GraphQL schema, most Sections trees, integrations        | Most server changes                      |
| `Source/Plugins/Core/com.equella.base`              | Shared beans, entities, `CurrentInstitution`/`CurrentUser`, `ApplicationStarter`                     | Domain model, ambient state, boot        |
| `Source/Plugins/Core/com.equella.serverbase`        | Server-side infrastructure: institution service, replicated cache, user sessions, Hibernate plumbing | Tenancy, caching, session infrastructure |
| `Source/Plugins/Core/com.equella.admin`             | Server-side services backing the Admin Console, GraphQL view converters                              | Admin Console features                   |
| `Source/Plugins/Core/com.equella.reporting`         | BIRT reporting integration, `JdbcQueryDelegate`                                                      | Reporting                                |
| `Source/Plugins/Extensions/` (≈90 plugins)          | Extension-point contracts (`com.tle.core.*`) and legacy web modules (`com.tle.web.*`)                | Defining new contracts; legacy UI areas  |
| `Source/Plugins/Platform/`                          | `com.tle.platform.equella`, `com.tle.platform.swing`                                                 | Platform-level shared code               |
| `Source/Plugins/Security/com.tle.core.security`     | `TLEAclManager` and ACL implementation                                                               | Authorisation                            |
| `Source/Plugins/Admin/`                             | `com.tle.web.adminconsole`, `com.tle.webstart.admin` (launch/bootstrap)                              | Admin Console delivery                   |
| `Source/Plugins/RemoteRepositories/`                | `com.equella.oai`, `com.equella.srw`, `com.equella.z3950`                                            | Repository interop protocols             |
| `Source/Plugins/Kaltura/`, `Generic/`, `Applet/`    | Kaltura integration, generic and applet-era plugins                                                  | Rarely                                   |
| `Platform/Plugins/com.tle.web.sections`             | The Sections framework itself                                                                        | Legacy UI framework changes              |
| `Platform/Plugins/com.tle.platform.common`          | `PropBagEx`, `com.tle.common.*` utilities; also used by autotest                                     | Shared utilities                         |
| `Platform/Plugins/com.tle.core.guice`               | Guice integration                                                                                    | DI plumbing                              |
| `Source/Server/equellaserver`                       | Bootstrap, plugin scanning, embedded Tomcat                                                          | Boot behaviour                           |
| `Source/Server/adminTool`                           | Swing Admin Console application                                                                      | Admin Console client                     |
| `Source/Server/conversion`                          | Out-of-process document conversion                                                                   | Format conversion                        |
| `Source/Reporting`, `Source/Themes`, `Source/Tools` | BIRT report support, UI themes, upgrade utilities                                                    | Reporting, theming, upgrades             |
| `react-front-end/tsrc`                              | New UI: React 19 + MUI 9 + fp-ts, including the legacy bridge                                        | All new UI work                          |
| `oeq-ts-rest-api/src`                               | Typed REST client; `gen-io-ts/` generates io-ts codecs for runtime response validation               | REST contract changes                    |
| `graphql-client/scala`, `graphql-client/typescript` | Generated GraphQL clients; the Scala one is consumed from source, not as a published artefact        | GraphQL contract changes                 |
| `autotest/`                                         | Selenium/TestNG and ScalaTest end-to-end suites, institution fixtures                                | End-to-end coverage                      |
| `Installer/`, `docker/`                             | Installer and container packaging                                                                    | Deployment shape                         |
| `Dev/learningedge-config/`                          | Generated dev configuration templates                                                                | Local runtime config                     |

## 7. The four request surfaces

openEQUELLA exposes **four** distinct server-side surfaces, not two. Conflating them is the most
common source of wrong assumptions about this codebase.

### The shared request pipeline

Every HTTP request passes through an ordered filter chain, registered as `webFilter` extensions
against `com.tle.web.core` and sorted by an explicit numeric `order`. All four surfaces sit
downstream of it, so this chain is where tenancy, transactions and identity are established
_once_, for everything.

| Order | Filter                    | URL pattern                        | Responsibility                                               |
| ----- | ------------------------- | ---------------------------------- | ------------------------------------------------------------ |
| 100   | `ThreadLocalFilter`       | `/*`                               | Establishes and tears down ambient per-request thread-locals |
| 200   | `CharacterEncodingFilter` | `/*`                               | Request/response encoding                                    |
| 300   | **`InstitutionFilter`**   | `/*`                               | Resolves the institution and its data source                 |
| 400   | `HibernateFilter`         | `/*`                               | Session/transaction boundary                                 |
| 500   | **`TleSessionFilter`**    | `/*`                               | Establishes `UserState` via `userStateHook` extensions       |
| 650   | `OAuthFilter`             | `/oauth/*`                         | OAuth token and authorise endpoints                          |
| 700   | `RequestFilter`           | `/*`                               | General request setup                                        |
| 750   | `LogonFilter`             | `/logon.do`, `/oauth/authoris(z)e` | Login handling                                               |
| 800   | `LoggingContextFilter`    | `/*`                               | Diagnostic logging context                                   |
| 850   | `SameSiteFilter`          | `/*`                               | Cookie `SameSite` attributes                                 |
| 900   | `JsonpFilter`             | `/api/*`                           | JSONP handling on the REST surface                           |
| —     | `CustomerFilter`          | `*.css`, `*.png`, …                | Static asset serving                                         |

Two consequences worth holding onto. First, **institution resolution precedes identity** — tenancy
is established at order 300, authentication at 500, so a `UserState` is always resolved within an
already-known institution. Second, everything downstream inherits ambient state it did not set;
code that runs _outside_ this chain must establish it explicitly (see §8.1).

### Tenancy resolution, concretely

`InstitutionFilter` (`com.equella.core/src/com/tle/web/institution/InstitutionFilter.java`) matches
the incoming URL against the set of known institution base URLs. On a match it:

- sets `CurrentInstitution` to the resolved `Institution`;
- sets `CurrentDataSource` via `SchemaDataSourceService.getDataSourceForId(instStatus.getSchemaId())`
  — so **institutions may live in separate database schemas**, and tenancy isolation is potentially
  at the schema level, not merely a `WHERE institution = ?` predicate;
- rewrites the request so the institution URL prefix is stripped from the servlet path
  (`RemappedRequest.wrap`), which is why downstream code sees institution-relative paths.

Unmatched or `Institution.FAKE` requests have institution and data source **removed**, and are
generally redirected to the server admin console (`institutions.do`), with a small allow-list of
paths that may proceed un-tenanted — notably `api/`, `invoke.heartbeat`, and `migration.do`.
Institutions that exist but are not valid (e.g. unlicensed) redirect to `unlicensed.do`.

The filter also implements `institutionEvent`, nulling its cached institution list — institution
create/edit/delete invalidates the routing table at runtime.

### Surface 1 — Sections + Freemarker (legacy UI)

The Sections framework (`Platform/Plugins/com.tle.web.sections`) is a bespoke Java web framework.
A page is a **section tree**: a `sectionTree` extension binds a URL `path` (e.g. `/hierarchy.do`) to
a root section class, and `section` extensions contribute child sections into named trees. Rendering
is Freemarker (`.ftl` templates under `resources/view/`), with legacy jQuery-era JavaScript for
AJAX. There are 88 `sectionTree` registrations in the core descriptor alone.

Composition is declarative and open: a plugin can inject a section into another plugin's page
without that page knowing. This is powerful and makes static reasoning about any legacy page's
actual composition unreliable — you must enumerate the extensions.

### Surface 2 — JAX-RS REST

RESTEasy, mounted at `/api/*` as a `webServlet`, with resources registered through the
`com.tle.web.remoting.rest/resource` extension point (20 registration blocks in the core
descriptor, each able to declare several resource classes). Resource classes live largely in
`com.equella.core/scalasrc/com/tle/web/api/` — this is the most actively developed server surface
and is predominantly Scala. Jackson handles serialisation
(`com.tle.core.jackson`); `mapperExtension` customises mapping.

Its client is `oeq-ts-rest-api`, a typed TypeScript client whose `gen-io-ts/` subproject generates
io-ts codecs so responses are **validated at runtime** on the client. That client is what
`react-front-end` consumes. The chain REST resource → client type → io-ts codec → React component
is the contract to keep coherent when changing an endpoint.

### Surface 3 — GraphQL

A Caliban 3.1.5 endpoint (`com.equella.core/scalasrc/com/tle/web/remoting/graphql/`, and see the
[GraphQL guide](graphql.md)), registered as
a `webServlet` on `/graphql`, `/graphql/schema` and `/graphql/ui/*`. Schema types and instances sit
under `.../graphql/schema/`, with view converters in
`com.equella.admin/scalasrc/com/tle/admin/graphql/conversion/`.

Its primary consumer is the **Swing Admin Console**, via `graphql-client/scala` — a separate SBT
build consumed _from source_ rather than as a published artefact (see
`project/CommonSettings.scala` and `graphql-client/scala/README.md`). The committed schema lives at
`graphql-client/scala/src/main/resources/schema.graphql`. A `graphql-client/typescript` client also
exists, and GraphiQL is bundled under `com.equella.core/graphiql`.

Security-relevant: `GraphQLModule` binds both `graphql.schema` and `graphql.ui` to **`false` by
default** — schema introspection and the GraphiQL UI are opt-in configuration, while `/graphql`
itself serves operations.

### Surface 4 — SOAP remoting (legacy)

`com.tle.web.remoting.soap` declares an `endpoint` extension point mapping a path under the SOAP
servlet (e.g. `/services/SoapService50`) to a service interface and implementing bean, including
"virtual" endpoints composed from multiple interfaces. Eleven endpoints are registered in the
core descriptor.
This surface exists for long-standing external integrations; it is not where new work goes.

### The New UI ↔ legacy bridge

Because migration is incremental, the React shell must host legacy Sections pages. That bridge is
`react-front-end/tsrc/legacycontent/`:

- `LegacyContent.tsx` — fetches a legacy page's content and state from the server and manages its
  lifecycle inside the React app.
- `LegacyContentRenderer.tsx` — renders the returned markup into the React tree.
- `LegacyForm.tsx` — reproduces Sections' form-submission semantics so legacy postbacks work from
  within the SPA.
- `JQueryDiv.tsx` — isolates DOM regions that legacy jQuery scripts manipulate directly, so React
  reconciliation does not fight them.

This bridge is the coupling point that makes the legacy UI's retirement incremental rather than
all-or-nothing, and it means "New UI" pages may still be executing Sections server-side logic.

### Comparison

| Surface               | Routing mechanism               | Primary client                         | Identity mechanism                    | Predominant language | Development status             |
| --------------------- | ------------------------------- | -------------------------------------- | ------------------------------------- | -------------------- | ------------------------------ |
| Sections + Freemarker | `sectionTree` path binding      | Browser                                | Session cookie via `TleSessionFilter` | Java + `.ftl`        | Maintained; effectively frozen |
| JAX-RS REST           | `resource` extensions, `/api/*` | `oeq-ts-rest-api` → React              | Session cookie, OAuth token           | Scala                | Actively extended              |
| GraphQL               | `webServlet` on `/graphql`      | `graphql-client/scala` → Admin Console | Session cookie                        | Scala                | Actively extended              |
| SOAP                  | `endpoint` extensions           | External integrations                  | Session/token                         | Java                 | Legacy                         |

## 8. Cross-cutting subsystems

### 8.1 Multi-tenancy and ambient state

`CurrentInstitution` (`com.equella.base/src/com/tle/common/institution/CurrentInstitution.java`) is
a `ThreadLocal<Institution>` with `get`/`set`/`remove`, plus two query helpers —
`equalityCriteria()` for legacy Hibernate `Criteria` and `equalityPredicate(...)` for JPA
`CriteriaBuilder`. Both filter on an `"institution"` property, which is the convention every
institution-owned entity follows. `CurrentUser` and `CurrentDataSource` follow the same
thread-local pattern.

Only four call sites set `CurrentInstitution`, and knowing them is essential:

| Setter                          | Context                                                        |
| ------------------------------- | -------------------------------------------------------------- |
| `InstitutionFilter` (line ~254) | Normal HTTP request                                            |
| `RunAsInstitutionImpl`          | Deliberate institution switch, restoring the prior value after |
| `RunAsUserImpl`                 | Deliberate user+institution switch                             |
| `AuthenticatedThread`           | Background thread inheriting the calling thread's institution  |

Anything executing off-request — scheduled tasks, cluster message handlers, thread pools, startup
beans — has **no ambient institution or user** unless it goes through one of the latter three. This
is the structural reason institution-wide background work is written as an iteration over
institutions wrapped in `RunAsInstitution`, and the structural risk behind tenancy-leak bugs.

`InstitutionService` and `InstitutionCacheImpl` (`com.equella.serverbase`) manage institution state
and institution-scoped caches; `InstitutionMessage` and `InstitutionGlobalTask` carry
institution-scoped work across the cluster.

### 8.2 Identity and authentication

Identity is a `UserState`, exposed ambiently as `CurrentUser`. `TleSessionFilter` (order 500)
establishes it by consulting **`userStateHook`** extensions — an ordered, pluggable chain. Three are
registered in the core descriptor:

- `tokenUserStateHook` (`TokenUserStateHook`) — shared-secret token login.
- `oauthUserStateHook` (`OAuthUserStateHook`, over `AbstractOAuthV1UserStateHook`) — OAuth-borne
  identity.
- `ltiConsumerUserStateHook` — identity arriving via LTI launch.

Sessions are `JSESSIONID`-based, with `UserSessionServiceImpl` (`com.equella.serverbase`) managing
session state and the replicated cache making it cluster-visible. Directory-backed authentication
(LDAP and friends) sits behind `com.tle.core.usermanagement`.

Password login is consolidated on a **single** endpoint, `POST api/auth/login`
(`com.equella.core/scalasrc/com/tle/web/api/auth/Auth.scala`), which establishes a `JSESSIONID`
session through `UserService.login`. Its current contract is deliberately hardened:

- Credentials arrive as a **JSON body** (`LoginRequest(username, password)`) and the endpoint is
  `@Consumes(APPLICATION_JSON)` — so credentials never reach access logs via the query string, and a
  cross-site HTML form cannot produce a conforming request.
- **CSRF origin check**: `Auth.isTrustedOrigin` validates the `Origin` and `Sec-Fetch-Site` headers
  against the institution URL; a cross-site origin is rejected with **403**.
- **Uniform failure**: every authentication failure — bad credentials, expired account, suspended
  account — collapses to one generic **401** so the response cannot be used to probe account state.
  Non-authentication failures propagate to the exception mapper. Failures are recorded via
  `AuditLogService.logUserFailedAuthentication`.
- `PUT api/auth/logout` tears the session down by `JSESSIONID`.

Both clients use it: `oeq-ts-rest-api` (`Auth.ts`), and the Swing Admin Console through
`com.equella.admin/scalasrc/com/tle/admin/rest/AuthApi.scala`, which deliberately redefines its own
`LoginRequest` rather than depend on the core module, and exposes a Java-friendly variant preserving
the contract of the retired `SessionLogin.postLogin` for pre-JPF bootstrap code.

An earlier `POST /session` servlet (`SessionServlet`), which was form-encoded and also supported
shared-secret token login, has been **removed**; the consolidation onto `api/auth/login` described
above is what replaced it.

### 8.3 Authorisation and the privilege tree

Authorisation is ACL-based and centred on `TLEAclManager`
(`Source/Plugins/Security/com.tle.core.security/`, implemented by `TLEAclManagerImpl`). Its shape
tells you how enforcement is meant to work:

- `filterNonGrantedObjects(privileges, domainObjs)` — **removes** objects the user lacks privileges
  for. Note the semantics: _all_ listed privileges must be met (AND, not OR).
- `hasPrivilege(domainObj, Privilege...)` — true if **any** listed privilege is granted.
- `hasPrivilege(Collection<String>, boolean includePossibleOwnerAcls)` — "does the user have this
  privilege on anything?", used to decide whether to show a feature at all.
- `getPrivilegesForObjects(...)` / `filterNonGrantedPrivileges(...)` — bulk resolution, for
  rendering per-object action sets without N queries.
- `getAclExpressions(UserState, boolean enableIpReferAcl)` — resolves a user's ACL expression ids as
  a `Triple` of grant/revoke sets. This is what makes index-level filtering possible.
- `setTargetList(Node, domainObj, TargetList)` / `addAccessEntry(...)` — writing ACLs.
- `userIdChanged` / `groupIdChanged` — ACL expressions embed principal ids, so identity renames must
  be transposed across them.

The privilege vocabulary is a **tree**: `com.tle.common.security.{Privilege, PrivilegeNode,
PrivilegeTree}`. `PrivilegeTree.Node` identifies the kind of thing an ACL attaches to, and
privileges are declared by `privilegeTreeProviders` extensions (parameter `provider`) — there are many (activations,
item admin, MIME templates, login notices, scheduled tasks, taxonomies, and so on), so the privilege
set is itself extension-driven rather than enumerated in one place.

The dominant enforcement pattern is **filtering rather than gate-checking**: rather than asking
"may I?" then acting, code obtains a collection and removes what is not permitted. Search takes
this furthest — `com.equella.core/src/com/tle/core/freetext/filters/SecurityFilter.java` applies
resolved ACL expressions inside the Lucene query, so authorisation is _collapsed into the index_
rather than applied after retrieval. This is why result counts are correct per-user, and why ACL
changes must trigger reindexing (`securityReindexHandler`).

Failure to hold a privilege surfaces as `PrivilegeRequiredException` (`com.equella.base`).

### 8.4 Persistence and schema evolution

Hibernate is the ORM. Entities are registered declaratively through the
`com.tle.core.hibernate/domainObjects` extension point — again decentralised, so the entity set is
the union across descriptors. Institution-owned entities carry an `institution` property, matching
the `CurrentInstitution` helpers. Connection pooling is HikariCP.

The working rules for DAO code - which session a query runs on, and why institution filtering
belongs in the query - are in [Persistence](persistence.md).

**All three databases must be supported** (PostgreSQL, MS SQL Server, Oracle). This constrains
schema changes, SQL in migrations, identifier lengths, and type choices, and it is a routine source
of defects that only appear on one engine.

Schema and data evolution go through the `migration` extension point, whose parameters encode a
genuine dependency solver rather than a linear version counter:

| Parameter            | Meaning                                                     |
| -------------------- | ----------------------------------------------------------- |
| `id`                 | Migration identity, recorded once executed                  |
| `date`               | Ordering hint                                               |
| `depends`            | Migrations that must run first                              |
| `obsoletedby`        | Run only if none of these will run; otherwise mark obsolete |
| `fixes`              | Run only if all of these have already run; otherwise skip   |
| `ifskipped`          | Conditional on another migration having been skipped        |
| `initial` / `system` | Bootstrap and system-scope flags                            |

Because migrations are declared across plugins and resolved by dependency rather than sequence, a
new migration must state its relationships explicitly — there is no implicit "runs last".

### 8.5 Search and indexing

Apache Lucene provides full-text search, faceting, and — per §8.3 — ACL resolution. Four extension
points from `com.tle.core.freetext` define the contract:

- `freetextIndex` — registers a named index (`id` + `class`). Indexes are per-institution and
  node-local on disk.
- `indexingExtension` — contributes to what gets written when an object is indexed.
- `indexFieldExtension` — contributes queryable fields.
- `securityReindexHandler` — declares, per privilege, what must be reindexed when ACLs affecting
  that privilege change.

Implementations live in `com.equella.core/src/com/tle/core/freetext/`. Related search-side plugins:
`com.tle.core.search` (search model), `com.tle.core.fedsearch` and `com.tle.web.fedsearch`
(federated search), `com.tle.web.searching`, and `SearchFacets`/`AdvancedSearch` on the REST side.

### 8.6 Content model, filestore and derivatives

An **item** is versioned metadata plus attachments; metadata is XML manipulated through
`PropBagEx` (`com.tle.platform.common`), which is the lingua franca for item metadata, wizard state
and institution export.

Binary content lives in the filestore, reached through `FileSystemService`. Contribution and editing
work against a **staging area** — a scratch filestore location — which is committed to the item on
save. Related subsystems:

- `com.tle.core.item`, `com.tle.core.item.standard` — item lifecycle and operations.
- `com.tle.core.metadata` — metadata extraction from files, with a scripting wrapper.
- `com.tle.core.workflow.thumbnail`, `com.tle.core.workflow.video` — derivative generation via
  ImageMagick/FFmpeg.
- `Source/Server/conversion` — out-of-process document conversion.
- `com.tle.core.quota` (`QuotaServiceImpl`) — per-institution storage quota.
- `com.tle.core.mimetypes` / `com.tle.web.mimetypes` — MIME type registry and the templates deciding
  how each type is viewed.
- `com.tle.web.viewitem`, `.viewitem.summary`, `.viewurl`, `.viewitem.treeviewer` — item delivery.

### 8.7 Institution import/export

Institutions are exportable and importable as a whole — the mechanism behind tenant migration,
environment promotion, and the autotest institution fixtures in `autotest/institutions/`. Three
extension points on `com.tle.core.institution.convert` cooperate:

- **`converter`** — an ordered unit of export/import for one slice of an institution (`id`, `class`,
  numeric `order`, and optional `selections` giving user-selectable sub-parts with i18n name keys).
  Ordering matters because slices have referential dependencies; observed values run from the low
  hundreds into the thousands (e.g. `cla_converter` 820, `HIERARCHY` 1000, `KEYRESOURCES` 1050).
- **`xmlmigration`** — transforms the exported XML on the way in, so an export from an older version
  can be imported into a newer one. Supports `depends` and `obsoletedby` like schema migrations.
- **`postreadmigration`** — runs after a specific converter (`forconverter`) has read its data, for
  fix-ups needing the objects in place; supports `alwaysRun`.

The obligation this creates: **exports from older versions must remain importable.** Any change to
an exported structure needs a corresponding `xmlmigration`. This is a backward-compatibility surface
as real as the REST API's, and it is easy to overlook because nothing fails at compile time.

### 8.8 Events, scheduling and clustering

- **Events** — `com.tle.core.events`, an in-process listener model (`InstitutionEvent` and the
  `institutionEvent` callback seen in `InstitutionFilter` are examples). Cross-node propagation is
  not automatic; it goes through cluster messaging.
- **Scheduling** — `com.tle.core.scheduler` (`SchedulerServiceImpl`) runs periodic tasks such as
  `CheckURLsScheduledTask`. Scheduled work runs off-request, so it must establish institution
  context per §8.1, and in a cluster must decide whether it runs on one node or all.
- **Clustering** — `clusterMessageHandler` for messaging, `appServerExtension` for lifecycle,
  ZooKeeper for coordination, replicated cache for shared cached state.

### 8.9 Internationalisation

`com.tle.common.i18n` plus language bundles. Legacy UI strings are Freemarker/properties-based, New
UI strings come through the language-bundle API. `Infrastructure/freemarker_i18n_check.py` exists to
catch untranslated Freemarker strings — a signal of how much i18n surface the legacy UI still holds.
Entity names and descriptions are themselves i18n bundles rather than plain strings, which is why
`LanguageBundle` appears throughout the domain model.

### 8.10 Scripting and reporting

- **Scripting** — `com.tle.core.scripting` provides a scripting environment used in wizard control
  logic, dynamic metadata rules and workflow conditions, with per-subsystem script object wrappers
  (e.g. `MetadataScriptWrapper`). Scripts are authored by institution administrators and executed
  server-side.
- **Reporting** — BIRT, via `com.equella.reporting` and `Source/Reporting`. `JdbcQueryDelegate`
  brokers report SQL, and `GenerateReportsAction` drives execution. Reports are institution-scoped
  and can reach the database more directly than ordinary application code.

## 9. Integration surfaces

openEQUELLA is designed to be embedded in other systems more often than visited directly, so its
integration surface is broad.

| Integration             | Direction                                         | Location                                                                                                         | Protocol / mechanism                                                                                |
| ----------------------- | ------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------- |
| LTI 1.1 (tool provider) | Inbound launch from LMS                           | `com.tle.web.lti.consumers`, `com.tle.core.lti`, `com.tle.web.lti`                                               | LTI 1.1 launch; identity via `ltiConsumerUserStateHook`; `LtiConsumerRestService` for configuration |
| LTI 1.3 / Advantage     | Inbound launch, platform registration             | `com.tle.web.lti13.platforms`, `com.tle.beans.lti.LtiPlatform`, `com.tle.web.api.lti`                            | OIDC-based LTI 1.3; per-platform config with custom role mapping and a username claim               |
| OIDC                    | Inbound authentication                            | `com.tle.integration.oidc`, `com.tle.web.api.oidc`                                                               | OpenID Connect; `Oidc.ts` on the REST client                                                        |
| OAuth                   | Inbound API authorisation                         | `com.tle.web.oauth`, `OAuthFilter`, `OAuthRestService`                                                           | OAuth endpoints at `/oauth/*`; identity via `oauthUserStateHook`                                    |
| LMS connectors          | **Outbound** — pushing/managing content in an LMS | `com.tle.core.connectors` (`blackboard`, `brightspace`, `canvas`, `moodle`, `equella`), `com.tle.web.connectors` | Per-LMS REST/web-service clients                                                                    |
| Federated search        | Outbound query at search time                     | `com.tle.core.fedsearch`, `com.tle.web.fedsearch`, `com.tle.admin.fedsearch.tool`                                | Pluggable remote search                                                                             |
| Remote repositories     | Outbound harvest/search of scholarly sources      | `Source/Plugins/RemoteRepositories/`: `com.equella.oai`, `com.equella.srw`, `com.equella.z3950`                  | OAI-PMH, SRU/SRW, Z39.50                                                                            |
| Harvester               | Scheduled inbound content acquisition             | `com.tle.core.harvester`, `com.tle.admin.harvester.tool`                                                         | Protocol-specific harvest jobs                                                                      |
| Kaltura                 | Media hosting                                     | `Source/Plugins/Kaltura/`                                                                                        | Kaltura API                                                                                         |
| IMS / METS              | Content package import/export                     | `com.tle.ims`, `com.tle.web.ims`, `com.tle.mets`                                                                 | IMS Content Packaging, METS                                                                         |
| SOAP services           | Inbound legacy automation                         | `com.tle.web.remoting.soap`                                                                                      | SOAP/WSDL                                                                                           |
| Prometheus metrics      | Outbound observability                            | `ApplicationStarter`, `io.prometheus.client`                                                                     | Metrics scrape endpoint                                                                             |

Note the direction column: connectors, federated search, remote repositories and the harvester make
openEQUELLA an **HTTP client** to third-party systems, with credentials stored per institution.

## 10. Glossary

Domain vocabulary, with the package that owns each concept.

- **Institution** — a tenant. Has its own base URL, users, content, configuration, search index,
  filestore partition, and possibly its own database schema. `com.tle.beans.Institution`,
  `com.tle.common.institution`, `com.tle.core.institution`.
- **Item** — the core content unit: versioned XML metadata plus attachments. `com.tle.beans.item`,
  `com.tle.core.item`.
- **Item version / status** — items are versioned; each version carries a status (draft, live,
  archived, suspended, deleted, moderating, review, personal). Status drives visibility and
  permitted operations.
- **Attachment** — a file, URL, or external resource bound to an item. Typed, with per-type viewers.
- **Collection** _(a.k.a. item definition)_ — the container items are contributed into. Binds a
  metadata schema, a wizard, a workflow and ACLs. `com.tle.core.collection`.
- **Metadata schema** — the XML structure item metadata conforms to, with nodes marked for indexing
  and display. `com.tle.core.schema`.
- **Wizard** — the multi-page contribution/editing form defined by a collection.
  `com.tle.core.wizard`, `com.tle.web.wizard`.
- **Wizard control** — one input in a wizard, extension-registered and often scripted. The
  "universal" control (`com.tle.web.wizard.controls.universal`) handles attachments of all types.
- **PropBagEx** — the XML wrapper used for item metadata, wizard state and export documents. In
  `com.tle.platform.common` (`com.dytech.devlib.PropBagEx`); shared with autotest.
- **Staging area** — a scratch filestore location holding in-progress contribution/edit files until
  commit.
- **Filestore** — on-disk binary storage, institution-partitioned, accessed via `FileSystemService`.
- **Taxonomy** — a controlled vocabulary, optionally hierarchical and data-driven, selectable from
  wizard controls. `com.tle.core.taxonomy`, `com.tle.admin.taxonomy.tool`.
- **Dynamic collection** — a saved, virtualised subset of content defined by a query rather than by
  contribution. `com.tle.common.dynacollection`.
- **Power search** — an administrator-defined advanced search form backed by a schema.
  `com.tle.core.powersearch`.
- **Hierarchy** — a browsable topic tree with per-topic queries and curated **key resources**.
  `com.tle.core.hierarchy`.
- **Key resource** — an item pinned into a hierarchy topic. Exported separately (`KEYRESOURCES`
  converter) from the hierarchy itself.
- **Activation** — a time-bounded grant of access to a resource, used for copyright licensing
  (CAL/CLA schemes). `com.tle.core.activation`, `com.tle.web.activation`.
- **DRM** — per-item terms a user must accept before access. `react-front-end/tsrc/drm`, item-side
  DRM settings.
- **Scrapbook** _(a.k.a. My Content)_ — a user's private holding area for personal files and pages.
  `com.tle.mycontent`, `com.tle.mypages`, `Scrapbook.ts`.
- **MyResources** — the user-scoped view across their contributions, scrapbook and moderation
  queue. `com.tle.web.myresources`.
- **Portlet / dashboard** — user-configurable dashboard tiles. `com.tle.core.portal`,
  `com.tle.web.portal`.
- **Workflow / workflow task** — a moderation graph attached to a collection; items in moderation
  occupy tasks assigned by ACL expression. `com.tle.core.workflow`, `com.tle.web.workflow`.
- **Connector** — configuration for an external LMS that content can be pushed to and managed in.
  `com.tle.core.connectors`.
- **Harvester** — scheduled acquisition of content from a remote source into a collection.
  `com.tle.core.harvester`.
- **Remote repository** — an external scholarly source searched or harvested via OAI-PMH, SRU/SRW or
  Z39.50. `Source/Plugins/RemoteRepositories/`.
- **Federated search** — searching remote sources live alongside local results.
  `com.tle.core.fedsearch`.
- **MIME template** — per-MIME-type configuration deciding how an attachment is viewed.
  `com.tle.core.mimetypes`, `com.tle.web.mimetypes`.
- **Sections tree** — a legacy UI page: a root section bound to a URL path, composed of
  extension-contributed child sections. `com.tle.web.sections`.
- **Target list / access entry** — the stored ACL for one target object: a list of grants/revokes
  pairing a privilege with an expression. `com.tle.common.security.TargetList`,
  `com.tle.beans.security.AccessEntry`.
- **Access expression** — the principal-matching expression an ACL grants to (users, groups, roles,
  owner, IP/referrer). `com.tle.beans.security.AccessExpression`.
- **Privilege node** — the kind of object an ACL attaches to, from `PrivilegeTree.Node`; determines
  where in the privilege hierarchy an entry sits. `com.tle.common.security`.
- **Entity / base entity** — the shared supertype of configurable administrative objects
  (collections, schemas, taxonomies, workflows, connectors…), with i18n name/description bundles,
  ACLs and locking. `com.tle.beans.entity.BaseEntity`, `com.tle.core.entity`.
- **Converter** — one ordered slice of institution export/import.
  `com.tle.core.institution.convert`.
- **Selection session** — the state machine behind "pick a resource and return it to the calling
  system", used by LMS integrations. `com.tle.web.selection`,
  `com.tle.web.integration`.

## 11. Where to look for X

| Intent                           | Go to                                                                                         | Pattern to copy                                                                                           |
| -------------------------------- | --------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| Add a REST endpoint              | `com.equella.core/scalasrc/com/tle/web/api/` + a `resource` extension in the core descriptor  | An existing Scala JAX-RS resource; then add the client method in `oeq-ts-rest-api/src/`                   |
| Change a REST response shape     | Resource class, then `oeq-ts-rest-api/src/` type, then regenerate io-ts codecs                | Follow the resource → client type → codec → component chain                                               |
| Add a GraphQL field              | `com.equella.core/scalasrc/com/tle/web/remoting/graphql/schema/`                              | Neighbouring schema/type files; update `graphql-client/scala` schema                                      |
| Add a database migration         | `com.equella.core/src/com/tle/core/institution/migration/v<YYYYR>/` + a `migration` extension | An existing migration in the latest `v*` package; set `depends` explicitly; verify on all three databases |
| Register a Hibernate entity      | A `domainObjects` extension against `com.tle.core.hibernate`                                  | Existing `objects_*` extension blocks                                                                     |
| Change what is searchable        | `com.equella.core/src/com/tle/core/freetext/` + `indexingExtension` / `indexFieldExtension`   | Consider whether `securityReindexHandler` is also needed                                                  |
| Add an institution-export slice  | A `converter` extension + implementation, plus an `xmlmigration` for backward compatibility   | `HierarchyConverter` / `KeyResourceConverter`; pick an `order` respecting dependencies                    |
| Add a startup task               | An `onStartup` extension with `type` (`initial`/`core`/`web`) and `order`                     | Existing startup beans; remember there is no ambient institution                                          |
| Add a scheduled task             | `com.tle.core.scheduler`                                                                      | `CheckURLsScheduledTask`; wrap per-institution work in `RunAsInstitution`                                 |
| Add a request filter             | A `webFilter` extension with an `order`                                                       | The chain in §7; place relative to institution (300) and identity (500)                                   |
| Add an authentication path       | A `userStateHook` extension                                                                   | `TokenUserStateHook`, `OAuthUserStateHook`                                                                |
| Add a privilege                  | A `privilegeTreeProviders` extension against `com.tle.core.security`                          | Any `*PrivilegeTreeProvider` in `com.equella.core`                                                        |
| Add a New UI page                | `react-front-end/tsrc/`                                                                       | Neighbouring feature directories; MUI 9 + fp-ts conventions                                               |
| Host a legacy page in the New UI | `react-front-end/tsrc/legacycontent/`                                                         | `LegacyContent.tsx` usage                                                                                 |
| Modify a legacy page             | The `sectionTree` extension for its path, then the section classes and `.ftl` templates       | Enumerate contributed sections before assuming composition                                                |
| Add an end-to-end test           | `autotest/src/test/scala/` (ScalaTest is where new tests go)                                  | Existing ScalaTest suites; institution fixtures in `autotest/institutions/`                               |
| Find who handles a concern       | Grep the core descriptor for the extension point id                                           | `grep -n 'point-id="<id>"' Source/Plugins/Core/com.equella.core/plugin-jpf.xml`                           |

## 12. Facts most likely to be stale

Re-verify these first if the document disagrees with the code:

1. **The composition metrics (§3).** Point-in-time measurements. The _direction_ is robust; the
   numbers are not.
2. **The version stream** `2026.2.0-Alpha`, set in `build.sbt`.
3. **Library versions** — Caliban 3.1.5, React 19.x, MUI 9.x, Scala 2.13, Java 21. Renovate keeps
   these moving.
4. **The login endpoint contract (§8.2).** The `/session` consolidation has landed and
   `api/auth/login` is now JSON-bodied with an origin check.
5. **The filter chain order values (§7).** Adding a filter is a routine change; the relative
   positions of institution (300) and identity (500) are the stable part.
6. **The structural counts** — 107 plugins, 166 extension points, a 6,225-line core descriptor,
   88 `sectionTree` and 20 `resource` registrations. Indicative of scale; they drift with every
   feature.
7. **Which `com.tle.core.*` plugins are declaration-only (§5).** The list was verified for five
   plugins; others may share the pattern, and any of them could gain source.
8. **GraphQL defaults** — `graphql.schema` and `graphql.ui` defaulting to `false`.
