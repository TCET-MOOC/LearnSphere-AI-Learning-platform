# LearnSphere AI — Build tracker

**Read this first when you pick the project up.** It says where we are, what's next, and what changed from the plan.
**Update it at the end of every working session**: tick items, add to the next-up list, and record any deviation from `Docs/PLAN.md`.

| | |
|---|---|
| Last updated | 2026-12-03 (H-06) |
| Current phase | **Hardening.** Phase 0 and Waves 1–8 are complete and tagged (`wave-0-done`…`wave-8-done`); the v1.0.0 release candidate is described in `Docs/release-notes.md`. H-01…H-06 done. |
| Next milestone | **Hardening** H-01…H-11 (release approval at the Hardening exit). |
| Plan | [`Docs/PLAN.md`](Docs/PLAN.md) · **Backlog: [`Docs/plan/waves.md`](Docs/plan/waves.md)** · API: [`Docs/plan/api-catalogue.md`](Docs/plan/api-catalogue.md) · Data: [`Docs/plan/schema-usage.md`](Docs/plan/schema-usage.md) |
| Audit | [`audit.md`](audit.md) (2026-10-24) — 5 P0 findings and the P1/P2 remediation overlay `AUD-01…AUD-16` |
| Repo | `https://github.com/TCET-MOOC/LearnSphere-AI-Learning-Platform.git` |

---

## 1. How to run it

Prerequisites: Java 17, Node 22, npm 10.9+, Docker (Testcontainers and CI), PostgreSQL 16+ for a bare-metal run, Git. The canonical builds are `learnsphere-backend/` and `learnsphere-payments-service/`; the root Maven duplicate was removed in P0-07.

```bash
# backend (port 8080) — needs PostgreSQL database MOOC
cd learnsphere-backend && ./mvnw spring-boot:run

# payments microservice (port 8081) — needs PostgreSQL database learnsphere_payments
cd learnsphere-payments-service && ./mvnw spring-boot:run

# frontend (port 4200)
cd learnSphere/frontend/learnsphere && npm ci && npm start

# hermetic fast tests (backend needs Docker for its Testcontainers PostgreSQL)
cd learnsphere-backend && ./mvnw test
cd learnSphere/frontend/learnsphere && npm test

# Playwright smoke (starts the Angular dev server)
cd learnSphere/frontend/learnsphere && npx playwright install chromium && npm run e2e

# build
cd learnsphere-backend && ./mvnw package
cd learnSphere/frontend/learnsphere && npm run build
```

| What | Where |
|---|---|
| Main API | `http://localhost:8080` |
| Payments microservice | `http://localhost:8081` |
| Angular app | `http://localhost:4200` |
| PostgreSQL | `localhost:5432` (`MOOC`, `learnsphere_payments`) |
| Seed users (`demo`/`test` only) | `admin@` / `teacher@` / `student@` / `external@` / `pending@learnsphere.com` — password from `SEED_PASSWORD`; never a literal (G-F10) |

---

## 2. Progress

Legend: `[x]` done · `[~]` partial · `[ ]` not started. Every ID below mirrors `Docs/plan/waves.md` exactly. A behaviour-changing story is not ticked until its first failing test, red/green evidence and integration test are recorded; docs/config stories use a verification checklist. Evidence blocks live in [`Docs/tracker-history.md`](Docs/tracker-history.md) under each wave (moved there 2026-11-30); this file keeps the checklist.

### Phase 0 — Foundations
- [x] P0-01 Freeze the source pack and docs tree
- [x] P0-02 Replace the stale tests with a real harness + test-first evidence format
- [x] P0-03 GitHub Actions CI
- [x] P0-04 Flyway baseline + `ddl-auto=validate`
- [x] P0-05 Docker Compose local stack
- [x] P0-06 Actuator health + structured logs
- [x] P0-07 Config hygiene (root duplicate build, env vars, profiles)
- [x] P0-08 Seed profile separation + reset script
- [x] P0-09 API conventions (problem+json, pagination, OpenAPI)

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#phase-0--foundations).

### Wave 1 — Identity, session and authorization
- [x] W1-01 Freeze role vocabulary and seed roles
- [x] W1-02 Registration hardening (STUDENT only, teacher application)
- [x] W1-03 Account lifecycle ACTIVE/FLAGGED/BLACKLISTED
- [x] W1-04 JWT claims and lifetime
- [x] W1-05 Refresh tokens, rotation, logout revocation
- [x] W1-06 Client session: memory-only access token
- [x] W1-07 Unique user-role + admin-only assignment (closed with W1-11)
- [x] W1-08 One ownership layer across controllers
- [x] W1-09 WebSocket handshake + SUBSCRIBE authorization
- [x] W1-10 Auth/IDOR regression suite (legacy user API, localStorage, refresh replay)
- [x] W1-11 Lock down legacy `/api/users/**` (AUD-14)
- [x] W1-12 Visual baseline harness + token inventory + stylelint ratchet (DS-01)
- [x] W1-13 Theme correctness: public routes light, no hardcoded surfaces (DS-02)
- [x] W1-14 Typography classes + heading semantics (DS-03)
- [x] W1-15 Landing truth, nav and dead links, no restyle (DS-04)
- [x] W1-16 Auth screens on tokens (DS-05)

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#wave-1--identity-session-and-authorization).

### Wave 2 — Curriculum and authoring
- [x] W2-01 Department FK + backfill
- [x] W2-02 Course state machine + isPublished projection
- [x] W2-03 Course archive/soft delete + restore
- [x] W2-04 Module/content ordering + delete renormalisation
- [x] W2-05 Lecture → CourseContent migration
- [x] W2-06 Assignment validation (create and update)
- [x] W2-07 Storage port + upload safety
- [x] W2-08 Notes/bookmarks rebind to CourseContent
- [x] W2-09 YouTube import into canonical content
- [x] W2-10 Curriculum contract suite
- [x] W2-11 Public catalogue/reference cache + ETag invalidation
- [x] W2-12 Canonical media source + secure local playback
- [x] W2-13 Opt-in YouTube channel publish (OAuth + idempotent upload)
- [x] W2-14 Token consolidation + lint ratchet to zero-new (DS-06)
- [x] W2-15 Icon unification: Lucide only (DS-07)
- [x] W2-16 Identity direction + proof page (DS-08)
- [x] W2-17 Public surfaces rebuild on the approved direction (DS-09)

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#wave-2--curriculum-and-authoring).

### Wave 3 — Enrolment, progress and credentials
- [x] W3-01 Enrolment unique, self-only, published check
- [x] W3-02 Roster/unenrol authorization
- [x] W3-03 Progress unique + upsert + BigDecimal
- [x] W3-04 90 % completion rule
- [x] W3-05 Content-based course completion
- [x] W3-06 Certificate eligibility + real grade
- [x] W3-07 Leaderboard materialisation
- [x] W3-08 Same-college entitlement
- [x] W3-09 Learning regression suite (course surfaces, resume, player auth)
- [x] W3-10 My Courses enrolled-only + Explore catalogue + resume (AUD-07)
- [x] W3-11 Canonical player route + server enrolment check (AUD-08)
- [x] W3-12 Course-surface polish (AUD-09)
- [x] W3-13 Hot-path query optimization + private no-store
- [x] W3-14 Student surfaces on the system (DS-10)
- [x] W3-15 Player workspace typography + density (DS-11)

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#wave-3--enrolment-progress-and-credentials).

### Wave 4 — Assessment integrity
- [x] W4-01 Hide correctAnswer in all student DTOs
- [x] W4-02 Retire legacy `/api/tests` surface
- [x] W4-03 Options in `Question.extra`
- [x] W4-04 One answer per question + upsert
- [x] W4-05 Grading correctness (TEXT manual)
- [x] W4-06 Attempt lifecycle + timeout job
- [x] W4-07 Schedule/duration/attempt-limit enforcement
- [x] W4-08 BigDecimal score/marks migration
- [x] W4-09 Attempt review + manual-grade audit
- [x] W4-10 Assessment integrity suite
- [x] W4-11 Player-attached quiz end-to-end + completion gate

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#wave-4--assessment-integrity).

### Wave 5 — Engagement and community
- [x] W5-01 Canonical thread/post + legacy migration
- [x] W5-02 Enrolment-gated community reads/writes
- [x] W5-03 Reply nesting + cross-thread validation
- [x] W5-04 Moderation on canonical posts
- [x] W5-05 Course-scoped announcements
- [x] W5-06 Notification event catalogue + outbox
- [x] W5-07 Live session enrolment gating
- [x] W5-08 Messaging pagination/authorization
- [x] W5-09 Feedback eligibility + average
- [x] W5-10 Live media provider + player integration

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#wave-5--engagement-and-community).

### Wave 5 Gate Verification (PASSED)
- [x] 1. One discussion model in UI and API (`discussion_thread`/`post`) — verified in W5-01, W5-02, W5-03, W5-04; legacy routes return 404.
- [x] 2. Only enrolled users read/write — verified across discussions, announcements, and live sessions; unenrolled requests receive 404 IDOR defense.
- [x] 3. Flagged post is actually hidden/masked — verified in W5-04 (`[Content removed by moderator]`).
- [x] 4. Teacher announcements notify only that course — verified in W5-05 & W5-06; outbox partitions events per recipient/course.
- [x] 5. Live session cannot start without a real source — verified in W5-10; starting without source returns 400.
- [x] 6. Enrolled student sees provider playback only while `LIVE` — verified in W5-10; descriptor returned only in LIVE state.
- [x] 7. Non-enrolled user cannot obtain a descriptor — verified in W5-10; returns 404 NOT_FOUND.
- [x] 8. Public rating cache invalidates on a feedback write — verified in W5-09; Caffeine cache invalidated immediately on submit/update/delete.
- [x] Regression test suite: Backend 90/90 passed (`BUILD SUCCESS`), Payments 10/10 passed (`BUILD SUCCESS`), Frontend 79/79 passed (`BUILD SUCCESS`).

