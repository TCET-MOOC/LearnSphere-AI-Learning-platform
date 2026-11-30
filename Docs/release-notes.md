# LearnSphere AI — release notes, v1.0.0 release candidate (Waves 0–8)

**Date:** 2026-11-30 · **Contract:** `Docs/source/spec.md` v1.1 · **Plan:** `Docs/PLAN.md` · **Evidence per story:** `Docs/tracker-history.md`

This is the first release candidate of the college-first learning platform: an Angular 21.2 web app,
a Spring Boot backend, a separate Razorpay payments service and PostgreSQL. It is **not yet
production-approved**: the Hardening wave (H-01…H-11) — security review, UAT sign-off,
production-scale migration rehearsal and the audit checklist — runs next (`PLAN.md` §10.3).

## What is in this release

| Area | What people can do | Built in |
|---|---|---|
| Accounts and sessions | Register, sign in, verify a college affiliation; short-lived in-memory access token with a rotating `HttpOnly` refresh cookie; server-side sign-out | Wave 1 (W1-04…W1-06) |
| Roles and access | Student, teacher and admin areas; every write checks ownership (self, enrolled, staff, admin); admin-only user and role management with an audit log | Wave 1 (W1-10, W1-11) |
| Courses and curriculum | Teachers build modules and lessons (canonical `CourseContent`), upload video or import YouTube playlists, submit for approval; admins approve, publish and archive | Waves 2, 8 (W8-04) |
| Learning | Enrol, resume where you left off, signed playback, progress per lesson, certificates with public verification | Wave 3 |
| Assessments | Quizzes and tests whose answers never reach the browser; one answer per question per attempt; teacher grading of text answers; a quiz gate inside the player | Waves 4, 7 (W7-16) |
| Community | Course discussion threads and replies, messaging, announcements, notifications, moderation and sentiment views | Wave 5 |
| Commerce | One Razorpay checkout; the server sets the price; idempotent enrolment per gateway payment; truthful receipts and payment history; teacher royalties and admin payouts; same-college free access | Wave 6 |
| Client experience | Lazy-loaded role areas within bundle budgets, phone/tablet layouts, design-system tokens, accessibility checks | Wave 7 |
| AI (NVIDIA NIM) | Quiz generation from a lesson's stored transcript or pasted notes, lesson summaries for enrolled learners, a grounded course chatbot — all fail gracefully with "AI unavailable" and never invent content | Wave 8 (W8-01…W8-03, W8-16) |
| Discovery | Catalogue search and filters, trending courses with a labelled signal, public course pages with a free preview lesson, public instructor profiles | Wave 8 (W8-05, W8-06, W8-10…W8-15) |
| Operations | Admin reports and CSV/PDF exports, Prometheus metrics behind a token, alerts, a Grafana dashboard and runbooks | Wave 8 (W8-07, W8-08) |

## Release-readiness results (W8-09, 2026-11-30)

