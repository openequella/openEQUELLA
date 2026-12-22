# New UI components in the Old UI

Every New UI page is a page of the [Main UI](mainui.md), the single page app that the browser loads
once and then navigates within. However, some of them are also used inside the old, server-rendered pages.

The pages involved are Search, Advanced search, My resources, Hierarchy (both the topic page and the
browse page) and Favourites.

This only happens in a Selection Session where many features still rely on their legacy implementation,
and re-implementing the entire Selection Session is a large job. So it was agreed to embed the new pages
in the Selection Session instead, which keeps it working as before while giving users the new pages where
appropriate.

This guide explains:

1. how the files in [react-front-end/entrypoint](../../react-front-end/entrypoint/) are built, and
   how the server uses them;
2. why these pages are started by calling functions on `window["oEQRender"]`;
3. what `NewPage` in [App.tsx](../../react-front-end/tsrc/mainui/App.tsx) is for.

## The entry files

```text
react-front-end/
├── entrypoint/                       - where the front end starts
│   ├── index.html, index.ts          - the Main UI: calls main("mainDiv")
│   └── public/                       - pages shown inside old pages
│       ├── AdvancedSearchPage.html   - calls oEQRender.advancedSearchPage()
│       ├── FavouritesPage.html       - calls oEQRender.favouritesPage()
│       ├── HierarchyBrowsePage.html  - calls oEQRender.hierarchyBrowsePage()
│       ├── HierarchyPage.html        - calls oEQRender.hierarchyPage()
│       ├── MyResourcesPage.html      - calls oEQRender.myResourcesPage()
│       └── SearchPage.html           - calls oEQRender.searchPage()
└── tsrc/mainui/
    ├── index.tsx                     - main(), and the oEQRender functions
    └── App.tsx                       - App
```

Every entry file ends up calling `main`: `index.ts` calls it directly, and the `public/` files call
it through `window["oEQRender"]`.

- **`main(id)`**, in [mainui/index.tsx](../../react-front-end/tsrc/mainui/index.tsx), is the starting
  point of the whole front end. `id` is the id of an HTML element already on the page, such as
  `mainDiv` or `searchPage`. `main` loads the language strings, then tells React to draw `App` inside
  that element.
- **`App`**, in [mainui/App.tsx](../../react-front-end/tsrc/mainui/App.tsx), is the top-level React
  component - the one everything else is drawn inside. It provides things every page needs, such as
  the current user and error messages, and then uses the same `id` to choose what to show: the whole
  Main UI for `mainDiv`, or a single page, such as the search page for `searchPage`.

`index.html` is the Main UI itself. Each file in `public/` is a small piece of HTML - just a `<div>`
with a one-line script in it - for one of the pages above:

<!-- prettier-ignore -->
```html
<div id="searchPage">
  <script>window["oEQRender"].searchPage()</script>
</div>
```

