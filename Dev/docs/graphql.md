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
- **A lookup for a single entity returns `NOT_FOUND`** when it does not exist. Write new fields this
  way, but be aware the existing code is not yet consistent: `UserDirectorySchema` and
  `BaseEntityProvider` do this, while `CollectionQueries.byId` is nullable and `JavaScriptProvider`
  uses `noneIfNotFound`, both of which return `null` instead. Standardising this is OEQ-3021.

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

## The Scala client

`graphql-client/scala/` is a **separate SBT build** with its own launcher, consumed from source by
the main build (`project/CommonSettings.scala` wires it in; `com.equella.admin` depends on it). It is
deliberately not published - see [its README](../../graphql-client/scala/README.md).

- `src/main/resources/schema.graphql` - the committed SDL, downloaded from a running server.
- `src/main/scala/io/github/openequella/graphql/client/` - 92 generated files, **committed** so that
  schema changes show up as a reviewable diff.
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
  the root SBT aggregate, so a root `sbt test` does not run them.
- There is no GraphQL coverage in `autotest/` or `oeq-ts-rest-api/`.

For poking at the API by hand, there is an `oeq-graphql` skill under `.agents/skills/` which handles
login, schema fetch and running operations.
