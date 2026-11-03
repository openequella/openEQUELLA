# GraphQL

openEQUELLA exposes a GraphQL API alongside its [REST endpoints](restendpoint.md). It is built with
[Caliban](https://ghostdogpr.github.io/caliban/) 3.1.5, code-first, and lives entirely in
`Source/Plugins/Core/com.equella.core/scalasrc/com/tle/web/remoting/graphql/`.

## Status and direction

**This area is under active development**, so expect it to move, and expect gaps. Two things about
where it is heading shape how you should read the rest of this guide.

**The immediate goal is to replace the HTTP Invoker comms layer used by the Admin Console.** That
layer is Spring's HTTP Invoker - `ClientProxyFactory` on the client and `RemoteInterceptor` (an
`HttpInvokerServiceExporter`) on the server, wired through the `com.tle.web.services:invoker`
extension point, of which there are 25 registrations in the core descriptor. It is Java
serialisation over HTTP: it couples both ends to the same classes, it is invisible to anything that
isn't a JVM, and it is not something to build on. The schema's current shape - collections, metadata
schemas, users, groups, user directory configuration - is the Admin Console's surface, and it is
growing in that direction because that is what is being migrated.

**Longer term, GraphQL is intended to be available to New UI work too.** That is not where it is
today: there is no generated TypeScript client, `graphql-client/typescript/` is an empty
placeholder, and nothing in `react-front-end/` or `oeq-ts-rest-api/` references it. So **if you are
adding an API for the New UI right now, use [REST](restendpoint.md)** - but design with the
expectation that GraphQL becomes an option, and raise it if a new API looks like a natural fit.

The only current consumer is therefore the **Swing Admin Console**, through the Scala client in
`graphql-client/scala/`.

## The endpoint

`GraphQLServlet` is registered as a `webServlet` extension in the core `plugin-jpf.xml`, on three
url-patterns. They are institution-relative, like everything else:

| Path                       | Method | Notes                                                 |
| -------------------------- | ------ | ----------------------------------------------------- |
| `<insturl>/graphql`        | `POST` | Operations. Requires `Content-Type: application/json` |
| `<insturl>/graphql/schema` | `GET`  | The SDL. Only when `graphql.schema` is enabled        |
| `<insturl>/graphql/ui/*`   | `GET`  | Bundled GraphiQL. Only when `graphql.ui` is enabled   |

`GraphQLModule` binds `graphql.schema` and `graphql.ui` from `optional-config.properties`, and
**both default to `false`**. A dev server therefore serves operations but not the schema or the UI
until you turn them on - which matters, because the client's codegen fetches the schema over HTTP.

There is no GraphQL-specific authentication. The servlet sits behind the same filter chain as
everything else, so the institution and `CurrentUser` are already established by the time it runs.
Log in through `POST <insturl>/api/auth/login` and keep the `JSESSIONID`; see
[Using security](security.md).

## How the server code is arranged

Three layers, and new work touches all three:

```
schema/     GraphQL shape - root resolvers, argument case classes, types, converters
provider/   Resolver bodies - security annotations, calls into the legacy services
            (legacy service)
```

- **`schema/*Schema.scala`** - one per subject area (`CollectionSchema`, `TLEUserSchema`, ...). Each
  is `@Bind @Singleton`, extends `SchemaProvider`, and builds `graphQL(RootResolver(...))` from case
  classes whose fields are functions from an args class to a result. `@GQLDescription` and `@GQLName`
  supply the documentation that ends up in the SDL.
- **`schema/Schema.scala`** - injects all ten providers and folds them together with `|+|` into one
  API. Add a new `*Schema` here or it is not served.
- **`schema/types/`** and **`schema/conversion/`** - the GraphQL domain types, and the converters
  between them and the legacy beans.
- **`provider/*Provider.scala`** - where the work happens. These carry the authorisation annotations
  and call the legacy services.

Every root field is a **namespace object** rather than a flat field - `Queries.collection` returns
`CollectionQueries`, which holds the actual operations. That is deliberate: it keeps any single case
class under Caliban's 22-field limit. Follow the pattern.

Current roots are `adminConsolePlugin`, `baseEntities`, `collection`, `javaScript`, `language`,
`metadataSchema`, `internalGroups`, `internalUsers`, `userDirectoryConfig` and `userDirectory` for
queries, with mutations for the subset that is writable.

### Authorisation

Providers use the legacy AOP annotations rather than explicit checks - `@SecureEntity` on the class
and `@RequiresPrivilege` on each method, enforced by `MethodSecurityInterceptor`. See
`provider/CollectionProvider.scala`, and [Using security](security.md) for the privilege model.

