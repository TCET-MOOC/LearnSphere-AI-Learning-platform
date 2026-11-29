# LearnSphere frontend

Angular 21.2 single-page app for students, teachers and admins. It talks to the backend on
`:8080` (REST + STOMP at `/ws-native`) and to the payments service on `:8081`. The endpoints
are set in `src/environments/environment*.ts`. Node `^22.12.0 || ^24.0.0`.

## Run

```bash
npm ci        # first time
npm start     # http://localhost:4200 (start the backend and payments service first; see the root CLAUDE.md)
npm run build # production build into dist/
```

## Tests and checks

| Command | What it runs |
|---|---|
| `npm test` | Unit and component specs (Vitest via `ng test`), single run |
| `npm run e2e` | Playwright smoke, accessibility, mobile and journey suites (chromium, stubbed API) |
| `npm run e2e:visual` | Visual baselines at 360/768/1280 px, light and dark. Update baselines with `e2e:visual:update`, and only after the visual diff is approved |
| `npm run lint:copy` | Copy ratchet: user-facing text must come from `src/app/core/content/*.ts` |
| `npm run lint:styles` | Style ratchet: hex colours and radii counts may only fall (use design tokens) |
| `npm run lint:a11y` | Static accessibility lint |
| `npm run check:bundle-budget` | Initial bundle budget |
| `npm run check:prod-urls` / `check:static-cache` / `check:toolchain` | Production URL, static cache header and toolchain guards |

## Where things go

- `src/app/core/`: services, models, guards, interceptors and `content/` (all copy).
- `src/app/features/<role>/`: lazy route groups for `student`, `teacher`, `admin` and `public`.
- `src/app/shared/`: the shells and shared components. Reuse them; don't restyle them (NFR-01).
- `src/styles/_variables.scss`: design tokens.
- `e2e/`: Playwright specs. `e2e/visual/__screenshots__/` holds the approved baselines.

Project rules (test-first, design preservation, copy and caching rules) are in the root
`CLAUDE.md`. Status and next steps are in `TRACKER.md`.