**Automated suites** on `main` at this release: backend 659/659, payments 34/34, frontend unit
58 files / 352 tests, Playwright 670/670 and visual baselines 337/337 (see `TRACKER.md` "Latest
full-suite totals").

**Performance after Hardening H-03:** every hot path including the media and live playback
descriptors p95 ≤ 257 ms (k6, 29,492 requests, 0 failed); student hot paths cost a constant number
of SQL statements (no N+1); the public entry pages are prerendered, so mobile LCP is 0.9–1.2 s
(was 7.2 s) and desktop 0.2–0.3 s, gated by Lighthouse CI.

**Performance at W8-09** (`ops/k6/release-p95.js`, 10 virtual users for 60 s on the demo seed, Spring Boot
3.5.16): every measured hot path met p95 < 1 s (`PLAN.md` NFR-02) with 0 failed requests out of
21,584. Highest p95: lesson list 319 ms; resume 300 ms; dashboard reads ≤ 310 ms; catalogue,
course page, outline and trending ≈ 100 ms. **Not measured:** the media playback descriptor — the
demo seed had no `course_content` rows at the time; H-01 fixed the seed and H-03 measures it.

**Security scan** (dependencies):
- Frontend production dependencies: **0 advisories** after moving Angular to 21.2.26 and
  DOMPurify to 3.5.0 (`npm audit --omit=dev`). Development tooling still has advisories (build
  server, archive and glob libraries); they are not shipped and are listed for H-02.
- Java services: the scan found about 100 advisory groups per service on Spring Boot 3.3.5,
  several critical (Tomcat, Spring MVC, Spring Security). Both services now run **Spring Boot
  3.5.16** with patched Tomcat 10.1.62, Jackson 2.21.9, PostgreSQL driver 42.7.15, commons-lang3
  3.22.0 and log4j 2.25.5; the payments service also takes org.json 20260814 and OkHttp 4.12.1
  under the Razorpay SDK (W8-18; `PLAN.md` A-30). **2 advisories remain**, both in Spring
  Framework 6.2.19 with no open-source fix on that line: GHSA-j9f9-w8pj-32f8 (server-sent-event
  rendering) and GHSA-pc63-qcmh-9cmg (`XsltView`). Neither feature is used by either service. The
  full fix is a move to Spring Boot 4 / Spring Framework 7.0.9+.
- Scanner: OSV-Scanner over CycloneDX SBOMs of the resolved dependency trees. The planned OWASP
  dependency-check could not complete without an NVD API key (the NVD API returned HTTP 524 at 94 %
  of the initial download); run it in CI once a key is available.

**Backup and restore drill** (`scripts/backup-restore-drill.sh`, runbook
`Docs/runbooks/backup-restore.md`): both databases dropped and restored from `pg_dump` with every
table count and the Flyway history identical (backend V30, payments V1); both services healthy
again in 32.5 s, total recovery 53.9 s, sign-in working afterwards. The demo data set is small, so
this proves the procedure, not production-scale timing (H-05).

## Deploying

- **Required secrets** (none has a shipped default — W8-17, `NoDefaultSecretsTests`): `JWT_SECRET`,
  `INTERNAL_API_KEY`, `POSTGRES_PASSWORD`, and for live payments `RAZORPAY_KEY_ID`,
  `RAZORPAY_KEY_SECRET`, `RAZORPAY_WEBHOOK_SECRET`. `METRICS_TOKEN` enables `/actuator/prometheus`
  (unset = closed). `NVIDIA_NIM_API_KEY` enables AI features (unset = "AI unavailable").
  `YOUTUBE_CLIENT_ID`, `YOUTUBE_CLIENT_SECRET` and `YOUTUBE_REDIRECT_URI` (a Google Cloud OAuth web
  client; the redirect URI ends in `/api/teacher/media/youtube/callback`) enable YouTube channel
  connection and publishing (unset = "YouTube publishing is not configured", H-02).
- **Profiles:** production uses `prod` and starts empty. Demo personas exist only under `demo`
  or `test` and need `SEED_PASSWORD`; never enable `demo` on a shared host.
- **Database:** PostgreSQL 16 with databases `MOOC` and `learnsphere_payments`; Flyway migrates
  forward on start and Hibernate only validates the schema.
- **Health:** `/actuator/health/readiness` and `/actuator/health/liveness` on both services.

## Known issues

- **Spring Framework 6.2 advisories** (above) remain until a Spring Boot 4 migration.
- **Payment ledger:** "one row per gateway payment" is enforced in code but not yet by a database
  unique constraint. Owner: H-05.
- **Placeholders still visible:** the lesson "Resources" tab lists invented files, and the
  landing page's three featured cards are samples that link to registration.
- **Branch protection:** the `CI gate` check is green but not yet required on `main` (needs a
  repository admin).

The full list, with owners, is in `TRACKER.md` §3 ("Open follow-ups") and §6 ("Known issues").