### Wave 6 — Commerce, royalties and institutions
- [x] W6-01 Remove simulated checkout rail
- [x] W6-02 Payments service authentication
- [x] W6-03 Fail-closed verification + order idempotency
- [x] W6-04 Remove `/orders/simulate-success`
- [x] W6-05 Internal enrol: server price + idempotent ledger
- [x] W6-06 One ledger + reconciliation
- [x] W6-07 Remove royalty auto-reconcile
- [x] W6-08 70/30 policy object
- [x] W6-09 Payout threshold/schedule/lock/statement
- [x] W6-10 College verification + affiliation gate
- [x] W6-11 Same-college free entitlement
- [x] W6-12 Commerce/security suite (forgery, replay, history, receipt)
- [x] W6-13 Receipt PDF + modal (AUD-01)
- [x] W6-14 Payment history UI truth (AUD-02)

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#wave-6--commerce-royalties-and-institutions).

### Wave 7 — Client experience and performance
- [x] W7-01 Angular 21 baseline + docs correction
- [x] W7-02 Lazy-load role route groups
- [x] W7-03 API base URL injection
- [x] W7-04 Session UX: refresh/expiry/logout
- [x] W7-05 Remove dead `store/` scaffolding
- [x] W7-06 Route ↔ SCR matrix
- [x] W7-07 Copy extraction for changed screens
- [x] W7-08 Accessibility fixes
- [x] W7-09 Responsive verification at 360/768/1280
- [x] W7-10 Frontend unit + Playwright smoke (profiles, settings, receipt, resume) — profile/settings journeys move to W7-11/W7-12 (§4)
- [x] W7-11 Teacher/admin profiles real data + save (AUD-11/AUD-12)
- [x] W7-12 Profile/settings completeness + admin inspect (AUD-10/AUD-12/AUD-13)
- [x] W7-13 Frontend performance + visual-preservation guard
- [x] W7-14 Teacher/admin consoles on the system (DS-12)
- [x] W7-15 Motion restraint + copy pass (DS-13)
- [x] W7-16 Teacher assessments screen: grade TEXT answers (SCR-35) — added 2026-11-03

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#wave-7--client-experience-and-performance).

### Wave 8 — Intelligence, discovery and release
- [x] W8-01 AI quiz generation into `extra`
- [x] W8-02 Transcript summary + fallback
- [x] W8-03 Chatbot grounding/safety
- [x] W8-04 YouTube import hardening
- [x] W8-05 Catalogue search/filter/pagination
- [x] W8-06 Trending/recommendations
- [x] W8-07 Admin reports/exports
- [x] W8-08 Observability dashboards/alerts/runbooks
- [x] W8-10 Course overview fields + public course stats (M-16) — `spec §11`, A-29
- [x] W8-11 Public curriculum outline
- [x] W8-12 Public instructor profile API + teacher headline
- [x] W8-13 Preview playback exception (one preview item per `LIVE` course)
- [x] W8-14 Public course page (SCR-12 public state) + course editor overview fields
- [x] W8-17 Retire production fakes; enforce internal-key and JWT secrets — added 2026-11-30
- [x] W8-15 Instructor profile page (SCR-62) + headline on teacher profile
- [x] W8-16 Stored transcripts end to end (follow-up to W8-04) — added 2026-11-29
- [x] W8-18 Patched server runtime (Spring Boot 3.5.16) from the W8-09 scan — added 2026-11-30
- [x] W8-09 Release readiness (k6, dependency scan, backup/restore drill, release notes)

