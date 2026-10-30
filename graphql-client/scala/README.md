# Scala GraphQL Client for openEQUELLA

This library has its own SBT build, separate from the main openEQUELLA one, so that it keeps its own
tests, its own code generation, and stricter compiler options (`-Werror`, scapegoat) than the rest of
the codebase. The main build consumes it **from source** - `graphqlClient` in
`project/CommonSettings.scala` - so there is no publishing step and nothing to install before
building openEQUELLA. Its own test suite runs from this directory with `sbt test`, against a local
openEQUELLA instance - see [Test Configuration](#test-configuration).

> **Prerequisites:** Ensure you have the openEQUELLA development environment set up as described
> in the root [CONTRIBUTING.md](../../CONTRIBUTING.md) before following these instructions.

## Why this is not a published library

It was once intended to be published to Maven Central so that integrators could build against
openEQUELLA in Scala. That is not being pursued: it has no consumers outside this repository, its
main consumer (the Swing Admin Console) is being migrated to the New UI, and the GraphQL API has no
versioning policy for a published client to make compatibility promises against. Publishing is a
commitment that only pays for a real audience, so the module keeps a clean boundary without the
distribution ceremony - and carries no version of its own, since nothing consumes one.

Worth revisiting if either of those changes: an external consumer actually asks for it, or the
GraphQL API gains a versioning policy. Because this remains a standalone build, that is a `publish`
task and a dependency change away. Note that for enabling integrators the more valuable artefact is
probably the schema itself (served at `/graphql/schema`, see `downloadSchema` below) rather than a
Scala-only client.

## Code Generation

First, download the latest schema from a local instance of openEQUELLA:

```bash
wget http://localhost:8080/vanilla/graphql/schema
```

> **Note:** This assumes your institution URL is `http://localhost:8080/vanilla` and that the
> GraphQL schema endpoint is enabled. To enable it, set `graphql.schema=true` in
> `optional-config.properties`.

Move the downloaded `schema` file into `src/main/resources/` and rename it to `schema.graphql`.

Alternatively, the following SBT task handles the download and places the file in the correct
location automatically, replacing the manual steps above:

```bash
sbt downloadSchema
```

By default the task targets `http://localhost:8080/vanilla`. To use a different institution URL,
configure it in order of precedence (lowest → highest):

1. **`local.properties` file** — copy `local.properties.sample` to `local.properties` (gitignored)
   and set:
   ```properties
   oeq.institution.url=http://localhost:9090/myinst
   ```
2. **CLI `-D` flag** — override for a single run:
   ```bash
   sbt -Doeq.institution.url=http://localhost:9090/myinst downloadSchema
   ```

Once the schema is in place, open the SBT console and run the following task to generate the client
classes:

```sbt
calibanGenClient
  src/main/resources/schema.graphql
  src/main/scala/io/github/openequella/graphql/client/
  --splitFiles true
  --packageName io.github.openequella.graphql.client
  --scalarMappings LocalDateTime:java.time.LocalDateTime
```

> **Note:** The trailing slash on the output path is required.

The generated files are stored in `src/main/scala/io/github/openequella/graphql/client/` and
committed to the repository, making it easy to review exactly what changed in the generated API
when the schema is updated.

After code generation, run the SBT `compile` task to automatically add license headers to the
generated files:

```bash
sbt compile
```

This uses the [sbt-header plugin](https://github.com/sbt/sbt-header), which automatically applies
the header set in `build.sbt` to all source files during compilation.

## Test Configuration

The test suite runs integration tests against a local openEQUELLA instance on the `rest` institution
(the standard test institution used by CI). By default, it assumes the instance is on
`localhost:8080`. You can customize the port for local development:

The `vanilla` institution must also be present. The cross-institution security tests source an entity
from `rest` and confirm it is invisible to a `vanilla` session — entity IDs are globally unique, so a
by-ID lookup which is not institution filtered would return another institution's entity. Both
institutions are in the standard dev fixture set (`autotest/institutions/<name>/institution`). Those
tests authenticate to `vanilla` as `TLE_ADMINISTRATOR`, so no user or ACL setup is needed there.

### Quick Start (CLI override only)

Run tests with a different server port:

```bash
sbt -Doeq.test.port=9090 test
```

### Persistent Configuration (recommended for IntelliJ)

To avoid creating multiple IntelliJ run configurations:

1. Copy the sample configuration file:

   ```bash
   cp src/test/resources/test.properties.sample src/test/resources/test.properties
   ```

2. Edit `src/test/resources/test.properties` and set your local port:

   ```properties
   oeq.test.port=9090
   ```

3. Run tests normally — your configuration is automatically loaded:

   ```bash
   sbt test
   ```

**Note:** `test.properties` is gitignored — do not commit it. Only `.sample` is committed.

### Configuration Precedence

Settings are applied in this order (later values override earlier ones):

1. **Default value:** `localhost:8080`
2. **`test.properties` file:** If present in `src/test/resources/`
3. **CLI `-D` options:** Highest priority — e.g., `-Doeq.test.port=9090`

This means:
- CI uses the default port 8080 (no local test.properties file)
- Local development can use `test.properties` for convenience
- Individual test runs can still override via CLI if needed

Tests run against the `rest` institution (the standard test institution) to ensure consistent test
expectations and data fixtures. The only exception is the cross-institution security tests, which
additionally require `vanilla` — see [Test Configuration](#test-configuration).

## Writing tests

The tests are ScalaTest `AnyFunSpec` suites that run against a live server, logging in with
`loginToRestInstitution()` from `TestHelper`. `TestHelper` is also the home for shared constants
and assertions - add to it rather than repeating a literal across suites.

### The suites run concurrently

sbt runs the suites in parallel against the same institution, and the mutation suites create and
delete entities while the query suites are reading. Most flaky failures here come from forgetting
that. The symptom is a test that passes when run on its own and fails one full run in N.

- **Mutation tests create their own entities** with the loan-pattern helpers in
  `*MutationsTestHelper` (`withTestCollection`, `withTestSchema`), under names no other test uses,
  and never modify the fixture entities.
- **Never `.head` a listing and assume the entity is still there.** Scan for the first entity whose
  lookup succeeds, with `.view` so the scan stops at the first match. `TestHelper.getIfPresent`
  treats a `NotFoundError` as "gone" and fails on any other error, so a real fault is not
  mistaken for a vanished entity.
- **Don't compare counts across two calls** to prove one result is a superset of another; entities
  come and go between them. Assert a property that concurrent churn cannot break instead.

### Derive expectations from the API, not the fixtures

Source entities from listing calls rather than hardcoding IDs, and derive expected values from other
API calls - list the collections and fetch each one, say, rather than restating institution data.
When a test needs an entity with a particular property, scan for one that has it, and `fail` if
none does; the fixtures differ between institutions and are not always what their exports suggest.
Where both sides of an assertion come from live data, also assert that the expectation is non-empty,
so a data change fails loudly instead of passing empty against empty.

### What to cover for each operation

1. **Found** - a real entity, checked by identity (`details.id`, `details.uuid`).
2. **Not found** - `TestHelper.INVALID_ENTITY_ID` or `INVALID_ENTITY_UUID`, asserted with
   `assertNotFoundError` for a lookup, or an empty result for a listing. See the
   [not-found convention](../../Dev/docs/graphql.md#errors).
3. **Unauthenticated** - `assertAccessDeniedError(<Entity>Api.method(...)(_))`.
4. **Another institution**, for a by-id lookup - `CrossInstitutionTestBehaviours` checks that an ID
   from `rest` is `NOT_FOUND` from `vanilla`.

When the change is a flag or a filter, **test the contrast** as well as the new behaviour. "The
variant including system entities contains My Content" passes even if the flag is ignored, as long
as the plain listing contains it too; the assertion that catches the bug is that the plain listing
_does not_. `SystemEntityListingTestBehaviours` and `ExportTestBehaviours` show how to share such a
pair between entity types.

Behaviours shared between entity types live in the `test.behaviours` package. A suite mixes in
`BaseEntityQueryBehaviours` or `BaseEntityMutationBehaviours` to get the whole group, and calls just
the behaviours its API supports.

### Traps

- **`shouldBe None` against a value that is not an `Option` compiles**, because `shouldBe` takes
  `Any`, and then fails only at run time. After changing an API method's return type, search the
  tests for `shouldBe None`, `Right(None)` and `shouldBe Some` rather than trusting a green compile.
- **Sorted means natural order.** Server-side sorting generally uses `Format.STRING_COMPARATOR`,
  which is case-insensitive and digit-aware, so a result does not equal Scala's default `.sorted`.
  Compare contents with `contain theSameElementsAs`, and check the ordering separately.
- **`TLE_ADMINISTRATOR` bypasses all method security**, so tests of privilege behaviour must use an
  ordinary user such as `CREDENTIALS_AUTOTEST`. See
  [Using security](../../Dev/docs/security.md#the-aop-annotations-and-what-they-dont-do).

## IntelliJ Setup

### Add the graphql-client module

This is a standalone SBT project rather than a sub-project of the root openEQUELLA build, but the
root build depends on it from source, so importing or refreshing the root SBT project should bring
it in as a module automatically.

If it does not appear, add it by hand:

1. Open `File > Project Structure` (or `Ctrl+Alt+Shift+S`).
2. Navigate to `Project Settings > Modules`.
3. Click the **Add** button and select **Import Module**.
4. Select the `graphql-client/scala` directory and click **OK**.
5. Set the module JDK to match that of the main project.
6. Click **OK** in the **Project Structure** dialog — IntelliJ will handle the rest.

### Mark the Caliban `ArgBuilder` import as used

Caliban relies heavily on macros at compile time. One import required for this is
`caliban.schema.ArgBuilder.auto._`. IntelliJ will always flag this as unused, so running
**Optimize Imports** will silently remove it and break compilation. To prevent this, mark the
import as always used:

1. Open **Settings**.
2. Navigate to `Editor > Code Style > Scala`.
3. Select the **Imports** tab.
4. In the **Imports always marked as used** section (bottom right), add
   `caliban.schema.ArgBuilder.auto._`.

## Code Quality

This project enforces strict code quality standards:

### Compiler Warnings

The Scala compiler is configured with strict warning settings via `scalacOptions`:

- `-Werror`: Treat all compiler warnings as errors, ensuring code quality is maintained
- `-Wunused`: Warn about unused imports, variables, and other unused declarations
- `-Xlint`: Enable additional linting checks for best practices

These settings ensure that code quality issues are caught early in the development process and must
be resolved before code can compile.

### Static Analysis with Scapegoat

[Scapegoat](https://github.com/scapegoat-scala/scapegoat) is integrated as a static code analyzer.
It runs during compilation to detect potential bugs and code smells. Generated files in
`src/main/scala/io/github/openequella/graphql/client/` are excluded from Scapegoat analysis since
they are automatically generated.
