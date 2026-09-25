# The Main UI

When the new UI is turned on, openEQUELLA runs in a Single Page App (SPA) style with the initial HTML markup being supplied by [react.ftl](../../Source/Plugins/Core/com.equella.core/resources/view/layouts/outer/react.ftl).

The entrypoint for the SPA is located at [mainui/index.tsx](../../react-front-end/tsrc/mainui/index.tsx).

Routing uses [react-router](https://v5.reactrouter.com/) (still v5), with the
pages declared in [mainui/routes.tsx](../../react-front-end/tsrc/mainui/routes.tsx) and rendered by
[mainui/IndexPage.tsx](../../react-front-end/tsrc/mainui/IndexPage.tsx).

New UI pages live under `/page/...`. A path which matches no route is **not** a 404 - it falls
through to [LegacyContent](../../react-front-end/tsrc/legacycontent/LegacyContent.tsx), which renders
the legacy Sections page for that path inside the SPA shell.

## Template

The new SPA uses a root level template component which supports the following:

- Responsive menu
- App bar with title and user links menu
- Optional extra markup in title (search bar)
- Additional area for tabs
- Error notifications

In order to maintain a smooth navigation experience, individual pages no longer render their own top level `<Template>` components as this would cause a
whole page DOM refresh which is usually visible to the user.

Instead, pages update the properties of the `<Template>` through an `updateTemplate` callback passed
into their root component, normally from a `React.useEffect()`. `IndexPage` owns the template state
and diffs each update, so an update which changes nothing does not re-render.

`templateDefaults(title)` in [mainui/Template.tsx](../../react-front-end/tsrc/mainui/Template.tsx)
returns an update function which resets the template to sensible defaults with the given title -
that is what most pages want. See the same file for the full set of available properties.

## Adding a page

A page is a function component. Most only need the template callback, so they take
`TemplateUpdateProps` and destructure it - [SearchPage](../../react-front-end/tsrc/search/SearchPage.tsx)
is the page to copy:

```typescript
export const SearchPage = ({ updateTemplate }: TemplateUpdateProps) => {
```

The full set of properties a routed page is given is `BaseOEQRouteComponentProps` in
[routes.tsx](../../react-front-end/tsrc/mainui/routes.tsx):

- `updateTemplate` - as above.
- `redirect` - navigate to another location.
- `setPreventNavigation` - block navigation away from unsaved work.
- `isReloadNeeded` - true when the New UI is being displayed but is not actually enabled.

`IndexPage` also spreads react-router's own `RouteComponentProps` into what it passes down, so
`match`, `location` and `history` are available at runtime if a page declares them.

Two things that are **not** props, and are reached with `useContext(AppContext)` instead - see
[App.tsx](../../react-front-end/tsrc/mainui/App.tsx):

- `refreshUser` - re-fetch the current user.
- `appErrorHandler` - report an error. See [Unexpected error handling](clienterrors.md).

### Declaring the route

Routes are code-split, so first add a lazy import:

```typescript
const HelloWorldPage = React.lazy(() => import("../helloworld/HelloWorldPage"));
```

Then add the page in **two** places in `routes.tsx` - a key on the `Routes` interface, and the
matching entry in the `routes` object. The interface is what makes `routes` type-checked; miss it and
the build fails:

```typescript
interface Routes {
  // ...
  HelloWorld: OEQRouteNewUI;
}

export const routes: Routes = {
  // ...
  HelloWorld: {
    path: "/page/helloworld",
    component: HelloWorldPage,
  },
};
```

`OEQRouteNewUI` has only three members - `path`, `component` and an optional `permissionChecks`.
There is no `exact` or `render` field. A route which is only a destination to link to, rather than a
New UI page, is declared with `to` instead (see `OEQRouteTo` and the legacy entries such as
`ViewItem`).

### Restricting access

`permissionChecks` is a list of checks run by
[ProtectedPage](../../react-front-end/tsrc/mainui/ProtectedPage.tsx) before the component renders.
With none, the route simply requires authentication. To make a page public, supply a check which
always resolves `true`. Existing checks such as `isEditSystemSettingsGranted` are good models:

```typescript
ContentIndexSettings: {
  path: "/page/contentindexsettings",
  component: ContentIndexSettings,
  permissionChecks: [isEditSystemSettingsGranted("searching")],
},
```

### Linking to it

Where a route takes parameters, it also carries a `to` function which builds the path, so callers
never assemble URLs by hand. `EditLti13Platform` is a good example - its `to` base64-encodes the
platform id before interpolating it.

Please see [react-router](https://v5.reactrouter.com/)
for examples of route specific functionality (e.g. linking to other pages and extracting parameters
from urls).