The [scripts/uploadlist.js](../../react-front-end/entrypoint/scripts/uploadlist.js) file is
unrelated - see [React JS based front ends](reactjs.md#entry-points).

### Building

[Vite](../../react-front-end/vite.config.mts) turns `index.html` and `index.ts` into a built
`index.html` that loads the compiled JavaScript and CSS. The files in `public/` have no code of their
own to compile, so Vite copies them as they are.

The output goes to `target/resources/web/reactjs/`, and the SBT task `buildReactFrontEnd` packages it
into the server. In development, Vite writes straight into the server's compiled classes instead, so a
running server picks up changes - see [React JS based front ends](reactjs.md#development-cycle).

The server finds each file by its name, so the names must not change during the build.

### How the server uses them

[RenderNewTemplate.parseEntryHtml](../../Source/Plugins/Core/com.equella.core/scalasrc/com/tle/web/template/RenderNewTemplate.scala)
reads an entry file and splits it into two parts:

- **The head part** - the `<script>` and `<link>` tags at the top of the file, which load the
  compiled code and styles. Their URLs are rewritten to point at where the server serves the files.
- **The body part** - everything from the first `<div>` onwards.

The head part is added to the `<head>` of the page being rendered, along with jQuery, the language
strings and the theme. Note that a `<script>` tag placed before the `<div>` counts as part of the head.

**`index.html`** becomes the outer page for everything shown in the New UI.
`RenderNewTemplate.renderNewHtml` puts it into
[react.ftl](../../Source/Plugins/Core/com.equella.core/resources/view/layouts/outer/react.ftl),
together with `renderData`, the settings the Main UI reads when it starts.

**The `public/` files** are used by the old pages. When one of these is rendered in a Selection
Session, it calls
[RenderNewSearchPage](../../Source/Plugins/Core/com.equella.core/scalasrc/com/tle/web/template/RenderNewSearchPage.scala),
which returns the body part of the matching file. The old page then shows that instead of its own
content:

| Old page                                                                                                                                 | File used                                          |
| ---------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------------- |
| [RootSearchSection](../../Source/Plugins/Core/com.equella.core/src/com/tle/web/searching/section/RootSearchSection.java)                 | `SearchPage.html`                                  |
| [RootAdvancedSearchSection](../../Source/Plugins/Core/com.equella.core/src/com/tle/web/searching/section/RootAdvancedSearchSection.java) | `AdvancedSearchPage.html`                          |
| [RootMyResourcesSection](../../Source/Plugins/Core/com.equella.core/src/com/tle/web/myresources/RootMyResourcesSection.java)             | `MyResourcesPage.html`                             |
| [RootHierarchySection](../../Source/Plugins/Core/com.equella.core/src/com/tle/web/hierarchy/section/RootHierarchySection.java)           | `HierarchyBrowsePage.html` or `HierarchyPage.html` |
| [RootFavouritesSection](../../Source/Plugins/Core/com.equella.core/src/com/tle/web/favourites/RootFavouritesSection.java)                | `FavouritesPage.html`                              |

### What happens in the browser

A Selection Session runs inside the Main UI. Its addresses look like `/selectoradd/searching.do` or
`/access/selection/home.do`. None of the Main UI's own pages in
[IndexPage](../../react-front-end/tsrc/mainui/IndexPage.tsx) match these, so the Main UI shows them
with [LegacyContent](../../react-front-end/tsrc/legacycontent/LegacyContent.tsx), which asks the
server to render the old page and then displays the result.

The result contains the old page's HTML, including the `<div>` and script from the `public/` file.
[JQueryDiv](../../react-front-end/tsrc/legacycontent/JQueryDiv.tsx) adds that HTML to the page using
jQuery, and jQuery runs any scripts in the HTML as it does so. Running that one-line script starts the
New UI page in the `<div>`.

## Why `window["oEQRender"]`

[mainui/index.tsx](../../react-front-end/tsrc/mainui/index.tsx) adds one function per page to
`window["oEQRender"]`, each calling `main` with that page's id. The Main UI's code is always loaded in
a Selection Session, so these functions are always there when one of the `public/` files arrives.

Why not let each file load its own code, the way `index.html` does? Because modern JavaScript files
(ES modules, which is what Vite produces) run only once per page load. A Selection Session is a single
page load from start to finish, but the user can come back to the same page many times - through the
navigation links, the browser's Back button and so on. Every time, the page has to be started again.

A plain inline script does that, because jQuery runs it every time the HTML is added. So each
`public/` file contains only a call to an `oEQRender` function, and the code it calls is already
loaded.

This is also why the script must stay inside the `<div>`. Placed before it, the server treats it as
part of the head, and a script added to the head runs only the first time.

### History

Before 2023 these files loaded their own code with ordinary scripts, which jQuery ran every time. The
upgrade to Parcel v2, the build tool used before Vite, turned those into ES modules, and the Search
page in a Selection Session stopped working. The fix added `oEQRender` for Search and My
resources. Vite also produces ES modules, so all of this still applies.

### Adding a page

To show another New UI page in a Selection Session:

1. Add `public/<Name>Page.html`, copying an existing one - a `<div>` with the page's id containing
   the `oEQRender` call.
2. In `index.tsx`, add the id to `EntryPage`, and add the function to both `Window.oEQRender` and
   `window["oEQRender"]`.
3. In `App.tsx`, add a case for the id that shows the page inside `NewPage`.
4. Add a method to `RenderNewSearchPage` for the new file, and call it from the old page.

## Passing extra data from the old page

Sometimes the old page knows something about the Selection Session that the New UI page has no other
way of finding out. The old page can send it along as a small piece of JavaScript that sets a global
variable, which the New UI page then reads.

For example, an LMS can limit a Selection Session to certain collections, and the search page must
then search only those:

1. [RootSearchSection](../../Source/Plugins/Core/com.equella.core/src/com/tle/web/searching/section/RootSearchSection.java)
   builds the statement `var configuredCollections = [...]` and passes it to
   `RenderNewSearchPage.renderNewSearchPage`.
2. The server sends the statement back with the page's HTML, as a separate script.
3. In the browser,
   [LegacyContentRenderer](../../react-front-end/tsrc/legacycontent/LegacyContentRenderer.tsx) runs
   that script once the HTML is shown, which creates the variable.
4. [SearchModule](../../react-front-end/tsrc/modules/SearchModule.ts) declares the variable with
   `declare const configuredCollections`, so that TypeScript knows about it, and checks
   `typeof configuredCollections !== "undefined"` before using it, because the variable exists only
   in this one situation.

At the moment only the search pages send extra data. Another page can do the same with a few small
changes. For example, to send a hypothetical `myVariable` to My resources:

1. In `RenderNewSearchPage`, let the page's method take the script and pass it on.
   `buildSection`, which every method uses, already knows what to do with it:

   ```scala
   def renderNewMyResourcesPage(
       context: RenderEventContext,
       extraJs: JSStatements
   ): SimpleSectionResult =
     buildSection(context, "MyResourcesPage.html", Option(extraJs))
   ```

2. In the old page, `RootMyResourcesSection`, build the statement and pass it in, the same way
   `RootSearchSection` does:

   ```java
   RenderNewSearchPage.renderNewMyResourcesPage(
       context, new DeclarationStatement(new ScriptVariable("myVariable"), value));
   ```

3. In the New UI code, declare the variable and check that it exists before using it. It is only
   set when the page is shown inside a Selection Session, so it is missing everywhere else:

   ```typescript
   declare const myVariable: string | undefined;

   if (typeof myVariable !== "undefined") {
     // Use myVariable.
   }
   ```

## What `NewPage` is for

In the Main UI, every page sits inside [IndexPage](../../react-front-end/tsrc/mainui/IndexPage.tsx),
which gives it three things:

- **The theme** - colours, fonts and so on for the Material UI components.
- **A router** - React Router, which pages use to read the address, move to another page, and
  remember their search options when the user goes Back.
- **The template** - the app bar, menu and page title.

A page started from a `public/` file is not inside `IndexPage`, so it gets none of these. `NewPage`
gives it the first two. It does not need the template, because the old page already provides the
surrounding layout, so these pages are passed an `updateTemplate` that does nothing.

The router `NewPage` provides is a minimal one: it shows whatever page it is given, whatever the
address. Since the upgrade to React Router 8 it has to be the kind created with
`createBrowserRouter`, and it is created only once per page load. The comments in `App.tsx` explain why
it must not be created again each time React re-renders.

## Deprecated: the settings page entry

`entrypoint/Settings.html` and `Settings.ts` are left over from the Old UI, where the settings page
was shown by
[SettingsSection](../../Source/Plugins/Core/com.equella.core/scalasrc/com/tle/web/settings/section/SettingsSection.scala).
Once the New UI is the only UI (OEQ-3032), that page is no longer used, so these files, their entry in
`vite.config.mts`, the `settingsPage` case in `App.tsx` and `SettingsPage`'s `useFullPageLinks` option
can all be removed.
