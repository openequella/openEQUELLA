# Unexpected error handling

Handling of unexpected errors such as network problems & server errors can be painful, so the New UI
has two places which will display them for you. Prefer one of these over rendering an error yourself.

**App wide, as a Snackbar.** `appErrorHandler` on the
[AppContext](../../react-front-end/tsrc/mainui/App.tsx) takes an `Error` or a string and surfaces it
without disturbing the page. Reach it with `useContext(AppContext)`. This is what most components
want.

**Full page.** For an error which makes the page meaningless - a failed initial load, or a lack of
privileges - [IndexPage](../../react-front-end/tsrc/mainui/IndexPage.tsx) holds a `fullPageError`
state and renders [ErrorPage](../../react-front-end/tsrc/mainui/ErrorPage.tsx) in place of the
route's component.

Both consume an `ErrorResponse`, which is defined along with its constructors in
[api/errors.ts](../../react-front-end/tsrc/api/errors.ts):

- `fromAxiosError` and `fromAxiosResponse` - build one from an Axios failure.
- `generateFromError` - build one from a plain `Error`.
- `generateNewErrorID` - when raising an error of your own.

If you reach the server through the typed REST client rather than Axios directly, note that it has
its own error model which you will hit first - `ApiError` and `isApiError` in
[oeq-ts-rest-api/src/Errors.ts](../../oeq-ts-rest-api/src/Errors.ts).

On the server side, exceptions thrown from REST API's are converted into `ErrorResponse` JSON objects
and HTTP status codes by the
[RestEasyExceptionMapper](../../Source/Plugins/Core/com.equella.core/src/com/tle/web/remoting/resteasy/RestEasyExceptionMapper.java)

Bear in mind that this is only for **unexpected errors**, if the error is something that would be reasonable for
a user to generate, it should be handled by displaying error text next to the location of the field which caused the
error.

In the context of REST server / JS client this means the server should return a 400 Bad Request with some JSON
which contains error codes/ids for relevant fields. For example you might return a JSON response for an invalid image upload
such as:

```json
{
  "logo": "invalidformat"
}
```

# Notifications

Some user actions require confirmation and/or acknowledgement. The [material design guidelines](https://m2.material.io/design/communication/confirmation-acknowledgement.html)
provides great docs for deciding which UI component is appropriate for each situation.

These link to **Material Design 2**, not the newer M3, because M2 is what MUI implements - the
version of `@mui/material` in `react-front-end` points at the M2 spec throughout. Anything M3
introduces is not available to us. Worth revisiting if MUI moves to M3.

One of the prescribed components is the [SnackBar](https://m2.material.io/design/components/snackbars.html),
which can display a small notification message which will automatically disappear after a set amount of time.
There is a small wrapper component in openEQUELLA called [MessageInfo](../../react-front-end/tsrc/components/MessageInfo.tsx)
which decorates the standard `SnackBar` with an Icon and colours based on the variant chosen: `success`, `warning`, `error`, `info`.
