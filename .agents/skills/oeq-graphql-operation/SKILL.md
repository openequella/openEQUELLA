---
name: oeq-graphql-operation
description: >
  Add or change openEQUELLA GraphQL queries or mutations - server provider and
  schema, live validation, regenerating the Scala client, the hand-written
  client API and its tests, and any Admin Console facade change - either in one
  go or as one slice (a layer, or a group of operations) of a larger migration.
  Use this whenever a task means a new GraphQL operation, a new argument on an
  existing one, or a change to an operation's shape or error behaviour,
  including migrating an Admin Console HTTP Invoker call to GraphQL. For just
  running queries against a server, use oeq-graphql instead.
---

## Overview

This skill is the sequence. The rules each step must follow live in the
committed guides, and this skill links to them rather than repeating them -
read the linked section when you reach its step:

- [Dev/docs/graphql.md](../../../Dev/docs/graphql.md) - how the layer is
  arranged, authorisation, errors and not-found semantics, arguments, the Admin
  Console facade, and the after-you-change-the-schema checklist
- [Dev/docs/security.md](../../../Dev/docs/security.md#the-aop-annotations-and-what-they-dont-do)
  - what the method security annotations do and do not enforce
- [Dev/docs/persistence.md](../../../Dev/docs/persistence.md) - DAO and
  institution filtering rules, for any new data access
- [graphql-client/scala/README.md](../../../graphql-client/scala/README.md) -
  code generation, and writing the live-server tests

It delegates server lifecycle to **oeq-dev-server** and live queries to
**oeq-graphql**. All commands run from the repo root unless a step says
otherwise.

**Metadata Schema is the reference implementation** at every layer:
`MetadataSchemaSchema` and `MetadataSchemaProvider` on the server,
`MetadataSchemaApi` and its tests in the client. Mirror it, and prefer symmetry
with it over small style improvements. Where the new operation has no
precedent, set the pattern cleanly - it becomes the reference for the next one.

## Slicing the work

The steps below are the order the work happens in, not the size of a merge
request. Migrating an area end to end is usually too big to review at once, so
it is delivered as a series of slices, each its own merge request, cut along
either or both of two lines:

- **By layer** - the server (steps 1-2), then the client (steps 3-5), then the
  Admin Console (step 6). Each slice stands alone: the server needs no consumer,
  the client is regenerated from a server that already has the operations, and
  the Admin Console builds on the merged client.
- **By group of operations** - a set of related queries, then the related
  mutations, cycling through the layers again for each group.

At the start, establish which operations and which layers the current slice
covers, and do only those steps. Step 0 applies to each group before its server
work; validation and the quality gates apply to every slice.

The exception is **changing the shape of an existing operation**. That cannot be
split by layer, because the client would no longer match the server, so the
slice spans every layer for the entities it touches - see step 7.

---

## Step 0: check the operation is needed

Do this before writing anything. Each check has, in practice, removed planned
work.

1. **Read the service implementation, not just its interface.** Some HTTP
   Invoker methods are purely local transformations that ended up server-side
   only because remoting hid the round trip - no institution data, no
   persistence, no security decision. Migrate those to a client-side
   implementation and delete the remoting method; don't build a GraphQL
   equivalent.
2. **Grep the SDL** (`graphql-client/scala/src/main/resources/schema.graphql`).
   The value is often already a field on an existing type, reachable with the
   existing lookup.
3. **Compare apparent equivalents by implementation, not by name.** A method
   named as if it filters may be a straight passthrough, and a field named as if
   it matches may aggregate far more.
4. **Check where the method is declared.** If it is on the shared entity service
   base rather than one entity's service, every entity type needs it - consider
   a single entity type agnostic operation under `baseEntities`, resolving the
   concrete service from the entity (see `BaseEntityProvider.securityById`).
   Only the shared part can be served generically; the caller composes it with
   the per-entity lookup in one GraphQL document.

If the operation turns out to be unnecessary, tell the user what you found and
where the value is already available, so the finding is not lost.

## Step 1: server

Under `Source/Plugins/Core/com.equella.core/scalasrc/com/tle/web/remoting/graphql/`.

1. **Provider method** in `provider/<Entity>Provider.scala`. Secure it
   explicitly, log at debug on entry, and normalise the service's failure modes
   with the helpers in `provider/package.scala`, following
   [Authorisation](../../../Dev/docs/graphql.md#authorisation) and
   [Errors](../../../Dev/docs/graphql.md#errors). Build on safe service
   primitives rather than wrapping a legacy method that misbehaves on missing
   data. Convert to the GraphQL type with its companion `apply` in
   `schema/types/`, checking whether it needs an injected service. GraphQL has
   no set type, so a service `Set` becomes a `List` - `asScala.toList` keeps a
   `TreeSet`'s order.
2. **Schema** in `schema/<Entity>Schema.scala`: an arguments case class with a
   `@GQLDescription` on every field, a field on the `<Entity>QueryOps` (or
   `<Entity>MutationOps`) case class, and its wiring line in the `queries` (or
   `mutations`) value. New arguments on an existing field follow
   [Arguments](../../../Dev/docs/graphql.md#arguments).
3. **Unit tests** for any logic in the provider, under
   `Source/Plugins/Core/com.equella.core/test/scala/com/tle/web/remoting/graphql/`.
4. **Compile** with `./sbt com_equella_core/compile`. `equellaserver/compile`
   does not cover the plugin.

If this fails with `Method too large: CollectionSchema.getApi`, read
[references/troubleshooting.md](references/troubleshooting.md) before anything
else.

## Step 2: restart and validate live

The schema is built at server startup, so a running server serves the old one.
With **oeq-dev-server**, `stop` then `start`. Then with **oeq-graphql**:
`login`, `schema` (grep for the new fields), and `query` to exercise:

- [ ] each key, and that multi-key lookups return the same entity
- [ ] not-found: a `null` plus an error with `extensions.cause = "NOT_FOUND"`
- [ ] empty-but-found, if the result has lists - the case the error semantics
      exist to distinguish
- [ ] another institution: take an ID from `rest`, query it from `vanilla`
      (`OEQ_INSTITUTION_URL=<server>/vanilla`) and expect `NOT_FOUND`
- [ ] for a new data access shape, the number of SQL statements - see
      [counting queries](../../../Dev/docs/persistence.md#counting-the-queries-a-request-makes)
- [ ] for a new argument on an existing field, the query with it left out

Entity types nest their identity: select `details { id uuid }`, not `id`. A
`BaseEntityReference` has only `id` and `uuid` - there is no `name` on it.

## Step 3: regenerate the client

With the server still running, from `graphql-client/scala/`: `downloadSchema`,
`calibanGenClient` and `compile`, exactly as in the client README's
[Code Generation](../../../graphql-client/scala/README.md#code-generation)
section. Then review the diff: `schema.graphql` should gain exactly the new
fields, and the matching `client/<X>Queries.scala` the matching methods. Take
argument names and types from the regenerated SDL, not from memory.

## Step 4: client API

In `graphql-client/scala/src/main/scala/io/github/openequella/graphql/api/`,
mirroring `MetadataSchemaApi`, including its ScalaDoc style.

- Build the selection from the generated `<Entity>Queries.<field>(...)` and a
  view selector from `api/views/` - reuse an existing one where it fits.
- Return lookups and mutations through `flatQuery` / `flatMutate`, so errors
  surface as `ApiError`s and no `Option` reaches the caller. Use plain `query`
  only for a listing, or a value that is optional on success.
- A boolean flag becomes two named public methods over one private helper - see
  [Arguments](../../../Dev/docs/graphql.md#arguments).

## Step 5: client tests

Follow [Writing tests](../../../graphql-client/scala/README.md#writing-tests):
found, not-found, unauthenticated and, for a by-id lookup, cross-institution.
From `graphql-client/scala/`, with the server running:

```bash
./sbt 'testOnly io.github.openequella.graphql.api.<Suite>'   # scoped first
./sbt test                                                   # then the full suite
```

The full run matters. The suites run concurrently, and it is the one that
exposes a test that is only correct in isolation.

## Step 6: Admin Console, if it consumes the operation

Update the facade in `Source/Plugins/Core/com.equella.admin/scalasrc/com/tle/admin/service/`,
following [The Admin Console facade](../../../Dev/docs/graphql.md#the-admin-console-facade).
`com.equella.admin` compiles the client from source, so a normal
`./sbt com_equella_admin/compile` picks up the new client methods.

When an existing operation's shape changed, compile first and follow the
errors: they list every consumer. Then search the client tests for
`shouldBe None`, `Right(None)` and `shouldBe Some`, which the compiler does not
catch.

## Step 7: quality gates and commits

Run `npm run format` and `npm run check` from the repo root. The client build
also enforces `-Werror`, `-Wunused` and Scapegoat, so a clean
`graphql-client/scala` compile is part of the gate.

Commit messages follow
[CONTRIBUTING.md](../../../CONTRIBUTING.md#contributing-code--pull-requests).
Within a slice, shape the commits so that each one builds and passes its own
tests:

- **Adding an operation**, in a slice that spans layers: split by layer - the
  server commit, then the client commit. The server half stands alone.
- **Changing an existing operation's shape**: split by entity area instead, each
  commit spanning server, client and Admin Console. A layer split would leave
  the client expecting the old shape. Entities that share plumbing go in one
  commit together.
- **Generated output** - `schema.graphql` and `client/` - goes in its own
  `chore` commit at the end, reviewable as "the regeneration was run".
- **Tidy-ups** of code the change touches go in their own `refactor` commits,
  ahead of the commit that benefits from them.

## Step 8: hand back to the user

Stop the dev server with **oeq-dev-server** when validation is done. Then leave
these to the user, and say so rather than working around them:

- checks that need the Admin Console GUI
- anything needing the server administration password, such as running a
  database migration

For API-only work, a GraphQL example query in the merge request stands in for
screenshots.
