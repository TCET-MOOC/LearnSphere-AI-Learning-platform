#!/usr/bin/env node
// H-03: serves the production build (dist/learnsphere/browser) with SPA fallback for Lighthouse CI.
// Hashed assets get `public, max-age=31536000, immutable` and the shell `no-cache`, as in production
// (W7-13). Usage: node scripts/serve-dist.mjs [port]   (default 4300)
import { createServer } from 'node:http';
import { readFile, stat } from 'node:fs/promises';
import { extname, join, normalize, resolve } from 'node:path';
import { fileURLToPath } from 'node:url';

const root = resolve(fileURLToPath(new URL('..', import.meta.url)), 'dist/learnsphere/browser');
const port = Number(process.argv[2] || 4300);
const types = {
  '.html': 'text/html; charset=utf-8', '.js': 'text/javascript', '.css': 'text/css', '.json': 'application/json',
  '.svg': 'image/svg+xml', '.png': 'image/png', '.jpg': 'image/jpeg', '.webp': 'image/webp', '.ico': 'image/x-icon',
  '.woff2': 'font/woff2', '.txt': 'text/plain; charset=utf-8', '.webmanifest': 'application/manifest+json',
};

async function file(path) {
  try {
    const info = await stat(path);
    return info.isFile() ? path : null;
  } catch {
    return null;
  }
}

createServer(async (req, res) => {
  const urlPath = decodeURIComponent(new URL(req.url, 'http://x').pathname);
  const candidate = normalize(join(root, urlPath));
  // Prerendered routes are `<route>/index.html`; every other route gets the client shell (H-03).
  const target = (candidate.startsWith(root) && ((await file(candidate)) || (await file(join(candidate, 'index.html')))))
    || join(root, 'index.csr.html');
  const isShell = target.endsWith('.html');
  res.writeHead(200, {
    'Content-Type': types[extname(target)] || 'application/octet-stream',
    'Cache-Control': isShell ? 'no-cache' : 'public, max-age=31536000, immutable',
  });
  res.end(await readFile(target));
}).listen(port, () => console.log(`serve-dist listening on http://localhost:${port}`));
