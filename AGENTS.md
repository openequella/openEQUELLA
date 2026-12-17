# openEQUELLA Agent Instructions

This file is the shared source of truth for AI coding agents working in this repository.
Vendor-specific entry points such as `CLAUDE.md` reference it rather than duplicating it.

It covers **how code should be written here**. It deliberately does not restate what is already
documented elsewhere:

| For                                                     | Read                                                   |
| ------------------------------------------------------- | ------------------------------------------------------ |
| How the system fits together                            | [Dev/docs/architecture.md](Dev/docs/architecture.md)   |
| The developer guides index                              | [Dev/docs/README.md](Dev/docs/README.md)               |
| Environment setup, build commands, running a dev server | [CONTRIBUTING.md](CONTRIBUTING.md)                     |
| The end-to-end test suite and locator strategy          | [autotest/README.md](autotest/README.md)               |
| The typed REST client and its tests                     | [oeq-ts-rest-api/README.md](oeq-ts-rest-api/README.md) |
| Release and versioning                                  | [RELEASING.md](RELEASING.md)                           |

Those files are not loaded into context automatically. Read the one you need for the task at hand.

## Orientation

openEQUELLA is a digital repository platform for teaching and learning, research, media and library
content, maintained by [Edalex](https://www.edalex.com). It runs on Java 21 inside an embedded Tomcat,
supports Linux and Windows, and persists to PostgreSQL, MS SQL Server or Oracle.

Two things shape almost every change:

- **It is a hybrid.** A large legacy body (Java, the in-house Sections web framework, Freemarker,
  JPF plugin descriptors) alongside newer code (Scala on the server, TypeScript and React in the
  browser). Most of the application is still legacy. Leave it alone unless the task is in that area;
  when it is, that area gets migrated.
- **It is multi-tenant by institution.** One server hosts many institutions, each with its own URL,
  users, content, configuration and search index. Code that queries without an institution
  predicate, or runs off-request without establishing context, is a bug.

See [Dev/docs/architecture.md](Dev/docs/architecture.md) before making a structural change.

## General Principles

When writing or modifying code:

- Follow **Clean Code** principles
- Prefer **declarative** over imperative idioms
- Use **pragmatic functional programming** patterns where appropriate
- Leverage **modern language features** (Scala 2.13, Java 21, ES2020+)
- Match conventions in similar existing code
- Document complex logic with clear comments
- Add ScalaDoc/JavaDoc/JSDoc for public APIs

## Language-Specific Guidance

**Scala:**

- Preferred for all new server-side code
- Use functional programming patterns (immutability, pure functions, etc.)
- Leverage Scala collections and for-comprehensions
- Follow conventions in existing Scala code
- Name constants in `UPPER_SNAKE_CASE` (`private val MAX_RETRIES = 3`), as in Java - not the
  `UpperCamelCase` the Scala style guide recommends

**Java:**

- Use for specific contexts or when maintaining existing Java code
- Follow modern Java practices (streams, Optional, etc.)
- Consider refactoring to Scala when making substantial changes

**TypeScript:**

- Required for all new UI code
- Use strict type checking
- Leverage fp-ts for functional patterns
- Use io-ts for runtime type validation
- Prefer functional components with hooks in React

**Dependency injection** is Guice throughout. Prefer constructor injection, fall back to setters,
and avoid field injection in new code - see
[Dev/docs/guice.md](Dev/docs/guice.md#injection-style). Do not reach for `LegacyGuice`; it is
transitional and on its way out.

**String helpers** come from three places only, in every module including the Admin Console:

- The JDK or Scala's own library, where it does the job exactly and readably (`String::isBlank`,
  `String.join`, `Objects.equals`)
- commons-lang3 for null-safe helpers - `StringUtils`, `ObjectUtils`, `SerializationUtils` and
  the like
- commons-text for escaping (`StringEscapeUtils`) and `WordUtils`

Do not use Guava's `Strings`, commons-lang 2, or utility classes borrowed from unrelated libraries
such as ROME, log4j, Spring, or Hibernate and TestNG internals; checkstyle rejects them.

The in-house `Check.isEmpty(String)` is deprecated. It trims, so it means "blank", not "empty"; use
`StringUtils.isBlank` in new code, bearing in mind that the two disagree on control characters and
Unicode spaces. The one exception to commons-text for escaping is `Utils.ent`, `Utils.unent` and
`Utils.jsescape`: the Sections framework and the XML exports depend on their exact output, so keep
using them where they are already used rather than swapping in `StringEscapeUtils`. The Admin Console
bundles its own libraries: a library its code needs, including code in `com.equella.base` and
`com.tle.platform.*`, must be declared in both
`Source/Plugins/Core/com.equella.core/jarsrc/build.sbt` and `Source/Server/adminTool/build.sbt`.

## When to Work Where

**Adding New UI Features:**

- Work in `react-front-end/tsrc/` - see [Dev/docs/mainui.md](Dev/docs/mainui.md) for adding a page
- Add REST client methods in `oeq-ts-rest-api/src/`, and regenerate the io-ts codecs
- Write tests for REST client methods in `oeq-ts-rest-api/test/`
- Write Vitest tests in `react-front-end/__tests__/`
- Consider Storybook stories in `react-front-end/__stories__/`

**Adding REST Endpoints:**

- Create in `Source/Plugins/Core/com.equella.core/` (typically in `scalasrc/.../api/` packages)
- Use JAX-RS annotations (`@Path`, `@GET`, `@POST`, etc.) and register in `RestEasyServlet`
- See [Dev/docs/restendpoint.md](Dev/docs/restendpoint.md)

**Working on GraphQL:**

- Server code in `com.equella.core/scalasrc/com/tle/web/remoting/graphql/`
- Under active development. Its only consumer today is the Swing Admin Console, where it is
  replacing the HTTP Invoker comms layer; availability for New UI work is a longer-term goal
- See [Dev/docs/graphql.md](Dev/docs/graphql.md), including the checklist for regenerating the
  client after a schema change

**Modifying Legacy UI:**

- Java code in `Source/Plugins/` using the Sections framework
- Freemarker templates (`.ftl`) in `resources/view/` directories
- Legacy JavaScript in `Source/Plugins/Core/com.equella.core/resources/web/js/`

**Adding Backend Business Logic:**

- Write new code in Scala
- Use Guice for dependency injection
- Add unit tests (ScalaTest preferred)

**Database Changes:**

- Use Hibernate entities
- Consider migration scripts for schema changes
- Consider data migration for Export/Import files changes (e.g. backward-compatible import)
- Support all three databases (Postgres, MS SQL, Oracle)
- Queries and DAO code - sessions, institution filtering, criteria over HQL over SQL:
  [Dev/docs/persistence.md](Dev/docs/persistence.md)

**Security-sensitive work:**

- Privilege checks, the current user and institution: [Dev/docs/security.md](Dev/docs/security.md)

## Testing Standards

Follow the testing pyramid - lots of unit tests, fewer integration tests, very few end-to-end tests.
A change that can only be verified end-to-end usually wants restructuring so that it can't.

- **Unit tests.** ScalaTest for Scala, JUnit for Java, Vitest and React Testing Library for the New
  UI. Mockito is available. This is where the bulk of new test code belongs, and it is a reason to
  prefer constructor injection - a class you can construct is a class you can test cheaply.
- **REST client tests** live in `oeq-ts-rest-api/test/` and validate the client, not the server.
  They need a running instance. See [oeq-ts-rest-api/README.md](oeq-ts-rest-api/README.md).
- **End-to-end tests** live in `autotest/`. New ones go in `src/test/scala` under ScalaTest. Use the
  page-object pattern, follow the locator priority, and never sleep - wait explicitly. See
  [autotest/README.md](autotest/README.md).

Note that `autotest/IntegTester/` is a set of support services the tests start up, not a test suite
in its own right.

## Code Quality Gates

Run before finishing:

```bash
npm run format   # scalafmt, google-java-format, prettier, eslint
npm run check    # the same tools in verify mode, plus markdown link checking
```

Pre-commit hooks (husky + lint-staged, installed by `npm ci`) format staged files automatically, but
they only see what is staged - run the above over the whole change.

Remove Eclipse NLS suppressions from every Java file you change: `// $NON-NLS-n$` comments and
`@SuppressWarnings("nls")` annotations (or just the `"nls"` element when there are others). Nothing
uses Eclipse string externalisation any more, so they are noise.

Commit messages are `<type>(<scope>): <description>`, enforced by commitlint, with a body that
explains _why_. For the full guidelines see
[CONTRIBUTING.md](CONTRIBUTING.md#contributing-code--pull-requests).

## Key Conventions to Match

1. Study similar existing code for patterns and conventions
2. Use consistent naming (e.g., match package structure, file organisation)
3. Follow the existing module/plugin organisation
4. Maintain consistency with error handling patterns
5. Use logging appropriately (SLF4J on backend)
6. Handle i18n properly (language bundles in New UI)
7. Consider accessibility in all UI changes
8. Write tests that match existing test patterns

Version numbers age faster than anything else in a document like this, so they are deliberately
absent. Read them from `build.sbt`, the relevant `package.json`, or `.nvmrc`.
