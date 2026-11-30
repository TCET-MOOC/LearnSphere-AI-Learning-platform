#!/usr/bin/env node
// H-03 (NFR-02, mobile LCP): the public entry pages are prerendered at build time so their content
// paints before Angular runs. Checks the production build (run `npm run build` first):
//   - `/`, `/login`, `/register` exist as static HTML with rendered content inside <app-root>
//     and hydration enabled (so the client adopts the DOM instead of re-creating it);
//   - `index.csr.html` (the empty client shell) exists, and every SPA fallback uses it, so
//     deep links to client-rendered routes never flash the prerendered landing page.
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('..', import.meta.url)));
const dist = resolve(root, 'dist/learnsphere/browser');
const problems = [];

const PAGES = {
  '/': 'index.html',
  '/login': 'login/index.html',
  '/register': 'register/index.html',
};

for (const [route, file] of Object.entries(PAGES)) {
  const path = resolve(dist, file);
  if (!existsSync(path)) {
    problems.push(`${route}: no prerendered ${file}`);
    continue;
  }
  const html = readFileSync(path, 'utf8');
  const appRoot = html.match(/<app-root[^>]*>([\s\S]*)<\/app-root>/);
  const text = appRoot ? appRoot[1].replace(/<[^>]+>/g, ' ').replace(/\s+/g, ' ').trim() : '';
  if (text.length < 40) problems.push(`${route}: <app-root> has no rendered content`);
  if (!/ngh=|ng-server-context/.test(html)) problems.push(`${route}: not server-rendered (no hydration markers)`);
}

const shell = resolve(dist, 'index.csr.html');
if (!existsSync(shell)) {
  problems.push('index.csr.html (client shell for SPA fallback) is missing');
} else if (!/<app-root>\s*<\/app-root>/.test(readFileSync(shell, 'utf8'))) {
  problems.push('index.csr.html is not an empty client shell');
}

const nginx = readFileSync(resolve(root, 'nginx.conf'), 'utf8');
if (!/try_files \$uri \$uri\/index\.html \/index\.csr\.html;/.test(nginx)) {
  problems.push('nginx.conf: SPA fallback must be `try_files $uri $uri/index.html /index.csr.html;`');
}
const serveDist = readFileSync(resolve(root, 'scripts/serve-dist.mjs'), 'utf8');
if (!serveDist.includes("'index.csr.html'")) problems.push('scripts/serve-dist.mjs: SPA fallback must be index.csr.html');

if (problems.length) {
  console.error('Prerender check failed:\n  - ' + problems.join('\n  - '));
  process.exit(1);
}
console.log(`Prerender check passed: ${Object.keys(PAGES).join(', ')} prerendered; client shell fallback in place.`);