Evidence: [`Docs/tracker-history.md`](Docs/tracker-history.md#wave-8--intelligence-discovery-and-release).

### Hardening
- [x] H-01 Full regression + seed reset (clean clone green; demo seed now canonical and reproducible)
- [x] H-02 Security review/pen test (no critical/high open; fixes retested)
- [x] H-03 Performance + bundle budgets (k6 incl. media/live descriptors, query budgets, Lighthouse CI; public pages prerendered)
- [x] H-04 Accessibility AA audit (axe clean on every route 360/768/1280 × both themes; keyboard, focus-visible, page titles; screen-reader checklist on the accessibility tree — [`Docs/a11y-audit.md`](Docs/a11y-audit.md); live NVDA/VoiceOver listening carried to H-08)
- [x] H-05 Migration rehearsal + restore (V31 = `M-07` ledger integrity; rehearsal V30→V31 at production-like volume and rollback by restore — [`Docs/runbooks/migration-rehearsal.md`](Docs/runbooks/migration-rehearsal.md))
- [x] H-06 Backup/restore + incident runbook (drill passed on V31; one-page [`Docs/runbooks/on-call.md`](Docs/runbooks/on-call.md); token-compromise runbook; sessions revoked on reset/blacklist; reset token no longer returned outside demo/test)
- [ ] H-07 Docs truth pass
- [ ] H-08 UAT + sign-off
- [ ] H-09 Audit remediation verification (all `AUD-xx`)
- [ ] H-10 Cache safety + visual-preservation gate
- [ ] H-11 Design-system conformance gate (NFR-04)

### Audit remediation status (`audit.md` 2026-10-24)

An item is **Closed** once its owning wave gate has passed; **Fixed** means the owning stories are committed with test evidence but that wave's gate has not run yet. `AUD` IDs mirror `Docs/plan/waves.md`; story status is in the sections above.

| AUD | Priority | Finding | Owner | Status |
|---|---|---|---|---|
| AUD-01 | P1/P2 | Receipt PDF/modal glyphs, layout, identity/time, tax wording, print fidelity | W6-13 | Closed (W6-13; Wave 6 gate 2026-11-02) |
| AUD-02 | P1/P2 | Payment history fabrication/status/unit/timestamp defects | W6-06, W6-14 | Closed (W6-06, W6-14; Wave 6 gate 2026-11-02) |
| AUD-03 | P0 | Signature verification fails open | W6-03 | Closed (W6-03; Wave 6 gate 2026-11-02) |
| AUD-04 | P0 | Simulation/order lookup unauthenticated or replayable | W6-02, W6-04 | Closed (W6-02, W6-04; Wave 6 gate 2026-11-02) |
| AUD-05 | P0 | Internal enrol trusts amount and is non-idempotent | W6-05 | Closed (W6-05; Wave 6 gate 2026-11-02) |
| AUD-06 | P1/P2 | Two payment rails; simulated checkout reachable | W6-01 | Closed (W6-01; Wave 6 gate 2026-11-02) |
| AUD-07 | P1/P2 | My Courses/catalogue conflated; no resume surface | W3-10 | Closed (W3-10) |
| AUD-08 | P1/P2 | Player fallback/client-only enrolment/duplicate aliases | W3-11 | Closed (W3-11) |
| AUD-09 | P3 | Course UI currency/mojibake/duration/filter defects | W3-12 | Closed (W3-12) |
| AUD-10 | P2 | Student profile mojibake/error-toast gaps | W7-12 | Closed 2026-11-24 (W7-12; Wave 7 gate) |
| AUD-11 | P1 | Teacher profile static/fake save | W7-11 | Closed 2026-11-15 (W7-11) |
| AUD-12 | P1/P2 | Admin profile fake saves/metrics/inspect | W7-11, W7-12 | Closed 2026-11-24 (W7-11 profile; W7-12 Inspect roles/payments/audit + role assign; Wave 7 gate) |
| AUD-13 | P2 | Settings local-only; sign-out unimplemented | W7-12 | Closed 2026-11-24 (W7-12: real theme/password/sign-out, unsupported rows disabled; Wave 7 gate) |
| AUD-14 | P0 | Legacy `/api/users/**` over-exposed | W1-11 | Closed (W1-11) |
| AUD-15 | P1 | Tokens in `localStorage`; refresh/logout contract | W1-05, W1-06 | Closed (W1-05, W1-06; Wave 1 gate) |
| AUD-16 | P2 | Account status semantics inconsistent | W1-03 | Closed (W1-03; Wave 1 gate) |

### Design-system overlay status (`PLAN.md` §12, 2026-10-25)

Findings `F24` were measured on the running app (Chromium, 1489×1000 and 390×844, light and dark). `DS-01`…`DS-11` are closed at their wave gates (W1–W3); `DS-12` closed by W7-14 and `DS-13` by W7-15 (2026-11-24). `DS` IDs mirror `Docs/plan/waves.md`; story status is in the sections above.

**P0 blocker (resolved):** `DS-02`…`DS-05` fixed a landing page that was unreadable in the shipped default theme (`#f8fafc` on `#ffffff`, 1.03:1) plus the undefined section-heading classes; all four closed at the Wave 1 gate (2026-10-27).

| DS | Priority | Finding | Owner | Status |
|---|---|---|---|---|
| DS-01 | P0 | No visual baseline; no styling lint; token counts unmeasured | W1-12 | Closed (W1-12) |
| DS-02 | P0 | Default dark theme + hardcoded light sections → invisible landing text | W1-13 | Closed (W1-13) |
| DS-03 | P0 | `.h2/.sec-label/.sub/.divider` undefined; headings are `div`s at 16px/400 | W1-14 | Closed (W1-14) |
| DS-04 | P0 | Landing nav hidden, dead links, invented stats/courses/prices | W1-15 | Closed (W1-15) |
| DS-05 | P1 | Auth inputs dark-on-white; disabled-button contrast | W1-16 | Closed (W1-16) |
| DS-06 | P1 | Two palettes, 723 hex literals, 18 radii, 11 local `$brand-*` redefinitions | W2-14 | Closed (W2-14) |
| DS-07 | P2 | Two icon families (Lucide vs `mat-icon` + Material Icons font) | W2-15 | Closed (W2-15) |
| DS-08 | P1 | No identity decision; text-only hero, zero imagery | W2-16 | Closed (W2-16) |
| DS-09 | P1 | Public/auth surfaces not on the system | W2-17 | Closed (W2-17) |
| DS-10 | P1 | Student surfaces use four card styles, no token scale | W3-14 | Closed (W3-14) |
| DS-11 | P1 | Player workspace shares generic card chrome | W3-15 | Closed (W3-15) |
| DS-12 | P2 | Teacher/admin consoles drift from shared components | W7-14 | Done (2026-11-24): conform-and-keep-the-look by user decision; console zone at zero literals; tabular figures; one card radius |
| DS-13 | P2 | 117 `transition: all`, 52 hover lifts, `→` suffixes, unverifiable superlatives | W7-15 | Done (2026-11-24): `transition: all` zero app-wide; no lift on static cards; copy rules lint (no `→`, no claims, verb + object CTAs) |

**Release gate:** `H-11` (Hardening) runs the design-conformance checks and closes at the Hardening exit.

### Wave gate results

The Phase 0 gate passed on 2026-10-26 (`wave-0-done`). `AUD-14` (P0) is closed by `W1-11`; no later gate can pass until the owning wave's remaining `AUD-xx` items are closed and TDD evidence is recorded. The same rule applies to the design overlay: `DS-xx` items close at the owning wave gate, `DS-01` is closed by `W1-12`, and `DS-02`…`DS-05` are P0.

| Date | Wave | Suites run | Result | Notes |
|---|---|---|---|---|
| 2026-10-26 | Phase 0 | Local on `main` `2f3fbf0` (clean tree): backend `mvnw -B clean test` 32/32 + `target/openapi.json`; payments 10/10; frontend `npm ci`, `npm test` 7/7, `lint:styles`, `build`, `e2e` 2/2, `e2e:visual` 277 passed / 1 skipped. Compose: `POSTGRES_PORT=5434 docker compose --env-file .env.example up -d --build --wait` → db/backend/payments/frontend healthy; readiness 200 on both services; `/api/courses`, `/`, `/login` 200; demo login 200; `down -v` 0. GitHub Actions run `40344867992` (first hosted run): all 6 jobs green incl. `CI gate` and `Visual baseline` (windows-latest). | **PASS** | Exit criterion met: one-command stack + full suite green in CI on a clean checkout; demo personas sign in. Every P0 story was re-verified on its own commit during the split. Suite includes W1-11/W1-12 (already on `main`). Open: branch protection must require `CI gate` (admin); actions v4/`setup-java@v4` deprecation warnings (Node 20). |
| 2026-10-27 | Wave 1 | Backend `mvnw test` 120/120; payments 10/10; frontend `npm test` 7/7, `lint:styles`, `build` 0. Full security regression suite (W1-10) passed. Token storage moved to memory (W1-06); refresh rotation and replay detection verified (W1-05). Visual baseline preserved across light/dark and auth tokenization (W1-12…W1-16). Commit `38f5597`. | **PASS** | Wave 1 complete (W1-01…W1-16). Role vocabulary frozen, STUDENT-only registration, account status lifecycle (ACTIVE/FLAGGED/BLACKLISTED), 15m JWT, refresh tokens, ownership layer, WebSocket handshake auth, legacy user API locked down (AUD-14), visual regression harness + design tokens (DS-01…DS-05). |
| 2026-10-28 | Wave 2 | Backend `mvnw test` 232/232; payments 10/10; frontend `npm test` 13 files / 56 tests passed, `lint:styles`, `build` 0. Publishing lifecycle, course CRUD, module/content renumbering, storage migration, signed playback descriptor, and public cache boundary (W2-11) verified. Commit `a125912`. | **PASS** | Wave 2 complete (W2-01…W2-17). Strict 3-tier hierarchy, course edit/publish lifecycle, storage abstraction + signed descriptors (AUD-16), public read cache + invalidation (NFR-02/03), unified palette/radii (DS-06), Lucide icon unification (DS-07), "verified" identity direction (DS-08), public/auth rebuild on tokens (DS-09). |
| 2026-10-28 | Wave 3 | Backend `mvnw test` 310/310; payments 10/10; frontend `npm test` 16 files / 79 tests passed, `lint:styles`, `build` 0. Learning regression suite (W3-09) passed. Enrolment unique + same-college free access (W3-01/08), progress upsert + 90% completion rule (W3-03/04), course completion aggregation (W3-05), certificates (W3-06), leaderboard materialization (W3-07), My Courses enrolled-only + Explore separation (W3-10, AUD-07), canonical player route + enrolment check (W3-11, AUD-08), course polish (W3-12, AUD-09), hot-path optimization + private no-store (W3-13, NFR-02/03), student dashboard + catalog design system (W3-14, DS-10), player workspace typography + density (W3-15, DS-11). Commit `217230e`. | **PASS** | Wave 3 complete (W3-01…W3-15). Enrolment, progress, certificates, leaderboard, hot-path queries, and student/player workspace UX completely unified on design tokens with tabular numerals and quiet chrome. AUD-07…AUD-09 and DS-10, DS-11 closed. |
| 2026-11-01 | Wave 4 | Recorded late, on current `main` `c71097e` (which also carries Wave 6 and the post-W6 audit work): backend `./mvnw -B test` 546/546; payments `./mvnw -B test` 25/25; frontend `npm test` 28 files / 180 tests, `npm run lint:styles` passed, `ng build` ok (initial bundle 2.55 MB, known budget warning, W7-13); Playwright `--project=chromium` 184/184. Exit evidence: answers hidden before submit (`QuestionAnswerPrivacyTests`, W4-01); one answer per question with upsert (W4-04); deadline auto-abandon (`AttemptLifecycleAndTimeoutTests`, W4-06); TEXT ungraded until a teacher grades (W4-05, `AttemptReviewAndGradeAuditTests`); post-video quiz completes content only after 90 % watch plus a server-verified pass, retakes within the limit (`PlayerAttachedQuizCompletionGateTests`, `ScheduleAndAttemptLimitTests`, W4-11); the player does not finish the lecture itself (W4-11, post-W6 `bb04b19`); attempt/answer/quiz responses `private, no-store` (`AssessmentIntegritySuiteTests`). | **PASS** | Wave 4 complete (W4-01…W4-11), tag `wave-4-done`. Gate recorded after Wave 5/6 work (§4, 2026-11-01). Known gap outside the Exit line: no visible quiz countdown timer in the student UI (the server enforces the deadline) — audit item, still open. |
| 2026-11-01 | Wave 5 | Full-suite row (replaces the 2026-10-31 partial row, whose "Backend 90/90" was the community subset): on current `main` `c71097e` — backend `./mvnw -B test` 546/546; payments 25/25; frontend `npm test` 28 files / 180 tests, `lint:styles` passed, `ng build` ok (2.55 MB, known budget warning); Playwright chromium 184/184. Exit evidence: one discussion model (`CanonicalDiscussionThreadTests`, W5-01); only enrolled users read/write (`EnrolmentGatedCommunityTests`); a flagged post is hidden (`CanonicalPostModerationTests`); a teacher announcement notifies only that course (`CourseScopedAnnouncementsTests`, `NotificationCatalogueAndOutboxTests`); a live session cannot start without a real source (`LiveMediaProviderAndPlayerTests` scenario 4, 400); an enrolled student gets provider playback only while `LIVE` and a non-enrolled user gets no descriptor (`LiveMediaProviderAndPlayerTests` 6–8, `LiveSessionEnrolmentGatingTests`, post-W6 `eafa27f`); the public rating cache invalidates on a feedback write (`FeedbackEligibilityAndAverageTests`). | **PASS** | Wave 5 complete (W5-01…W5-10), tag `wave-5-done`. Gate recorded after Wave 6 work (§4). Known gap outside the Exit line: the teacher UI has no form to set a live source, so a class can only be started through the API today; with the fake live-room actions (AUD-10…13) this is owned by Wave 7. |
| 2026-11-02 | Wave 6 | On `main` `5023c9d` plus this commit (re-captured baselines, resume stub): backend `./mvnw -B test` 546/546; payments `./mvnw -B test` 25/25; frontend `npm test` 28 files / 180 tests, `npm run lint:styles` passed, `ng build` ok (initial 2.57 MB, known budget warning, W7-13); Playwright `--project=chromium` 238/238; `e2e:visual` 277 passed / 1 skipped (SCR-05/10/11 and SCR-56/57 at 768 px dark re-captured after fixes, see below) after re-capturing the 241 changed captures (46 screens) with the user's approval ("complete wave 6 gate", 2026-11-02, after the review page). Exit evidence: one checkout rail — `SimulatedCheckoutRetirementTests` 5/5, `OrderSimulationRetirementTests` 2/2; invalid signatures never enrol — `FailClosedVerificationAndIdempotencyTests.verifyPaymentInvalidSignatureFailsClosed`; replay cannot mint a second enrolment/payment/royalty — `InternalEnrollmentSecurityAndIdempotencyTests` 5/5, `CommerceSecuritySuiteTests.replay_idempotencyPreventsDuplicates`, `verifyPaymentValidSignatureSucceedsAndReplayIsIdempotent`, `verifyPaymentRejectsDoubleCaptureWithDifferentPaymentId`, payout locks `concurrentPayouts_*`; revenue/royalty reconcile to the ledger — `LedgerReconciliationAndHistoryTests` 4/4, `RoyaltyAutoReconcileRetirementTests` 3/3, `RoyaltyPolicyTests` 2/2, `PayoutLifecycleAndStatementTests` 6/6; same-college free — `SameCollegeEntitlementTests` 7/7, `CollegeAffiliationAndAuthoringGateTests` 5/5; history real, no fabricated rows — `historyNotFabricated_whenNoPaymentRow`, `failedAttemptPreserved_afterLaterSuccess`, `statusMapping_normalizedCorrectly`, `payment-history.spec.ts`, `purchases.component.spec.ts`; receipts real identity/time, no missing glyphs — `receiptFields_allPresentForPaidPayment`, `receipt.spec.ts`, `pdf-export.service.spec.ts`, `e2e/receipt-print.spec.ts`; payment/receipt responses `private, no-store` — `cacheControl_*` (5), `paymentStatus/HistoryEnforcesPrivateNoStore`, `PaymentsSecurityAndOwnershipTests` 7/7. | **PASS** | Wave 6 complete (W6-01…W6-14). `AUD-01`…`AUD-06` closed. Live Razorpay keys may now be connected (§6). |
| 2026-11-24 | Wave 7 | On `main` `ee9b888` plus the gate commit: backend `./mvnw -B clean test` 557/557 and again 557/557 (two consecutive runs after the outbox fix); payments `./mvnw -B clean test` 25/25; frontend `npm test` 47 files / 298 tests; `lint:copy` (ratchet 625, down from 1,326; copy rules), `lint:a11y`, `lint:styles`, `check:toolchain`, `check:prod-urls`, `check:bundle-budget` (initial JS 211 kB gzip ≤ 500 kB; largest lazy chunk 133 kB ≤ 250 kB), `check:static-cache` (hashed assets `public, max-age=31536000, immutable`; shell `no-cache`); `ng build` ok; Playwright `--project=chromium` 653/653 (layout gate 360/768/1280, axe 47 screens × 3 widths × 2 themes, keyboard, motion, console system, smoke journeys); `e2e:visual` 325/325 (47 contracts + 42 states; no skipped contract). Exit evidence: lazy role groups and preload (W7-02); initial JS budget (W7-02, gated W7-13); a11y (W7-08) and responsive (W7-09, live room W7-13) gates; hashed assets `immutable` (W7-13); no unapproved restyle — every baseline change in Wave 7 was approved by the user (W7-09…W7-16). `AUD-10`/`AUD-12`/`AUD-13` closed by W7-12, `AUD-11` by W7-11. DS-12: console zone at zero hex/rgba/radius literals and `transition: all`, tabular figures, one card radius, axe-clean (W7-14). DS-13: `transition: all` zero app-wide, no hover-lift on static cards, ≤ 1 page-load animation, copy rules lint (W7-15); **copy lives in content files** for every template Wave 7 changed — the gate moved the copy of the 28 W7-14…W7-16 templates (691 strings) into `core/content/*.ui.ts` and locked them at zero in the copy ratchet (no rendered change: chromium and visual unchanged). | **PASS** | Wave 7 complete (W7-01…W7-16), tag `wave-7-done`. Stop-the-line during the gate: `NotificationCatalogueAndOutboxTests` failed in two full runs (scheduler racing the tests); fixed test-first (`NotificationOutboxConcurrencyTests`: two concurrent processors delivered 80 notifications for 40 rows → 40) by claiming rows with `FOR UPDATE SKIP LOCKED` and making the 5 s scheduler switchable (off in the test profile). The remaining 625 hard-coded strings belong to screens Wave 7 did not change; the ratchet keeps them from rising. |
| 2026-11-30 | Wave 8 | On `main` `307d4de` (W8-09) — all run after the last change to each tree: backend `./mvnw -B clean test` 659/659 and payments 34/34 on Spring Boot 3.5.16 (W8-18); frontend `npm test` 58 files / 352 tests, Playwright chromium 670/670, `e2e:visual` 337/337, `lint:copy`/`lint:a11y`/`lint:styles`, `check:bundle-budget`, `check:toolchain`, `ng build` 791.43 kB (Angular 21.2.26). k6 p95 < 1 s on every measured hot path (descriptor not measurable on the demo seed); dependency scan: frontend production 0, Java 2 per service (unused Spring 6.2 features, TRACKER §6); backup/restore drill passed. | **Passed** | Exit line met: AI degrades to "unavailable" (W8-01…03, W8-16); catalogue p95 101 ms; trending/rating caches invalidate (W8-06); signed-out course page and instructor profile with identical unknown-id 404s (W8-10…15); public payloads carry no e-mail/source/key (W8-10/11/12 tests); only the preview item plays without enrolment (W8-13); public reads ETag/304 with after-commit invalidation (W8-11/12); failed-payment diagnosis from logs + runbook (W8-08). No `AUD-xx`/`DS-xx` overlay item open. Tag `wave-8-done`. |

**Commit convention:** `<ID>: <story title>` — one story per commit; body lists failing test names and red/green commands. Wave done: commit `Wave <n> complete`, tag `wave-<n>-done`.

---

## 3. Next up (in order)

1. **H-07** Docs truth pass (README, RUNNING, Progress, AGENTS, screenshots).
2. **Hardening** H-08…H-11 in backlog order. H-08 UAT includes listening to the `Docs/a11y-audit.md` §4 flows with NVDA/VoiceOver.

### Open follow-ups (no story yet)

- **Password-reset e-mail delivery (from H-06):** outside demo/test the reset code is no longer returned to the browser; until SMTP delivery exists an administrator hands it over after an identity check (`Docs/runbooks/token-compromise.md` §1b), and Settings → Change password only says a code was issued. Needs an SMTP provider/sender domain (secret, no default) and a story with tests.
- **QR codes from a third-party service (from H-06):** the certificate result page, certificate list and certificate modal load their QR image from `api.qrserver.com`, sending every verification URL to that host and breaking the image (and Playwright's network-idle wait) when it is slow. Generate the QR locally; e2e now stubs the host (`e2e/visual/api-stubs.ts`).
- **Hash refresh tokens at rest (from H-06):** `refresh_tokens.token` holds the cookie value as issued, so a database or backup copy is a set of live sessions for up to 7 days (runbook §3 revokes them all). Store a SHA-256 of the token instead (forward migration: revoke all, then switch).
- **Admin Reports screen (from W8-07):** show completion, at-risk, monthly revenue and the server CSV/PDF exports (UI work; baselines will change).
- **Landing featured cards (from W8-14):** three hard-coded sample cards link to `/register`; making them real needs catalogue data on the landing page (redesign + baselines).
- **Landing/public header duplication (from W8-14):** `PublicHeaderComponent` copies the landing header markup; dedupe later.
- **Flaky axe checks (from W8-06):** SCR-31/32/33/34 at 1280 px dark failed once under load and passed on re-run; W8-16 saw the same for SCR-10/11/12 at 768 px light (`locator.waitFor` 15 s timeout while `ng build` ran in parallel; 96/96 on re-run). Stop the line if any fails twice.
- **Repository admin:** require the `CI gate` status check in branch protection (the first GitHub-hosted run `40344867992`, 2026-10-26, is green; the current token has `WRITE`, not `ADMIN`). Bump `actions/checkout`/`setup-node`/`upload-artifact` and `setup-java` to the Node 24 majors before GitHub removes Node 20.

### Latest full-suite totals

| Suite | Result | Recorded |
|---|---|---|
| Backend `./mvnw -B test` | 697/697 | 2026-12-03 (H-06) |
| Payments `./mvnw -B test` | 40/40 | 2026-11-30 (H-02) |
| Frontend `npm test` | 61 files / 363 tests | 2026-12-03 (H-06) |
| Playwright chromium | 856/856 (axe on every route; screen-reader spec) | 2026-12-03 (H-04) |
| Playwright visual | 337/337 | 2026-12-03 (H-04) |
| `ng build` initial bundle | 825.69 kB (205 kB gzip) | 2026-12-03 (H-04) |

### Rules of order

- Work in backlog order; do not skip waves to reach an audit story. P1 audit surfaces live in their owning waves (W3-10/W3-11, W6-13/W6-14, W7-11/W7-12), each with failing tests first and that wave's gate.
- The NFR stories W2-11, W3-13, W7-13 and H-10 are gates, not optional cleanup; do not defer them to H-09. Media completeness (W2-12/W2-13/W4-11/W5-10) belongs to the owning waves.


---

## 4. Deviations from the plan (and why)

| Date | Plan said | We did | Why |
|---|---|---|---|
| 2026-10-22 | Template path `docs/` (lowercase) | Used `Docs/` and kept relative links inside it | The repository already has `Docs/`; Windows is case-insensitive; a second tree would be confusing. |
| 2026-10-22 | Template assumes greenfield | Documented the target state while recording the existing MVP as `[~]` | This is a brownfield retrofit; deleting working code before the replacement is proven would be worse. |
| 2026-10-22 | A-01…A-22 were expected | Added A-23 (account lifecycle) and A-24 (affiliation gate) | Analysis A/F raised them; leaving them unresolved would violate the no-placeholder rule. |
| 2026-10-22 | `spec.md` v1.0 frozen | Issued v1.0.1 as an editorial correction (AC-06 cross-ref + §4 route-coverage note) | The 61 route entries map to 47 distinct screens; no contract changed, and the revision is logged in `spec.md`. |
| 2026-10-22 | `REF` is the schema authority | Payments, royalties, colleges and affiliations have no `REF` entity | The PDF ends at Section 10; for those areas the authority is `AG §4` + `spec` + `README` (recorded in F §0). |
| 2026-10-24 | Plan v1.0 with tests as a per-story step | Plan v1.1 adds mandatory TDD (red → green → refactor), explicit unit/integration layers, wave triggers/gates and the `AUD-01…AUD-16` audit overlay | The post-build audit found P0/P1 gaps; test-last or tests-as-follow-up is no longer acceptable. No product code was changed in this planning pass; audit fixes remain open. |
| 2026-10-24 | Plan v1.1 without explicit performance, caching or design-preservation rules | Plan v1.2 adds `NFR-01`…`NFR-03`, W2-11/W3-13/W7-13/H-10, cache/header tests and visual-regression gates | Optimization must be measured, caching must be safe and invalidated, and the current glassmorphic design must be preserved rather than redesigned. No product code was changed. |
| 2026-10-24 | Plan v1.2 claimed YouTube import and live-session gating, but not actual media sourcing/publishing, live playback or player-bound quiz completion | Plan v1.3 adds A-25…A-27, ADR-14/ADR-15, BR-25…BR-27, W2-12/W2-13/W4-11/W5-10, migrations M-12…M-15 and the media/player API/data/security/test gates | Code review showed local upload, YouTube publish, live video and post-video quiz were either mock, import-only or client-only. The new stories close F22/F23 without changing the design baseline. No product code was changed. |
| 2026-10-26 | One story = one commit, written as the story lands | P0-01…P0-09, W1-11 and W1-12 were committed retroactively, one commit each, on top of a `Snapshot: pre-plan product work` commit (`ee04458`); each commit was rebuilt and its suites re-run on that commit | All work had stayed uncommitted and interleaved with pre-plan WIP. The snapshot comes first so every story commit matches the tree its evidence was produced on; it lists known WIP defects (unowned unenrol/roster, `correctAnswer` reads, stub refresh) for W1-05/W1-08/W3-02/W4. Intermediate drafts of `docker-compose.yml`, `.env.example`, `RUNNING.md`, `PLAN.md` and `TRACKER.md` were not preserved and appear in final form in their first story. Pre-split tree kept at `refs/backup/pre-split`. |
| 2026-10-26 | W1 stories in `waves.md` order | W1-11 and W1-12 were completed before W1-02…W1-06 | `PLAN.md` §10.3 trigger 2 sequences P0 audit (`AUD-14`) and P0 design (`DS-01`) items first. W1-02…W1-06 remain next after the DS P0 stories. |
| 2026-10-26 | W1-01 ticked | W1-01 reopened as `[~]` | No W1-01 code exists beyond P0-08's `RoleSeeder`; the `INSTRUCTOR` → `TEACHER` edge mapping (A-01) is unimplemented and untested. |
| 2026-10-27 | W1-01 reopened | Closed W1-01 with `RoleVocabulary` and `RoleVocabularyTests` | Edge mapping (`INSTRUCTOR` → `TEACHER`) and frozen vocabulary (`ADMIN`, `TEACHER`, `STUDENT`) implemented across registration, admin filter, and admin `/api/roles/**`. |
| 2026-10-26 | `CLAUDE.md` is part of the frozen docs tree (P0-01) | `CLAUDE.md` is now tracked; `.gitignore` only ignores `.claude/` | The pre-plan `.gitignore` ignored `CLAUDE.md`, so the session entry point was never committed. |
| 2026-10-25 | `P0-02` harness: one throw-away container per test class | Added `@DirtiesContext(AFTER_CLASS)` to `PostgresIntegrationTest` | The static container is stopped after each class, but Spring reused a cached context whose datasource still pointed at the previous container port. With a fourth `test`-profile class the suite failed with 30 s Hikari timeouts. Evicting the context per class keeps the database and context lifecycles aligned; the test contract is unchanged. |
| 2026-10-28 | DS-08 identity direction decision (A-28) | Selected **"verified"** (stamp/seal motif, ink/paper/seal palette, Plus Jakarta Sans display + Inter UI type pairing, transcript tabular numerals) | Aligns with LearnSphere AI's institutional academic credentialing, verified certificates (`/verify-certificate`), accredited college affiliations, and proctored assessment model; proof delivered on verify-certificate screen. |
| 2026-11-01 | Each wave closes with a full-suite run, a `Wave <n> complete` commit and a `wave-<n>-done` tag before the next wave starts | Waves 4 and 5 were ticked and Wave 6 started (W6-01…W6-11 committed) without those records; the Wave 5 checklist cites the 90-test community subset, not the full backend suite | Found during a tracker review; the gate records were skipped, not failed. No story evidence was changed. The full suites are to be re-run and both gates recorded before the Wave 6 gate (§3 item 3). |
| 2026-11-01 | P0-08 persona contract: exactly one affiliation request (the pending teacher's `PENDING`) | Demo seed has two: the demo teacher's `APPROVED` plus the pending teacher's `PENDING`; the persona test asserts both exactly | W6-10's authoring gate (A-24) needs an approved affiliation before a teacher can create courses; without it the demo teacher couldn't author. The test was tightened to the new fixture, not loosened. |
| 2026-11-01 | Angular 21 runs zoneless (no zone.js) | Added zone.js `^0.16.3` (polyfill) and `provideZoneChangeDetection({ eventCoalescing: true })` | 36 of 63 data-loading components update state inside subscriptions/timers/websocket callbacks without notifying Angular; pages stayed on "Loading…" or a stale empty state until an unrelated event re-rendered them. A global "tick after HTTP" interceptor was tried and abandoned: zoneless `tick()` refreshes only views marked dirty. Decided with the user over rewriting 36 components. Cost: initial bundle 2.41 → 2.45 MB (still over the existing 2 MB budget warning, W7-13). Migrating back to zoneless means signals/`markForCheck` per component first. |
| 2026-11-01 | Post-W6 audit (5 areas + 360/1280 captures) | Decided with the user: "My Courses" keeps its name and stays enrolled-only (W3-10/AUD-07 unchanged; Explore remains the catalogue). Mobile (360 px) redesign approved: header and player first. Order: security/data-integrity fixes, then the zoneless re-render fix, then the mobile redesign. Visual baseline re-capture waits until after the redesign. | Audit found enrolment/IDOR gaps, unsaved watch progress, a storage-field leak, live legacy attempt endpoints, a notes-export script injection, client-trusted live chat fields, and 17 components that never re-render under zoneless change detection. |
| 2026-11-01 | §10.3: a wave's stories start only after the previous gate passes; Wave 7 follows the Wave 6 gate | Parts of W7-09 (responsive layouts: the approved phone redesign) and W7-13 (desktop layout gate at 1280 px, player/profile/settings/table fixes) were built before the Wave 4/5/6 gates were recorded, labelled `W7-09 (part)` / `W7-13 (part)` | Decided with the user after the post-W6 audit: the phone UI and the 1280 px overlaps were blocking day-to-day use. Each part was test-first with the full suite green; the remaining W7-09/W7-13 scope stays in Wave 7, which formally starts only after the Wave 6 gate. |
| 2026-11-01 | NFR-01: keep the established layout; the phone (<768 px) used the desktop sidebar as a drawer plus the full desktop header | Approved mobile redesign (<768 px only, 1280 unchanged): role bottom bar (student Home/My Courses/Live/Tests/More, teacher Home/Courses/Live/Messages/More, admin Home/Users/Approvals/Reports/More) with every other sidebar destination in a More sheet; slim header (page title, search icon, notifications); no ALL-CAPS eyebrows, `A · B · C` meta strings or the placeholder Resources tab on phones; My Courses rows resume on tap with details behind an info button; new token `--brand-deep` (#1e1b4b) for the resume card/Continue bar. | User approved the design canvas ("this is good"); the 360 px audit found the drawer nav, crowded header and clipped player unusable on phones. |
| 2026-11-01 | Session UX (refresh on page load) belongs to W7-04 | Pulled the start-up session restore forward: `provideSessionRestore()` calls `/auth/refresh` once before routing; refreshes are serialised (Web Locks, else an in-tab queue); a start-up 401 is "silent" (no logout, no redirect) | Since W1-06 every reload signed users out, and the visual harness could not hold a session, which blocked the Wave 6 gate. W7-04's remaining items (expiry UX, logout flows) stay in W7-04. The existing W1-06 refresh spec now awaits the serialised call and also asserts the ordinary refresh is not silent. |
| 2026-11-01 | W6-12 includes frontend purchase/receipt specs | W6-12 closes with the backend suite; the frontend purchase/receipt/history specs are written red-first in W6-13 (receipt) and W6-14 (history) | The current purchases/receipt UI is known-wrong (fabricated `INV-` ids, status forced to `PAID`). Correct-behaviour specs would only be red, or skipped, until W6-13/W6-14; characterisation specs would lock in the defects. Decided with the user. |
| 2026-11-02 | `spec` frozen at v1.0.1; course detail is student-only and there is no public teacher page | `spec` v1.1 appends §11 (SCR-12 public state, SCR-62 instructor profile, AC-25…AC-29, Q-13); PLAN v1.5 adds A-29, F25, BR-28, M-16 and W8-10…W8-15, placed before W8-09 so release readiness stays last | Requested by the user: a course description and instructor profile page comparable to course marketplaces. Docs only, no code yet. Overview fields are optional so existing `LIVE` courses stay valid; the one preview item is the only no-enrolment playback exception. |
| 2026-11-03 | W7-06: fix route gaps so every `spec §4` screen has a route | SCR-35 (teacher assessments) left without a route; recorded as a known gap in `route-screen-matrix.spec.ts` | Authoring already works inside Upload/course editor; the missing part is a TEXT-answer grading screen, which is new UI (list submissions, grade via `PATCH /api/answers/{id}/grade`) rather than a routing fix. The user chose a new story W7-16 in Wave 7 (2026-11-03). |
| 2026-11-14 | W7-08 / `spec §7`: WCAG 2.1 AA contrast on every changed screen | Light-theme `--text-muted` stays `#94a3b8` (2.6:1 on white, below AA); `e2e/a11y/axe.spec.ts` excuses only light-theme `color-contrast` findings on text whose computed colour is exactly that token. Dark `--brand-text` is `#9099f8` (narrowed from `#99a3fa`). | User decision: preserve the established light design (`NFR-01`) and keep the dark brand colour as close to `#6366f1` as AA allows. Every other axe finding, and every dark-theme finding, still fails. Revisit at W7-15 (DS-13) or H-10. |
| 2026-11-15 | W7-10 covers profile save and settings persistence in the smoke suite | W7-10 ships the session, purchase/receipt, catalogue, resume and notification-badge journeys; the profile-save and settings-persistence journeys are written red-first in W7-11 and W7-12 | Those screens are still partly fake until W7-11/W7-12 (`AUD-10`…`AUD-13`): correct-behaviour journeys would only be red or skipped, and characterisation would lock the defects in. Same approach as the W6-12/W6-13 split; decided with the user. |
| 2026-11-23 | W7-12 / BR-24: "persist supported settings or remove unsupported controls" | Unsupported preferences stay on screen, disabled and labelled "Not available yet"; only theme, Change password, Sign out and read-only account facts are live; no preferences table | User decision (2026-11-23): keeps the established layout (`NFR-01`) and is honest (BR-24 allows "explicitly disabled"). Persisting would add a data model the spec does not define, with nothing acting on the stored values. |
| 2026-11-23 | `/api/admin/users` keeps its array shape until its owning wave | Paginated in W7-12 (`PageResponse`), with `GET /api/admin/users/counts` for the tab counts and `GET /api/admin/users/{id}` for Inspect | User decision (2026-11-23): the tracker had assigned the migration to W7-11/W7-12. The filter still runs in memory before paging (no measured need for a query rewrite, NFR-02). |
| 2026-11-23 | BR-03: only admins assign/revoke roles | Added: an admin cannot revoke their own `ADMIN` role (409 `CONFLICT`, nothing written, no audit row) | Role revoke is now one click in Inspect; a slip would lock the acting admin out with no way back. Narrow guard on the existing endpoints, tested in `AdminUserInspectTests`. |
| 2026-11-24 | DS-12: console tables, stat cards and pills on the shared components (`shared/data-table`, `shared/stat-cards`, `shared/status-pills`) | Conformed the existing console markup to the token layer (zero literals, tabular figures, one card radius, one row density) without switching components | User decision (2026-11-24): keep the established console look (NFR-01); a component swap would restyle most teacher/admin screens for little user benefit. |
| 2026-11-24 | DS-01 style ratchet: counts may only fall | Re-baselined upwards once (hex 249 → 328, radius 136 → 157) when W7-15 extended the ratchet to inline component `styles:` | Scope change, not a regression: those literals were always there but outside the measured scope. From now on inline styles ratchet like SCSS; console zone and `transition: all` stay at zero. |
| 2026-11-29 | api-catalogue: `POST /api/ai/summarize-transcript` is teacher-only | Any signed-in user, with input bounds, a 15 s timeout, one retry and no invented fallback (W8-02) | The only caller is the student lecture player; teacher-only would have removed the feature. Decided with the user 2026-11-29. Binding the summary to a lecture's stored transcript and enrolment follows W8-04 (transcript cache). |
| 2026-11-29 | W8-03 "chatbot grounding/safety" (no detail on fallback or attempts) | Removed the keyword knowledge-base fallback (honest "unavailable" reply instead); the assistant is paused while the caller has a live assessment attempt; grounding is the enrolled course's outline only | The knowledge base stated wrong rules (80% split vs A-07 70/30; 100% vs 90% completion). Pausing during attempts is the model-proof way to meet AC-15. Decided with the user 2026-11-29. |
| 2026-11-29 | W8-04 "transcript cache"; failed imports fell back to sample lectures | Transcripts are teacher-provided and stored per content (`content_transcripts`, V29); `GET /api/teacher/youtube/transcript/{videoId}` and the `/api/youtube/**` aliases are retired; a failed import returns 502/429/422 and imports nothing. Two tests of the retired hard-coded transcript endpoint were replaced by stored-transcript tests | Every video got the same invented transcript and failed imports wrote six invented lectures into real courses (BR-24). Captions for other people's videos are only available through an undocumented endpoint. Decided with the user 2026-11-29. |
| 2026-11-29 | Wave 8 backlog W8-01…W8-15 + W8-09 | Added W8-16 "Stored transcripts end to end" (teacher transcript editor, player reads stored transcript, AI summary/quiz read it by `contentId` with the enrolment check), run after W8-15 and before W8-09 | W8-04 replaced invented transcripts with teacher-provided stored ones, leaving no UI to write them and AI features still using client-sent text. Added by the user 2026-11-29. |
| 2026-11-29 | NFR-01: keep the established design | Teacher Trending's right card shows real course ratings instead of the invented sentiment breakdown and reviews; student "Recommended" cards show real counts; 8 baselines re-captured | The panel and cards showed invented numbers and named reviews (BR-24). Same card shell and layout. Approved by the user 2026-11-29. |
| 2026-11-29 | W8-07 "at-risk" (no definition in spec/PLAN; `spec §8` lists an at-risk cron as later) | At-risk = LIVE-course student enrolled ≥ 14 days, not complete, < 40 % of content items complete | Reuses the 40 % lesson threshold of the teacher standings; the 14-day grace stops every new enrolment counting as at risk. Recorded for review at H-09. |
| 2026-11-30 | W8-14: "landing/catalogue cards open it" | Landing featured cards unchanged (hard-coded samples without course ids); the public page uses a duplicated landing top bar | Wiring the landing cards needs real catalogue data on the landing page (a redesign with new baselines); the header duplication avoids a test-bundle issue and keeps the approved landing baselines untouched. Recorded for H-07/H-09. |
| 2026-11-30 | Keep all project docs | Removed stale, unreferenced docs: `AngularDirectory.md`, `FRONTEND_DESIGN_VERIFICATION.md`, `Docs/VIDEO_PLAYER_LEARNING_FLOW_AUDIT.md` (V1; V2 kept), `Docs/YouTube_Data_API_Integration.md`, `Docs/YouTube_Chat_Moderation_Plan.md` and the empty `build-errors.txt`. Frozen sources (MANIFEST), `audit.md`, `RESPONSIVENESS_AUDIT.md` and `FEATURES_AND_ENHANCEMENTS.md` kept | None is cited by the plan, analysis, code or the source manifest; the YouTube and Angular guides described code that no longer exists. Approved by the user 2026-11-30. Also removed the local `project-docs-template/` clone (gitignored; clean, nothing unpushed upstream) and its mentions in `.gitignore`, `CLAUDE.md` and the `PLAN.md` tree, at the user's request. |
| 2026-11-30 | `TRACKER.md` holds status and the per-story evidence (CLAUDE.md: "tick `TRACKER.md` with test evidence") | Evidence blocks moved verbatim to `Docs/tracker-history.md` (by wave); TRACKER keeps every checklist line plus a link per wave (355 KB → 64 KB, no line lost, checked by script). CLAUDE.md's story loop now says to add evidence there. Also reconciled `api-catalogue.md` (37 rows; every endpoint in the generated OpenAPI document is now listed) and `schema-usage.md` (V1…V30 ledger; plan differences in §6) | The tracker had grown too large to read or edit safely. Requested by the user 2026-11-30. |
| 2026-11-30 | Wave 8 backlog ends at W8-16 + W8-09 | Added and ran W8-17 (retire production fakes; enforce internal-key and JWT secrets) before W8-15 | Four security defects found during the docs reconciliation: YouTube publish simulators live for any teacher, outbox processing open to any user, a repo-public fallback JWT secret in payments, and an entitlement query trusting any `X-Internal-Key`. Fix-now chosen by the user 2026-11-30. |
| 2026-11-30 | W8-16: AI summary and quiz "read the stored transcript by `contentId` … instead of client-sent text" | The summary is `contentId`-only (client text → 400). Quiz generation accepts `contentId` **or** the teacher's pasted notes (not both); the lecture quiz modal defaults to the stored transcript | The teacher Upload page's free-text notes box is not tied to a lesson; removing pasted text would have removed it or needed a lesson picker (layout change). Quiz generation is teacher/admin-only, so pasted text exposes nothing. Decided with the user 2026-11-30. Closes the W8-02 row's "binding to the stored transcript" follow-up. |
| 2026-11-30 | Stack: Spring Boot 3.3.5 (`AGENTS.md` §1, `CLAUDE.md`, PLAN §5) | Both services on Spring Boot 3.5.16 with patched managed versions (W8-18, PLAN A-30); new story W8-18 run before W8-09 closed | The W8-09 dependency scan found ~100 advisory groups per service on 3.3.5, several CVSS 9.1–9.8 (Tomcat, Spring MVC, Spring Security). 2 remain per service (Spring Framework 6.2.19, no open-source fix; features unused). Decided with the user 2026-11-30. `AGENTS.md` is frozen and unchanged. |
| 2026-11-30 | Angular SPA rendered in the browser only (`PLAN` §5, NFR-02 LCP < 2.5 s) | `/`, `/login`, `/register` prerendered at build time (`@angular/ssr`, `outputMode: "static"`, client hydration); every other route stays client-rendered from `index.csr.html` (nginx fallback); no runtime Node server | H-03 measured mobile LCP 7.2–7.3 s (simulated slow 4G, 4× CPU) on the client-rendered pages; prerendering brought it to 0.9–1.2 s. Decided with the user 2026-11-30. Parameterised string redirects became function redirects (the SSR engine sends string targets literally). `HttpClient` stays on XHR (`withFetch` would lose upload progress). |
| 2026-11-30 | INP < 200 ms (NFR-02) gated by Lighthouse CI | Lighthouse asserts LCP < 2.5 s, CLS < 0.1, accessibility and best practices ≥ 0.95 (mobile and desktop); TBT (lab proxy for INP) only warns above 200 ms | INP needs real interactions (field data); a lab run cannot measure it. Mobile TBT under 4× CPU throttling is 310–660 ms (desktop 20–50 ms); recorded as the baseline for a later main-thread story. |
| 2026-11-30 | W8-09 security scan with OWASP dependency-check (agreed with the user) | Java dependencies scanned with OSV-Scanner over CycloneDX SBOMs of the resolved trees; frontend with `npm audit` | OWASP dependency-check 12.1.0 could not finish without an NVD API key: the NVD API returned HTTP 524 at 94 % of the 433,914-record download (39 min), and that version also failed on over-long reference URLs. Re-run it in CI once an `NVD_API_KEY` secret exists (H-02). |
| 2026-11-30 | OpenAPI: backend document generated in CI only (`openapi-document` artifact); no payments document | Added the published API reference (outside the backlog, requested by the user): backend operations grouped into 13 functional tags with summaries and security matching `SecurityConfig` (bearer default, 28 public, `X-Internal-Key` on `/internal/**`); springdoc in the payments service (off in `prod`, test-profile fakes excluded); snapshots + Redoc viewer in `Docs/api/`; CI uploads `openapi-document-payments`. Guards: `OpenApiDocumentQualityTests`, `PaymentsOpenApiDocumentTests` | The generated document listed every endpoint under Java class names with no summaries and showed public endpoints as needing a token; the payments service had no contract at all. |
| 2026-12-03 | W7-08 axe exception: light `--text-muted` #94a3b8 excused only when the test requests the light theme | Excused when the page *renders* light (`<html data-theme>`); a page rendered dark still fails on every finding | Public routes always render light (W1-13), so the dark run of `/verify-certificate/:code` painted the approved light pixels and failed only on the recorded exception; the exception itself is unchanged |
| 2026-12-03 | H-04 exit: "manual checklist signed" (screen-reader spot checks) | Checklist run on the accessibility tree that screen readers read and automated (`e2e/a11y/screen-reader.spec.ts`, 14 tests); H-04 closed on that evidence by the product owner; listening with NVDA/VoiceOver moved to H-08 UAT | No screen reader in the build environment; user instruction "complete 04" (2026-12-03). The automated checks found and fixed two real defects (keyboard-inoperable conversation lists, ungrouped quiz options) |
| 2026-12-03 | Password reset (W1 auth): `/api/auth/forgot-password` returned the reset token to the caller in every profile ("a real deployment would drop this field") | Token returned only when `app.auth.expose-reset-token=true` (demo/test); elsewhere the response is a generic, truthful message and the code is handed over by an administrator after an identity check (runbook §1b) | Found in H-06: unauthenticated account takeover by e-mail address. User decision 2026-12-03 "demo/test only"; e-mail delivery is a follow-up |

---

## 5. Rules for anyone working here

- **The frozen source pack is read-only.** `AGENTS.md`, `Docs/LMS_Entity_Reference.*` and the old project docs are not edited to match code; code is changed to match them, or an assumption is recorded. `Docs/source/spec.md` is versioned: contract changes append v1.x and add a PLAN assumption; editorial corrections are logged in its revision log.
- **One story at a time.** Do not start a story until the previous ID is ticked. Story IDs live in `Docs/plan/waves.md`; this tracker mirrors them exactly.
- **Test-first is mandatory for behaviour changes.** Write the failing unit/integration test (red), record the failure, then the smallest production change (green), then refactor. A story with tests written after the code is not done; docs/config-only changes need a verification checklist. Tests live in the same commit.
- **Keep the current design.** Preserve the glassmorphic shells, tokens, typography, spacing, shared components and established flows (`NFR-01`). Do not restyle, re-layout or replace components as part of a behaviour fix; only audit-required changes may alter layout, and they must reuse the existing shell. Update a visual baseline only for an approved visual change.
- **Measure before optimizing; cache only safe reads.** Name the metric and baseline first (`NFR-02`). Cache only public/reference DTO read models with TTL ≤ 60 s and after-commit invalidation; never cache auth, profiles, progress, attempts/answers, payments/receipts/royalties, admin data, uploaded-file downloads, media/live playback descriptors, signed URLs or YouTube connection/publish jobs, and send `private, no-store` (`NFR-03`). No speculative cache/index/rewrite.
- **Wave trigger then gate.** A wave starts only when its trigger in `PLAN.md` §10.3 is met; it finishes only when the full suite, Exit line, audit overlay, performance/cache/visual checks and TDD evidence pass. No gate, no next wave.
- **Money and answer suites block merges.** Payment forgery/replay, answer leakage, duplicate answers, and the IDOR matrix are merge gates (`PLAN §10`).
- **Assumptions only change by editing `PLAN.md` §3 and this tracker.** A silent local interpretation is a bug.
- **Migrations are forward-only.** No `ddl-auto=update`; no manual production DDL; destructive steps require a verified backfill (ADR-07).
- **No secrets or default passwords.** Seed users exist only under `demo`/`test`; production starts empty (G-F10, A-23).
- **Never weaken a test to get green.** A test that fails twice stops the line and is reported.
- **One story = one commit** (`<ID>: <title>`). Do not mix unrelated refactors into a story.
- **Angular baseline is 21.2**, not 19; the lockfile wins over prose (ADR-06).

---

## 6. Known issues / notes

- **Payment ledger integrity — resolved by H-05 (2026-12-03).** V31 ships `M-07`: UNIQUE `gateway_payment_id`, NOT NULL `user_id`/`course_id`/`amount`, `amount > 0`, status `CREATED/PAID/FAILED`, index `(status, paid_at)`; exact duplicates removed, unresolvable rows stop the migration with a report (`Docs/runbooks/migration-rehearsal.md` §3). Concurrent deliveries of one payment used to answer 409 to all but one caller (enrolment unique key); `/internal/enroll` now inserts with `ON CONFLICT DO NOTHING` and answers 200 `ALREADY_PROCESSED`.
- **V21 dropped legacy discussion replies (found 2026-11-30).** `V21__discussion_thread_canonical_migration.sql` copied only top-level `discussion_posts` (`WHERE dp.parent_post_id IS NULL`) into `discussion_thread`, then dropped the table, so replies on any pre-W5-01 database were lost. Forward-only: nothing to undo; production starts empty. Recorded in `schema-usage.md` (M-10).
- **Schema differs from the plan in places (found 2026-11-30; details in `Docs/plan/schema-usage.md` §2).** `questions.extra` is TEXT holding JSON, not JSONB (M-06); YouTube connections store a plain `access_token` and lack `scopes`/`revoked_at`, and publish jobs' `idempotency_key` is not unique (M-13); one required quiz per content is enforced only in code (M-14); `live_sessions.join_url` remains (M-15); `courses.department_id` is nullable (M-01); certificate reissue (`schema-usage` §4.4, `supersedes_id`) has no column and V12's unique `(user_id, course_id, type)` would block it; `course_content(module_id, position)` is indexed twice (V8, V14). For H-02/H-07/H-09.
- **API-catalogue reconciliation items (2026-11-30) — closed by H-02.** (1) affiliation approve/reject now 409 unless `PENDING`; (2) college "delete" = archive (`REJECTED`) is intended (pinned by `rejectCollegeArchivesInsteadOfHardDelete`), no change; (3) archive and restore are audited; (4) repeat flags/reports are idempotent per reporter; (5) an empty conversation cannot be reported (400); (6) module/content endpoints still return entities — no field leaks (storage fields write-only, assignments benign; reorder no-leak test added); converting them to DTOs is a P3 refactor, not security.
- **Frontend dev tooling advisories (after H-02).** `npm audit fix` (non-breaking) cleared the high ones; 16 moderate remain, all `glob`/`minimatch` inside `@angular/cli` → `pacote` (developer machine only; `npm audit --omit=dev`: 0). They clear with the next Angular CLI that bumps `pacote`; do not `--force`.
- **Spring Framework 6.2 advisories remain (W8-18).** GHSA-j9f9-w8pj-32f8 (SSE rendering) and GHSA-pc63-qcmh-9cmg (`XsltView`) affect spring-webmvc 6.2.19, the last open-source 6.2; fixed only in 7.0.9+ (Spring Boot 4). Neither service uses `SseEmitter`/`ResponseBodyEmitter`/`XsltView` (grep 2026-11-30). A Boot 4 migration is a separate story; until then any new SSE/XSLT use must be refused in review.
- **YouTube publishing notes (H-02).** Needs `YOUTUBE_CLIENT_ID`/`YOUTUBE_CLIENT_SECRET`/`YOUTUBE_REDIRECT_URI` (else 503). Used OAuth states are remembered in memory (single instance, 10-min expiry): a restart within 10 minutes forgets them, and a second instance would need a shared store. Stored Google tokens are AES-GCM encrypted with a key derived from `JWT_SECRET`: rotating that secret means teachers reconnect their channel. Not yet exercised against real Google (needs credentials); the HTTP contract is covered by `HttpGoogleYouTubeClientTests`. Low (hygiene): `FileController` writes the raw original filename into `Content-Disposition`; use `ContentDisposition` encoding.
- **CI gate is not enforced remotely yet.** `.github/workflows/ci.yml` runs backend, payments, frontend, Playwright smoke and visual checks and exposes a `CI gate`; the `Visual baseline` job should go green with the 2026-11-02 re-capture; it ran green on GitHub for the first time on 2026-10-26 (`40344867992`). A repository admin must still require that check in branch protection. Business-rule coverage is still thin (W1 onward).
- **Performance and cache gates are partial.** Public catalogue/course-detail reads are cached ≤ 60 s with `ETag`/304 and after-commit invalidation (W2-11); hot paths (resume/player/dashboard) use DTO projections with query-count assertions and sensitive reads send `private, no-store` (W3-13); the public rating cache invalidates on feedback writes (W5-09). Bundle budgets are met and gated (W7-13: initial 209 kB gzip ≤ 500 kB, largest lazy chunk 133 kB ≤ 250 kB) and hashed assets are served `immutable` (`check:static-cache`). H-03 added the load test (k6, every hot path incl. media and live descriptors), Lighthouse CI (mobile + desktop) and query-count budgets for the student hot paths. Still missing: the end-to-end cache/visual gate (H-10). The visual baseline (`W1-12`) guards pixels only; it is not a performance measurement.
- **Session hardened (W1-04…W1-06).** 15-minute in-memory access token, rotating `HttpOnly` refresh cookie with replay revocation, server-side logout. Superseded the old `ls_token`/24 h JWT note.
- **Money is hardened (W6-01…W6-14).** One Razorpay rail; the payments service requires a JWT; `/orders/verify` fails closed; `/orders/simulate-success` is gone from production; `/internal/enroll` uses the server price and is idempotent per gateway payment id. W6-12's suite locks these in, including the concurrent payout lock; receipts (W6-13) and payment history (W6-14) are truthful. The Wave 6 gate passed on 2026-11-02; live Razorpay keys may be connected (secrets via environment only).
- **Answer leakage closed (W4-01, W4-02, W4-04).** Student DTOs hide `correctAnswer`, the legacy `/api/tests` surface is retired, and answers upsert per `(attempt, question)`; W4-10 locks this in.
- **Legacy user API is closed.** `W1-11` retired the generic list/create/update/delete/status routes; `/api/users/me` edits only `fullName`, `bio` and `avatarUrl`, and user/role management is ADMIN-only with `audit_log` history (`AUD-14`). `GET /api/admin/users` is paginated since W7-12; `/api/admin/users/{id}/status` remains the status write.
- **Payment history and receipts are truthful** (W6-13 `AUD-01`, W6-14 `AUD-02`). Open: audit A6 (receipt link right after checkout).
- **Visual baselines re-captured (2026-11-02, Wave 6 gate; history below).** Before the harness fix: `276 failed, 1 skipped, 1 passed` (authenticated screens captured the login page). After `a0afc57` (session restore) and `391f862` (harness): `139 passed, 138 failed, 1 skipped`, with no unmodelled endpoints. The 138 are real differences against baselines captured before DS-07…DS-11 and W3…W6: 34 screens differ only in the 1280 px desktop shell (logo + AI badge, sidebar offset, notification badge, Lucide icons); 12 also differ at 360/768 (SCR-01…07, 10, 11, 13, 16, 22). A before/after review page went to the user; re-capture only the screens they approve (`npx playwright test --project=visual --update-snapshots -g "SCR-xx"`), then record the result here. Until then the CI `Visual baseline` job stays red. **Re-run 2026-11-02 on `e68a655`** (after the W7-09 phone/tablet redesign `a0b446b`): `36 passed, 241 failed, 1 skipped`, all pixel diffs (no timeouts). 29 screens differ at 360/768/1280 (SCR-01…07, 10, 11, 13…17, 19, 22…26, 37, 38, 41, 56…61); 17 at 360/1280 only (SCR-08, 12, 18, 20, 21, 30…34, 36, 50…55). The user approved re-capturing all of them ("complete wave 6 gate"); after `--update-snapshots` the visual suite is 277 passed / 1 skipped (SCR-05/10/11 and SCR-56/57 at 768 px dark re-captured after fixes, see below).
- **Resolved by W7-02 (2026-11-02): admin Moderation/Sentiment (SCR-56/57) rendered late.** Cause: unregistered Lucide icons (`ban`, `alert-octagon`, `smile`, `frown`, `minus-circle`) threw mid-render; now registered and guarded by `icon-registry.spec.ts`. History: The bulk re-capture stored SCR-56/57 at 768 px dark half-rendered (no list/counts); both were re-captured fully rendered, and one of 36 repeat runs still captured SCR-57 without its figures. The page stays partial until another change-detection pass, so `toHaveScreenshot` sees it as stable. The visual stub table also gained `GET /student/courses/{id}/resume` (360 px resume card), which had made SCR-10/11 fail at random as an unmodelled endpoint. Owner: W7-13 (visual-preservation guard).
- **Landing top bar at 360 px redesigned (2026-11-02, user-approved, W7-09 part).** The bar wrapped "Log in"/"Sign up free" onto 2–3 lines and pushed the menu icon off-screen. Below 600 px it now shows the logo, a short "Sign up" and the menu; the drawer carries the page links plus full-width "Log in" / "Sign up free". 768/1280 px unchanged. Copy in `core/content/landing-header.content.ts`. Also fixed: `shield-check` was never registered in `app.config.ts`, which threw during the landing page's first render and left template-bound text unrendered until a later change-detection pass. Test: `e2e/mobile-landing-header.spec.ts` (red: 360 px tests `element(s) not found` for the short Sign up / Open menu, then bar text missing with the API stubbed; green 4/4).
- **Resolved by W7-09 (2026-11-15): landing page cut content at 360 px.** "Try before you enroll" overflowed by 18 px, the colleges/faculty band was 400 px wide and the footer ran 1 px past the edge, hidden by body `overflow-x: hidden`. Fixed with capped grid minimums; the layout audit now checks the viewport edge (check 5) and a panel-width test guards the landing sections and footer.
- **Teacher royalty statement PDF rebuilt (2026-11-01, follow-up to W6-09).** The old statement drew its second and third cards in the last text colour (near-black, indigo) because jsPDF shares text and fill colour, overlapped the Status/Royalty headers, cut titles at 40 characters, never printed payout history, and claimed payouts are "processed automatically ... via bank transfer" (A-22 says admin-settled, monthly, INR 500 minimum). It now uses the receipt's monochrome writer: no filled boxes, padded columns laid out by width, wrapped titles, page breaks with a repeated header, payout history, and A-22 policy text from `core/content/statement.content.ts`. The royalties screen no longer sends a made-up `instructor@learnsphere.io`. Tests: 6 new in `pdf-export.service.spec.ts` (red `6 failed | 8 passed`; column-gap tightening red `"Paid students" runs into "Status"`), green 20 files / 125 tests; real jsPDF output (26 courses, 2 pages, payouts) inspected by eye.
- **Session restore and visual harness fixed (2026-11-01).** `a0afc57` restores the session from the refresh cookie on page load (pulled from W7-04, §4); `391f862` makes the visual harness answer credentialed requests and `/auth/refresh`, and models `/payments/orders/me` and `/courses/{id}/entitlement`. Verified against stubs only; not yet against a live backend + browser.
- **Course surfaces separated (W3-10/W3-11).** My Courses is enrolled-only and the player route checks enrolment server-side (`AUD-07`/`AUD-08` closed at the Wave 3 gate).
- **Media/player stories are implemented** (W2-07, W2-12, W2-13, W4-11, W5-10): signed playback descriptors, YouTube publish, player-bound quiz completion gate, and real YouTube Live/HLS sources. The Wave 4/5 gates were recorded on 2026-11-01.
- **Resolved by W7-10 (2026-11-15): admin/teacher topbar unread badge never showed (found 2026-11-14, W7-08).** Role now comes from the signed-in user; guarded by `e2e/smoke/notifications-badge.spec.ts`. History: `TopbarComponent.role` reads `router.url`; since the role groups lazy-load (W7-02) the `/notifications` response can arrive before navigation ends, so the count is stored under `student` and the admin/teacher badge stays empty (student badge works). Present on `7990edd`; the visual baselines still show the old badge and the 0.2 % threshold hides the miss. Fix: take the role from the signed-in user, regression test first. Owner: W7-10 (session/notification smoke) unless the user picks another story.
- **Resolved at the Wave 7 gate (2026-11-24): the notification outbox could deliver an item twice.** `processOutbox()` read PENDING rows without a claim, so the 5 s `@Scheduled` processor and a direct call (or two instances) both delivered them; it made `NotificationCatalogueAndOutboxTests` fail in two full runs. Now rows are claimed with `SELECT … FOR UPDATE SKIP LOCKED` (`NotificationOutboxRepository.claimPending`) and the scheduler is its own bean (`NotificationOutboxScheduler`, `app.notifications.outbox.scheduler.enabled`, default on, off in the test profile). Regression: `NotificationOutboxConcurrencyTests` (red: 80 deliveries for 40 rows; green 40).
- **Lecture "Resources" panel is placeholder content (found 2026-11-24, W7-15).** The desktop player lists two invented files ("Lecture Handout & Formula Reference" PDF 2.4 MB, "PyTorch Code Implementation Notebook") and their download buttons have no handler; the phone layout already hides this tab. Owner: next player/media story or H-09 (BR-24: no fake action); not fixed in W7-15 (copy-only).
- **Resolved by W7-16 (2026-11-24): SCR-35 had no teacher grading screen.** `/teacher/assessments` lists tests and grades TEXT answers through `PATCH /api/answers/{id}/grade`; `SCR-35` left `KNOWN_GAPS`.
- **Resolved by W7-12 (2026-11-23): settings and admin Inspect were partly fake.** Settings now have a real theme switch, password reset and sign-out, with unsupported preferences disabled and labelled; the student profile reports failures and can clear its bio; Inspect loads roles, payments and audit history with role assign/revoke (`AUD-10`, `AUD-12`, `AUD-13`).
- **Audit baseline.** `audit.md` is the 2026-10-24 source for the remediation overlay; it is not evidence that any finding is fixed. The audit verification checklist is H-09.
- **Seeded credentials.** Demo personas exist only under `demo`/`test` and use the required `SEED_PASSWORD` environment value; `local` and `prod` create no demo rows. Never enable `demo` on a shared host.
- **Docs are stale outside this tree.** `README.md` says 80/20 and Docker; `RUNNING.md:80` says H2. H-07 corrects them; until then, this plan/spec wins. (`Docs/Architecture.md`, `Docs/Frontend.md` and `Docs/Progress.md` were corrected to Angular 21.2 in W7-01.)
- **Canonical build only.** The stale root `pom.xml`/`mvnw`/`.mvn` duplicate was removed in P0-07; use `learnsphere-backend/` or `learnsphere-payments-service/`.
- **Build artefacts are not evidence.** `target/` and any local logs are leftovers; do not treat them as a green build. (`backend-boot.log` and `build-errors.txt` were removed on 2026-11-30.)
- **Migrations are baselined.** `V1__baseline.sql` exists for both services and `ddl-auto=validate` is enforced; new schema changes must be forward-only Flyway migrations (P0-04 closed). Existing databases are adopted at V1 by `baseline-on-migrate`.
- **Health endpoints exist.** Both services expose `/actuator/health`, `/actuator/health/readiness` and `/actuator/health/liveness`; JSON logs carry a `traceId` (P0-06 closed). Deploy probes can use these endpoints.
