import { build } from 'esbuild';
import { sassPlugin } from 'esbuild-sass-plugin';
import { NodePackageImporter } from 'sass';

await build({
  entryPoints: ['src/template/style.scss'],
  outfile: 'build/style.css',
  bundle: true,
  sourcemap: true,
  minify: true,
  loader: { '.woff': 'file', '.woff2': 'file', '.ttf': 'file' },
  assetNames: 'fonts/[name]-[hash]',
  plugins: [sassPlugin({
    importers: [new NodePackageImporter()],
  })],
});