Every provider method is explicitly secured: `EDIT_VIRTUAL_BASE` for reads of an entity,
`CREATE_VIRTUAL_BASE` for creation paths. Two consequences of how the annotations work, both
explained in [what the annotations don't do](security.md#the-aop-annotations-and-what-they-dont-do):

- **A provider cannot filter by ACL.** Per-entity filtering is `@SecureOnReturn` on the service
  method the provider calls. When a new field calls a different service method from an existing
  one, such as a listing variant, check that both carry the same `@SecureOnReturn`. If the one you
  need lacks it, add a correctly secured sibling to the service rather than wiring it through as is.
  `AbstractEntityService.listEditableIncludingSystem` exists for exactly this reason.
- **An entity type agnostic provider** (one serving every entity type, as on `baseEntities`) cannot
  have a class-level `@SecureEntity`, so it cannot use the `*_VIRTUAL_BASE` privileges. It uses
  `@RequiresLogin` and relies on the concrete service it delegates to for the ACL checks.
  `BaseEntityProvider.securityById` is the example, and its ScalaDoc says why - keep that
  explanation with any such method, so nobody "fixes" it.

### Errors

Providers either return a value and throw, or return `Either[ProviderError, T]`. Schema fields
declare `ResultWithErrors[T]`, and an implicit conversion in `schema/package.scala` bridges the two,
so you rarely write the lifting by hand. `ProviderError.Try("msg") { ... }` wraps a throwing legacy
call.

`Errors.mapException` maps legacy exceptions onto an `ErrorCode` - `ACCESS_DENIED`, `BAD_REQUEST`,
`CLIENT_ABORT`, `INTERNAL_ERROR`, `IN_USE`, `IO_ERROR`, `LOCKED`, `NOT_FOUND` - which reaches the
client as `extensions.cause`. Without this, Caliban would report a bare "Effect failure".

Two conventions for what a field should do when it finds nothing:

- **A field returning a collection returns an empty collection**, not an error. An empty result set
  is a successful result. This already holds everywhere - every list field in the schema is
  non-nullable (`[X!]!`).
- **A lookup for a single entity returns `NOT_FOUND`** when it does not exist, rather than `null`.
  Use `errorIfNotFound` in the provider and `ResultWithErrors[T]` on the schema field.

The not-found convention runs through every layer:

| Layer                                | What to write                                                                                            |
| ------------------------------------ | -------------------------------------------------------------------------------------------------------- |
| Provider                             | `errorIfNotFound("<Thing> with id of <id> not found") { ... }`, giving `Either[ProviderError, T]`        |
| Schema field                         | `ResultWithErrors[T]`                                                                                    |
| Client API (`graphql-client/scala`)  | `flatQuery` / `flatMutate`, with no `Option` in the signature                                            |
| Client test                          | `assertNotFoundError`                                                                                    |
| Admin Console (`GraphQLQueryHelper`) | `getEntityOrNotFound` to throw `NotFoundException`, `getEntityOrNoneOnNotFound` for an `Optional` result |

`errorIfNotFound` is built on `noneIfNotFound`, which copes with both legacy service shapes: a
`get(id)` that throws `NotFoundException`, and a `getByUuid(uuid)` that returns `null`. Reach for
`noneIfNotFound` directly only when you need the `Option` for something other than the return
value. `idForUuid` does the same for the legacy "`0L` means missing" convention.

Two distinctions to hold on to:

- **An empty result is not a miss.** An entity that exists but has, say, no ACL entries returns a
  successful empty collection. Reporting that as not-found would read, for security data, as "no
  restrictions". If the entity exists but the answer cannot be determined, that is an
  `INTERNAL_ERROR`.
- **A value that is optional on success is still an `Option`.** `userDirectory.parentGroup` returns
  `Either[ProviderError, Option[Group]]`: an unknown group is `NOT_FOUND`, but a known group with no
  parent is a successful `None`. A collection's `schemaId` is the same, which is why
  `getOptionalEntityOrNotFound` exists alongside `getEntityOrNotFound`.

The return type is invisible in the SDL - `ResultWithErrors[T]` renders as a nullable field exactly
as `Option[T]` does - but `@GQLDescription` text is not. It lands in both the committed SDL and the
ScalaDoc of the generated client, so rewording a description means regenerating the client. After a
change that only touches descriptions, every line of the regeneration diff should be a description;
anything structural means something else has changed.

Write descriptions at the level of the API contract. "System type collections, _such as_ the My
Content collection" documents a flag; "the only such collection is..." states a server detail that
consumers cannot verify and a later release could make false.

### Arguments

**Boolean flags live in the schema, not in the client's public API.** The SDL and the provider carry
the flag; the hand-written client unwraps it into two named methods over one private helper, so
callers never pass a bare `true`:

| Layer         | Example                                                                                               |
| ------------- | ----------------------------------------------------------------------------------------------------- |
| SDL           | `usersInGroup(groupId, recursive: Boolean!)`, `list(includeSystem: Boolean)`                          |
| Provider      | `listCollections(includeSystem: Boolean)`                                                             |
| Client API    | `usersInGroup` / `usersInGroupRecursively`, `listCollections` / `listCollectionsIncludingSystem`      |
| Admin Console | dispatches the Java boolean to one of the two client methods, as `AdminEntityService.exportWith` does |

`UserDirectoryApi.usersInGroup` is the cleanest example of the client half. Don't add two SDL fields
that differ only by a flag; nothing in the schema does that.

**A flag must change exactly one thing, and its name must say what.** If honouring a flag means
switching to a service method that differs in more than that one respect (different security, say),
either add a service method that differs only in that respect, or use a separate field. A flag whose
name understates what it changes hides a behaviour change from every reviewer.

**An argument added to an existing field is optional, with a default.** A required one breaks every
existing query document that uses the field. Declare it as `Option[Boolean] = Some(false)` in the
arguments case class and unwrap it with `getOrElse(false)` in the wiring; it renders as a nullable
argument, and the generated client method defaults it to `None`. Required arguments are for new
fields. Check the result by running the query with the argument left out.

### Pagination

Relay cursor connections, via `caliban.relay`. Caliban's built-in support only covers an in-memory
`List`, so `schema/package.scala` adds `paginationOffsetLimit` to map Relay pagination onto the
offset/limit access the legacy DAOs actually offer. `TLEUserSchema` and `UserDirectorySchema` are
the examples to copy.

## Two things that will bite you

**Entity edits are a session, and the lock outlives a failed attempt.** The mutation lifecycle is
`startEdit` (or `startCreate`) → `stopEdit` (or `add`) → and `cancelEdit` if you abandon it.
`startEdit` locks the entity; if you never send `stopEdit` or `cancelEdit`, the next attempt fails
with the entity still locked. `cancelEdit` takes a `force` flag to break a lock owned by another
session.

**Derivation order in `CollectionGraphQLInstances.scala`.** Most schemas use Caliban's full-auto
derivation, which inlines the whole typeclass instance at the use site. Once `CollectionDefinition`
became an _input_ type its nested tree got deep enough that the inlined expansion blew the JVM's
64 KB per-method bytecode limit:

```
[error] Method too large: CollectionSchema.getApi ()Lcaliban/GraphQL;
```

The fix is named `implicit lazy val` semi-auto instances, and **they must be declared leaf-first** -
each instance before anything that depends on it. Get the order wrong and Magnolia silently falls
back to inlining, which reintroduces the problem. If you add a nested input type under
`CollectionDefinition`, add its instances above its parent's. The file's own Scaladoc explains this
at length; read it before editing.

`Workflow` hit the same limit when it became an input type, and `WorkflowGraphQLInstances.scala` is
the same fix. Some leaf types are shared by every base entity: entity details, language bundles
and access control lists. Their instances are defined once, in the `BaseEntityGraphQLInstances`
trait, and both `CollectionGraphQLInstances` and `WorkflowGraphQLInstances` extend it. If another
base entity type hits the limit, give it its own `<Entity>GraphQLInstances` object that extends the trait
as well.

If that error appears when you have not added a type, **check that the schema still has its
`<Entity>GraphQLInstances._` import** (`CollectionSchema.scala`, `WorkflowSchema.scala`) before
debugging anything else. It is a wildcard import of implicits with no explicit reference in the
file, so an IDE's "optimise imports" - including the one IntelliJ runs as part of Reformat Code -
removes it as unused. The diff looks innocent, and the error names a method you did not touch. The
project's IntelliJ code style lists these as always-used imports, as it does
`caliban.schema.ArgBuilder.auto._`; if you use your own scheme, add them all.

## The Scala client

`graphql-client/scala/` is a **separate SBT build** with its own launcher, consumed from source by
the main build (`project/CommonSettings.scala` wires it in; `com.equella.admin` depends on it). It is
deliberately not published - see [its README](../../graphql-client/scala/README.md).

- `src/main/resources/schema.graphql` - the committed SDL, downloaded from a running server.
- `src/main/scala/io/github/openequella/graphql/client/` - the generated files, **committed** so
  that schema changes show up as a reviewable diff.
- `src/main/scala/io/github/openequella/graphql/api/` - hand-written wrappers over the generated
  client, plus `views/` mapped with Chimney. This is what the Admin Console calls.

### After you change the schema

The generated client is not regenerated by the main build, so this is a manual sequence and it is
easy to half-finish:

1. `./sbt compile`, then **restart the dev server**. The schema is built at startup, so a running
   server keeps serving the old one.
2. Make sure `graphql.schema = true` in `optional-config.properties`, or step 3 has nothing to fetch.
3. In `graphql-client/scala/`: `sbt downloadSchema` (defaults to `http://localhost:8080/vanilla`,
   overridable via `local.properties` or `-Doeq.institution.url=...`).
4. Still there: `sbt calibanGenClient` with the arguments given in the client README, then
   `sbt compile`. That build is stricter than the main one - `-Werror`, `-Wunused` and Scapegoat.
5. Commit **both** the regenerated `schema.graphql` and the generated `client/` sources.
6. Add or update the `api/` wrapper and its Chimney view if the Admin Console needs the change.

Nothing currently fails a build when the committed schema drifts from the server code, so step 5 is
discipline rather than something CI will catch for you.

### The Admin Console facade

The Admin Console reaches the client through service implementations in
`com.equella.admin/scalasrc/com/tle/admin/service/`, which implement the same `Remote*Service`
interfaces the HTTP Invoker layer used. `AdminEntityService` is their shared base, and
`GraphQLQueryHelper` turns client results into what those interfaces promise.

- **Add shared service methods to the core `AbstractEntityService`, not
  `RemoteAbstractEntityService`.** The latter lives in `com.equella.base` and the facade implements
  it too, so an addition there needs a stub in `AdminEntityService`. Only `AbstractEntityServiceImpl`
  implements the core interface, so an addition there is inherited by every entity type.
- **Not every facade method can pass a `NOT_FOUND` straight through.** Some interfaces promise a
  legacy answer that is not an exception: `AdminEntityService.idByUuid` must return `0L` for an
  unknown UUID, and `exportWith` must throw `NotFoundException`. Both fold the error back by hand,
  because the generic `handleEither` turns _any_ error into a `ClientRequestException`. Check the
  contract of the interface method before delegating.
- **When a client API method changes shape, let the compiler find the consumers.** Removing an
  `Option` from a client signature breaks every facade call site at compile time, and the client
  build's `-Werror -Wunused` catches stale `case None` matches in its own tests - so start from the
  provider and follow the errors down.

### GraphiQL

`Source/Plugins/Core/com.equella.core/graphiql/` is a small Vite + React app. It is built by an SBT
`resourceGenerators` task in the core `build.sbt` and served from `/graphql/ui/*`, so `./sbt
resources` rebuilds it - an IntelliJ-only compile will not.

## Testing

- **Unit tests, no server needed** -
  `Source/Plugins/Core/com.equella.core/test/scala/com/tle/web/remoting/graphql/`. ScalaTest and
  Mockito, covering the providers, pagination, conversion and the security types. New logic belongs
  here.
- **Integration tests, server required** - `graphql-client/scala/src/test/scala/`, run with `sbt
test` **from `graphql-client/scala`**, against a running instance on `localhost:8080` by default.
  They need the `rest` and `vanilla` institutions imported. Note that `graphql-client` is not part of
  the root SBT aggregate, so a root `sbt test` does not run them. The suites run concurrently against
  shared data, which shapes how they have to be written - see
  [Writing tests](../../graphql-client/scala/README.md#writing-tests) in the client README.
- There is no GraphQL coverage in `autotest/` or `oeq-ts-rest-api/`.

A few things that catch out the unit tests:

- **Don't leave a `mockStatic` open.** Mockito's static mocks are registered per thread, and sbt
  reuses threads across concurrently running suites, so an unclosed one breaks whichever suite runs
  on that thread next. For `CurrentInstitution` no mock is needed at all: it is a plain
  `ThreadLocal`, so `set` it in `beforeAll` and `remove` it in `afterAll`.
- **Stub wildcard return types with `doReturn`.** `when(...).thenReturn(...)` does not typecheck
  against a Scala existential such as `AbstractEntityService[_, BaseEntity]`; use
  `doReturn(x, Nil: _*).when(mock).method(...)`.
- **`new TargetList(Collections.emptyList())` is ambiguous** against the varargs constructor, and
  needs an explicit type argument.

For poking at the API by hand, there is an `oeq-graphql` skill under `.agents/skills/` which handles
login, schema fetch and running operations. For adding or changing an operation end to end, the
`oeq-graphql-operation` skill walks through the whole sequence.
