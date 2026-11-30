# Developer Guides

openEQUELLA began life in 2002, and the code still falls into two broad categories - the "legacy"
architecture and the "new" one.

**Legacy architecture**

- Java, using an in-house server-side web framework called Sections, with some facility for doing
  AJAX DOM updates semi-transparently
- Freemarker templates, jQuery, Bootstrap
- XML based extension declarations (JPF)
- Hibernate for persistence

**New architecture**

- Scala preferred for server-side code, Java where it already exists
- Separate backend and frontend - REST and GraphQL APIs on the server, React and TypeScript in the
  browser
- Material UI component library
- Extensions declared in compiled code rather than XML where the extension point allows it

Most of the application is still legacy, and the intent is to leave it that way until an area needs
substantial work - then that area gets migrated. New work should follow the new architecture.

For the full picture - runtime topology, the JPF plugin model, the request surfaces and how
multi-tenancy works - start with the [Architecture overview](architecture.md).

## Code layout

Originally EQUELLA was built out of several hundred "plugins" which each had their own classpath and
dependencies. For a few reasons (lack of typesafety for core functionality, slowness of the build,
complexity) the number of plugins was cut back. For "core" functionality, rather than creating a new
plugin and filling out the various XML extension points, add your classes to an existing (or new)
package inside one of a few select plugins.

Inside `Source/Plugins/Core`:

- `com.equella.core` - Anything related to the web site, frontend or backend.
- `com.equella.serverbase` - Classes that don't have an affiliation with the web, e.g. DB access,
  core services.
- `com.equella.base` - Classes shared between admin console and web site.
- `com.equella.admin` - Admin console.
- `com.equella.reporting` - Classes related to reporting with BIRT.

Usually `com.equella.core` is where new architecture classes belong. Scala sources live in
`scalasrc/`, Java in `src/`.

The [module map](architecture.md#6-module-map) covers the rest of the tree.

## Guides

- [Architecture overview](architecture.md) - how the whole thing fits together
- [Important classes](important.md) - where to start reading for each major subsystem
- [Guice integration](guice.md) - dependency injection, `@Bind`, extension trackers, injection style
- [REST endpoint creation](restendpoint.md) - adding a JAX-RS resource and its typed client
- [GraphQL](graphql.md) - the Caliban schema, the Scala client, and regenerating it
- [Using security](security.md) - institutions, the current user, and privilege checks
- [Persistence](persistence.md) - Hibernate sessions, institution filtering, and DAO helpers
- [React based web pages](reactjs.md) - the `react-front-end` module and its build
- [The Main UI](mainui.md) - the SPA shell, the template contract, and adding a page
- [New UI components in the Old UI](new-components-in-old-ui.md) - the entry points, how the server
  serves them, and New UI pages inside Selection Sessions
- [Unexpected errors and notifications](clienterrors.md) - how errors reach the user
- [FreeMarker reflection](freemarker-reflection.md) - why `AbstractRenderDirective` reflects on
  FreeMarker internals

Older guides to the legacy Sections framework are archived under [`Dev/old/`](../old/). They are
unmaintained, but Sections is still most of the application, so they remain the best description of
it.

## Related documentation

- [CONTRIBUTING.md](../../CONTRIBUTING.md) - setting up a development environment, and the
  contribution workflow
- [AGENTS.md](../../AGENTS.md) - conventions expected of code contributed here, human or otherwise
- [autotest/README.md](../../autotest/README.md) - the end-to-end test suite
- [oeq-ts-rest-api](../../oeq-ts-rest-api/README.md) - the typed REST client consumed by the New UI
- [graphql-client/scala](../../graphql-client/scala/README.md) - the Scala GraphQL client used by the
  Admin Console
- [Legacy jQuery assets](../../Source/Plugins/Core/com.equella.core/jquery/README.md) - the jQuery
  libraries and vendored plugins used by the Legacy UI, how they are built, and how to add a plugin
