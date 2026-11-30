import { RenderMode, ServerRoute } from '@angular/ssr';

/**
 * H-03 (NFR-02 mobile LCP): only the public entry pages are prerendered at build time; they need no
 * user data. Every other route renders in the browser from the empty shell (`index.csr.html`).
 */
export const serverRoutes: ServerRoute[] = [
  { path: '', renderMode: RenderMode.Prerender },
  { path: 'login', renderMode: RenderMode.Prerender },
  { path: 'register', renderMode: RenderMode.Prerender },
  { path: '**', renderMode: RenderMode.Client },
];
