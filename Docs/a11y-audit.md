# Accessibility audit — WCAG 2.1 AA (H-04)

Story: `waves.md` H-04 — accessibility audit at AA, keyboard-only flows, screen-reader spot checks. Exit: no serious/critical axe findings; this checklist signed. Rules: `spec §7` (keyboard reachable, visible focus, contrast AA, 360/768/1280 px); `PLAN §7` Accessibility (labels, focus visible, modals trap focus, keyboard path for player/quiz/checkout); `NFR-01` (no restyle); recorded exception TRACKER §4 2026-11-14 (light `--text-muted` #94a3b8).

Date of the automated run: 2026-12-03. Frontend: `learnSphere/frontend/learnsphere`.

## 1. Automated gates

| Check | Scope | Result | Command |
|---|---|---|---|
| axe-core, tags `wcag2a/2aa/21a/21aa` | every screen route: 46 screen contracts + 7 state contracts (in-player quiz, live room states, settings, public course) + 9 routes no contract opened (`e2e/a11y/extra-screens.ts`) × 360/768/1280 px × light/dark | 0 violations (except the recorded light `--text-muted` exception) | `npx playwright test e2e/a11y/axe.spec.ts --project=chromium` |
| Page titles (2.4.2) | every screen route has its own title; the browser shows "<screen> — LearnSphere AI" | pass | `npx ng test --include src/app/app.routes.spec.ts`, `src/app/core/a11y/page-title.strategy.spec.ts`; `e2e/a11y/page-titles.spec.ts` |
| Template lint | 94 templates: click-only non-interactive elements, `<a (click)>` without href, `<img>` without alt, unannounced form banners (4.1.3), icon-only buttons without a name (4.1.2) | pass | `npm run lint:a11y` |
| Keyboard flows | player playlist, quiz begin/answer/next/back, checkout → gateway, certificate modal focus trap + Escape return, sign-in form, sidebar navigation | pass | `npx playwright test e2e/a11y/keyboard.spec.ts --project=chromium` |
| Focus visible (2.4.7) | first 40 Tab stops on SCR-01/02/03/10/12/13/17/30/32/50/51 show an outline or the focus ring | pass | same spec |
| Lighthouse accessibility | `/`, `/login`, `/register`, mobile + desktop | ≥ 0.95 (H-03) | `npm run lighthouse` |

## 2. Findings and fixes (H-04)

Before H-04 the axe gate covered only the 46 captured screen contracts. Widening it to every route found 33 failing runs on 7 screens; the keyboard spec found one more.

| # | WCAG | Finding | Fix | Code |
|---|---|---|---|---|
| 1 | 2.4.2 | Every route kept index.html's one `<title>` | `PageTitleStrategy` + a title on every route; copy in `page-titles.content.ts` | `src/app/core/a11y/page-title.strategy.ts`, `*.routes.ts` |
| 2 | 4.1.3 | Sign-in/register/reset/college-verification errors appeared silently | `role="alert"` / `role="status"` on the banners; lint rule 4 | auth templates; `scripts/a11y-lint.mjs` |
| 3 | 4.1.2 | Icon-only buttons announced as "button": live-room and teacher chat send, course rating stars, quiz delete | `aria-label` from `A11yCopy`; stars also `aria-pressed`; lint rule 5 | `live-room`, `teacher/messages`, `course-detail`, `quiz-builder` |
| 4 | 2.1.1 | Scrollable chat thread not reachable by keyboard | `role="log"`, `tabindex="0"`, `aria-label` (student, teacher, admin messages) | `*/messages/messages.component.html` |
| 5 | 1.4.3 | Teacher discussion titles inline `#1a1830` on dark surfaces (1.02:1) | `var(--text-primary)` | `teacher/discussion/discussion.component.html` |
| 6 | 1.4.3 | 404 page fixed light colours on the dark background (2.85:1, 3.69:1) | theme tokens `--brand-text`, `--text-secondary`, `--text-primary` | `not-found.component.ts` |
| 7 | 1.4.3 | Live room (always dark): message time 2.6:1, ended/scheduled badge 4.0:1, live badge 3.8:1, return/send buttons 4.5:1 | `#94a3b8`, `#cbd5e1`, `#dc2626`, `#5850ec` (dark `--brand-primary`, W7-08) | `live-room.component.scss` |
| 8 | 1.4.3 | Teacher/admin chat time on the brand bubble (3.6:1 dark) | 90 % white, as student messages | `teacher|admin/messages/messages.component.scss` |
| 9 | — (test) | The axe exception keyed on the requested theme; public routes always render light (W1-13), so the certificate result page "dark" run was the approved light pixels | exception follows the rendered `data-theme`; a page rendered dark still fails on every finding | `e2e/a11y/axe.spec.ts` |

Visual baselines: `e2e:visual` 337/337 after the fixes (no baseline updated).

## 3. Known, not fixed (low)

- Light `--text-muted` #94a3b8 is 2.6:1 on white — recorded exception (TRACKER §4, 2026-11-14), revisited in H-11.
- Submit buttons are `[disabled]` while a form is invalid (login, register, …): a disabled button is skipped by Tab and gives no reason. The field hints carry the rules, so this is not an AA failure; changing it alters the visual baseline (NFR-01).
- No visible "skip to content" link; bypass (2.4.1) is met by the `<main>`/`<nav>` landmarks in the shells (`app.html`, sidebars), which screen readers jump to.

## 4. Manual screen-reader spot checks (to sign)

Run on the demo stack (`scripts/reset-demo.sh`) with NVDA + Chrome on Windows (or VoiceOver + Safari on macOS). Record pass/fail and notes.

| # | Flow | What to hear | Result | Notes |
|---|---|---|---|---|
| 1 | Open `/login` | "Sign in — LearnSphere AI", heading "Welcome back", labelled email/password fields | | |
| 2 | Submit a wrong password | the error message is read without moving focus | | |
| 3 | Sign in as student, use the sidebar with Tab | each link's name; the new page title on arrival | | |
| 4 | Player: play/pause, change lecture from the playlist | control names; lecture title announced | | |
| 5 | Quiz: begin, answer by arrow keys, next, submit | question text, option names, selected state, result | | |
| 6 | Course detail: rate the course | "Rate 4 out of 5, toggle button, pressed" | | |
| 7 | Certificate preview dialog | dialog name; focus stays inside; Escape returns to the button | | |
| 8 | Messages: read a conversation, send a reply | thread is a named log; "Send message" button | | |
| 9 | Checkout (paid course) | price and buy button named; gateway opens | | |
| 10 | Teacher: course editor, add a lecture | form labels; status messages read | | |
| 11 | Admin: users table, change a status | column headers read with cells; confirmation read | | |
| 12 | Zoom to 200 % and 400 % (1.4.4 / 1.4.10) on dashboard and player | no lost content or horizontal scroll at 320 CSS px | | |

## 5. Sign-off

| Role | Name | Date | Decision |
|---|---|---|---|
| Accessibility reviewer | | | |
| Product owner | | | |
