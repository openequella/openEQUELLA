import * as esbuild from "esbuild";
import { rmSync } from "fs";

// Clean the target directory
try {
  rmSync('target', { recursive: true, force: true });
} catch (err) {
  console.error(err);
}

const entryPoints = [
  'vendor/fancybox/jquery.fancybox.js',
  'vendor/fancybox/jquery.fancybox.css',
  'vendor/stylish-select/jquery.stylish-select.js',
  'vendor/stylish-select/jquery.stylish-select.css',
  'vendor/bootstrap/js/bootstrap.js',
  'vendor/bootstrap/css/bootstrap.css',
  'vendor/stars/jquery.stars.js',
  'vendor/hint/jquery.hint.js',
  'vendor/timer/jquery.timer.js',
  'vendor/tablesorter/jquery.tablesorter.js',
  'vendor/idtabs/jquery.idTabs.js',
];

// Run the esbuild compilation
esbuild.build({
  entryPoints: entryPoints,
  outbase: 'vendor',
  outdir: 'target/vendor',
  outExtension: {
    '.js': '.min.js',
    '.css': '.min.css',
  },
  minify: true,
  target: 'es5',
})
  .then(() => console.log('Build complete! Files minified successfully.'))
  .catch(() => process.exit(1));
