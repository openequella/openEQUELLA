# Legacy jQuery assets

The jQuery libraries used by the Legacy UI. The core SBT resource generator (`build.sbt`, "Pull in
the jQuery libraries") runs `npm ci` and `npm run build` here, then copies everything into the
plugin's managed web resources under `web/vendor/`.

Libraries come from two places:

- **npm packages** (`package.json` dependencies) - jQuery, jQuery UI, Select2, ScrollTo and
  Mousewheel. SBT copies the selected directories from `node_modules` unchanged, so each is
  served as `web/vendor/<package>/<the package's own layout>`.
- **Vendored plugins** (`vendor/<plugin>/`) - third-party plugins with no maintained npm release,
  several of them locally modified, plus the custom Bootstrap 2 subset. They are kept as source
  with their images, fonts and licence notices, and served as `web/vendor/<plugin>/`.

`npm run build` runs `build.js`, which minifies the files listed in its `entryPoints` with
esbuild. The list matches the Java wrappers that opt into
minification using `IncludeFile.hasMin()` or `CssInclude.hasMin()`:

- **JavaScript (8 files):** FancyBox, Stars, Stylish Select, Hint, Timer, Tablesorter, idTabs
  and Bootstrap's main script.
- **CSS (3 files):** FancyBox, Stylish Select and Bootstrap.

The `.min.js` and `.min.css` twins are generated into `target/vendor/` with the same relative
paths. All original vendor files are still copied, including those without minified twins.
Full minification (whitespace, identifiers and syntax) is enabled, and JavaScript output
targets ES5.

To add a vendored plugin, put it in its own `vendor/<plugin>/` directory. It is copied
automatically. In its Java wrapper, include it with
`new VendoredPluginInclude("<plugin>/<file>.js", ...)` and its stylesheets with
`VendoredPluginInclude.css("<plugin>/<file>.css")`. Paths are relative to `vendor/`, and jQuery
core is added as a dependency automatically. If its wrapper uses `.hasMin()`,
also add the corresponding source file to `entryPoints` in `build.js`.
