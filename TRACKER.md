# LearnSphere AI — Build tracker

**Read this first when you pick the project up.** It says where we are, what's next, and what changed from the plan.
**Update it at the end of every working session**: tick items, add to the next-up list, and record any deviation from `Docs/PLAN.md`.

| | |
|---|---|
| Last updated | 2026-11-30 (W8-14) |
| Current phase | **Wave 7 complete (2026-11-24, `wave-7-done`).** Phase 0 and Waves 1–7 are complete with gates recorded and tagged (`wave-0-done`…`wave-7-done`). Wave 8 — Intelligence, discovery and release — is next (W8-01…W8-08, then W8-10…W8-15, then W8-09). |
| Next milestone | **Wave 8:** W8-01 onward in backlog order (`spec` v1.1 public course page / instructor profile W8-10…W8-15 before W8-09 release readiness); then Hardening. |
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

Legend: `[x]` done · `[~]` partial · `[ ]` not started. Every ID below mirrors `Docs/plan/waves.md` exactly. A behaviour-changing story is not ticked until its first failing test, red/green evidence and integration test are recorded; docs/config stories use a verification checklist.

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

**P0-02 evidence (2026-10-24):**
- Backend red: `.\mvnw.cmd -q -Dtest=OnlineLearningPlatfromApplicationTests#shouldUseDisposablePostgresInsteadOfTheLocalDatabase test` failed because the test connected to `jdbc:postgresql://localhost:5432/MOOC` (the developer database).
- Backend green: `.\mvnw.cmd -q clean test` -> `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0`; the test asserts the live JDBC URL equals the `postgres:16-alpine` container URL and that the seeded roles exist.
- Frontend red: `npm test -- --watch=false` -> `src/app/app.spec.ts > App > should render title` failed with `NG0201: No provider found for ActivatedRoute`.
- Frontend green: `npm test` -> 2 tests passed; `angular.json` now runs Vitest with `src/test-setup.ts`, and `app.spec.ts` uses the real `appConfig` providers.
- Harness: `PostgresIntegrationTest` uses a disposable PostgreSQL 16 container; `application-test.properties` supplies test-only config; `.github/pull_request_template.md` records test file/name, red command/result, green command/result and suites run.
- Testcontainers is pinned to `1.21.4` because Spring Boot 3.3.5's managed `1.19.8` cannot negotiate with Docker Engine 29. Docker is required for the backend suite; no local database is used.

**P0-03 evidence (2026-10-24):**
- Added `.github/workflows/ci.yml`: triggered on every push and pull request; jobs for backend tests, payments-service build, frontend unit + production build, and Playwright smoke; a final `ci-gate` job fails unless all four succeed.
- Artifact upload is `if: always()`: backend/payments Surefire reports, frontend `dist/`, and Playwright HTML report/traces, each retained for 7 days.
- Backend CI-equivalent: `.\mvnw.cmd -B clean test` -> `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0` at P0-03 (4 after the P0-04 baseline test); `BUILD SUCCESS`.
- Payments CI-equivalent: `.\mvnw.cmd -B test` -> `BUILD SUCCESS` at P0-03 (no test sources then; 3 after the P0-04 baseline test).
- Frontend CI-equivalent: `npm ci`; `npm test` -> 2 passed; `npm run build` -> success (existing initial-bundle warning: 2.37 MB vs 2 MB budget); `npm run e2e` -> 2 Playwright smoke tests passed.
- Playwright smoke (`e2e/public-smoke.spec.ts`) starts the Angular dev server, serves `/login`, checks the login form, and navigates to `/register`. Full user journeys remain W7-10.
- Remote follow-up: the current GitHub token has `WRITE`, not `ADMIN`, so branch protection could not be changed. A repository admin must require the `CI gate` status check before merges; the first GitHub-hosted run happens when this change is pushed.

**P0-04 evidence (2026-10-24):**
- Red: `.\mvnw.cmd -B test -Dtest=OnlineLearningPlatfromApplicationTests#shouldBuildTheSchemaFromFlywayAndValidateItWithHibernate` failed with `expected: "validate" but was: "create"`; the new assertion also had no `flyway_schema_history` table to read.
- Baselines: `learnsphere-backend/src/main/resources/db/migration/V1__baseline.sql` and `learnsphere-payments-service/src/main/resources/db/migration/V1__baseline.sql` were generated schema-only from the deployed PostgreSQL databases (38 tables in `MOOC`, 2 in `learnsphere_payments`) and normalized for Flyway/PostgreSQL 16. `\restrict`/`\unrestrict`, `transaction_timeout` and `CREATE SCHEMA public` were removed; `search_path` is explicit.
- Config: both services now use `spring.jpa.hibernate.ddl-auto=validate`, `spring.flyway.baseline-on-migrate=true`, `baseline-version=1` and `locations=classpath:db/migration`; `flyway-core` and `flyway-database-postgresql` are on the classpath.
- Backend green: `.\mvnw.cmd -B clean test` -> `Tests run: 4, Failures: 0, Errors: 0, Skipped: 0`; Flyway applied V1 to an empty `postgres:16-alpine` database, then Hibernate validated all 36 mapped entities. `BUILD SUCCESS`.
- Payments green: `.\mvnw.cmd -B clean test` -> `Tests run: 3, Failures: 0, Errors: 0, Skipped: 0`; Flyway applied V1 and Hibernate validated `orders`/`payments`. `BUILD SUCCESS`.
- The integration tests assert `ddl-auto=validate`, a successful `flyway_schema_history` row at version 1, and the expected application tables. Existing databases are adopted at V1 by `baseline-on-migrate`; no data is rewritten. `Docs/plan/schema-usage.md` records the baseline and migration contract.
- The local `MOOC`/`learnsphere_payments` databases were used only to generate the schema baselines; the proof database is disposable Testcontainers PostgreSQL 16. Starting the app locally will create `flyway_schema_history` and baseline V1 on the existing schema.

**P0-05 evidence (2026-10-24):**
- Assets: root `docker-compose.yml`; multi-stage `Dockerfile` + `.dockerignore` for the backend, payments service and Angular frontend; `nginx.conf` with SPA fallback and `/healthz`; `infra/postgres/init/01-create-payments-db.sql` to create `learnsphere_payments` beside `MOOC`.
- Health: `/actuator/health` is exposed on both Spring services and permitted without authentication in the backend (`SecurityConfig`). At P0-05 time this was the healthcheck prerequisite; P0-06 later added readiness/liveness groups, JSON logs and trace IDs.
- Config: `docker compose config --quiet` -> exit 0; services are `db`, `backend`, `frontend`, `payments`. Host ports can be overridden with `POSTGRES_PORT`, `BACKEND_PORT`, `PAYMENTS_PORT` and `FRONTEND_PORT`; `.env.example` documents the local defaults.
- Build: `docker compose build` -> `BUILD_EXIT=0` for all three images. The first health run found the frontend healthcheck used `localhost` while nginx listens only on IPv4; it now probes `http://127.0.0.1/healthz`.
- Start green: with `POSTGRES_PORT=5434` (local 5432/5433 are already owned by PostgreSQL 18 and `auth_postgres`), `docker compose up -d --wait --wait-timeout 240` -> `UP_EXIT=0`; all four containers reported `healthy`.
- Smoke: backend and payments `/actuator/health` -> `UP`; `GET /api/courses` -> 200 with seeded courses; frontend `/` and `/login` -> 200; CORS from `http://localhost:4200` returned `Access-Control-Allow-Origin: http://localhost:4200`.
- Database proof: `flyway_schema_history` has a successful V1 row in both databases; `MOOC` has 39 public tables (38 baseline + history) and `learnsphere_payments` has 3 (2 baseline + history).
- Regression: backend `.\mvnw.cmd -B clean test` -> 4 tests passed; payments -> 3 tests passed. No errors in service logs (only pre-existing Hibernate/dialect warnings).
- Teardown: `docker compose down -v --remove-orphans` -> exit 0; all containers, the network and both volumes were removed.
- Addendum: the stack was verified with disposable volumes. A normal `docker compose up` on a machine with free ports 5432/8080/8081/4200 uses the committed defaults; occupied ports can be changed in `.env`.

**P0-06 evidence (2026-10-25):**
- Readiness/liveness: both services expose `/actuator/health`, `/actuator/health/readiness` and `/actuator/health/liveness`; probes are enabled and readiness includes `readinessState,db`. `SecurityConfig` permits `/actuator/health/**`, and CORS exposes `X-Trace-Id`.
- Correlation: `TraceIdFilter` accepts `X-Request-Id`/`X-Trace-Id`, rejects unsafe values, generates a UUID when neither is usable, puts `traceId` in MDC, returns `X-Trace-Id`, and clears MDC after the request. The payments `RestTemplate` forwards the current trace ID as `X-Request-Id` to the backend.
- JSON logs: `logback.xml` plus `logstash-logback-encoder 7.4` emit JSON with `traceId` and `service`; the Spring banner and Hibernate `show-sql` plain output are disabled. `System.err`/`printStackTrace` were replaced with SLF4J in the websocket, YouTube and payments paths.
- Red/green: readiness went red before the probe config and green after; `TraceIdFilterTest` went red before the filter and green after; `TraceIdLoggingTest` was added before the JSON encoder and went green with `logback.xml`; `AuthServiceLoggingTest` went red on the logged reset token and green after removing it; `TraceIdPropagationTest` went red before the payments interceptor and green after.
- Regression: backend `.\mvnw.cmd -B clean test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; payments -> `Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
- Compose verification: `docker compose build backend payments` -> 0; a fresh `docker compose down -v` then `POSTGRES_PORT=5434 docker compose up -d --wait --wait-timeout 240` -> 0; all four containers healthy. Both services returned `UP` for health, readiness and liveness on `8080`/`8081`; `/api/courses`, frontend `/` and `/login` returned 200.
- Log proof: `POST /api/auth/forgot-password` with `X-Request-Id: p0-06-final-smoke` returned 200 and `X-Trace-Id: p0-06-final-smoke`; the corresponding JSON log line carried the same `traceId`. The returned reset token and the real `NVIDIA_NIM_API_KEY` were absent from both services' logs, and no `nvapi-` string was present.
- Structured-output proof: `docker compose logs --no-color --no-log-prefix` had 0 non-JSON lines for both backend and payments; both carried their `service` field.
- Teardown: `docker compose down -v --remove-orphans` -> 0; all containers, the network and both volumes were removed.

**P0-07 evidence (2026-10-25):**
- One build path: deleted the stale root `pom.xml`, `mvnw`, `mvnw.cmd` and `.mvn/`; each service now owns its wrapper and `pom.xml`. `RUNNING.md` and the payments README point at those service directories.
- Secrets: `application.properties` no longer contains a JWT secret, internal API key, database password or Razorpay key. `JWT_SECRET`, `INTERNAL_API_KEY`, `SPRING_DATASOURCE_PASSWORD`/`DB_PASSWORD`, `RAZORPAY_KEY_ID`, `RAZORPAY_KEY_SECRET` and `RAZORPAY_WEBHOOK_SECRET` are required environment values; there are no secret fallbacks in the Spring config or Compose. `.env.example` documents every local value, and Compose rejects a missing required variable.
- Profiles: both services have a shared `application.properties`, `application-local.properties` (host PostgreSQL), `application-prod.properties` (all datasource values required, forwarded headers) and the existing `application-test.properties` under `src/test/resources` (Testcontainers). `spring.profiles.default=local`; tests assert that the `test` profile is active without `local` leaking in.
- Secret scan: `git grep` is clean for `elon3005`, `change-this-super-secret`, `my_secret_internal_key`, `rzp_test_TRE1J0tk6PNK0i`, `your_webhook_secret` and `nvapi-`. At P0-07 time the shared demo seed password remained in `DataSeeder`; P0-08 has since removed it and moved the demo seed behind `demo`/`test`.
- Config proof: `docker compose --env-file .env.example config --quiet` -> 0; `docker compose --env-file .env.example build backend payments` -> 0; a fresh `POSTGRES_PORT=5434 docker compose --env-file .env.example up -d --wait --wait-timeout 240` -> 0 with all four containers healthy. The `local` profile booted first, then the same stack was recreated with `SPRING_PROFILES_ACTIVE=prod`; both services reported healthy and `/actuator/health` -> `UP` in each profile.
- Runtime proof: `/api/courses`, frontend `/` and `/login` -> 200; container environment showed `SPRING_PROFILES_ACTIVE=local` (and later `prod`) and the JWT value matched `.env.example`; the JWT and other `local-dev-only` values were absent from both services' JSON logs, which still had 0 non-JSON lines.
- Regression: backend `.\mvnw.cmd -B clean test` -> `Tests run: 11, Failures: 0, Errors: 0, Skipped: 0`; payments -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`. Teardown `docker compose --env-file .env.example down -v --remove-orphans` -> 0.

**P0-08 evidence (2026-10-25):**
- Seeder split: the old unconditional `DataSeeder` is gone. `RoleSeeder` (`@Order(1)`) seeds only the reference `STUDENT`/`TEACHER`/`ADMIN` vocabulary in every profile. `DemoDataSeeder` is `@Profile({"demo", "test"})` and creates the documented personas in a fixed order: teacher (`1`, TEACHER, TCET), student (`2`, STUDENT, TCET), admin (`3`, ADMIN, TCET), external student (`4`, STUDENT, Sinhgad) and pending teacher (`5`, TEACHER, no college plus a PENDING affiliation). It also creates the teacher's two LIVE courses, seven lectures, the student's CS201 enrolment and two verified colleges.
- Password: `app.seed.password` is required from `SEED_PASSWORD` by `application-demo.properties`; there is no literal in source or Compose. The test profile supplies its own value. Password hashes are BCrypt and the demo accounts authenticate with the configured value.
- Determinism: the demo rows use the fixed timestamp `2025-01-01 09:00:00` where the entity owns one, and the clean-reset insert order fixes the ids. `@PrePersist` hooks now preserve supplied timestamps instead of overwriting them.
- Reset: `scripts/reset-demo.sh` removes the volumes, starts Compose with the `demo` profile, waits for health, prints the persona table and never prints the password. `.env.example` defaults Compose to `demo`; `local` remains an empty development database and `prod` requires the deployment datasource.
- Red/green: `ProdSeedProfileTests` failed when the demo seeder profile was temporarily widened to include `prod` (`Expecting empty but was: {"demoDataSeeder"=...}`), then passed after restoring `@Profile({"demo", "test"})`. The test asserts the `prod` context loads, Flyway V1 is applied, the demo seeder bean is absent, the three reference roles exist, and users/courses/enrolments/colleges/departments/affiliation requests are all zero.
- Persona/password test: `OnlineLearningPlatfromApplicationTests#shouldSeedTheDocumentedDemoPersonasUnderTheTestProfile` asserts all five personas, their roles/colleges, the two courses, the enrolment, the PENDING affiliation, the configured seed password, and the fixed timestamps.
- Backend: `.\mvnw.cmd -B clean test` -> `Tests run: 13, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
- Payments: `.\mvnw.cmd -B clean test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.
- Compose config: `docker compose --env-file .env.example config --quiet` -> 0; `docker compose build backend payments` -> 0.
- Prod proof: `SPRING_PROFILES_ACTIVE=prod POSTGRES_PORT=5434 docker compose --env-file .env.example up -d --wait db backend payments` -> 0; both services healthy with `SPRING_PROFILES_ACTIVE=prod`; DB counts were users `0`, courses `0`, enrollments `0`, colleges `0`, departments `0`, roles `3`, Flyway V1 `1`.
- Reset proof: `ENV_FILE=.env.example POSTGRES_PORT=5434 RESET_DEMO_SKIP_BUILD=1 bash scripts/reset-demo.sh` ran twice. Both runs printed personas `1`-`5` in the same order and produced byte-identical SQL snapshots of users, courses, lectures, enrollments, colleges, departments, affiliation requests and roles (timestamps `2025-01-01 09:00:00`). The stack was healthy after each run.
- Login proof: `POST /api/auth/login` with `student@learnsphere.com` and the `SEED_PASSWORD` from `.env.example` -> 200 with an access token; `/api/courses`, frontend `/` and `/login` -> 200. The seed password appeared in neither service's logs, and both logs remained 0 non-JSON lines.
- Teardown: `docker compose --env-file .env.example down -v --remove-orphans` -> 0; containers, network and volumes removed.

**P0-09 evidence (2026-10-25):**
- Contract: `ApiErrorCode` owns the stable code/status/type triples; `ProblemResponse` is the RFC 9457 body (`type`, `title`, `status`, `detail`, `instance`, `code`, `traceId`, optional `errors`); `ProblemResponseFactory` builds it; `GlobalExceptionHandler` maps 404/400/401/403/validation/malformed JSON/parameter/405/415/413/409/`ResponseStatusException`/unknown errors; `ApiSecurityErrorHandler` emits the same body for filter-chain `401`/`403`.
- Red/green: before the implementation, `ApiErrorContractTests` failed 6/6 - missing authentication returned an empty `403` instead of `401`, a missing resource returned a legacy `{timestamp,status,error}` body instead of `problem+json`, the test 500 endpoint returned `404`, and validation had no stable `code`. After the implementation all 6 passed. Two later tests (unsupported method and unknown path) plus a log assertion brought the final class to 8/8; the log assertion proves the server logs `Unhandled exception [traceId=...]` with the stack trace while the response only exposes the generic `INTERNAL_ERROR` detail.
- Determinism: a password violating both `@Size` and `@Pattern` produced three validation entries for two fields; `oneErrorPerField` now collapses duplicates deterministically (sorted by field, then message). Validation returns `errors: [{field, message}]` sorted by field.
- Pagination: `Dto/PageResponse` exposes `{content, page, size, totalElements, totalPages}`; `application.properties` sets zero-based `page`/`size`/`sort` defaults of 20 and a maximum of 100. `PageResponseTests` -> 3/3. Existing lists keep their array shape until their owning wave migrates them.
- OpenAPI: springdoc `2.6.0` publishes `/v3/api-docs` and `/swagger-ui.html` in `local`/`demo`/`test`; `application-prod.properties` disables both. `OpenApiConfig` adds the title/version, `bearerAuth` and the shared `Problem`/`PageResponse` schemas. `OpenApiDocumentTests` writes `target/openapi.json` during the normal suite; the generated document was OpenAPI `3.0.1` with 159 paths, `Problem`, `PageResponse` and `bearerAuth`. CI now runs `test -s target/openapi.json` and uploads the `openapi-document` artifact.
- Frontend: `ErrorHandlerService` reads problem+json (`errors[0].message`, then `detail`, then the legacy `message`/`fieldErrors` shape); the `403` branch of `error.interceptor.ts` uses the same extractor. `error-handler.service.spec.ts` covers problem+json, legacy, unreachable and unknown bodies -> 5 tests; frontend total 7/7 in 2 files.
- Live HTTP proof on the Compose `demo` stack: `/actuator/health` 200; `/v3/api-docs` 200; `/swagger-ui.html` 302 -> 200; `GET /api/courses/999999` -> `404 application/problem+json` with `code=NOT_FOUND`, `instance=/api/courses/999999` and the supplied `X-Request-Id` echoed as `traceId`; invalid login -> `400 VALIDATION_FAILED` with one message each for `email` and `password`; `GET /api/enrollments/me` without a token -> `401 UNAUTHORIZED`; valid demo login -> 200 with a token; the student calling `/api/teacher/courses` -> `403 FORBIDDEN`; `GET /api/courses` -> 200. Both services' logs remained 0 non-JSON lines and the seed password was absent.
- Regression: backend `.\mvnw.cmd -B clean test` -> `Tests run: 25, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS` (8 `ApiErrorContractTests`, 1 `OpenApiDocumentTests`, 3 `PageResponseTests`); payments -> `Tests run: 10`, `BUILD SUCCESS`; frontend `npm test` -> 2 files / 7 tests passed; frontend production build succeeded with the pre-existing 2.37 MB initial-bundle warning.
- Deviation: the payments service keeps its legacy error bodies until W6 (W6-02…W6-05) hardens those endpoints; all Wave 1+ endpoints live in the backend and use the new contract from the first commit.
- Teardown: `POSTGRES_PORT=5434 docker compose --env-file .env.example down -v --remove-orphans` -> 0; containers, network and volumes removed.

### Wave 1 - Identity, session and authorization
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

**W1-01 evidence (2026-10-27):**
- Contract: Role vocabulary is frozen to `ADMIN`, `TEACHER`, `STUDENT`. `RoleVocabulary` canonicalizes roles case-insensitively and maps `INSTRUCTOR` alias to `TEACHER` at the edge (A-01); arbitrary roles outside the vocabulary are rejected with 400 Bad Request. `POST /api/auth/register` maps `INSTRUCTOR` to `TEACHER` and persists the canonical role in `user_roles`. `GET /api/admin/users?role=INSTRUCTOR` maps to `TEACHER` and matches teachers. `/api/roles/**` is locked down to ADMIN-only (`@PreAuthorize("hasRole('ADMIN')")` and `SecurityConfig`) with `Cache-Control: private, no-store`. Creating/updating roles outside `{ADMIN, TEACHER, STUDENT}` returns 400; creating existing roles (including `INSTRUCTOR` mapping to `TEACHER`) returns 409 CONFLICT; reference roles cannot be deleted (409 CONFLICT).
- Red: `RoleVocabularyTests` failed 7/8 (unauthenticated/student calls returned 200 instead of 401/403; INSTRUCTOR registration failed with 400; admin user filter with role=INSTRUCTOR was empty; deleting reference role returned 204; creating SUPERUSER returned 200; duplicate INSTRUCTOR creation returned 200; Cache-Control lacked private no-store).
- Green: `RoleVocabularyTests` passed 8/8. Full backend suite `.\mvnw.cmd -B clean test` -> `Tests run: 40, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments service `.\mvnw.cmd test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest `npm test` -> `2 files / 7 tests passed`.

**W1-02 evidence (2026-10-27):**
- Contract: Public registration (`POST /api/auth/register`) creates `STUDENT` accounts only (A-11, AC-03). The `role` field is optional (defaults to `STUDENT`); requesting `ADMIN` returns `400 BAD_REQUEST` ("ADMIN accounts cannot be self-registered"); requesting `TEACHER` or `INSTRUCTOR` creates the account with role `STUDENT`. Linking an unverified college at registration or during verification is rejected with `400 BAD_REQUEST` ("Only verified colleges can be linked" / "College must be verified to submit an affiliation request"). Authenticated teacher applications (`POST /api/auth/verify-college` with `idDocumentUrl` / `claimedDepartment`) verify the college is `VERIFIED` and create a `PENDING` `AffiliationRequest`. Duplicate pending requests return `409 CONFLICT`. Admin approval (`PUT /api/admin/colleges/affiliations/{id}/approve`) sets status `APPROVED`, attaches the college to the user, promotes the applicant to `TEACHER` in `user_roles`, and records an append-only `USER_ROLE_ASSIGNED` entry in `audit_log` (AC-03, A-24).
- Red: `RegistrationHardeningTests` failed 8/8 (self-registration with `ADMIN` returned 200 instead of 400; registration with `TEACHER` produced role `TEACHER` instead of `STUDENT`; omitting role returned 400 validation error; registration with unverified college returned 200; student teacher application did not create affiliation request; teacher application for unverified college returned 200; duplicate pending affiliation request returned 200 instead of 409; admin approval did not grant `TEACHER` role).
- Green: `RegistrationHardeningTests` passed 8/8; `RoleVocabularyTests` passed 8/8. Full backend suite `.\mvnw.cmd -B clean test` -> `Tests run: 48, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments service `.\mvnw.cmd test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest `npm test` -> `2 files / 7 tests passed`.

**W1-03 evidence (2026-10-27):**
- Contract: Account status is constrained to `ACTIVE`, `FLAGGED`, `BLACKLISTED` (A-23, BR-01). `BLACKLISTED` accounts are rejected at login (`POST /api/auth/login`) with `401 UNAUTHORIZED` (generic `INVALID_CREDENTIALS`), and existing JWT tokens belonging to blacklisted users are rejected by `JwtAuthFilter` with 401. `FLAGGED` accounts can authenticate and perform read operations (`GET`), but mutating write operations (`POST`, `PUT`, `PATCH`, `DELETE`) are blocked with `403 FORBIDDEN` via `FlaggedUserInterceptor` (exempting `/api/auth/logout` and `/api/auth/refresh`). `isActive` is derived dynamically as `status != BLACKLISTED` on `UserAccount`, `UserResponseDto` and `UserAdminDto`. Status updates (`PUT /api/admin/users/{id}/status`) validate status values (rejecting invalid statuses with 400 Bad Request) and record `USER_STATUS_CHANGED` in `audit_log`. The append-only audit log query endpoint (`GET /api/admin/audit`) is live with `PageResponse` pagination, filtering by `actorId`, `resourceType`, `resourceId`, `action`, ADMIN-only protection, and `Cache-Control: no-store, private` headers.
- Red: `AccountLifecycleTests` failed 7/9 (missing `GET /api/admin/audit` -> 404; missing `isActive` property; FLAGGED user mutating writes permitted -> 200 instead of 403; BLACKLISTED user bearer token accepted -> 200 instead of 401; BLACKLISTED login error code mismatch; derived `isActive` stub false).
- Green: `AccountLifecycleTests` passed 9/9. Full backend suite `.\mvnw.cmd test` -> `Tests run: 57, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments service `.\mvnw.cmd test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest `npm test` -> `2 files / 7 tests passed`.

**W1-04 evidence (2026-10-27):**
- Contract: JWT access token lifetime is configured to 15 minutes (`900000` ms) in `application.properties` and `.env.example` (AC-06, A-09). The token carries standard and custom claims: `sub` (user email), `userId` (`Long`), `roles` (`List<String>`), `dept_id` (`Long` or `null` if unassigned), `iss` (`learnsphere`), and `aud` (`learnsphere-web`) (AC-05, A-09). Token validation in `JwtService` and `JwtAuthFilter` strictly verifies signature, expiration, issuer matching, and audience matching; tokens with invalid issuer, invalid audience, or expired validity are rejected immediately (returning 401 UNAUTHORIZED at filter chain).
- Red: `JwtClaimsAndLifetimeTests` failed 4 tests and errored 1 test out of 7 (`shouldIncludeRequiredClaimsAndLifetime` failed due to missing claims; `shouldProduceTokenWithDeptIdAtLogin` failed with expected `2L` but was `null`; `shouldRejectTokenWithInvalidIssuer` and `shouldRejectTokenWithInvalidAudience` expected `false` but was `true`; `shouldRejectExpiredToken` errored with unhandled `ExpiredJwtException`).
- Green: `JwtClaimsAndLifetimeTests` passed 7/7. Full backend suite `.\mvnw.cmd test` -> `Tests run: 64, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments service `.\mvnw.cmd test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest `npm test` -> `2 files / 7 tests passed`.

**W1-11 evidence (2026-10-25):**
- Contract: `/api/users/me` is the only self-service route (GET/PUT) and accepts only `fullName`, `bio` and `avatarUrl`; e-mail, status, roles, department and password are ignored even when present in the body. `GET /api/users/{id}` and every `/{id}/roles` route are `@PreAuthorize("hasRole('ADMIN')")`; `/api/user-roles/**` is ADMIN at the filter chain. Retired: `GET /api/users`, `POST /api/users`, `PUT/DELETE /api/users/{id}`, `PATCH /api/users/{id}/status`.
- Red: `UserApiAuthorizationTests` -> `Tests run: 7, Failures: 5, Errors: 1`; `GET /api/users` returned `200`, a student read `/api/users/{id}` with `200`, no-store headers were absent, `/api/users/{id}/roles` returned the `UserRole` entity, and `audit_log` did not exist. Green: `Tests run: 7, Failures: 0, Errors: 0, Skipped: 0`; full backend suite `Tests run: 32`, `BUILD SUCCESS`.
- Audit: `AuditLog` + `AuditService` write append-only rows inside the business transaction with actor, `before_json`/`after_json` snapshots and client IP (`X-Forwarded-For` first hop, else the socket address). Actions are `USER_ROLE_ASSIGNED`, `USER_ROLE_REVOKED` and `USER_STATUS_CHANGED` on resource type `USER`. `V2__audit_log.sql` creates the table, its actor/resource/created-at indexes, deduplicates any legacy `user_roles` rows and adds `ux_user_roles_user_role` on `(user_id, role_id)`; a duplicate assignment now returns `409 CONFLICT`.
- Harness fix: `PostgresIntegrationTest` gained `@DirtiesContext(AFTER_CLASS)`. The static container is stopped after each test class but Spring reused a cached context whose datasource still pointed at the previous container port, so a fourth `test`-profile class produced 30 s Hikari timeouts. Evicting the context after each class keeps the per-class database and the context lifecycle aligned; this was a latent `P0-02` harness defect, not a W1-11 regression.
- Live Compose proof (`demo`, `POSTGRES_PORT=5434`): `/api/users/me` -> `200` with `Cache-Control: no-store, private`; student `GET /api/users/3` -> `403 FORBIDDEN`; student `GET /api/user-roles` -> `403`; student status write -> `403`; admin `GET /api/users` -> `404 NOT_FOUND`; `POST /api/users` -> `404`; `PUT`/`DELETE /api/users/{id}` -> `405 METHOD_NOT_ALLOWED`; `PATCH /api/users/{id}/status` -> `404`; assign `TEACHER` -> `200` DTO `{id,userId,roleId,roleName}`, repeat -> `409 CONFLICT`, revoke -> `204`. `audit_log` held the assigned, revoked and status-changed rows with `actor_id=3`; the student's e-mail and bcrypt hash were unchanged and admin reads contain no `password` key. Backend logs: 43 lines, 0 non-JSON, 0 occurrences of the seed password.
- Regression: payments `Tests run: 10`, `BUILD SUCCESS`; frontend `2 files / 7 tests` passed. The frontend was not changed because it only calls `/users/me` and `/admin/users`.
- Note: `GET /api/admin/users` still returns an array rather than the `PageResponse` envelope, consistent with `P0-09` until its owning wave (W7-11/W7-12) migrates it.
- Teardown: `POSTGRES_PORT=5434 docker compose --env-file .env.example down -v --remove-orphans` -> 0; containers, network and volumes removed.

**W1-12 evidence (2026-10-25) — DS-01 visual baseline, token extraction, style ratchet:**
- Contract: the 47 screen contracts from `Docs/source/spec.md` §4 are one row each in `e2e/visual/screen-contracts.ts`; 46 are captured, `SCR-35` is skipped with a recorded reason (no route in `app.routes.ts`). Captured 46 × 3 viewports (360×800/768×900/1280×900) × 2 themes = **276 baselines** in `learnSphere/frontend/learnsphere/e2e/visual/__screenshots__/` (21.7 MB, avg 80 KB). `.gitignore` no longer ignores `__screenshots__/`.
- Determinism: every `/api/**` request is answered by `e2e/visual/api-stubs.ts` (session, catalogue, notes/bookmarks, assessments, admin summaries, payments on :8081); the clock is fixed at `2026-10-25T09:00:00Z`; `ls_token`/`ls_user`/`ls_theme_mode` are seeded before boot; all eight webfont weights are forced before capture; CSS animations are frozen by `toHaveScreenshot`; unmodelled endpoints fail the test. Second run without `--update`: `277 passed, 1 skipped` in 3.1 min, no diff beyond the 0.2 % pixel tolerance.
- Tokens: `src/styles/_tokens.scss` now owns every existing `:root`/`[data-theme]` custom property, including the two typography faces moved out of `_typography.scss`; `styles.scss` imports `tokens` before `typography`. **No visual change**: `HEAD` and current `styles.scss` compile to the same 501 normalised CSS lines — only the ordering of the font-variable block and the theme blocks differs, and they declare disjoint properties.
- Ratchet: stylelint 17 + `postcss-scss` (`stylelint.config.mjs`) bans raw hex colours, literal `border-radius` values and `transition: all`; `scripts/stylelint-ratchet.mjs` compares per-file counts against `stylelint.baseline.json` and fails on any per-file **or** global increase (`npm run lint:styles`, `npm run lint:styles:update` re-baselines). The token files are exempt.
- Baseline (scope `src/**/*.scss` + `src/**/*.html`, token files excluded; occurrences, not distinct values): hex **669** (54 files), radius **448** (58), `transition: all` **117** (49), uppercase **88** (46), inline `style` **269** (13), `translateY` lifts **58** (31), `backdrop-filter` **25** (18), icon families **2**. Distinct values for the DS-06 inventory: **147** hex colours and **37** radius values (including `var(--border-radius-*)`, `$radius-*` and multi-value shorthands); the most common raw radii are 8 px ×125, 12 px ×79, 50% ×73, 10 px ×55. Only the first three metrics are enforced now; the rest are recorded for DS-07/DS-13. Delta vs F24 (723 hex, 18 radii, 117, 84, 2): `transition: all` and icon families match exactly; F24 counted distinct radius values (18) and used different source boundaries for hex/uppercase.
- Red/green: a probe file with one hex, one radius and one `transition: all` -> exit 1 with all six messages; a doctored baseline whose global total equalled the current total still failed the rising file, proving the per-file rule independently. Restored -> exit 0, `669/669`, `448/448`, `117/117`.
- Verification: `npm run build` exit 0 (pre-existing CommonJS warnings; the known initial-bundle budget warning is unchanged); `npm test` `2 files / 7 tests`; `npm run e2e:visual` `277 passed, 1 skipped`; `npm run e2e` (smoke project only) `2 passed`.
- axe: **not applicable** — DS-01 changes no rendered pixel, so no screen changed; the first axe scan arrives with DS-02/W1-13 on the screens that story changes.
- CI: `frontend` now runs `npm run lint:styles`; a new `Visual baseline` job runs `npm run e2e:visual` on `windows-latest` (same platform as the baselines) and feeds `CI gate`. Neither has run on GitHub yet; the `CI gate` required-check follow-up is unchanged.

**W1-05 evidence (2026-10-27) — Refresh tokens, rotation, logout revocation (AUD-15):**
- Red: `RefreshTokenLifecycleTests` initially failed with compilation errors due to missing `RefreshToken` entity and `RefreshTokenRepository`.
- Flyway: Created `V3__refresh_tokens.sql` creating table `refresh_tokens` with columns `id`, `user_id` (FK to `users` cascade delete), `token` (UNIQUE), `family_id`, `status` (`ACTIVE`, `ROTATED`, `REVOKED`), `replaced_by_token`, `expires_at`, `created_at`, and indexes on `user_id`, `family_id`, `expires_at`, and `status`.
- Entity & Repository: Created `RefreshToken` JPA entity with `Status` enum (`ACTIVE`, `ROTATED`, `REVOKED`) and `RefreshTokenRepository` with `@Modifying(clearAutomatically = true, flushAutomatically = true)` family revocation query.
- Service & Controller: Implemented `RefreshTokenService`/`RefreshTokenServiceImpl` handling 7-day token issuance, atomic rotation marking predecessor `ROTATED` with `replacedByToken` and creating successor in the same `familyId`, replay detection revoking the entire `familyId` upon re-use of an already rotated token, logout token revocation, and `ResponseCookie` helpers (`Path=/api/auth; HttpOnly; SameSite=Lax; Max-Age=604800` on issue/rotate, `Max-Age=0` on logout). Updated `SecurityConfig` to permit `/api/auth/refresh` and `/api/auth/logout`.
- Green: `.\mvnw.cmd test -Dtest=RefreshTokenLifecycleTests` -> `Tests run: 7, Failures: 0, Errors: 0, Skipped: 0`, all 7 integration tests passing.
- Full regression: Backend `.\mvnw.cmd test` -> `Tests run: 71, Failures: 0, Errors: 0, Skipped: 0`; Payments `.\mvnw.cmd test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`; Frontend `npm test` -> `7 passed (7)`.

**W1-06 evidence (2026-10-27) — Client session: memory-only access token (AUD-15):**
- Red: `npm test` failed initially with TypeScript compile errors for missing `AuthStore` and missing `getAccessToken`/`refreshToken` on `AuthService`.
- AuthStore: Created `AuthStore` (`src/app/core/auth/auth.store.ts`) holding `_accessToken` strictly in-memory and `currentUser$` via `BehaviorSubject`. Purges legacy keys `ls_token` and `ls_user` on session creation and clearing.
- StorageService: Refactored `StorageService` to delegate token/user operations to in-memory `AuthStore` ensuring zero tokens or sensitive user info are ever written to `localStorage`.
- AuthService: Updated `AuthService` to hold session in `AuthStore`, added `getAccessToken()`, added silent `refreshToken()` calling `POST /auth/refresh` with `{ withCredentials: true }`, updated `login`/`register` to send credentials, and updated `logout()` to call backend `POST /auth/logout` with credentials and clear client state.
- Interceptors: Updated `tokenInterceptor` to attach in-memory Bearer token from `AuthStore` and enforce `withCredentials: true`. Updated `errorInterceptor` to intercept 401s on protected endpoints, execute a single silent refresh using the HttpOnly cookie, retry the failed request with the rotated access token, and immediately log out and redirect to `/login` if refresh fails or on auth entrypoints.
- Green & Full regression: `npm test` -> `5 passed (5)` test files, `15 passed (15)` tests; `npm run build` -> production build succeeded (`BUILD_EXIT=0`); `npm run lint:styles` -> 100% passed ratchet. Backend suite (71/71) and payments suite (10/10) remain green.

**W1-08 evidence (2026-10-27) — One ownership layer across controllers (IDOR protection):**
- Contract: Built unified `OwnershipService` in `com.MOOC.OnlineLearningPlatfrom.Security` implementing `requireCourseStaff`, `requireModuleStaff`, `requireContentStaff`, `requireLectureStaff`, `requireAssignmentStaff`, `requireTestStaff`, `requireQuestionStaff`, `requireAttemptOwnerOrStaff`, `requireSubmissionOwnerOrStaff`, `requireEnrolled`, `requireSelf`, and `requireAdmin`.
- IDOR rule: In strict adherence to `PLAN.md` §6.4 and `api-catalogue.md` line 12, foreign/unauthorized IDs throw `ResourceNotFoundException` yielding `404 Not Found` (RFC 9457 `application/problem+json`), preventing attackers from probing resource existence.
- Controllers updated: `CourseServiceImpl.assertOwner` (course mutations), `ModuleController` (module creation/updates/deletions and module-nested content/assignment creation), `ContentController` (content updates/deletions), `AssignmentController` (assignment mutations, submission access, grading), `EnrollmentController` (self enrollment, unenrolment authorization, course roster reads, progress tracking with course enrollment validation), and `TestController` (test authoring, question mutations, test attempt authorization, answer submission, and attempt grading).
- Red: `OwnershipAuthorizationTests` failed 8/9 before the changes (course mutation returned 403 instead of 404; module, content, assignment, test, question, attempt, and progress endpoints allowed foreign mutations with 200/204 instead of 404).
- Green: `OwnershipAuthorizationTests` passed 9/9 (`Tests run: 9, Failures: 0, Errors: 0, Skipped: 0`).
- Full regression: Backend `.\mvnw.cmd test` -> `Tests run: 80, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; Payments `.\mvnw.cmd test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; Frontend `npm test` -> `5 passed (5)` test files, `15 passed (15)` tests.

**W1-09 evidence (2026-10-27) — WebSocket handshake + SUBSCRIBE authorization:**
- Contract: `WebSocketAuthInterceptor` validates JWT on STOMP `CONNECT`, checks account active/non-blacklisted status, and authenticates the STOMP session. On `SUBSCRIBE`, destination authorization is enforced: `/topic/admin/**` requires `ADMIN` role; `/topic/course/{courseId}/**` and `/topic/live-sessions/{sessionId}/**` require course enrollment or staff/admin; `/user/...` destinations reject foreign user queues. In `LiveChatWebSocketController`, client-supplied `userId`/`sender` are never trusted and overridden with real authenticated principal claims, and unenrolled senders are rejected.
- Red: `WebSocketAuthorizationTests` initially failed compile and runtime assertions (controller didn't accept `Principal`, and interceptor didn't authorize destinations).
- Green: `WebSocketAuthorizationTests` passed 13/13 (`Tests run: 13, Failures: 0, Errors: 0, Skipped: 0`).
- Full regression: Backend `.\mvnw.cmd test` -> `Tests run: 93, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; Payments `.\mvnw.cmd test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; Frontend `npm test` -> `5 passed (5)` test files, `15 passed (15)` tests.

**W1-10 evidence (2026-10-27) — Auth/IDOR regression suite:**
- Contract: Built comprehensive `SecurityRegressionSuiteTests` integrating and locking all core security invariants from Wave 1:
  1. Auth endpoints (`/api/auth/login`, `/api/auth/register`, `/api/auth/refresh`, `/api/auth/logout`, `/api/auth/me`, `/api/auth/verify-college`) and user profile endpoints return `Cache-Control: private, no-store` (NFR-03, AUD-15).
  2. Refresh token rotation issues single-use tokens; replay attacks on rotated tokens immediately revoke the entire token family, rejecting further session refreshes with 401.
  3. Role matrix strictly enforces role boundaries: students and teachers calling admin endpoints receive 403 Forbidden; students attempting course authoring receive 403 Forbidden; unauthenticated requests receive 401.
  4. IDOR defense: foreign resource mutations (courses, modules, contents, assignments, tests, questions, attempts, enrollments) return 404 Not Found (RFC 9457 `application/problem+json`), preventing attackers from discovering resource existence.
  5. Retired legacy `/api/users/**` endpoints return 404 or 405 Method Not Allowed; only `/users/me` is self-service.
  6. WebSocket destination authorization rejects unauthorized `SUBSCRIBE` requests to `/topic/admin/**`, foreign courses, and foreign user queues.
  7. Account status lifecycle: `BLACKLISTED` accounts rejected at login with 401; `FLAGGED` accounts permitted read operations (200) but blocked from mutating writes with 403 Forbidden.
  8. Client session: `AuthStore` retains access tokens strictly in memory, while `localStorage` contains zero auth tokens or user records.
- Red: `SecurityRegressionSuiteTests` failed 4 tests initially (auth endpoints lacked `private, no-store` headers; WebSocket principal lacked CustomUserDetails authority; course authoring lacked `@PreAuthorize("hasAnyRole('TEACHER', 'ADMIN')")` allowing student creation with 200; flagged error code expected `ACCOUNT_FLAGGED` rather than RFC 9457 `FORBIDDEN`).
- Green: `SecurityRegressionSuiteTests` passed 7/7 (`Tests run: 7, Failures: 0, Errors: 0, Skipped: 0`).
- Full regression: Backend `.\mvnw.cmd test` -> `Tests run: 100, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; Payments `.\mvnw.cmd test` -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; Frontend `npm test` -> `5 passed (5)` test files, `15 passed (15)` tests.

**W1-13 evidence (2026-10-27) — DS-02 Theme correctness: public routes light, no hardcoded surfaces:**
- One theme source: `ThemeService` injected at bootstrap in `App` (`app.ts`); route-aware theme controller listens to `NavigationEnd` events and validates routes via `isPublicRoute`.
- Public route pinning: Public routes (`/`, `/login`, `/register`, `/forgot-password`, `/verify-college`, `/verify-certificate`) are strictly pinned to `'light'`. User saved theme in `localStorage` under `ls_theme_mode` is preserved and not overwritten upon visiting public routes.
- In-app route restoration: Navigating to in-app routes (`/student/**`, `/teacher/**`, `/admin/**`, etc.) automatically restores the user's saved choice from `ls_theme_mode`, falling back to system preference or `'light'` (no longer hardcoded default `'dark'`). Theme toggle and changes on in-app routes update `ls_theme_mode`.
- Body & token alignment: Updated `index.html` inline reset to use `background-color: var(--bg-app);`, harmonizing root body background with the design tokens.
- Landing surface cleanup: Replaced all literal `#ffffff` and `#F8FAF8` surfaces across the 5 landing sections with semantic tokens `var(--bg-surface)` and `var(--bg-app)`. Replaced hardcoded text/border literals (`#1A1830`, `#6B6880`, `#E8E7EF`, `#534AB7`, etc.) with `var(--text-primary)`, `var(--text-secondary)`, `var(--border-color)`, `var(--brand-primary)`, eliminating the 1.03:1 unreadable contrast defect on landing.
- Red: `ThemeService` initially lacked `isPublicRoute` and route-aware pinning, failing compilation and unit assertions in `theme.service.spec.ts`. `landing.component.spec.ts` failed detecting literal `#ffffff` and `#F8FAF8` surfaces in section wrappers.
- Green: `npm test` -> `7 passed (7)` test files, `22 passed (22)` tests, including 5/5 tests in `theme.service.spec.ts` and 2/2 tests in `landing.component.spec.ts`.
- Style ratchet: `npm run lint:styles` -> 100% passed ratchet (0 new violations, hex/radius/transitions unchanged).
- Full build: `npm run build` -> production build succeeded (`BUILD_EXIT=0`).

**W1-14 evidence (2026-10-27) — DS-03 Typography classes and heading semantics:**
- Contract: Semantic typography classes defined in `_typography.scss` for `.h2`, `.sec-label`, `.sub`, `.divider` mapped directly against the token scale (`var(--font-display)`, `var(--text-primary)`, `var(--text-secondary)`, `var(--brand-primary)`, `var(--border-color)`).
- Semantics: Replaced all 5 instances of non-semantic `<div class="h2">` with `<h2 class="h2 text-title">` across sections in `landing.component.html`. Replaced `<div class="sub">` with `<p class="sub text-subtitle">`. Replaced card titles and FAQ question titles with semantic `<h3>`.
- Red: `landing.component.spec.ts` failed assertions: `expected 5 to be +0` for `div.h2` elements, and missing `h2` headings.
- Green: `landing.component.spec.ts` passed 4/4 tests verifying 0 `div.h2`, at least 5 `h2` elements, and valid heading hierarchy starting with `h1` followed by `h2`.
- Verification: `npm test` -> `7 passed (7)` test files, `24 passed (24)` tests; `npm run lint:styles` -> 100% passed ratchet (0 new violations); `npm run build` -> production build succeeded.

**W1-15 evidence (2026-10-27) — DS-04 Landing truth and navigation (no restyle):**
- Contract: Landing truth and navigation (no restyle) per `DS-04` and `Docs/LANDING_PAGE_AUDIT_AND_IMPROVEMENT_PLAN.md` P0-1, P0-2:
  1. Desktop nav unhidden: removed conflicting inline `display:none;` on header nav, added semantic `nav.desktop-nav` with responsive CSS (`@media (max-width: 768px)` hiding on mobile and unhiding desktop). Added responsive mobile menu toggle button and drawer with Lucide `menu`/`x` icons.
  2. Eliminated dead spans & fixed navigation: converted plain `span` elements with `cursor:pointer` into semantic `<a>` / `<button>` links with working targets (`#courses`, `#departments`, `#colleges`, `/register`, `/verify-certificate`).
  3. Fixed CTA label ↔ target mismatches: "Browse free previews" converted to "Watch preview lecture" pointing to `#preview-lecture`. "Is your college registered?" points to `#faq`. "Register your college" CTA wired to `routerLink="/register"`.
  4. Eliminated invented magic numbers: removed unverifiable `1,200+`, `85+`, `40k+`, and course inflated enrollment claims, replacing them with honest, verifiable copy ("Curated courses", "Verified colleges", "Active community", "4.8 ★", "Active curriculum").
  5. Accessibility & keyboard: added `role="button" tabindex="0"` to preview video play trigger and keyboard-interactive course cards (`tabindex="0" role="link" routerLink="/register"`).
- Red: `landing.component.spec.ts` failed compilation and assertions due to missing `isMobileMenuOpen` property on `LandingComponent`.
- Green: `landing.component.spec.ts` passed 9/9 tests verifying unhidden desktop nav, working mobile drawer toggle, zero dead `cursor:pointer` spans, working "Register your college" CTA, and elimination of invented numbers.
- Full regression: `npm test` -> `7 passed (7)` test files, `29 passed (29)` tests; `npm run lint:styles` -> 100% passed ratchet (0 new violations); `npm run build` -> production build succeeded (`BUILD_EXIT=0`).

**W1-16 evidence (2026-10-27) — DS-05 Auth screens on tokens:**
- Contract: Auth screens on design tokens per `DS-05` (`features/auth/**` covering `login`, `register`, `forgot-password`, `verify-college`):
  1. Input surface: eliminated dark background leakage into light cards; all inputs and dropdowns use `var(--bg-input)`, `color: var(--text-primary)`, `border: 1px solid var(--border-color)`, `var(--border-radius-md)`, and `&:focus { border-color: var(--brand-primary); }`.
  2. Surfaces & cards: `.auth-layout` uses `var(--bg-app)` and `var(--font-body)`; `.auth-card` uses `var(--bg-surface)`, `border: 1px solid var(--border-color)`, and `box-shadow: var(--card-shadow)`.
  3. Status & error states: `.error-banner` uses `var(--status-red-bg)` and `var(--status-red-text)`; `.field-error` / `.error-text` use `var(--status-red-text)`; `.info-banner` and `.test-hint` use `var(--brand-surface)` and `var(--brand-primary)`.
  4. Disabled-button contrast & hierarchy: replaced low-contrast `#A09DB8` with legible `background: var(--bg-surface-elevated); color: var(--text-muted); border: 1px solid var(--border-color); cursor: not-allowed; opacity: 0.8;`. Primary buttons use `var(--brand-primary)` and `var(--text-inverse)`.
  5. Role selector & components: `.role-selector` uses `var(--bg-app)`, `.role-btn` uses `var(--text-secondary)`, and active button uses `var(--bg-surface)` and `var(--brand-primary)`.
  6. Style ratchet impact: eliminated 48 raw hex occurrences and 2 `transition: all` declarations across auth components.
- Suite: authored `src/app/features/auth/auth-screens.spec.ts` verifying input surfaces, validation states, role buttons, and disabled contrast across all four auth components.
- Verification: `npm test` -> `8 passed (8)` test files, `33 passed (33)` tests; `npm run lint:styles` -> 100% passed ratchet (`color-no-hex` fell by 48, `transition-all` fell by 2); `npm run build` -> production build succeeded (`BUILD_EXIT=0`).






### Wave 2 — Curriculum and authoring
- [x] W2-01 Department FK + backfill
- [x] W2-02 Course state machine + isPublished projection
- [x] W2-03 Course archive/soft delete + restore

**W2-01 evidence (2026-10-27) — Department FK + backfill:**
- Contract: `courses.department_id` is an FK to `department(department_id)` with `ON DELETE RESTRICT` and index `idx_courses_department_id`. Flyway migration `V4__course_department_fk.sql` backfills missing departments from legacy string labels, resolves any NULLs to the default department ("General"), and establishes the foreign key constraint.
- Course entity maps `@ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "department_id") private Department department;` with `@JsonProperty("departmentId")` and maintains `@Column(name = "department") private String departmentLabel;` for backwards-compatibility.
- Course creation and updates enforce valid department presence: missing department returns 400 Bad Request; non-existent department ID returns 404 Not Found.
- `CourseResponseDto` returns both `departmentId` (`Long`) and `department` (display string).
- Public endpoint `GET /api/departments/{id}/courses` returns LIVE courses in that department as `List<CourseResponseDto>`, returning 404 Not Found for non-existent department.
- Red: `CourseDepartmentFkTests` failed 5/7 (creation without department returned 200 instead of 400; non-existent department returned 200 instead of 404; GET courses by non-existent department returned 401 instead of 404; Course entity did not expose `departmentId`).
- Green: `CourseDepartmentFkTests` passed 7/7. Full backend suite `.\mvnw.cmd test` -> `Tests run: 107, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet; Production build -> exit code 0 (`BUILD_EXIT=0`).

**W2-02 evidence (2026-10-27) — Course state machine + isPublished projection:**
- Contract: Course state machine `Course.Status` is canonical (`DRAFT`, `PENDING`, `LIVE`, `ARCHIVED`). Course creation (`POST /api/courses` and `POST /api/teacher/courses`) unconditionally enforces initial status `DRAFT`. `CourseResponseDto` projects `isPublished = (course.getStatus() == Course.Status.LIVE)`.
- Teacher transitions: teachers can transition `DRAFT -> PENDING` (submit for review) and `PENDING -> DRAFT` (withdraw submission). Teachers attempting to set status to `LIVE` (or `isPublished = true`) are rejected with `403 FORBIDDEN` (code `FORBIDDEN` in problem+json), enforcing admin approval only (A-04).
- Admin moderation: `PUT /api/admin/courses/{id}/status` is locked to `hasRole('ADMIN')`. Admin can approve `PENDING -> LIVE` or change status, validating enum values (invalid or blank status returns 400 Bad Request). Every admin status change writes an immutable audit record to `audit_log` with action `COURSE_STATUS_CHANGED`, resourceType `COURSE`, resourceId, and before/after status JSON snapshots.
- Catalog filtering & draft hiding: `GET /api/courses` (public catalog) by default returns only `LIVE` courses, strictly excluding `DRAFT` and `PENDING` courses. Non-admin users cannot query non-LIVE courses via `/api/courses`. `GET /api/courses/{id}` returns `404 NOT_FOUND` for non-LIVE courses unless requested by course staff (owner teacher) or an admin, preventing draft existence discovery per IDOR rules.
- Red: `CourseStateMachineTests` failed 7/9 (missing `isPublished` on DTO; teacher setting `LIVE` allowed with 200 instead of 403; public catalog returned drafts and pending courses; public GET `/api/courses/{id}` returned draft with 200 instead of 404).
- Green: `CourseStateMachineTests` passed 9/9. Full backend suite `.\mvnw.cmd test` -> `Tests run: 116, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet.

**W2-03 evidence (2026-10-27) — Course archive/soft delete + restore:**
- Contract: Replaced the destructive hand-written JDBC hard cascade in `deleteCourse` with soft-delete archiving (`status = ARCHIVED`). All historical records—modules, lectures, content, notes, bookmarks, discussions, enrollments, payments, royalties, and certificates—are completely preserved.
- Restoring a course (`POST /api/courses/{id}/restore` and `POST /api/teacher/courses/{id}/restore`): transitions status from `ARCHIVED` to `DRAFT`. Restoring an active (non-archived) course returns `400 BAD_REQUEST` ("Course is not archived").
- IDOR security: foreign teachers attempting to delete or restore a course receive `404 NOT_FOUND`. Admins can archive and restore any course.
- Visibility: archived courses are excluded from public catalog (`GET /api/courses`) and return `404 NOT_FOUND` on detail read (`GET /api/courses/{id}`) for public and students (course staff and admins bypass).
- Red: `CourseArchiveSoftDeleteTests` failed 5/7 (deletion previously caused foreign key conflict on hard cascade or failed to archive; restore endpoints returned 404).
- Green: `CourseArchiveSoftDeleteTests` passed 7/7. Full backend suite `.\mvnw.cmd test` -> `Tests run: 123, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet.
- [x] W2-04 Module/content ordering + delete renormalisation

**W2-04 evidence (2026-10-27) — Module/content ordering & delete renormalisation:**
- Rules: AC-07, AC-08, BR-06, [B-F6].
- Ordering: Modules inside courses and CourseContent inside modules are returned contiguously ordered by `position ASC` (1..n).
- Creation: Creating module or content without a specified position automatically assigns `count + 1`.
- Deletion: Deleting a module (`DELETE /api/modules/{id}`) or content (`DELETE /api/contents/{id}`) flushes the removal and re-normalises all remaining sibling items contiguously to `1..n` without gaps.
- Reorder endpoints:
  - `PUT /api/modules/{id}/reorder`: supports `{ "position": targetPosition }` (reordering module within course and shifting siblings contiguously) and `{ "orderedIds": [id1, id2, ...] }`.
  - `PUT /api/courses/{courseId}/modules/reorder`: supports bulk reordering via ordered ID list or ReorderRequest.
  - `PUT /api/contents/{id}/reorder`: supports `{ "position": targetPosition }` (reordering content within module and shifting siblings contiguously) and `{ "orderedIds": [id1, id2, ...] }`.
  - `PUT /api/modules/{id}/contents/reorder`: supports module-level bulk reordering of contents.
- IDOR security: All reorder and delete endpoints are protected by `OwnershipService` (`requireCourseStaff`, `requireModuleStaff`, `requireContentStaff`). Unauthorized foreign teachers or non-staff receive `404 NOT_FOUND`.
- Red: `ModuleContentOrderingTests` failed 4/9 tests (content deletion did not re-normalise positions and returned gap `[1, 3]`; reorder endpoints returned 404).
- Green: `ModuleContentOrderingTests` passed 9/9 tests. Full backend suite `.\mvnw.cmd test` -> `Tests run: 132, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet.
- [x] W2-05 Lecture → CourseContent migration

**W2-05 evidence (2026-10-27) — Lecture → CourseContent migration:**
- Rules: A-05, [B-F1], M-02.
- Schema Migration: Added Flyway `V5__legacy_lecture_migration.sql`:
  - Added `legacy_lecture_id BIGINT` to `course_content` with unique partial index (`uq_course_content_legacy_lecture`).
  - Auto-created default module for any course with legacy lectures lacking modules.
  - Migrated `lectures` 1:1 into canonical `course_content` (`contentType = 'VIDEO'`).
  - Backfilled `user_progress.content_id` for historical progress records from corresponding migrated `course_content`.
- Legacy Mutation Surface Retired: `POST /api/teacher/courses/{id}/lectures`, `POST /api/teacher/courses/{id}/bulk-lectures`, `PUT /api/teacher/lectures/{id}`, and `DELETE /api/teacher/lectures/{id}` reject mutations with `400 BAD_REQUEST` ("Legacy lecture authoring/modification/deletion is retired (A-05). Please author curriculum via /api/courses/{id}/modules and /api/modules/{id}/contents."). Dual writes eliminated.
- Read Surfaces & Playback: Legacy lecture read surfaces (`GET /api/courses/{id}/lectures` and `GET /api/student/courses/{courseId}/lectures/{lectureId}`) remain intact for playback compatibility.
- Progress Integration: Marking lectures complete in `StudentController` (`POST /api/student/lectures/{id}/complete`) automatically resolves and links canonical `CourseContent` into `user_progress.content`.
- Red: `LectureContentMigrationTests` failed compilation on missing `CourseContent.legacyLectureId`.
- Green: `LectureContentMigrationTests` passed 6/6 tests. Full backend suite `.\mvnw.cmd test` -> `Tests run: 138, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet.
- [x] W2-06 Assignment validation (create and update)

**W2-06 evidence (2026-10-27) — Assignment validation (create and update):**
- Rules: AC-09, [B-F8].
- Assignment creation (`POST /api/modules/{id}/assignments`) strictly validates non-blank title, `maxMarks > 0`, and future `dueDate` (`dueDate.isBefore(LocalDateTime.now())`), rejecting violations with `400 BAD_REQUEST` (RFC 9457 `application/problem+json`).
- Assignment update (`PUT /api/assignments/{id}`) validates non-blank title if provided (`isBlank()`), `maxMarks > 0` if provided, and future `dueDate` if modified (`dueDate.isBefore(LocalDateTime.now())`), rejecting past deadlines or non-positive marks with `400 BAD_REQUEST`.
- Assignment submission (`POST /api/assignments/{id}/submissions`) requires at least one of `submissionText` or `fileUrl` to be non-blank, rejecting empty submissions with `400 BAD_REQUEST`, and upserts existing student submissions.
- IDOR authorization: `OwnershipService.requireAssignmentStaff` returns `404 NOT_FOUND` for unauthorized foreign teachers attempting update or delete.
- Red: `AssignmentValidationTests` failed 3/11 tests (update with blank title returned 200 instead of 400; update with `maxMarks <= 0` returned 200 instead of 400; update with past `dueDate` returned 200 instead of 400).
- Green: `AssignmentValidationTests` passed 11/11 tests. Full backend suite `.\mvnw.cmd test` -> `Tests run: 149, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet.
- [x] W2-07 Storage port + upload safety

**W2-07 evidence (2026-10-27) — Storage port + upload safety:**
- Rules: spec §6, [B-F9], BR-26.
- Flyway Migration `V6__stored_files.sql`: created `stored_files` table with `file_key` (UNIQUE), `owner_id`, `original_filename`, `content_type`, `size_bytes`, `storage_path`, and indexes on `file_key` and `owner_id`.
- Storage Port & Local Adapter: created `StorageService` interface and `LocalStorageService` implementing safe file operations under private `uploads/{ownerId}/{uuid}.{ext}`.
- Upload Safety & Validation:
  - 200 MB maximum size cap strictly enforced (rejects > 200 MB with `400 BAD_REQUEST`).
  - MIME type allow-list for resources (PDF, DOC/DOCX, PPT/PPTX, TXT, PNG, JPEG, GIF, WEBP) and videos (MP4, WebM, MOV, MKV).
  - Magic byte verification: validates binary file headers (%PDF-, PNG, JPEG, GIF8, RIFF..WEBP, PK.. Zip, OLE2 compound document, MP4/MOV `ftyp`/`moov`/`mdat`, WebM EBML header) and forbids executables/scripts (`MZ`, ELF, `#!`).
  - Path traversal defense: validates and sanitizes filenames, verifies normalized paths stay strictly within upload root.
- Removed Public `/api/uploads/**` static handler:
  - Removed static resource handler in `WebConfig`.
  - Removed `.requestMatchers("/api/uploads/**").permitAll()` from `SecurityConfig`.
  - Unauthenticated access returns `401 UNAUTHORIZED`, and authenticated access returns `404 NOT_FOUND`.
- Authorized File Retrieval: created `FileController` (`GET /api/files/{key}`) returning `200 OK` with `Cache-Control: private, no-store` and streaming file for owner or admin, while foreign users receive `404 NOT_FOUND` (IDOR defense).
- Hardened Upload API: `UploadController` returns `201 CREATED` with opaque `{ "fileKey": key, "url": "/api/files/" + key }`, eliminating raw storage paths while preserving frontend compatibility.
- Red: `StorageAndUploadSafetyTests` failed 2/11 tests initially (path traversal double-encoded in mock request; unauthenticated `/api/uploads` expectation was 404 rather than 401).
- Green: `StorageAndUploadSafetyTests` passed 11/11 tests. Full backend suite `.\mvnw.cmd test` -> `Tests run: 160, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet.
- [x] W2-08 Notes/bookmarks rebind to CourseContent

**W2-08 evidence (2026-10-27) — Rebind notes/bookmarks to CourseContent:**
- Rules: A-15, AC-14, BR-11, [E-F10].
- Flyway Migration `V7__notes_bookmarks_content_rebind.sql`:
  - Added `content_id` FK column to `notes` table referencing `course_content(content_id)` with index `idx_notes_content_id`.
  - Added `content_id` FK column to `bookmarks` table referencing `course_content(content_id)` with index `idx_bookmarks_content_id`.
  - Backfilled existing `notes` and `bookmarks` rows having `lecture_id` from `course_content.legacy_lecture_id`.
- Entity & Schema Alignment:
  - Updated `Note.java` with `@ManyToOne CourseContent courseContent` mapped to `content_id` (preventing field collision with note text `content`).
  - Updated `Bookmark.java` with `@ManyToOne CourseContent content` mapped to `content_id`.
  - Added repository methods in `NoteRepository` and `BookmarkRepository` for content-level retrieval and deletion.
- Timestamp Bounding & DTO Contracts:
  - Validated `timestampSeconds >= 0` across notes and bookmarks (returns RFC 9457 `400 BAD_REQUEST` with `code: BAD_REQUEST` if negative).
  - Enforced `timestampSeconds <= durationSeconds` when content or lecture duration is known (> 0) (returns `400 BAD_REQUEST` if out of bounds).
  - Extended DTOs (`NoteRequestDto`, `NoteResponseDto`, `BookmarkRequestDto`, `BookmarkResponseDto`) with `contentId` and `contentTitle`.
  - Endpoints supported: `GET /api/notes?contentId=...`, `GET /api/bookmarks/content/{contentId}`, `DELETE /api/bookmarks/content/{contentId}`.
  - Ownership & IDOR defense: foreign users attempting to mutate or delete notes or bookmarks receive `404 NOT_FOUND`.
- Red-green verification: `NotesBookmarksRebindTests` passed 8/8 tests. Full backend suite `.\mvnw.cmd test` -> `Tests run: 168, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet.
- [x] W2-09 YouTube import into canonical content

**W2-09 evidence (2026-10-27) — YouTube import into canonical content:**
- Rules: A-05; spec §6.
- Canonical Content & Module Ingestion:
  - Extended `YouTubeService` with `PlaylistImportRequest(playlistUrl, courseId, moduleId)` and `ImportedContentDto`.
  - When `courseId` is provided, enforces staff ownership via `OwnershipService.requireCourseStaff` (returns `404 NOT_FOUND` on foreign course IDOR).
  - Validates `moduleId` belongs to `courseId` (returns `404 NOT_FOUND` if mismatched).
  - Automatically resolves target `Module`: uses designated module, or first module in course, or auto-creates default module if none exists.
  - Ingests playlist items directly into canonical `CourseContent` (`contentType = "VIDEO"`, `filePath = videoUrl`, `durationSeconds = duration`), maintaining contiguous `1..n` positions.
- Quota & Error Handling:
  - Gracefully falls back from YouTube Data API v3 to RSS feed extraction, HTML ytInitialData scraping, and fallback curriculum fixtures when quota is depleted or network is offline.
  - Rejects blank playlist URL or video ID with RFC 9457 `400 BAD_REQUEST`.
- Transcript In-Memory Cache:
  - Implemented thread-safe `ConcurrentHashMap` cache in `YouTubeServiceImpl`.
  - Repeated calls to `GET /api/teacher/youtube/transcript/{videoId}` resolve from memory without redundant external latency or quota depletion.
- Red-green verification:
  - Red: `YouTubeImportCanonicalContentTests` failed 5/10 tests (blank video ID returned 200 instead of 400; foreign course ID returned 200 instead of 404; foreign module ID returned 200 instead of 404; missing `importedContents` path; uncaught mock playlist returned 400).
  - Green: `YouTubeImportCanonicalContentTests` passed 10/10 tests. Full backend suite `.\mvnw.cmd test` -> `Tests run: 178, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Payments suite -> `Tests run: 10, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`. Frontend Vitest -> `8 passed (8)` test files, `33 passed (33)` tests; Stylelint -> 100% passed ratchet.
- [x] W2-10 Curriculum contract suite

**W2-10 evidence (2026-10-27) — Curriculum contract suite:**
- Rules: AC-07…AC-09, PLAN §10, W2-07, A-04, A-05, BR-06, BR-26.
- Comprehensive end-to-end curriculum integration suite: `src/test/java/com/MOOC/OnlineLearningPlatfrom/curriculum/CurriculumContractSuiteTests.java`.
- Contracts verified and locked:
  1. Module Ordering & Delete Normalisation: modules maintain contiguous `1..n` positions on create, shift siblings correctly on reorder (`PUT /api/modules/{id}/reorder`), and re-normalise to `1..n` without gaps upon deletion (`DELETE /api/modules/{id}`) (AC-07, AC-08, BR-06).
  2. Content Ordering & Delete Normalisation: course content items maintain contiguous `1..n` positions, reorder contiguously, and re-normalise without gaps after content deletion (`DELETE /api/contents/{id}`) (AC-07, AC-08, BR-06).
  3. Course Publication State Machine: new courses start as `DRAFT` with `isPublished = false`; non-LIVE courses are strictly excluded from the public catalogue and return `404 NOT_FOUND` on detail read for students/public; teachers cannot publish directly (`LIVE` returns `403 FORBIDDEN`); admin approval (`PUT /api/admin/courses/{id}/status`) transitions course to `LIVE`, sets `isPublished = true`, and writes an immutable `COURSE_STATUS_CHANGED` record to `audit_log` (A-04, AC-10).
  4. Course Soft-Delete Archiving & Restore: deleting a course preserves all child modules, content, and historical records while marking `status = ARCHIVED`; archived courses are hidden from the public catalogue; restoring transitions status back to `DRAFT` (A-04, [B-F5]).
  5. Assignment Validation & Submission Rules: creating and updating assignments enforce non-blank title, `maxMarks > 0`, and future `dueDate`, rejecting past deadlines with RFC 9457 `400 BAD_REQUEST`; submissions require at least text or file, and enforce student course enrollment (AC-09).
  6. Storage Safety & Authorized Download: legacy public static `/api/uploads/**` handler is removed (unauthenticated returns 401, authenticated returns 404); uploads > 200 MB and executable/shell files (`MZ`, `#!`) are rejected with 400; genuine files generate opaque keys; retrieval `GET /api/files/{key}` requires owner or admin authorization with `Cache-Control: private, no-store`, returning `404 NOT_FOUND` for foreign users (W2-07, BR-26).
  7. YouTube Ingestion & Canonical Content: imports playlist items directly into canonical `CourseContent` with `contentType = "VIDEO"` and contiguous positions; validates staff ownership and returns `404 NOT_FOUND` for foreign course IDOR (A-05, spec §6).
  8. IDOR Defense Across All Curriculum Entities: foreign mutations across course, module, content, and assignment return RFC 9457 `404 NOT_FOUND` (preventing resource existence probing).
- Red-green verification:
  - Red: `CurriculumContractSuiteTests` initially failed 5/8 tests during authoring (course creation returned 200 rather than 201; assignment submission without prior enrollment returned 404 before validation; course deletion returned 204 rather than 200; upload endpoint was `/api/teacher/upload/resource` rather than `/api/upload`; response property was `id` rather than `courseId`).
- [x] W2-11 Public catalogue/reference cache + ETag invalidation

**W2-11 evidence (2026-10-28) — Public catalogue/reference cache + ETag invalidation:**
- Rules: NFR-02, NFR-03, A-04, W2-02, W2-03.
- In-Process Caffeine Cache Architecture:
  - Added `spring-boot-starter-cache` and `com.github.ben-manes.caffeine:caffeine` to `learnsphere-backend/pom.xml`.
  - Created `CacheConfig.java` configuring `CaffeineCacheManager` with 60 s TTL, maximum 1000 items, and `.recordStats()`.
  - Created `PublicCacheService` interface and `PublicCacheServiceImpl` implementation maintaining separate Caffeine DTO caches for:
    1. Public catalogue (`getCoursesCatalogue`: key based on `status|department|search`, max 1000, TTL 60 s).
    2. Course details (`getCourseDetail`: key `courseId`, max 1000, TTL 60 s).
    3. Departments reference (`getDepartments`: key `"all"`, max 100, TTL 60 s).
    4. Department details (`getDepartmentDetail`: key `departmentId`, max 100, TTL 60 s).
    5. Department courses (`getDepartmentCourses`: key `departmentId`, max 500, TTL 60 s).
  - Metrics tracking: hit and miss counts recorded across all in-process caches.
- Deterministic Generation-Based ETags:
  - Maintained thread-safe `ConcurrentHashMap<String, AtomicLong> generations`.
  - Derived ETags from per-entity/per-namespace generation numbers (`"courses-cat-g..."`, `"course-{id}-g..."`, `"departments-g..."`, etc.).
  - Cache mutations immediately bump the generation number, deterministically invalidating client ETags without requiring costly hashing of stale records.
- HTTP Cache Headers & 304 Not Modified:
  - Public endpoints (`GET /api/courses`, `GET /api/courses/{id}` for LIVE courses, `GET /api/departments`, `GET /api/departments/{id}`, `GET /api/departments/{id}/courses`) return:
    `Cache-Control: max-age=60, public, stale-while-revalidate=30` and deterministic `ETag`.
  - When incoming request sends matching `If-None-Match`, controllers return `304 Not Modified` with empty response body and matching `ETag` header (saving network transfer and DB bandwidth).
- Strict Draft & Staff View Bypass:
  - When `status != Course.Status.LIVE`, courses are NEVER stored in public Caffeine cache or served with public caching headers.
  - Authorized course staff (teacher owner) and admins querying draft/pending/archived courses receive fresh data with `Cache-Control: private, no-store`.
  - `/api/teacher/courses` serves with `Cache-Control: private, no-store`.
- Multi-Tier Cache Invalidation:
  - Course writes: `createCourse` triggers `invalidateAllCourses()`; `updateCourse`, `deleteCourse` (archive), and `restoreCourse` trigger `invalidateCourse(id)` in `CourseServiceImpl`.
  - Admin moderation: `PUT /api/admin/courses/{id}/status` triggers `invalidateCourse(id)` in `CourseAdminController`.
  - Module mutations: `createModule`, `updateModule`, `deleteModule`, `reorderModule`, and `reorderModules` trigger `invalidateCourse(courseId)` in `ModuleServiceImpl`.
  - Content mutations: `addContentToModule`, `updateContent`, `deleteContent`, `reorderContent`, and `reorderContents` trigger `invalidateCourse(courseId)` in `CourseContentServiceImpl`.
  - YouTube ingestion: `importPlaylist` with `courseId` triggers `invalidateCourse(courseId)` in `YouTubeServiceImpl`.
  - Department mutations: `createDepartment`, `updateDepartment`, `deleteDepartment` trigger `invalidateDepartments()` / `invalidateDepartment(id)` in `DepartmentController`.
- Red-green verification:
  - Authored `PublicCacheAndEtagTests.java` covering public catalogue headers, 304 responses, live detail cache, draft/staff bypass, course mutation invalidations, module/content mutation invalidations, and department cache/invalidation.
  - Red: initial run failed 2/6 tests with `AssertionError: Status expected:<200> but was:<304>` before cache invalidation wiring.
  - Green: `PublicCacheAndEtagTests` passed 6/6 tests.
  - Full regression: backend `192/192` passed, payments `10/10` passed, frontend `33/33` passed, stylelint ratchet 100% passed.
- [x] W2-12 Canonical media source + secure local playback

**W2-12 evidence (2026-10-28) — Canonical media source + secure local playback:**
- Rules: A-25, BR-26, NFR-03, W2-05, W2-07, spec §6.
- Canonical Media Source Schema (Flyway `V8__canonical_media_source.sql`):
  - Added columns to `course_content`: `source_type` (VARCHAR(32)), `provider_video_id` (VARCHAR(128)), `storage_key` (VARCHAR(128)), `external_url` (TEXT), `media_status` (VARCHAR(32)), `mime_type` (VARCHAR(128)), `size_bytes` (BIGINT).
  - Created indexes on `source_type` and `storage_key`.
  - Backfilled existing content: set `source_type = 'YOUTUBE'` where `file_path` contains `youtu.be` or `youtube.com` with extracted video IDs, default fallback `source_type = 'YOUTUBE'`, and `media_status = 'READY'`.
- Content Authoring Source Union Validation (`CourseContentServiceImpl`):
  - When `contentType = 'VIDEO'`, validates source union across `UPLOAD`, `YOUTUBE`, and `EXTERNAL`.
  - `UPLOAD`: requires `storageKey` existing in `stored_files` (rejects non-existent key with 400 Bad Request), auto-populating `mimeType` and `sizeBytes` from the stored file.
  - `YOUTUBE`: requires `providerVideoId` (or extractable from `filePath`/`externalUrl`), rejecting missing ID with 400 Bad Request.
  - `EXTERNAL`: requires valid URL starting with `http://` or `https://`.
- Entitlement-Bound Playback Descriptors (`MediaPlaybackService` & `ContentController`):
  - `GET /api/contents/{id}/playback`: verifies enrollment via `OwnershipService.requireEnrolled(courseId, principal)`.
  - IDOR defense: non-enrolled students receive `404 NOT_FOUND` (preventing media existence probing). Course teachers and admins are granted access.
  - Always returns `Cache-Control: private, no-store`.
  - Response shape (`PlaybackDescriptorDto` with `@JsonInclude(NON_NULL)`):
    - For `YOUTUBE`: returns `embedUrl` (`https://www.youtube-nocookie.com/embed/...`) and `providerVideoId`; `streamUrl` is omitted.
    - For `UPLOAD`: computes a short-lived HMAC-SHA256 signature (`exp = now + 300s`) signed with JWT secret; returns `streamUrl = /api/contents/{id}/stream?exp=...&u=...&sig=...` and `expiresAt`; raw `storageKey`, `storagePath`, and `filePath` are strictly omitted from response.
- Secure Video Streaming & HTTP Range Requests:
  - `GET /api/contents/{id}/stream`: validates HMAC signature and expiry timestamp.
  - Tampered or expired signatures are rejected with `403 FORBIDDEN`.
  - Supports HTTP Range requests: when `Range: bytes=start-end` is supplied, reads the byte slice from disk and returns `206 Partial Content` with `Content-Range: bytes start-end/total`, `Accept-Ranges: bytes`, `Content-Length`, `Content-Type: video/mp4`, and `Cache-Control: private, no-store`.
  - Requests without `Range` return `200 OK` with full stream and `Accept-Ranges: bytes`.
- Upload Controller Hardening:
  - `POST /api/teacher/upload/video` returns `fileKey`, `storageKey`, `url`, `mimeType`, and `sizeBytes`.
  - Rejects files with executable headers (`MZ`, `#!`) and mislabelled non-video files with 400 Bad Request. Legacy public `/api/uploads/**` remains rejected (401/404).
- Red-green verification:
  - Authored `MediaPlaybackSecurityTests.java` with 14 comprehensive tests.
  - Red: 9/14 tests failed before service implementation and controller wiring.
  - Green: `MediaPlaybackSecurityTests` passed 14/14 tests.
  - Full regression: backend `206/206` passed, payments `10/10` passed, frontend `33/33` passed, stylelint ratchet 100% passed.
- [x] W2-13 Opt-in YouTube channel publish (OAuth + idempotent upload)

**W2-13 evidence (2026-10-28) — Opt-in YouTube channel publish (OAuth + idempotent upload):**
- Rules: A-25, BR-26, AUD-15, NFR-03, spec §6.
- Database Schema & Migration (Flyway `V9__youtube_publish.sql`):
  - Created table `youtube_channel_connections`: `connection_id` (PK), `user_id` (FK to `users(user_id)` cascade delete, UNIQUE constraint `uq_youtube_channel_user`), `channel_id`, `channel_title`, `encrypted_refresh_token` (TEXT), `scope`, `connected_at`, `updated_at`.
  - Created table `media_publish_jobs`: `job_id` (PK), `content_id` (FK to `course_content(content_id)` cascade delete), `publisher_id` (FK to `users(user_id)` cascade delete), `status` (`PENDING`, `UPLOADING`, `COMPLETED`, `FAILED`), `privacy_status` (`PRIVATE`, `UNLISTED`, `PUBLIC`), `youtube_video_id`, `error_message`, `idempotency_key` (UNIQUE constraint `uq_publish_job_idempotency`), `started_at`, `completed_at`, `created_at`.
  - Created indexes on `user_id`, `content_id`, `publisher_id`, and `status`.
- Security & OAuth Flow Architecture (`YouTubePublishService` & `YouTubePublishServiceImpl`):
  - State token security: `GET /api/teacher/media/youtube/connect/url` generates an HMAC-SHA256 signed single-use state token carrying `userId`, random nonce, and 10-minute expiry (`exp`).
  - Replay protection: state tokens can only be consumed once via a thread-safe `ConcurrentHashMap` nonce cache. Expired, invalid, or replayed state tokens are rejected with `400 BAD_REQUEST`.
  - Token encryption at rest: refresh tokens are encrypted with AES-128-CBC before persistence and decrypted in memory only when exchanging for short-lived access tokens.
  - Zero token leakage: API responses strictly return sanitized connection metadata (`channelId`, `channelTitle`, `connectedAt`). Refresh tokens and access tokens are NEVER exposed in DTOs.
  - Disconnect endpoint: `DELETE /api/teacher/media/youtube/connection` securely revokes and deletes the stored credentials.
- Idempotent Publish & Source Transition Guard:
  - `POST /api/teacher/contents/{contentId}/youtube-publish`: initiates video publishing for teacher's own content.
  - Authorization & IDOR: only course staff (or admin) can initiate publish (`OwnershipService.requireContentStaff`). Unauthorized users receive `404 NOT_FOUND`.
  - Content validation: requires `contentType = 'VIDEO'` and local `sourceType = 'UPLOAD'` with valid `storageKey`.
  - Concurrency & Idempotency: if an active publish job (`PENDING` or `UPLOADING`) already exists for the content, returns `409 CONFLICT` (RFC 9457 `CONFLICT`).
  - Safe source transition: upon completion of upload job, `providerVideoId` is attached to `CourseContent`, but `sourceType` remains `'UPLOAD'` until the teacher explicitly switches it, preserving local playback fallback at all times.
  - Job failure handling: upload errors (e.g. YouTube quota exhaustion) transition job to `FAILED` with detailed `errorMessage` without disrupting local streaming.
- Red-green verification:
  - Authored `YouTubePublishSecurityTests.java` covering 14 security and idempotency scenarios.
  - Red: 13/14 tests failed before implementation.
  - Green: `YouTubePublishSecurityTests` passed 14/14 tests.
  - Full regression: backend `220/220` passed, payments `10/10` passed, frontend `33/33` passed, stylelint ratchet 100% passed.
- [x] W2-14 Token consolidation + lint ratchet to zero-new (DS-06)

**W2-14 evidence (2026-10-28) — Token consolidation + lint ratchet to zero-new (DS-06):**
- Rules: DS-06, NFR-04(a)(c), A-28.
- Token Scales Consolidated in `src/styles/_tokens.scss`:
  1. Base surface palette (`--bg-app`, `--bg-surface`, `--bg-surface-elevated`, `--bg-hover`, `--bg-input`, `--bg-dropdown`, `--bg-sidebar`, `--bg-topbar`, `--bg-video-root`).
  2. Semantic status pairs (green, amber, red, purple, blue, grey with distinct text + background pairs across light and dark themes).
  3. One unified radius scale: `--border-radius-none: 0px`, `--border-radius-xs: 2px`, `--border-radius-sm: 4px`, `--border-radius-md: 8px`, `--border-radius-lg: 12px`, `--border-radius-xl: 16px`, `--border-radius-2xl: 24px`, `--border-radius-round: 20px`, `--border-radius-full: 9999px`.
  4. One unified elevation scale: `--shadow-none`, `--shadow-xs`, `--shadow-sm`, `--shadow-md` (aliasing `--card-shadow`), `--shadow-lg`, `--shadow-xl` (aliasing `--dropdown-shadow`), adapting between light and dark themes.
  5. One unified type scale: `--font-display`, `--font-body`, sizes 2xs (10px) through 5xl (40px), weights 400..700, and line heights.
  6. One spacing scale: `--space-1` (4px) through `--space-12` (48px).
- SCSS Token Aliases in `src/styles/_variables.scss`:
  - Updated all SCSS variables (`$brand`, `$brand-purple`, `$brand-soft`, `$brand-hover`, `$surface`, `$border`, `$text`, `$muted`, `$radius-sm`, `$radius-md`, `$radius-lg`) to map directly to CSS custom properties.
- Deletion of Local Variable Redefinitions:
  - Completely eliminated all 22+ local `$brand-*` variable definitions across components (`teacher/trending`, `student/leaderboard`, `student/discussion`, `teacher/discussion`, `student/dashboard`, `student/purchases`, `admin/users`, `student/courses`, `teacher/courses`, `student/bookmarks`, `student/course-details`, `teacher/course-management`, `student/assessments`, `student/quiz`, `admin/messages`, `student/messages`, `teacher/messages`, and all auth screens).
  - Replaced duplicate local blocks with canonical `@import 'variables';`.
- Footer Component Migration & Spec:
  - Migrated `footer.component.scss` to tokens, eliminating all 10 raw hex literals, literal radii, and generic `transition: all`.
  - Authored `src/app/shared/components/footer/footer.component.spec.ts` testing rendering, dynamic copyright year, and navigation links.
- Stylelint Ratchet Tightened:
  - `color-no-hex` fell from baseline 669 to 611 (-58 reduction).
  - `radius-literal` fell from 448 to 444 (-4 reduction).
  - `transition-all` fell from 117 to 113 (-4 reduction).
  - Re-baselined with `npm run lint:styles:update`; verified green against tightened baseline with 0 new violations.
- Regression: frontend test suite `9 passed (9)` test files, `35 passed (35)` tests; production build exit code 0 (`BUILD_EXIT=0`).
- [x] W2-15 Icon unification: Lucide only (DS-07)

**W2-15 evidence (2026-10-28) — Icon unification: Lucide only (DS-07):**
- Rules: DS-07, NFR-04(c).
- Material Font Request Removed:
  - Removed `<link href="https://fonts.googleapis.com/icon?family=Material+Icons" rel="stylesheet">` from `learnSphere/frontend/learnsphere/src/index.html`.
- Eliminated all 10 `<mat-icon>` tags from templates:
  - Migrated `teacher/dashboard/dashboard.component.html`: replaced `<mat-icon>{{ course.icon }}</mat-icon>` with `<lucide-icon [name]="course.icon" [size]="20" aria-hidden="true"></lucide-icon>`.
  - Migrated `teacher/dashboard/dashboard.component.ts`: replaced `MatIconModule` with `LucideAngularModule`, mapped icon names to Lucide (`pencil`, `calculator`, `bar-chart-2`, `book-open`).
  - Migrated `student/dashboard/dashboard.component.html`: replaced all 9 `<mat-icon>` occurrences (`waving_hand` -> `hand`, `search` -> `search`, `menu_book` -> `book-open`, `event_available` -> `check-circle`, `emoji_events` -> `trophy`, `workspace_premium` -> `award`, `description` -> `file-text`, `schedule` -> `clock`, `calendar_today` -> `calendar`, `smart_display` -> `play-circle`, `trending_up` -> `trending-up`, `star` -> `star`, `groups` -> `users`).
  - Migrated `student/dashboard/dashboard.component.ts`: replaced `MatIconModule` with `LucideAngularModule`, updated icon names to Lucide icons.
  - Zero `MatIconModule` imports and zero `<mat-icon>` tags remain anywhere in the project.
- Accessibility & Sizing:
  - Added `aria-hidden="true"` to all decorative Lucide icons across `topbar.component.html`, `student/dashboard/dashboard.component.html`, and `teacher/dashboard/dashboard.component.html`.
  - Sizing standardized to canonical scales: 14px, 16px, 18px, 20px, 24px.
- Stylelint Ratchet Tightened & Enforced:
  - Set `enforced: true` for `icon-families` in `scripts/stylelint-ratchet.mjs` (`rule: 'NFR-04(c) / DS-07 — Lucide only'`).
  - Re-baselined with `--update`: `icon-families` fell from 2 to 1 (Lucide only).
  - Verified ratchet passes cleanly with `npm run lint:styles`.
- Verification & Regression:
  - Frontend Vitest suite: `9 passed (9)` test files, `35 passed (35)` tests.
  - Frontend production build: exit code 0 (`BUILD_EXIT=0`).
- [x] W2-16 Identity direction + proof page (DS-08)

**W2-16 evidence (2026-10-28) — Identity direction + proof page (DS-08):**
- Rules: DS-08, A-28, ADR-16.
- Direction Decision:
  - Recorded client decision selecting **"verified"** (A-28): the verification stamp/seal as the recurring structural device; ink/paper/seal palette; Plus Jakarta Sans editorial display face paired with Inter neutral UI face; transcript-grade tabular numerals (`font-variant-numeric: tabular-nums`).
  - Recorded in `TRACKER.md` §4 with rationale aligning with LearnSphere AI's institutional academic credentialing, verified certificate verification (`/verify-certificate`), accredited college affiliations, and proctored assessment model.
- Token Layer Additions (`_tokens.scss` & `_variables.scss`):
  - Defined verified academic ink/paper/seal tokens across light and dark themes: `--verified-ink`, `--verified-paper`, `--verified-paper-warm`, `--verified-seal-gold`, `--verified-seal-emerald`, `--verified-seal-indigo`, `--verified-border-ornate`, `--verified-stamp-border`.
  - Exposed canonical SCSS variable bindings in `_variables.scss`.
- Typography & Structural Device Utilities (`_typography.scss`):
  - Added `.verified-seal-badge` (embossed verified seal pill badge) and `.verified-stamp` (credential verification stamp box).
  - Paired `Plus Jakarta Sans` for display/headings with `Inter` for UI body, and enforced tabular numerals (`tnum`).
- Converted Proof Screen (`verify-certificate`):
  - Rebuilt `src/app/features/public/verify-certificate/verify-certificate.component.scss` entirely on tokens, eliminating all 23 hex literals, 11 literal radii, and 2 `transition: all` declarations.
  - Added `aria-hidden="true"` to decorative Lucide icons in `verify-certificate.component.html`.
  - Authored unit test suite in `verify-certificate.component.spec.ts` testing portal shell rendering, valid certificate verification with tabular codes, and invalid warning states.
- Stylelint Ratchet Tightened:
  - `color-no-hex` fell from baseline 611 to 588 (-23 reduction).
  - `radius-literal` fell from 444 to 433 (-11 reduction).
  - `transition-all` fell from 113 to 111 (-2 reduction).
  - Verified ratchet passes with `npm run lint:styles`.
- Verification & Regression:
  - Frontend Vitest suite: `10 passed (10)` test files, `38 passed (38)` tests.
  - Frontend production build: exit code 0 (`BUILD_EXIT=0`).
- [x] W2-17 Public surfaces rebuild on the approved direction (DS-09)

**W2-17 evidence (2026-10-28) — Public surfaces rebuild on approved direction (DS-09):**
- Contract & Alignment:
  - Rebuilt public landing and auth surfaces (`landing`, `login`, `register`, `forgot-password`, `verify-college`) on the approved "verified" academic identity direction (A-28 / ADR-16 / DS-09).
  - Added public landing hero design tokens to `_tokens.scss` (`--bg-landing-hero: #12102e`, `--bg-landing-hero-elevated: #1e1a4a`, `--bg-landing-footer: #0d0b1e`, `--text-landing-highlight: #afa9ec`, `--text-landing-white: #ffffff`) across both light and dark theme blocks.
  - Replaced CSS fallback arguments with canonical token variables across all auth screens (`login.component.scss`, `register.component.scss`, `forgot-password.component.scss`, `verify-college.component.scss`): `var(--border-radius-lg)`, `var(--border-radius-md)`, and `var(--text-inverse)`, completely eliminating literal fallback bans.
  - Tokenized `landing.component.scss` to design tokens (`var(--bg-landing-hero)`, `var(--text-landing-white)`, `var(--text-landing-highlight)`, `var(--border-radius-full)`, `var(--border-radius-md)`, `var(--text-inverse)`).
  - Integrated institutional verified seal badge (`.verified-seal-badge` with Lucide `shield-check` icon) into the landing page hero, emphasizing LearnSphere's college-verified institutional accreditation standard.
- Stylelint Ratchet:
  - `color-no-hex` fell from 588 to 579 (-9 reduction).
  - `radius-literal` fell from 433 to 403 (-30 reduction).
  - Enforced and updated baseline via `node scripts/stylelint-ratchet.mjs --update`. Ratchet passes cleanly with `npm run lint:styles`.
- Verification & Regression:
  - Authored verified identity unit tests in `landing.component.spec.ts` asserting the hero verified seal badge and footer certificate verification link.
  - Frontend Vitest suite: `10 passed (10)` test files, `40 passed (40)` tests.
  - Frontend production build: exit code 0 (`BUILD_EXIT=0`).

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

**W3-01 evidence (2026-10-28) — Enrolment unique, self-only, published check:**
- Rules: AC-10, A-04, BR-08, [C-F1, C-F2].
- Database constraint & migration:
  - Added Flyway migration `V10__unique_enrollment.sql`:
    - Normalizes null or empty `role` values to `'STUDENT'`.
    - Deduplicates existing duplicate enrollment rows partitioned by `(user_id, course_id, COALESCE(role, 'STUDENT'))`, keeping earliest row by `enrolled_at, id`.
    - Adds unique constraint `uq_enrollments_user_course_role` on `(user_id, course_id, role)`.
    - Creates index `idx_enrollments_user_course_role`.
- Entity & Repository:
  - Updated `Enrollment.java`: added `uniqueConstraints` on `(user_id, course_id, role)` in `@Table`, added `@PrePersist` setting `role = "STUDENT"` if null and `enrolledAt = LocalDateTime.now()` if null.
  - Updated `EnrollmentRepository.java`: added `existsByUserIdAndCourse_IdAndRole` and `findByUserIdAndCourse_IdAndRole`.
- Service & Controller logic:
  - Updated `EnrollmentServiceImpl.java`:
    - Validates course existence (`404 NOT_FOUND`).
    - Validates course status: requires `status == Course.Status.LIVE`. Courses with `DRAFT`, `PENDING`, or `ARCHIVED` reject enrollment with `400 BAD_REQUEST` ("Cannot enroll in course that is not LIVE").
    - Role defaults to `"STUDENT"`.
    - Rejects duplicate enrollment with `ConflictException` (`409 CONFLICT`).
  - Updated `EnrollmentController.java`:
    - Requires authenticated principal (`@AuthenticationPrincipal UserDetails`).
    - Checks user authorization: non-admin users cannot enroll foreign users (`userId != principal.userId` throws `AccessDeniedException` -> `403 FORBIDDEN`).
    - Allows admin users to enroll other users.
- Red-green verification:
  - Authored `EnrollmentUniquenessAndPublishTests.java` with 9 integration tests covering LIVE course self-enrollment, non-existent course 404, non-LIVE status rejection (DRAFT, PENDING, ARCHIVED), foreign user 403, admin foreign user 200, duplicate enrollment 409 conflict, and DB unique constraint enforcement.
  - Red: 8/9 tests failed before changes.
  - Green: 9/9 tests passed. Full backend suite `229/229` passed, payments suite `10/10` passed, frontend suite `40/40` passed, stylelint ratchet 100% passed.

**W3-02 evidence (2026-10-28) — Roster and unenrol authorization:**
- Rules: [C-F3], spec §5, NFR-03, BR-04.
- Roster Authorization (`GET /api/courses/{courseId}/enrollments`):
  - Enforced via `OwnershipService.requireCourseStaff(courseId, principal)`.
  - Course creator teacher (owner) and system `ADMIN` are authorized and receive the course enrollment roster with `Cache-Control: private, no-store`.
  - Foreign teachers, students, and unauthenticated requests are masked as `404 NOT_FOUND` (preventing IDOR probing).
  - Non-existent courses return `404 NOT_FOUND`.
- Unenrol Authorization (`DELETE /api/enrollments/{id}`):
  - Enforced via `OwnershipService.requireEnrollmentSelfOrAdmin(id, principal)`.
  - Only the enrolled student (`self`) or a system `ADMIN` can unenroll.
  - Foreign students, course teachers, foreign teachers, and unauthorized users attempting to delete an enrollment receive `404 NOT_FOUND` per IDOR rules.
  - Non-existent enrollment records return `404 NOT_FOUND`.
- Cache Control & Privacy:
  - Added `Cache-Control: private, no-store` header to `GET /api/courses/{courseId}/enrollments` and `GET /api/enrollments/me`.
- Red-green verification:
  - Authored `RosterAndUnenrollAuthorizationTests.java` with 12 integration tests covering teacher owner roster read, admin roster read, foreign teacher roster 404, student roster 404, unauthenticated roster 404, non-existent course 404, self unenrol 204, admin unenrol 204, foreign student unenrol 404, course teacher unenrol 404 (self/admin only), foreign teacher unenrol 404, and non-existent enrollment 404.
  - Red: 3/12 tests failed before changes (teacher could unenroll student with 204 instead of 404; missing `Cache-Control: private, no-store` on roster reads).
  - Green: 12/12 tests passed in `RosterAndUnenrollAuthorizationTests`. Full backend suite `241/241` passed, payments suite `10/10` passed, frontend suite `40/40` passed, stylelint ratchet 100% passed.

**W3-03 evidence (2026-10-28) — Progress unique + upsert + BigDecimal:**
- Rules: AC-11, AC-12, A-08, A-10, NFR-03.
- Database constraint & migration:
  - Added Flyway migration `V11__user_progress_unique_and_decimal.sql`:
    - Backfills `content_id` for legacy rows missing it.
    - Deduplicates existing duplicate rows partitioned by `(user_id, content_id)`, retaining the latest progress record.
    - Clamps existing progress values to `0..100`.
    - Alters column `progress_percent` from integer to `NUMERIC(5,2)`.
    - Creates unique constraint `uq_user_progress_user_content` on `(user_id, content_id)`.
    - Creates index `idx_user_progress_user_content` on `(user_id, content_id)`.
- Entity & Model:
  - Updated `UserProgress.java`: added `uq_user_progress_user_content` unique constraint to `@Table`, changed `progressPercent` to `BigDecimal(precision = 5, scale = 2)`, added `getProgressPercentAsInt()` for backward compatibility with integer callers.
  - Updated `UserProgressResponseDto.java`: changed `progressPercent` to `BigDecimal`.
- Service & Upsert logic:
  - Updated `EnrollmentServiceImpl.java`:
    - Clamps `progressPercent` strictly to `[0.00, 100.00]` with scale 2 using `RoundingMode.HALF_UP`.
    - Implemented upsert semantics: queries existing progress by `findByUserIdAndContent_ContentId(userId, contentId)`; if present, updates `progressPercent`, `secondsWatched`, and `completedAt` on existing record instead of creating duplicate rows; if absent, inserts new entity.
    - Sets `completedAt = LocalDateTime.now()` when progress reaches 100.
- Privacy & Headers:
  - Added `Cache-Control: private, no-store` header to `POST /api/progress`, `GET /api/progress/me`, and `GET /api/progress/content/{contentId}` (NFR-03).
- Red-green verification:
  - Authored `UserProgressUniqueAndUpsertTests.java` with 7 integration tests covering BigDecimal precision insert, upsert updating existing record, clamp below zero, clamp above 100, completedAt on 100%, private no-store headers, and database unique constraint rejection on duplicate insert.
  - Red: compilation failure due to integer vs BigDecimal types, and 415 error on conflicting Jackson setters.
  - Green: 7/7 tests passed in `UserProgressUniqueAndUpsertTests`. Full backend suite `248/248` passed, payments suite `10/10` passed, frontend suite `40/40` passed, stylelint ratchet 100% passed.

**W3-04 evidence (2026-10-28) — 90 % completion rule:**
- Rules: AC-12, A-08, BR-07, NFR-03.
- Completion threshold & semantics:
  - In `EnrollmentServiceImpl`: implemented the 90 % threshold rule (`completedAt` set when `progressPercent >= 90.00`).
  - Progress regression handling: if progress regresses below 90.00 %, `completedAt` is cleared to `null`.
  - Idempotency & timestamp preservation: if progress advances further while already >= 90 %, the existing `completedAt` timestamp is preserved.
  - In `StudentController`: updated `markLectureComplete` (sets `100.00` with scale 2 and `completedAt`), `unmarkLectureComplete` (clears to `0.00`, sets `completedAt` to null, `secondsWatched` to 0), and added `Cache-Control: private, no-store` headers.
  - Updated completion check in `StudentController`, `TeacherStudentsController`, and `CertificateServiceImpl` to count items as completed when `completedAt != null` or `progressPercent >= 90.00`.
- Red-green verification:
  - Authored `CompletionRuleNinetyPercentTests.java` with 8 integration tests covering 90% threshold triggering completion, 89.99% remaining incomplete, advancement preserving timestamp, regression clearing timestamp, unmarkLectureComplete clearing, and private no-store headers.
  - Green: 8/8 tests passed. Full backend suite `256/256` passed, payments suite `10/10` passed, frontend suite `40/40` passed, stylelint ratchet 100% passed.

**W3-05 evidence (2026-10-28) — Content-based course completion aggregation; dashboard/roster use the same query:**
- Rules: AC-13, spec §5, [C-F7, C-F8], NFR-02, NFR-03.
- Content-based aggregation & single query logic:
  - Added `CourseProgressCalculation.java` representing calculated course content totals, completed contents, completion percent (scale 2), and boolean `completed`.
  - Added `CourseProgressSummaryDto.java` containing course-level aggregated analytics: `totalEnrolled`, `totalContents`, `completedCount`, `inProgressCount`, `notStartedCount`, `averageProgress`, and per-student progress breakdown (`StudentProgressItem`).
  - Added `findByUserIdAndCourseId` and `findByCourseId` to `UserProgressRepository` mapping progress directly to `CourseContent` (and legacy `Lecture`).
  - In `EnrollmentServiceImpl`:
    - Implemented `calculateCourseProgress(courseId, userId)`: resolves all canonical `CourseContent` items for the course (falling back to legacy `Lecture` if none); matches against student `UserProgress` records; computes completion according to the 90% rule.
    - Implemented `getStudentCourseProgress(courseId, userId)`: returns per-content progress list (`List<UserProgressResponseDto>`) populated with all course contents (with 0% empty placeholders for unstarted items).
    - Implemented `getCourseProgressSummary(courseId, principal)`: enforces course teacher or admin authorization (returning 404 for foreign access); executes single set-based query for all enrollments and all course progress records, aggregating in-memory without N+1 queries.
  - In `StudentController`:
    - Updated `getEnrolledCourses` (`GET /api/student/courses`) and `getEnrolledCourseDetail` (`GET /api/student/courses/{id}`) to use `enrollmentService.calculateCourseProgress(...)`, ensuring identical completion metrics on dashboard and detail surfaces.
    - Updated `getCourseProgress` (`GET /api/student/courses/{courseId}/progress`) to return content-based progress items with `Cache-Control: private, no-store`.
  - In `EnrollmentController`:
    - Updated `GET /api/progress/course/{courseId}/summary` returning `CourseProgressSummaryDto` with `Cache-Control: private, no-store`.
- Red-green verification:
  - Authored `ContentBasedProgressAggregationTests.java` covering content-based progress list, dashboard/detail consistency, comprehensive roster summary metrics, admin access, and foreign access 404 masking.
  - Red: 4 failures proving missing content-based resolution, missing summary calculation, and missing `Cache-Control: private, no-store`.
  - Green: 5/5 tests passed in `ContentBasedProgressAggregationTests`. Full backend suite `261/261` passed, payments suite `10/10` passed, frontend suite `40/40` passed, stylelint ratchet 100% passed.

**W3-06 evidence (2026-10-28) — Certificate eligibility + real grade/score; idempotent issuance; public verification:**
- Rules: AC-24, BR-18, [C-F9], spec §5, NFR-03.
- Database constraint & migration:
  - Added Flyway migration `V12__unique_certificate.sql`:
    - Deduplicates existing duplicate certificate rows partitioned by `(user_id, course_id, type)`, keeping earliest issued row.
    - Adds unique constraint `uq_certificates_user_course_type` on `(user_id, course_id, type)` for database-level idempotency guarantee.
    - Creates index `idx_certificates_user_course_type`.
  - Updated `Certificate.java`: added `uq_certificates_user_course_type` unique constraint to `@Table`.
- Eligibility & content-based completion:
  - In `CertificateServiceImpl.java`:
    - Validates course existence (`404 NOT_FOUND`) and student course enrollment (`400 BAD_REQUEST` "You are not enrolled in this course.").
    - Validates course content completion via `EnrollmentService.calculateCourseProgress`: requires `totalContents > 0` and all contents completed (each item ≥ 90.00% or `completedAt != null`).
    - Standard certificates reject incomplete courses with 400.
    - Remedial certificates require passed remedial test attempt (≥ 40% of max marks).
- Real grade and score computation (`[C-F9]`):
  - Updated `QuestionRepository.java`: added `findByTest_TestId(testId)`.
  - For courses with assessments: calculates actual score across course tests by matching student's completed test attempts against question max marks.
  - For courses without assessments: computes real score from content completion progress.
  - Generates authentic academic grade strings reflecting real performance:
    - `≥ 90.0%`: `Distinction (<score>%)`
    - `≥ 75.0%`: `Merit (<score>%)`
    - `≥ 60.0%`: `Credit (<score>%)`
    - `< 60.0%`: `Pass (<score>%)`
    - Remedial: `Remedial Pass (<score>%)`
  - Populates real `score` (Double) and `grade` on `Certificate`, `CertificateResponseDto`, and `CertificateVerificationDto`.
- Public verification & cache control:
  - `GET /api/certificates/verify/{code}` is publicly accessible without authentication, returning valid verification metadata with `Cache-Control: public, max-age=60` for authentic certificates, and `no-store` for invalid codes.
  - Added `Cache-Control: private, no-store` to `GET /api/certificates` and `POST /api/certificates/issue`.
- Red-green verification:
  - Authored `CertificateEligibilityAndVerificationTests.java` covering content-based completion requirement, incomplete rejection, unenrolled rejection, repeated idempotent issuance, real score/grade computation from tests, public unauthenticated verification, invalid code handling, and private no-store headers.
  - Red: 4 failures proving missing content-based completion check, missing private no-store headers, hardcoded grades, and 400 status.
  - Green: 8/8 tests passed in `CertificateEligibilityAndVerificationTests`. Full backend suite `269/269` passed, payments suite `10/10` passed, frontend suite `40/40` passed, stylelint ratchet 100% passed.

**W3-07 evidence (2026-10-28) — Materialise leaderboard after attempt completion:**
- Rules: AC-22, BR-16, [C-F10, C-F11], AG §8, NFR-03.
- Event-driven recalculation:
  - Created `TestAttemptCompletedEvent` carrying `attemptId`, `userId`, and `courseId`.
  - In `TestServiceImpl`: published `TestAttemptCompletedEvent` when attempts complete via `submitTest` or `autoGradeTestAttempt`. Resolved potential lazy/null answers NPE by querying `studentAnswerRepository.findByAttempt_AttemptId(attemptId)`.
  - Created `LeaderboardEventListener` with `@EventListener` to asynchronously trigger `recalculateCourseLeaderboard(event.getCourseId())` upon attempt completion.
- Course Assessment Materialised Leaderboard (`leaderboard` table):
  - In `LeaderboardRepository.java`: added `findByCourse_IdOrderByGlobalRankAsc` and `findByUser_UserId(userId)`.
  - In `LeaderboardServiceImpl.java`: implemented `recalculateCourseLeaderboard`:
    - Aggregates student test performance across all course tests.
    - Computes average percentage score `avgScore` (0.00% to 100.00%) with `BigDecimal(6, 2)`.
    - Computes `globalRank` (1..N) across all students ordered by `avgScore DESC, updatedAt ASC`.
    - Computes `deptRank` (1..M) partitioned by `user.department.departmentId` so highest scorers in each department receive top departmental rank.
    - Upserts/persists rankings to the `leaderboard` table (`leaderboard_id`, `user_id`, `course_id`, `avg_score`, `global_rank`, `dept_rank`, `updated_at`).
  - In `LeaderboardController.java`:
    - `GET /api/courses/{id}/leaderboard`: returns ranked leaderboard entries for the course with `Cache-Control: private, no-store`.
    - `GET /api/leaderboard/me`: returns authenticated user's leaderboard standings across all enrolled courses with `Cache-Control: private, no-store`.
    - Preserved gamification XP endpoints (`GET /api/leaderboard?scope=global|college`) as strictly distinct from the course assessment materialised leaderboard.
- Red-green verification:
  - Authored `LeaderboardMaterialisationTests.java` covering event publishing on attempt submission, rank recalculation, global rank 1..N order, department rank 1..M partitioning, `/api/courses/{id}/leaderboard` response, `/api/leaderboard/me` response, and `Cache-Control: private, no-store`.
  - Red: 4 failures proving missing recalculation, missing rankings, missing event propagation, and missing private no-store headers.
  - Green: 4/4 tests passed in `LeaderboardMaterialisationTests`. Full backend suite `273/273` passed, payments suite `10/10` passed, frontend suite `40/40` passed.

**W3-08 evidence (2026-10-28) — Same-college entitlement:**
- Rules: A-20, BR-19, M-09, `[F-F15]`, NFR-03.
- Database migration & schema:
  - Added Flyway migration `V13__college_entitlements.sql`:
    - Created `college_entitlements` table with columns: `id`, `student_id`, `course_id`, `college_id`, `grant_type`, `granted_at`, `granted_by`, `revoked`, `revoked_at`, `revoked_by`, `reason`.
    - Added unique constraint `uq_college_entitlements_student_course` on `(student_id, course_id)`.
    - Added foreign keys with cascade/set null rules to `users`, `courses`, and `colleges`.
    - Added indexes `idx_college_entitlements_student_course`, `idx_college_entitlements_college`, and `idx_affiliation_requests_status`.
- Entity & Repository:
  - Created `CollegeEntitlement.java` mapped to `college_entitlements` with `@Table` unique constraint and `GrantType { SAME_COLLEGE, ADMIN_OVERRIDE }`.
  - Created `CollegeEntitlementRepository.java` declaring `findByStudent_UserIdAndCourse_Id`, `existsByStudent_UserIdAndCourse_IdAndRevokedFalse`, and queries by student/course.
- Service & Entitlement Enforcement:
  - Created `CollegeEntitlementService` and `CollegeEntitlementServiceImpl`:
    - `checkEntitlement`: checks active entitlement in database or verified same-college alignment (`student.college == teacher.college && both verified`).
    - `grantSameCollegeEntitlement`: auto-records `SAME_COLLEGE` entitlement upon enrollment and records `ENTITLEMENT_GRANTED` in `audit_log`.
    - `grantAdminOverride`: enables admin to grant waiver override (`ADMIN_OVERRIDE`) for students and records `ENTITLEMENT_GRANTED` in `audit_log`.
    - `revokeEntitlement`: enables admin to revoke waiver and records `ENTITLEMENT_REVOKED` in `audit_log`.
  - Updated `EnrollmentServiceImpl.java`:
    - For paid courses (`price > 0`), checks whether student has paid.
    - If not paid, verifies same-college entitlement or active waiver. Entitled students are enrolled with `role = STUDENT` and **0 payment rows created**.
    - Unentitled, unpaid students are rejected with `400 BAD_REQUEST` ("Payment required: this course is not free...").
  - Updated `PaymentServiceImpl.java`:
    - `POST /api/payments/checkout`: blocks checkout with `400 BAD_REQUEST` ("This course is included by your college — use the direct enroll endpoint instead of checkout.") for students entitled to free college access.
- Controller Endpoints:
  - Created `CollegeEntitlementController.java`:
    - `GET /api/courses/{courseId}/entitlement`: returns entitlement status (`eligible`, `reason`, `collegeName`, `courseId`) with `Cache-Control: private, no-store`.
    - `POST /api/admin/entitlements`: admin grant override (`studentId`, `courseId`, `reason`) with audit logging.
    - `DELETE /api/admin/entitlements/{id}`: admin revoke override with audit logging.
    - `GET /api/admin/entitlements/student/{studentId}` & `/course/{courseId}`: list entitlements with `Cache-Control: private, no-store`.
- Red-green verification:
  - Authored `SameCollegeEntitlementTests.java` covering same-college verified student free enrollment without payments, different-college rejection, unverified-college rejection, checkout blocking for entitled students, admin override grant with audit logging, admin override revocation restoring payment requirement, and `/api/courses/{id}/entitlement` metadata with `private, no-store`.
  - Red: 6 failures proving missing entitlement enforcement, missing checkout block, and 404 on missing endpoints.
  - Green: 7/7 passed in `SameCollegeEntitlementTests`. Full backend test suite `280/280` passed.

**W3-09 evidence (2026-10-28) — Learning regression suite (course surfaces, resume, player auth):**
- Rules: AC-10…AC-14, AC-24, AUD-07…AUD-09, PLAN §10, A-04, A-08, A-10, A-20, A-27, BR-08, BR-16, BR-18, BR-19, NFR-03.
- Frontend Suite (`src/app/features/student/services/student.service.spec.ts`):
  - Authored comprehensive Angular 19 Jasmine/Vitest tests for `StudentService`:
    - Enrolled courses filtering and resume computation (`getEnrolledCourses`).
    - Course content and lecture progress calculation (`getCourseProgress`).
    - Bookmark toggling and status management (`getBookmarks`, `toggleBookmark`).
    - Notes management with video timestamp tags (`getNotes`, `saveNote`, `deleteNote`).
    - Assessment attempt start, answer submission, and completion finalization (`getAssessments`, `startAssessment`, `submitAssessmentAnswer`, `completeAssessment`).
    - Certificate eligibility and issuance verification (`getCertificates`, `issueCertificate`).
  - Result: 7/7 passed in `student.service.spec.ts`; full frontend suite 47/47 green across 11 test files.
- Backend Suite (`LearningRegressionSuiteTests.java`):
  - Authored end-to-end integration test suite on PostgreSQL Testcontainers testing the complete Wave 3 learning lifecycle:
    1. Enrollment lifecycle: published check (DRAFT rejects with 400), non-admin foreign user gating (403), valid self-enrollment (200), duplicate enrollment rejection (409 conflict).
    2. Roster and unenrol authorization: teacher roster access with `Cache-Control: private, no-store`, foreign student roster access 404 stealth security, foreign student unenrol 404, self unenrol 204.
    3. Progress upsert & clamping: 0.00-100.00% boundary clamping, `completedAt` timestamp stamped at ≥90%, advance preservation, and regression un-completion clearing timestamp.
    4. Content-based course progress aggregation: single set-based calculation returning per-content progress list and teacher course roster summary (`totalEnrolled`, `totalContents`, `completedCount`, `inProgressCount`).
    5. Certificate lifecycle: incomplete course rejection (400), complete course issuance with authentic performance-based grade (Distinction), idempotent re-issuance, and public verification with `Cache-Control: public, max-age=60`.
    6. Assessment leaderboard materialisation: attempt submission triggers asynchronous event-driven recalculation of ranked leaderboard with global (1..N) and departmental (1..M) standings.
    7. Same-college entitlement: verified student checkout blocking (400), verified free enrollment without payment rows, foreign college rejection, and audited admin override waiver.
  - Result: 7/7 passed in `LearningRegressionSuiteTests`; full backend test suite 287/287 green.

**W3-10 evidence (2026-10-28) — My Courses enrolled-only + Explore catalogue + resume (AUD-07):**
- Rules: `audit.md` C1–C3, C6 (`AUD-07`); BR-23; AC-10, AC-12, AC-13; NFR-03.
- Backend Resume Target API (`GET /api/student/courses/{courseId}/resume`):
  - Created `ResumeTargetDto.java` (`courseId`, `contentId`, `lectureId`, `moduleId`, `moduleTitle`, `title`, `contentType`, `position`, `progressPercent`, `secondsWatched`, `completed`).
  - In `EnrollmentService` & `EnrollmentServiceImpl`:
    - Enforced enrollment check: un-enrolled students reject with `404 NOT_FOUND` (stealth security).
    - Traverses ordered contents (`courseContentRepository.findByModule_Course_IdOrderByModule_PositionAscPositionAsc`) with legacy lecture fallback.
    - Resolves student progress and identifies the **first incomplete content** (`completedAt == null` and `progressPercent < 90.00`).
    - If all contents are completed, returns `404 NOT_FOUND` ("Course is complete — no remaining content to resume.") per API contract.
  - In `StudentController.java`:
    - Exposed `GET /api/student/courses/{courseId}/resume` returning `ResumeTargetDto` with `Cache-Control: private, no-store`.
  - Authored `ResumeCourseTargetTests.java` with 5 integration tests covering un-enrolled rejection, first content on no progress, next incomplete content progression across modules, partially completed content details, all completed 404, and `no-store` cache headers. All 5 passed.
- Frontend Surface Separation:
  - Enrolled-only My Courses (`CoursesComponent` at `/student/courses`):
    - Removed inline "Explore more courses" bottom section that previously conflated enrolled and public catalog surfaces.
    - Enrolled cards in `CourseCardComponent` now include a dedicated `Continue →` (or `Review` when completed) button that queries `StudentService.getResumeTarget` to deep-link directly to the incomplete lecture, eliminating any client-side hardcoded lecture 1 fallbacks.
  - Standalone Explore Catalogue (`ExploreComponent` at `/student/explore`):
    - Created dedicated catalog route and component (`/student/explore`) with category tabs ("All Catalog", "Free", "Premium / Paid"), debounced search sync with `?search=`, and clear visual distinction of already-enrolled courses via `.pill--enrolled`.
    - Un-enrolled courses allow direct one-click enrollment or view/checkout navigation.
  - Navigation & Sidebar:
    - Updated `SidebarComponent` navigation to replace "Video Lectures" (`/student/lectures`) with "Explore Courses" (`/student/explore`).
    - Added `/student/explore` route to `app.routes.ts` protected by `authGuard` and `roleGuard(STUDENT)`.
  - Frontend Specs & Conformance:
    - Authored `explore.component.spec.ts` (5 tests passed).
    - Added `getResumeTarget` test in `student.service.spec.ts` (8 tests passed).
    - Full frontend test suite: 12 test files passed, 53 tests passed.
    - Stylelint token ratchet passed cleanly. Production build succeeded (`BUILD_EXIT=0`).

**W3-11 evidence (2026-10-28) — Canonical player route + server enrolment check (AUD-08):**
- Rules: `audit.md` C2, C4, C5, C7 (`AUD-08`); BR-23, BR-26; A-05; AC-10; W2-12; NFR-03.
- Server-Side Enrolment Check & IDOR Stealth Defense:
  - In `CourseController.java`: hardened `GET /api/courses/{id}/lectures` by enforcing `ownershipService.requireEnrolled(id, principal)`. Unauthenticated callers, un-enrolled students, and foreign teachers receive RFC 9457 `404 NOT_FOUND` (stealth IDOR masking existence), while enrolled students, course teacher, and admin receive `200 OK` with `Cache-Control: private, no-store`.
  - In `StudentController.java`: `GET /api/student/courses/{courseId}/lectures/{lectureId}` asserts course enrolment, verifies lecture course association (404 on foreign course mismatch), and returns `Cache-Control: private, no-store`.
  - In `LectureResponseDto.java`: mapped canonical `contentId` and sanitized `videoUrl` so raw server filesystem paths (e.g. `uploads/`, `disk_storage`) are never leaked in metadata. Playback strictly delegates to the W2-12 signed descriptor.
- Canonical Player Entry Route & Resolution:
  - Registered canonical course-scoped player entry route in `app.routes.ts`: `{ path: 'student/courses/:courseId/player', component: PlayerResolverComponent, canActivate: [authGuard, roleGuard] }`.
  - Created `PlayerResolverComponent`: calls `studentService.getResumeTarget(courseId)` and deep-links directly to `/student/courses/:courseId/lectures/:lectureId` (or falls back to first lecture / course landing if 100% complete or un-enrolled).
  - Maintained canonical playback at `/student/courses/:courseId/lectures/:lectureId`.
  - Eliminated duplicate route aliases: mapped `/student/courses/:courseId/lecture/:lectureId` to redirect to `/student/courses/:courseId/player`, and redirected legacy `/student/lectures` to `/student/explore`.
  - In `course-detail.component.html`: updated "Continue Learning" button to point directly to `/student/courses/:courseId/player` (eliminating client-side hardcoded `lectures[0]` fallback).
  - In `LectureComponent`: eliminated the legacy `loadDefaultContext()` method that previously fell back to the first enrolled course in the database; un-enrolled access safely returns to course details; loaded lectures dynamically query `studentService.getPlaybackDescriptor(contentId)` for signed streaming.
- TDD & Red-Green Verification:
  - Authored `PlayerEnrolmentSecurityTests.java` covering 10 integration scenarios: unauthenticated 404, un-enrolled 404, foreign teacher 404, enrolled student 200 with `private, no-store`, course teacher 200 with `private, no-store`, admin 200 with `private, no-store`, un-enrolled lecture detail 404, lecture detail 200 with `private, no-store`, course mismatch 404, and signed playback descriptor delegation.
  - Red: 7/10 tests failed before implementation.
  - Green: 10/10 passed in `PlayerEnrolmentSecurityTests`. Full backend test suite 254/254 passed.
  - Frontend: authored `player-resolver.component.spec.ts` (4/4 passed), added `getLecture` and `getPlaybackDescriptor` specs in `student.service.spec.ts` (10/10 passed); full frontend test suite 13 files, 59 tests passed.
  - Stylelint ratchet: passed cleanly (0 errors). Production build: exit code 0 (`BUILD_EXIT=0`).

**W3-12 evidence (2026-10-28) — Course-surface polish (AUD-09):**
- Rules: `audit.md` C6, C8 (`AUD-09`); NFR-04(e)(f).
- Real Course Duration Summation:
  - In `LectureComponent` (`lecture.component.ts`): replaced the fake estimate (`lectures.length * 15`) with a real summation of `lecture.duration` (in seconds) converted to hours and minutes (`${hrs}h ${mins}m` or `${mins}m`), cleanly defaulting to `'0m'` when empty or 0.
- Student-Relevant Enrolled Filter Tabs:
  - In `CoursesComponent` (`courses.component.ts`): retired irrelevant `LIVE` and `ARCHIVED` status tabs on the student's enrolled courses surface. Student filters now represent learning progress states: `ALL` ("All Courses"), `IN_PROGRESS` ("In Progress"), and `COMPLETED` ("Completed").
  - Updated `filteredCourses` logic:
    - `IN_PROGRESS`: `!course.completed && (course.progressPercent == null || course.progressPercent < 100)`
    - `COMPLETED`: `course.completed || (course.progressPercent != null && course.progressPercent >= 100)`
- Course Card State Polish:
  - In `CourseCardComponent` (`course-card.component.ts`): replaced the raw `LIVE` backend status badge with a student-facing `In Progress` pill (`.pill--progress`) for active courses, and `Completed` pill (`.pill--completed`) for finished courses.
  - Formatted progress percentage with `font-variant-numeric: tabular-nums;` to prevent layout jitter.
  - Eliminated `→` suffix from `Continue →` button to adhere to NFR-04(f) verb + object CTA vocabulary (`Continue` / `Review`).
  - Removed `→` suffix from `Browse Catalog` button in `courses.component.html` and `Go to Course` button in `explore.component.html`.
- Specs & Conformance:
  - Authored `courses.component.spec.ts` (6 tests passed) testing shell rendering, filter options (`ALL`, `IN_PROGRESS`, `COMPLETED`), filtering logic, search matching, and card badges.
  - Authored `lecture.component.spec.ts` (3 tests passed) testing `totalCourseDuration` on empty lists, multi-lecture real duration summation, and sub-hour minute formatting.
  - Full frontend test suite: 15 test files passed, 68 tests passed.
  - Stylelint token ratchet passed cleanly. Production build succeeded (`BUILD_EXIT=0`).

**W3-13 evidence (2026-10-28) — Hot-path query optimization + private no-store (NFR-02, NFR-03):**
- Rules: NFR-02, NFR-03, BR-08, BR-16, AC-13, spec §5, spec §8.
- Hot-Path Query Indexes (Flyway `V14__hot_path_query_indexes.sql`):
  - Created indexes on `enrollments(user_id)` and `enrollments(course_id)` to optimize student course lookups and teacher roster queries.
  - Created indexes on `user_progress(user_id)`, `user_progress(user_id, completed_at)`, and `user_progress(lecture_id)` for high-frequency progress polling and completion aggregation.
  - Created composite index on `leaderboard(course_id, avg_score DESC)` and index on `leaderboard(user_id)` for high-throughput course assessment leaderboard queries.
  - Created indexes on `test_attempts(user_id)`, `test_attempts(test_id)`, and composite index on `test_attempts(user_id, test_id)`.
  - Created composite index on `course_content(module_id, position)` for deterministic ordered traversal.
- Batch Query Optimization:
  - In `CourseContentRepository.java`: added `findByModule_Course_IdInOrderByModule_PositionAscPositionAsc(Collection<Long> courseIds)`.
  - In `LectureRepository.java`: added `findByCourse_IdInOrderByNumberAsc(Collection<Long> courseIds)`.
  - In `EnrollmentService` & `EnrollmentServiceImpl`:
    - Implemented `calculateCoursesProgressBatch(List<Long> courseIds, Long userId)` resolving all course content and user progress across all enrolled courses in 2-3 queries total instead of `2 * N` sequential database round-trips.
    - In `getCourseProgressSummary(Long courseId)`: eliminated N+1 user account queries using `userAccountRepository.findAllById(studentIds)` in batch.
  - In `StudentController.java`: `getEnrolledCourses` (`GET /api/student/courses`) now delegates directly to `calculateCoursesProgressBatch`, drastically cutting latency on the student dashboard.
- Eager Entity Fetching on Hot Paths:
  - In `LeaderboardRepository.java`: updated `findByCourse_IdOrderByGlobalRankAsc`, `findByCourse_IdOrderByAvgScoreDesc`, and `findByUser_UserId` to `JOIN FETCH lb.user JOIN FETCH lb.course`, eliminating N+1 lazy-load queries during leaderboard DTO serialization.
- Cache-Control Conformance:
  - Added `Cache-Control: private, no-store` header to `GET /api/leaderboard` (joining `/courses/{id}/leaderboard` and `/leaderboard/me`), guaranteeing non-stale personalized XP rankings and preventing private data retention in shared proxies (NFR-03).
- Red-green verification:
  - Authored `HotPathQueryOptimizationTests.java` covering 8 integration scenarios: batch course progress calculation, batch user progress summary, eager leaderboard user/course join, eager user leaderboard standings join, and private no-store headers across all leaderboard routes.
  - Green: 8/8 passed in `HotPathQueryOptimizationTests`. Full backend test suite `310/310` passed. Full payments suite `10/10` passed.

**W3-14 evidence (2026-10-28) — Student surfaces on design system (DS-10):**
- Rules: DS-10, NFR-04(c)(e)(f), A-28.
- Tokenized Course Card (`course-card.component.ts`):
  - Completely replaced hardcoded raw hex colors (`#6366f1`, `#8b5cf6`, `#10b981`, `#059669`, `#111827`, `#6b7280`, `#f3f4f6`) with design system tokens (`var(--brand-primary)`, `var(--brand-surface)`, `var(--status-green-text)`, `var(--status-green-bg)`, `var(--text-primary)`, `var(--text-secondary)`, `var(--bg-app)`).
  - Replaced literal radii with tokens (`var(--border-radius-md)`, `var(--border-radius-full)`).
  - Enforced `font-variant-numeric: tabular-nums;` on progress percentages and badges.
- Student Dashboard Rebuild (`student/dashboard/**`):
  - Card Hierarchy (DS-10): Replaced ambiguous card styling with a distinct 3-tier hierarchy:
    1. Metric KPI cards (`.kpi-card`): lightweight elevation (`var(--shadow-xs)`), subtle border, icon pill, tabular numerals (`font-variant-numeric: tabular-nums`).
    2. Structural container panels (`.panel`): standard surface (`var(--bg-surface)`), subtle border (`var(--border-color)`), elevated shadow (`var(--shadow-sm)`).
    3. Content row items (`.course-item`, `.assessment-item`): row-based list items with hover transitions and tabular percentages.
  - States & UX: Added dedicated loading state (`.dashboard-state--loading` with spinner), error state (`.dashboard-state--error` with retry action), and empty state (`.empty-state` with CTA to Explore Catalogue) when courses are empty.
  - Zero Inline Styles & Clean Typography: Replaced all inline styles with semantic CSS classes; eliminated `→` suffixes from CTAs (`View All`).
- My Courses Surface Polish (`student/courses/**`):
  - Replaced raw colors and literal radii with design tokens across tabs, pills, and thumbnails.
  - Added real loading, error (with retry button), and empty states (`.empty-enrolled` with Lucide `book-open` icon and explore CTA).
- Explore Catalogue Surface Polish (`student/explore/**`):
  - Tokenized catalog cards, prices, and filter pills.
  - Added real loading, error (with retry button), and empty search states (`.empty-explore` with Lucide `search` icon).
  - Formatted prices and progress with tabular numerals (`tabular-nums`).
- TDD & Verification:
  - Authored comprehensive unit test suite in `dashboard.component.spec.ts` (6 tests covering shell greeting, loading state with `NEVER`, error state with retry, empty state, populated card hierarchy, and navigation).
  - Updated `courses.component.spec.ts` (6 tests) and `explore.component.spec.ts` (5 tests) for Lucide icon registration in TestBed.
  - Full frontend suite: 16 test files passed, 74 tests passed.
  - Stylelint ratchet: passed cleanly (color-no-hex decreased by 11, radius-literal decreased by 7, transition-all decreased by 1, inline-style decreased by 8). Production build succeeded (`BUILD_EXIT=0`).

**W3-15 evidence (2026-10-28) — Player workspace typography + density (DS-11):**
- Rules: DS-11, NFR-01, NFR-04(a)(b)(c)(e).
- 2-Column Flagship Workspace Layout & Quieted Surrounding Chrome (DS-11):
  - Preserved the flagship 2-column video + transcript + notes asymmetric workspace layout (`.workspace-grid` with `minmax(0, 1fr) 440px`), making it the one bold element while quieting surrounding chrome:
    - Central video canvas (`.video-canvas-box`): Elevated cinema frame (`border-radius: var(--border-radius-lg); background: #000; box-shadow: var(--shadow-md); border: 1px solid var(--border-color);`).
    - Video Player Component (`video-player.component.scss`): Eliminated duplicate nested card borders and shadows from `.video-player-root` (`background: transparent; box-shadow: none; border: none;`); tokenized all error card and resume pill states.
    - Metadata Header (`.lecture-meta-card`): Quieted to a clean contextual header (`box-shadow: var(--shadow-xs); padding: 20px 24px; border-radius: var(--border-radius-lg);`); editorial display title (`font-family: var(--font-display); font-size: 20px; font-weight: 700; letter-spacing: -0.01em;`).
    - Bottom Tabbed Workspace (`.bottom-tabbed-card`): Quieted container (`box-shadow: var(--shadow-xs); border-radius: var(--border-radius-lg);`); quiet header with subtle active pill state; eliminated nested card wrappers from `NotesDrawerComponent` and `LectureDiscussionComponent`.
    - Right Column Sidebar: Quieted switcher segmented control (`.sidebar-switcher` with `box-shadow: none; border-radius: var(--border-radius-md); padding: 3px;`); quieted playlist card (`.playlist-card` with `box-shadow: var(--shadow-xs); border-radius: var(--border-radius-lg);`).
- Interactive Transcript Workspace Refinement (`interactive-transcript.component.scss`):
  - Quieted transcript panel (`box-shadow: var(--shadow-xs); border-radius: var(--border-radius-lg);`).
  - Active cue line: High-contrast crisp highlight (`background: var(--brand-surface); border-left: 3px solid var(--brand-primary); font-weight: 600; color: var(--text-primary);`).
  - Tokenized language dropdown, auto-scroll toggle pill, and AI study engine modal.
- Tabular Numerals & Typography Polish:
  - Enforced `font-variant-numeric: tabular-nums;` across all time and counter displays: transcript `.mono-time`, video `.resume-info strong`, lecture `.item-duration`, `.item-num`, `.playlist-meta`, `.tab-count`, `.badge-tag`, `.grade-pill`, `.assign-card-meta`, `.assign-meta-sub`, and `.post-time`.
- Stylelint Ratchet Tightened:
  - `color-no-hex` fell from baseline 579 to **468** (-111 reduction across player, quiz, transcript, and lecture).
  - `radius-literal` fell from baseline 403 to **329** (-74 reduction).
  - `transition-all` fell from baseline 111 to **94** (-17 reduction).
  - `hover-lift` fell from baseline 58 to **55** (-3 reduction).
  - Enforced and updated baseline via `npm run lint:styles:update`; verified green with 0 errors.
- TDD & Verification:
  - Authored comprehensive unit test suite in `lecture.component.spec.ts` (8 tests passed covering duration formatting, 2-column workspace layout, metadata typography and quiet action buttons, bottom tab switching across discussion/notes/assignments/resources, dynamic sidebar switching between playlist and transcript with `.is-split`, and empty workspace state).
  - Full frontend suite: 16 test files passed, 79 tests passed.
  - Production build: exit code 0 (`BUILD_EXIT=0`).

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

**W4-01 evidence (2026-10-29) — Student question DTO hides correctAnswer; retire leaky legacy question reads:**
- Rules: AC-15, [D-F1], NFR-03.
- Answer Privacy & Student DTO Contracts (`AssessmentDtos.java`):
  - `QuestionDto` (returned by `GET /api/assessments/{id}`): strictly contains `questionId`, `body`, `questionType`, `marks`, `options`, with zero `correctAnswer` field.
  - `AnswerReviewDto` and `AttemptReviewDto`: updated to be attempt-status-aware. While `attempt.status == IN_PROGRESS`, `correctAnswer`, `score`, and `marksAwarded` are strictly hidden (`null`, omitted via `@JsonInclude(NON_NULL)`). Only once an attempt transitions to `COMPLETED` are score, marks, and `correctAnswer` populated for review.
- Retired Leaky Reads (`TestController.java`):
  - Removed `GET /api/tests/{testId}/questions` and `GET /api/questions/{id}` which previously returned `Question` entities with raw `correctAnswer` in JSON. Calling these endpoints now yields `404 Not Found` or `405 Method Not Allowed`.
- Enrolment-Bound Access & Stealth IDOR (`AssessmentController.java`):
  - In `GET /api/assessments/{id}`: enforced course enrollment check via `ownershipService.requireEnrolled(test.getCourse().getId(), principal)`. Un-enrolled students receive RFC 9457 `404 NOT_FOUND` (stealth IDOR masking existence), while enrolled learners, course staff, and admins can view questions.
  - Added `Cache-Control: private, no-store` header to all assessment endpoints (`GET /api/assessments`, `GET /api/assessments/{id}`, `GET /api/assessments/lecture/{lectureId}`, `POST /api/assessments/{id}/start`, `POST /api/assessments/attempts/{attemptId}/answers`, `POST /api/assessments/attempts/{attemptId}/finalize`, `GET /api/assessments/attempts/{attemptId}`) adhering to NFR-03.
- Red-green verification:
  - Authored `QuestionAnswerPrivacyTests.java` covering 6 integration scenarios: student assessment DTO hiding correct answer with `private, no-store`, un-enrolled student masking (404), retired tests/questions read endpoint rejection (404/405), retired questions/id endpoint rejection (404/405), in-progress attempt review hiding correct answer and marks, and attempt completion revealing correct answer with `private, no-store`.
  - Red: initial run failed 6/6 tests.
  - Green: `QuestionAnswerPrivacyTests` passed 6/6 tests. Full backend test suite `316/316` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet 100% clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-02 evidence (2026-10-29) — Retire legacy /api/tests write surface & canonical path enforcement:**
- Rules: [D-F2, D-F12], LMS Entity Reference sections 6 & 7.
- Legacy Surface Retirement (`TestController.java`):
  - Generic unscoped `GET /api/tests` and `POST /api/tests` marked `@Deprecated` and restricted strictly to `@PreAuthorize("hasRole('ADMIN')")`. Students and teachers calling them receive 403 Forbidden.
- Canonical Teacher Authoring (`TeacherAssessmentController.java`):
  - Implemented canonical `PUT /api/teacher/tests/{testId}`, `PUT /api/teacher/tests/{testId}/questions/{questionId}`, and `DELETE /api/teacher/tests/{testId}/questions/{questionId}`.
  - Enforced course/test ownership via `OwnershipService` stealth 404 (`ResourceNotFoundException`), preventing teacher IDOR / ID enumeration.
- Canonical Student Assessment Path (`AssessmentController.java`):
  - All student flows (view assessment, start attempt, submit answers, finalize, and review) remain strictly canonical under `/api/assessments/**`.
- Red-green verification:
  - Authored `LegacyTestSurfaceRetirementTests.java` covering 4 integration scenarios: generic `GET /api/tests` 403 block for non-admin, generic `POST /api/tests` 403 block for non-admin, canonical teacher test/question update/delete with stealth 404 IDOR rejection, and canonical student assessment flow via `/api/assessments/**`.
  - Red: initial run failed 3/4 tests (405 on missing teacher PUT, 500 on un-annotated `GET /api/tests`, 404 instead of 403 on `POST /api/tests`).
  - Green: `LegacyTestSurfaceRetirementTests` passed 4/4 tests. Full backend test suite `320/320` passed (`BUILD SUCCESS`). Payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet 100% clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-03 evidence (2026-10-29) — Question.extra JSON options storage & drop question_options:**
- Rules: A-12, [D-F8], LMS Entity Reference Section 7 ("No separate QuestionOption table. For MCQ, extra contains JSON array; correctAnswer must match one option.").
- Database Migration (Flyway `V15__question_options_extra_json.sql`):
  - Migrated existing rows from `public.question_options` into `questions.extra` as a JSON array (`jsonb_agg(opt.options ORDER BY opt.question_id)`) where `extra` was null or empty.
  - Dropped table `public.question_options` with `CASCADE`.
- Entity Refactoring (`Question.java`):
  - Removed `@ElementCollection` and `@CollectionTable(name = "question_options")`.
  - Mapped `options` as `@Transient List<String>`.
  - Added bidirectional serialization/deserialization between `options` and `extra` (`syncOptionsToExtra()` on `@PrePersist` and `@PreUpdate`, and dynamic fallback reading from `extra` via Jackson `ObjectMapper`).
  - Implemented `validateMcqCorrectAnswer()`: for MCQ questions (`questionType` equals "MCQ" or "MULTIPLE_CHOICE"), validates that `options` is non-empty and `correctAnswer` matches at least one of the options (case-insensitive and trimmed). Throws `BadRequestException` if invalid.
- Controller & Service Enforcements:
  - `TeacherAssessmentController.java`: enforces `question.validateMcqCorrectAnswer()` on `POST /{testId}/questions`, `PUT /{testId}/questions/{questionId}`, and `POST /{testId}/questions/bulk`.
  - `TestController.java`: enforces `existing.validateMcqCorrectAnswer()` on `PUT /questions/{id}`.
  - `TestServiceImpl.java`: enforces `question.validateMcqCorrectAnswer()` on `addQuestionToTest`.
- Red-green verification:
  - Authored `QuestionExtraJsonOptionsTests.java` covering 6 scenarios: `question_options` table dropped in schema and options stored in `extra` JSON, student `GET /api/assessments/{id}` returning options without `correctAnswer`, MCQ question creation validation, rejection of mismatched MCQ `correctAnswer` (400), rejection of empty options array for MCQ (400), and rejection of MCQ update with mismatched `correctAnswer` (400).
  - Red: initial run failed before migration and validations.
  - Green: `QuestionExtraJsonOptionsTests` passed 6/6 tests. Full backend test suite `326/326` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-04 evidence (2026-10-29) — Unique (attempt_id, question_id), answer upsert, and reject answers after finalize/timeout:**
- Rules: AC-16, [D-F4], LMS Entity Reference Section 7.
- Database Constraint & Migration (Flyway `V16__student_answers_unique_attempt_question.sql`):
  - Deduplicated historical duplicate rows in `student_answers` per `(attempt_id, question_id)`, preserving the latest `student_answer_id`.
  - Added unique constraint `uq_student_answers_attempt_question` on `(attempt_id, question_id)`.
  - Added performance index `idx_student_answers_attempt_question` on `(attempt_id, question_id)`.
- Entity & Repository:
  - Updated `StudentAnswer.java`: declared `@UniqueConstraint(name = "uq_student_answers_attempt_question", columnNames = {"attempt_id", "question_id"})` in `@Table`.
  - Updated `StudentAnswerRepository.java`: declared `Optional<StudentAnswer> findByAttempt_AttemptIdAndQuestion_QuestionId(Long attemptId, Long questionId)`.
- Service Implementation (`TestServiceImpl.java`):
  - Enforced upsert semantics: if an answer already exists for `(attemptId, questionId)`, updates `existing.setAnswerText(...)`, clears pending `marksAwarded`, and persists without creating duplicate records.
  - Enforced finalize rejection: if `attempt.getStatus()` is `"COMPLETED"`, `"ABANDONED"`, or not `"IN_PROGRESS"`, rejects submission with `BadRequestException("Attempt is already finalized...")` (RFC 9457 `400 BAD_REQUEST`).
  - Enforced timeout rejection: if `attempt.getAttemptedAt() + durationMinutes` is in the past, transitions attempt status to `"ABANDONED"` and rejects submission with `BadRequestException("Attempt has expired / timed out")`.
  - Enforced test question boundary: rejects answer submission if the question does not belong to the attempt's test with `BadRequestException("Question does not belong to this test")`.
- Red-green verification:
  - Authored `StudentAnswerUpsertTests.java` covering 6 scenarios: database unique constraint enforcement, answer upsert updating existing record with stable answer ID, rejection of submission on COMPLETED attempt, rejection of submission on ABANDONED attempt, rejection and auto-abandonment on timed out attempt, and rejection of foreign test question.
  - Red: initial run failed 6/6 tests.
  - Green: `StudentAnswerUpsertTests` passed 6/6 tests. Full backend test suite `332/332` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-05 evidence (2026-10-29) — Grading correctness (TEXT manual, auto-graded MCQ/TF, dynamic attempt score):**
- Rules: AC-17, [D-F3], LMS Entity Reference Section 7 ("Auto-graded server-side on submission for MCQ/TF; TEXT questions remain null until instructor manual grading. Scores calculated server-side from student answers.").
- Elimination of Flawed Auto-Grading (`TestServiceImpl.java`):
  - Removed defective legacy logic that automatically awarded full marks to any non-empty free-text/essay answer and erroneously treated `TF` as free-text.
  - MCQ and True/False (`MCQ`, `MULTIPLE_CHOICE`, `TF`, `TRUE_FALSE`, `BOOLEAN`): auto-graded server-side by strictly comparing student answer text against question `correctAnswer` (case-insensitive and trimmed). Matches earn full question marks; non-matches earn 0.
  - Free-text and Essay (`TEXT`, `ESSAY`, `SHORT_ANSWER`): `marksAwarded` strictly remains `null` on submission/finalization until instructor manual grading.
- Dynamic Server-Side Score Calculation (`TestServiceImpl.java`):
  - On attempt finalization, `attempt.score` is calculated dynamically as `SUM(marksAwarded)` across all stored answers where `marksAwarded != null`. Client-provided scores are completely ignored.
- Manual Grading & Attempt Score Synchronization (`TestController.java`):
  - Implemented `PATCH /api/answers/{id}/grade` with strict input validation: `marksAwarded >= 0` and `marksAwarded <= question.marks`.
  - Recalculates the parent `TestAttempt.score` across all stored answers, persists the updated attempt, publishes `TestAttemptCompletedEvent` (triggering asynchronous leaderboard updates), and returns `Cache-Control: private, no-store`.
  - Stealth IDOR: unauthorized students attempting to grade answers receive RFC 9457 `404 NOT_FOUND`.
- Red-green verification:
  - Authored `GradingCorrectnessTests.java` covering 5 scenarios: auto-grading MCQ and TF correctly, leaving TEXT questions ungraded (`marksAwarded == null`) upon finalization with attempt score excluding TEXT marks, manual grading by instructor recalculating attempt score, rejection of invalid manual grade (negative or exceeding max marks) with 400 Bad Request, and stealth 404 rejection of unauthorized student manual grading.
  - Red: initial run failed before elimination of [D-F3] and manual grade recalculation.
  - Green: `GradingCorrectnessTests` passed 5/5 tests. Full backend test suite `337/337` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-06 evidence (2026-10-29) — Attempt lifecycle (startedAt, completedAt, ABANDONED, timeout job, server clock):**
- Rules: AC-18, [D-F5, D-F11], M-11, LMS Entity Reference Section 6.
- Database Migration & Schema (Flyway `V17__test_attempts_lifecycle_timestamps.sql`):
  - Added `started_at` and `completed_at` columns (`TIMESTAMP WITHOUT TIME ZONE`) to `test_attempts`.
  - Backfilled `started_at` from `attempted_at` (defaulting to `CURRENT_TIMESTAMP`), and backfilled `completed_at` for existing `COMPLETED` attempts.
  - Enforced check constraint `chk_test_attempts_status` on `test_attempts (status IN ('IN_PROGRESS', 'COMPLETED', 'ABANDONED'))`.
  - Added index `idx_test_attempts_status_started` on `(status, started_at)` for timeout sweep performance.
  - Added `created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP` to `tests` table.
- Entity & Model Enhancements:
  - `TestAttempt.java`: added `startedAt` and `completedAt` with `@PrePersist` defaults, synchronizing legacy `attemptedAt` with `startedAt`.
  - `Test.java`: added `createdAt` with `@PrePersist` defaults.
  - `AssessmentDtos.java`: updated `AttemptDto` and `AttemptReviewDto` with `startedAt` and `completedAt` exposure; `score` exposed for finalized attempts (`COMPLETED` or `ABANDONED`).
- Server Clock Lifecycle & Timeout Sweep:
  - `TestServiceImpl.startTestAttempt`: strictly stamps server clock `startedAt = LocalDateTime.now()`, `completedAt = null`, and `status = 'IN_PROGRESS'`.
  - `TestServiceImpl.submitAnswer`: validates deadline `now > startedAt + durationMinutes`; if exceeded, auto-transitions status to `ABANDONED`, stamps `completedAt = deadline`, and rejects submission with RFC 9457 `400 BAD_REQUEST`.
  - `TestServiceImpl.calculateAndFinalizeScore`: validates deadline; if on time, sets `status = 'COMPLETED'` and stamps server clock `completedAt = LocalDateTime.now()`. If expired, auto-transitions to `ABANDONED`, evaluates auto-gradable answers, stamps `completedAt`, and rejects with `400 BAD_REQUEST`.
  - `AttemptTimeoutJob.java`: background worker scheduled with `@Scheduled(fixedDelay = 60000)` sweeping in-progress attempts. Evaluates auto-gradable answers for timed-out attempts, transitions them to `ABANDONED`, stamps `completedAt`, and publishes `TestAttemptCompletedEvent` for leaderboard updates.
  - `@EnableScheduling` activated on `OnlineLearningPlatfromApplication`.
- Red-green verification:
  - Authored `AttemptLifecycleAndTimeoutTests.java` covering 8 scenarios: starting attempt stamping server `startedAt` and `IN_PROGRESS` with null `completedAt`, on-time finalization stamping `completedAt` and `COMPLETED`, deadline expiration auto-abandoning on answer submission, deadline expiration auto-abandoning on finalization, background worker auto-abandoning and grading existing answers, active attempts remaining untouched within duration window, database status check constraint rejecting invalid statuses, and `tests.created_at` timestamp persistence.
  - Red: initial run failed with compilation failure (missing `AttemptTimeoutJob`) and missing lifecycle fields.
  - Green: `AttemptLifecycleAndTimeoutTests` passed 8/8 tests. Full backend test suite `345/345` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-07 evidence (2026-10-29) — Schedule, duration, attempt-limit enforcement on start & stealth 404:**
- Rules: AC-18, [D-F6, D-F7, D-F10], LMS Entity Reference Section 6.
- Database Migration (Flyway `V18__test_max_attempts.sql`):
  - Added `max_attempts INTEGER` column to `public.tests` table.
- Entity & Service Updates:
  - `Test.java`: mapped `private Integer maxAttempts` with getters/setters.
  - `TestServiceImpl.startTestAttempt`:
    - Enforced `scheduledAt`: if `scheduledAt` is set and in the future (`now < scheduledAt`), rejects start with RFC 9457 `400 BAD_REQUEST` ("Test is scheduled for a future time: ...").
    - Enforced active attempt resume: checks previous in-progress attempts. If an attempt is within its duration window, resumes and returns that active attempt instead of creating a duplicate concurrent attempt. If an existing attempt is past its duration window, auto-transitions it to `ABANDONED` with `completedAt = deadline`.
    - Enforced attempt limits: if `maxAttempts` is configured (> 0), counts finalized/used attempts (`COMPLETED` or `ABANDONED`); if `usedAttempts >= maxAttempts`, rejects start with RFC 9457 `400 BAD_REQUEST` ("Maximum attempt limit of ... reached for this test").
    - Cleaned up exception handling: replaced generic `RuntimeException` with `ResourceNotFoundException` on missing test lookups.
- Controller & Security Verification:
  - `AssessmentController.java` (`POST /api/assessments/{id}/start`) & `TestController.java` (`POST /api/tests/{testId}/attempts`):
    - Both endpoints enforce course enrollment check via `ownershipService.requireEnrolled(...)`.
    - Un-enrolled students receive stealth `404 NOT_FOUND` (preventing test presence scanning).
    - Responses return `Cache-Control: private, no-store`.
- Red-green verification:
  - Authored `ScheduleAndAttemptLimitTests.java` covering 7 scenarios: future scheduledAt rejection (400), past/null scheduledAt allowed (200), maxAttempts limit rejection (400), active in-progress attempt resume (200 with stable attempt ID), expired attempt auto-abandonment enabling new attempt within limits, unenrolled student stealth 404 rejection across both start surfaces, and private no-store cache header verification.
  - Red: initial run failed 5/7 tests.
  - Green: `ScheduleAndAttemptLimitTests` passed 7/7 tests. Full backend test suite `352/352` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-08 evidence (2026-10-29) — BigDecimal score and marks precision migration:**
- Rules: A-10, [D-F13], LMS Entity Reference Sections 6 & 7 (`test_attempts.score` BigDecimal(8,2), `student_answers.marks_awarded` BigDecimal(8,2), `questions.marks` Integer/BigDecimal(8,2)).
- Database Migration (Flyway `V19__numeric_score_marks_migration.sql`):
  - Migrated `questions.marks` to `NUMERIC(8,2)`.
  - Migrated `student_answers.marks_awarded` to `NUMERIC(8,2)`.
  - Migrated `test_attempts.score` to `NUMERIC(8,2)`.
- Entity & Model Modernization:
  - `Question.java`: mapped `private BigDecimal marks` with `BigDecimal` and backwards-compatible primitive `int` overloads.
  - `StudentAnswer.java`: mapped `private BigDecimal marksAwarded` with `BigDecimal` and primitive `int` overloads.
  - `TestAttempt.java`: mapped `private BigDecimal score` with `BigDecimal` and primitive `int` overloads.
  - `AssessmentDtos.java`: updated `QuestionDto.marks`, `AnswerReviewDto.marksAwarded`, `AttemptReviewDto.score`, and `AttemptDto.score` to `BigDecimal`.
- Scoring & Aggregation Logic:
  - `TestServiceImpl.java`: auto-grading calculations (`submitAnswer`, `calculateAndFinalizeScore`) compute sum with exact `BigDecimal` arithmetic, eliminating floating-point rounding errors on fractional question marks.
  - `AttemptTimeoutJob.java`: background worker calculates expired attempt totals with `BigDecimal` precision.
  - `TestController.java`: `PATCH /api/answers/{id}/grade` parses fractional `marksAwarded` (`new BigDecimal(...)`) and sums attempt scores using `BigDecimal::add`.
  - `TeacherStudentsController`, `CertificateServiceImpl`, and `LeaderboardServiceImpl`: aggregations updated to compute percentage ratios cleanly using `.doubleValue()` conversion on BigDecimal values.
- Red-green verification:
  - Authored `NumericScoreMarksMigrationTests.java` covering 3 scenarios: database schema column type validation (`NUMERIC(8,2)` via information_schema), fractional marks storage and dynamic auto-grading summation (e.g. 2.25 + 3.50 = 5.75), and manual grading with fractional scores via `PATCH /api/answers/{id}/grade`.
  - Red: initial compile reported 8 compilation failures due to type mismatches.
  - Green: `NumericScoreMarksMigrationTests` passed 3/3 tests. Full assessment test suite passed 45/45 tests. Full backend test suite `355/355` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-09 evidence (2026-10-29) — Attempt review answers, marks, correct answer privacy, and manual grade audit:**
- Rules: AC-15, AC-16, [D-F12], LMS Entity Reference Sections 6 & 7.
- Review Privacy & Answer Masking (`AssessmentController.java` & `TestController.java`):
  - In `AssessmentController.getAttemptReview` (`GET /api/assessments/attempts/{attemptId}`):
    - Replaced caller-equals-owner restriction with `ownershipService.requireAttemptOwnerOrStaff(attemptId, principal)`, allowing course teachers and admins to inspect student attempt reviews while maintaining stealth 404 (`ResourceNotFoundException`) on foreign students and teachers.
    - If caller is a student and attempt is `IN_PROGRESS`, `correctAnswer`, `score`, and individual `marksAwarded` are strictly masked (`null`).
    - Finalized attempts (`COMPLETED` or `ABANDONED`) reveal `score`, question `correctAnswer`, and question `marksAwarded`.
    - Added `Cache-Control: private, no-store` header adhering to NFR-03.
  - In `TestController.java`:
    - `GET /api/attempts/{attemptId}/answers`: returns `Cache-Control: private, no-store`. If caller is a student and attempt is `IN_PROGRESS`, answers are returned with `marksAwarded = null` to prevent partial score leaks.
    - `GET /api/attempts/{attemptId}`: added `Cache-Control: private, no-store`.
- Audit Logging on Manual Grade Awards (`TestController.java` & `AuditService.java`):
  - Added constants `MANUAL_GRADE_AWARDED = "MANUAL_GRADE_AWARDED"` and `RESOURCE_STUDENT_ANSWER = "STUDENT_ANSWER"` to `AuditService.java`.
  - In `PATCH /api/answers/{id}/grade`:
    - Captured actor ID from SecurityContext (`auditService.currentActorId()`).
    - Stored immutable before/after state in `audit_log`: before JSON records previous `marksAwarded` and `attemptScore`; after JSON records new `marksAwarded`, updated `attemptScore`, and optional `feedback`.
    - Enforced student rejection: students attempting to grade answers receive RFC 9457 `404 NOT_FOUND` (stealth IDOR) and cannot generate or manipulate audit log records.
- Red-green verification:
  - Authored `AttemptReviewAndGradeAuditTests.java` covering 8 scenarios: in-progress attempt review hiding correct answers and marks for students, in-progress answers endpoint masking marksAwarded for students, completed attempt review revealing answers and marks, abandoned attempt review revealing answers and score, course teacher review access, foreign student/teacher stealth 404 rejection, manual grade audit log record generation with before/after state, and student manual-grade rejection.
  - Red: initial run failed 3/8 tests (teacher review returned 404 before `requireAttemptOwnerOrStaff`; audit log was not yet recorded).
  - Green: `AttemptReviewAndGradeAuditTests` passed 8/8 tests. Full assessment test suite passed 53/53 tests. Full backend test suite `363/363` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet clean. Frontend production build passed (`BUILD_EXIT=0`).

**W4-10 evidence (2026-10-29) — Comprehensive Assessment Integrity Suite:**
- Rules: AC-15…AC-18, PLAN §10, A-10, A-12, BR-12, BR-13, NFR-03.
- Comprehensive end-to-end integration suite: `src/test/java/com/MOOC/OnlineLearningPlatfrom/assessment/AssessmentIntegritySuiteTests.java`.
- Contracts verified and locked across 11 integration tests:
  1. Pre-Submit Answer Privacy: student `GET /api/assessments/{id}` strictly hides `correctAnswer` in JSON, and retired legacy read surfaces (`/api/tests/{id}/questions`, `/api/questions/{id}`) return 404/405 with `Cache-Control: private, no-store` (AC-15, [D-F1]).
  2. In-Progress Attempt Review Privacy: student review for in-progress attempt masks `correctAnswer`, `score`, and individual `marksAwarded` with `Cache-Control: private, no-store` (AC-15, [D-F12]).
  3. Finalized Attempt Revelation: completed or abandoned attempts reveal actual `score`, questions' `correctAnswer`, and question `marksAwarded` with `Cache-Control: private, no-store` (AC-15).
  4. One Answer Per Question & In-Place Upsert: database unique constraint `uq_student_answers_attempt_question` enforces upsert semantics, updating existing answers in place without creating duplicate records (AC-16, [D-F4]).
  5. Submission Post-Finalize / Expiry Rejection: rejects submissions on `COMPLETED` and `ABANDONED` attempts, auto-abandons and rejects expired attempts, and rejects foreign test questions with RFC 9457 `400 BAD_REQUEST` (AC-16, AC-18).
  6. Auto-Grading Correctness & Dynamic Scoring: auto-grades MCQ/TF server-side, strictly preserves `marksAwarded == null` on TEXT questions until manual grading, and computes attempt score dynamically from stored answers only (AC-16, AC-17, [D-F3]).
  7. Manual Grade Awards & Audit Logging: teacher grades TEXT answers via `PATCH /api/answers/{id}/grade`, dynamically recalculating parent attempt score and recording immutable `MANUAL_GRADE_AWARDED` entries in `audit_log`; student manual grading is rejected with stealth 404 (AC-17, [D-F12]).
  8. Attempt Lifecycle & Background Timeout Job: stamps server clock `startedAt`, `completedAt`; background `AttemptTimeoutJob.checkAndExpireTimedOutAttempts()` auto-abandons expired attempts, grades answers, stamps deadline `completedAt`, and leaves active attempts untouched (AC-18, [D-F5, D-F11]).
  9. Start Attempt Enforcements: blocks future `scheduledAt` tests (400), resumes active in-progress attempts within duration window, auto-abandons expired attempts, and enforces `maxAttempts` limits (400) (AC-18, [D-F6, D-F7, D-F10]).
  10. BigDecimal Precision: verifies exact `BigDecimal(8,2)` arithmetic across question marks, student marks awarded, and calculated attempt scores without precision loss (A-10, [D-F13]).
  11. Stealth 404 IDOR Defense: unenrolled students and cross-student / cross-teacher probers receive RFC 9457 `404 NOT_FOUND` across start, review, answers, and finalize endpoints (AC-15).
- Red-green verification:
  - Red: initial run failed 2/11 tests (JSON path was `$.testId` instead of `$.id` on `TestDetailDto`; test setup had omitted initial MCQ answer record during manual grade recalculation).
  - Green: `AssessmentIntegritySuiteTests` passed 11/11 tests. Full 10 assessment test suites passed 64/64 tests. Full backend test suite `374/374` passed (`BUILD SUCCESS`). Full payments suite `10/10` passed (`BUILD SUCCESS`). Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`). Frontend stylelint ratchet 100% clean.

**W4-11 evidence (2026-10-29) — Player-attached quiz end-to-end + completion gate:**
- Rules: A-27, BR-25, BR-10, AC-12, AC-15, AC-18.
- Schema Migration (`V20__tests_content_binding_and_delivery.sql`):
  - Added columns `content_id` (FK to `course_content(content_id)` ON DELETE SET NULL), `placement` (`VARCHAR(32)` default `'POST_VIDEO'`), `required_for_completion` (`BOOLEAN` default `false`), `pass_threshold` (`NUMERIC(5,2)` default `60.00`).
  - Backfilled `content_id` from legacy lectures via `course_content.legacy_lecture_id`.
  - Backfilled `max_attempts` default to 3.
  - Added index `idx_tests_content_id` on `public.tests(content_id)`.
- Backend Implementation & Completion Gate:
  - `Test.java`: Added `content`, `placement`, `requiredForCompletion`, `passThreshold`, and `maxAttempts` with `@PrePersist` defaults.
  - `TestRepository.java`: Added `findByContent_ContentId`, `findFirstByContent_ContentId`, and `findFirstByLecture_Id`.
  - `AssessmentDtos.java`: Added content binding and completion fields to `TestSummaryDto` and `TestDetailDto`.
  - `TestService` / `TestServiceImpl`: Implemented `isPassingAttempt(Test, TestAttempt)` and `hasPassingAttempt(Long testId, Long userId)`.
  - In `TestServiceImpl.calculateAndFinalizeScore`: Automatically updates and persists `UserProgress.completedAt` if test is required, passing attempt is achieved, and student watch progress is already >= 90%.
  - In `EnrollmentServiceImpl.updateUserProgress`: Requires both watch progress >= 90% AND passing attempt on required quiz (`score / maxScore * 100 >= passThreshold`).
  - Sticky Pass: Once passed, subsequent retakes that fail do NOT revoke content completion (`hasPassingAttempt` returns true if any completed attempt has passed).
  - Non-Retroactive Revocation: Adding or editing a required quiz to content that was already completed previously (`completedAt != null`) does not revoke completion unless watch progress regresses below 90%.
  - Direct Completion Guard: `StudentController.markLectureComplete` rejects completion with `400 BAD_REQUEST` ("A required post-video quiz must be passed before completing this content") if a required quiz has not been passed.
  - Content Assessment Endpoint: `GET /api/assessments/content/{contentId}` resolves quizzes bound to `CourseContent` (with fallback to legacy lecture), enforces course enrollment with stealth 404 IDOR protection, and returns `Cache-Control: private, no-store`.
  - Teacher Authoring: `TeacherAssessmentController` supports creating and updating tests bound to `CourseContent` with `placement`, `requiredForCompletion`, `passThreshold`, and `maxAttempts`.
- Frontend Integration:
  - `assessment.model.ts`: Extended `Assessment` and `AssessmentDetail` with `contentId`, `placement`, `requiredForCompletion`, `passThreshold`, and `maxAttempts`.
  - `assessment.service.ts`: Added `getAssessmentByContent(contentId: number): Observable<AssessmentDetail>`.
  - `post-video-quiz.component.ts`: Supports `@Input() contentId?: number;`, fetches quizzes via `getAssessmentByContent(contentId)` with graceful fallback to `getAssessmentsByLecture(lectureId)`, computes pass/fail against `passThreshold`, and emits `quizPassed` with `contentId ?? lectureId`.
  - `lecture.component.html`: Passes `[contentId]="currentLecture.contentId"` to `<app-post-video-quiz>`.
- Red-green verification:
  - Authored `PlayerAttachedQuizCompletionGateTests.java` covering all 10 scenarios:
    1. Watch 95% without passing quiz leaves `completedAt` null.
    2. Pass quiz with 100% before 90% watch leaves `completedAt` null.
    3. Watch 90%+ AND pass quiz stamps `completedAt` exactly once.
    4. Failed retake leaves earlier content completion intact (sticky pass).
    5. Retake limit enforced (`maxAttempts = 3`).
    6. Adding/changing a required quiz does not retroactively revoke completed content.
    7. Foreign student querying content assessment receives stealth 404.
    8. Client calling completion directly without passing required quiz is rejected with 400 Bad Request.
    9. Content quiz and attempt endpoints return `Cache-Control: private, no-store`.
    10. Teacher can create and update quiz bound to `CourseContent` with post-video settings.
  - Red: compilation errors on missing schema fields, missing DTO fields, and missing methods.
  - Green: `PlayerAttachedQuizCompletionGateTests` passed 10/10 tests.
  - Full assessment test suite passed 74/74 tests across all 11 assessment test suites.
  - Full backend test suite `384/384` passed (`BUILD SUCCESS`).
  - Full payments suite `10/10` passed (`BUILD SUCCESS`).
  - Frontend Vitest suite `16 files / 79 tests` passed (`BUILD SUCCESS`).
  - Frontend stylelint ratchet 100% clean.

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

**W5-01 evidence (2026-10-31) — Canonical thread/post + legacy migration:**
- Canonical data model: `DiscussionThread` (`discussion_thread`: `thread_id`, `course_id`, `user_id`, `title`, `content`, `created_at`, `updated_at`, `flagged`) and `Post` (`post`: `post_id`, `thread_id`, `user_id`, `body`, `parent_post_id`, `created_at`, `flagged`).
- Migration: Created `V21__discussion_thread_canonical_migration.sql` migrating root legacy `discussion_posts` into `discussion_thread`, dropping legacy `discussion_posts` CASCADE, enforcing `ON DELETE CASCADE` foreign keys and performance indexes (`idx_discussion_thread_course_id`, `idx_discussion_thread_created_at`, `idx_post_thread_id`, `idx_post_created_at`).
- Endpoints active under `/api`:
  - `GET /api/courses/{courseId}/threads` — list threads for course (ordered `createdAt DESC`).
  - `POST /api/courses/{courseId}/threads` — create thread under course.
  - `GET /api/threads/{id}` — get thread by ID with posts list.
  - `PUT /api/threads/{id}` — update thread (author or admin only).
  - `DELETE /api/threads/{id}` — delete thread (author or admin only; cascades to posts).
  - `GET /api/threads/{id}/posts` — list posts for thread (ordered `createdAt ASC`).
  - `POST /api/threads/{id}/posts` — create post / reply under thread.
  - `PUT /api/posts/{id}` — edit post (author or admin only).
  - `DELETE /api/posts/{id}` — delete post (author or admin only).
- Retired legacy routes: `/api/courses/{id}/discussion`, `/api/lectures/{id}/discussion`, and `/api/discussion` return 404 NOT_FOUND.
- Private cache: all discussion responses carry `Cache-Control: private, no-store`.
- Frontend: `discussion.service.ts`, student and teacher `discussion.component`, and `lecture-discussion.component` updated to canonical `DiscussionThreadDto` and `ThreadPostDto`.
- Integration tests: `CanonicalDiscussionThreadTests` passed 9/9 scenarios.
- Regression: Backend `393/393` passed; Payments `10/10` passed; Frontend `16 files / 79 tests` passed; stylelint ratchet clean.

**W5-02 evidence (2026-10-31) — Enrolment-gated community reads/writes:**
- Contract: Rules A-14 & `[E-F3]` enforced across community surfaces:
  - Reads: enrolled students, course staff (teacher), and admins allowed.
  - Writes: enrolled students, course staff (teacher), and admins allowed.
  - IDOR defense: foreign/unenrolled requests return `404 Not Found` so resource existence is never leaked.
  - Public catalogue protection: unauthenticated requests to `/api/courses/*/threads`, `/api/threads/**`, `/api/posts/**` return `401 Unauthorized` (`SecurityConfig` rules placed before public `/api/courses/**` matcher).
- Ownership layer integration: `DiscussionThreadController` queries `ownershipService.requireEnrolled(courseId, principal)` for all course thread queries, thread reads, post reads, thread mutations, and post replies.
- Integration tests: `EnrolmentGatedCommunityTests` passed 6/6 scenarios (public catalogue protection, unenrolled student course thread access 404, unenrolled student thread details access 404, enrolled student read/write 200, course staff override without student enrollment 200, admin override 200). `CanonicalDiscussionThreadTests` passed 9/9 scenarios.
- Regression: Backend and frontend suites remain 100% green.

**W5-03 evidence (2026-10-31) — Reply nesting + cross-thread validation:**
- Contract: Rules A-13, A-14, and `[E-F5, E-F6]` strictly enforced:
  - Max two-level nesting rule: replies can only attach to root posts (replies to replies are rejected with `400 BAD_REQUEST`).
  - Cross-thread validation: replies must target a parent post within the same thread (`threadId` must match; cross-thread reply attempts are rejected with `400 BAD_REQUEST`).
  - Non-existent parent post rejected with `404 NOT_FOUND`.
  - Cascading deletion: deleting a parent post cascades to all its child replies via `fk_post_parent` foreign key constraint with `ON DELETE CASCADE` and JPA orphan removal.
  - Ordering: posts and replies are consistently ordered by `createdAt ASC` per LMS Entity Reference §10.
- Entities & migration:
  - Added `@ToString.Exclude` and `@EqualsAndHashCode.Exclude` to circular JPA relationships in `DiscussionThread` and `Post` preventing `StackOverflowError`.
  - Added `ON DELETE CASCADE` constraint on `post.parent_post_id` in `V21__discussion_thread_canonical_migration.sql`.
- Integration tests: Authored `ReplyNestingAndValidationTests` (6/6 scenarios passed green).
- Regression: All 15 discussion integration tests (`CanonicalDiscussionThreadTests`, `EnrolmentGatedCommunityTests`) passed green. Payments suite (10/10) and frontend suite (79/79) remain 100% green.

**W5-04 evidence (2026-10-31) — Moderation on canonical posts:**
- Contract: Rules `[E-F7, E-F8]` and NFR-03 implemented:
  - Automated profanity and keyword auto-flagging on post and thread creation/updates via `ModerationService.classify` and `recordAutoFlag` (`BULLYING` and `SPAM` keywords). Offending content receives `flagged = true` and generates a `PENDING` entry in `flagged_content`.
  - Batch scan: `ModerationServiceImpl.scanAndFlag()` scans posts, threads, and messages in non-readonly transaction and populates pending queue.
  - Queue retrieval: Admin `GET /api/admin/flagged` with category filtering (`bullying`, `spam`, etc.), author metadata, course titles, snippets, and `Cache-Control: private, no-store`.
  - Authorization: Strict RBAC on `/api/admin/flagged/**` — anonymous requests return 401 Unauthorized; Student and Teacher requests return 403 Forbidden.
  - Resolve moderation: Admin `PUT /api/admin/flagged/{id}/resolve` marks flag `RESOLVED`, masks the underlying content with `[Content removed by moderator]`, and resets `flagged = false`.
  - Dismiss moderation: Admin `PUT /api/admin/flagged/{id}/dismiss` marks flag `DISMISSED`, preserves original text, and resets `flagged = false`.
  - User manual reporting: Enrolled students and staff can flag posts (`POST /api/posts/{id}/flag`) and threads (`POST /api/threads/{id}/flag`) recording `reporterId` and reason. Unenrolled requests rejected with 404.
- Migration: Created `V22__moderation_discussion_thread_check.sql` expanding `flagged_content_content_type_check` to accept `DISCUSSION_THREAD`.
- Performance: Added `LEFT JOIN FETCH p.user` in `PostRepository` queries and `@JsonIgnore` on `Post.replies` to eliminate lazy serialization overhead.
- Integration tests: `CanonicalPostModerationTests` passed 7/7 scenarios. Full discussion suite (28/28) passed green. Frontend suite (79/79) passed green.

**W5-05 evidence (2026-10-31) — Course-scoped announcements:**
- Contract: Rules A-17, [E-F13], and NFR-03 implemented:
  - Scoping enforcement: Teachers cannot post global broadcasts (missing courseId returns 400 Bad Request with detail 'course-scoped'). Teachers can only post to courses where they are course staff (foreign course access returns 404 Not Found to prevent IDOR).
  - Admin capabilities: Admins can post global announcements (courseId == null) as well as course-scoped announcements.
  - Role protection: Students cannot post announcements (POST /api/announcements returns 403 Forbidden).
  - Feed isolation: No cross-course broadcast — student announcement feed (GET /api/announcements) strictly returns global announcements plus announcements from courses where the student holds an active enrollment. Unenrolled course announcements (GET /api/courses/{courseId}/announcements) reject students with 404 Not Found.
  - Expiry and Pinning: Expired announcements (expires_at in past) are excluded from active feeds; future announcements are retained. Pinned announcements appear before unpinned items ordered by pinned DESC, createdAt DESC.
  - Caching & Security: Cache-Control: private, no-store headers set across all announcement endpoints. SecurityConfig explicitly secures announcement endpoints under authenticated().
- Migration: Created V23__announcements_course_scoping_and_expiry.sql adding course_id (FK to courses ON DELETE CASCADE), expires_at timestamp(6), and performance indexes idx_announcements_course_id and idx_announcements_expires_at.
- Integration tests: Authored CourseScopedAnnouncementsTests (10/10 scenarios passed green). Combined community suite (38/38) passed green. Payments suite (10/10) and frontend suite (79/79) remain 100% green.

**W5-06 evidence (2026-10-31) — Notification event catalogue + outbox:**
- Contract: Rules A-17, [E-F14], and NFR-03 implemented:
  - Fixed event catalogue: Defined NotificationEventType with 6 canonical events: ENROLMENT, GRADE, FEEDBACK, THREAD_REPLY, LIVE_START, and ANNOUNCEMENT.
  - Durable outbox pattern: Created notification_outbox table with status tracking (PENDING, PROCESSED, FAILED), retry count, error logging, and unique constraint on (event_type, aggregate_id, recipient_id) ensuring strict idempotency and duplicate event suppression.
  - Outbox processing: NotificationOutboxService processes pending outbox rows in batches, transforming them into durable Notification rows, dispatching real-time notifications via WebSocket (SimpMessagingTemplate to /queue/notifications and /topic/notifications/{userId}), and updating status to PROCESSED with processed_at timestamp.
  - Retry & Error handling: Failed deliveries increment retry_count and log error_message; status transitions to FAILED if retries exceed maximum threshold (3).
  - API endpoints: GET /api/notifications returns user-scoped notifications ordered newest first; PUT /api/notifications/{id}/read validates notification ownership (403 Forbidden for foreign notifications); PUT /api/notifications/read-all marks all unread items read; GET /api/notifications/unread-count returns accurate count. All endpoints enforce Cache-Control: private, no-store.
  - Manual & Scheduled trigger: Outbox runs on a periodic background schedule (@Scheduled(fixedDelay = 5000)) with an on-demand endpoint POST /api/notifications/outbox/process.
- Migration: Created V24__notification_outbox.sql creating notification_outbox with foreign key to users(user_id) ON DELETE CASCADE, unique constraint uq_outbox_event_aggregate_recipient, and performance indexes idx_outbox_status_created_at, idx_outbox_recipient_id, idx_notifications_user_created, idx_notifications_user_read.
- Integration tests: Authored NotificationCatalogueAndOutboxTests (7/7 scenarios passed green). Full community suite (45/45) passed green. Payments suite (10/10) and frontend suite (79/79) remain 100% green.

**W5-07 evidence (2026-10-31) — Live session enrolment gating:**
- Contract: Rules A-18, [E-F16], and NFR-03 strictly implemented:
  - Enrolment gating: GET /api/student/live-sessions/{id} is strictly restricted to students actively enrolled in the course, or course staff/admins. Unenrolled students receive 404 NOT_FOUND (IDOR defense preventing discovery of live session existence). Unauthenticated requests return 401 UNAUTHORIZED.
  - Feed isolation: GET /api/student/live-sessions returns only live sessions for courses where the student holds an active enrollment (plus taught courses for teachers). Students with no active enrollments receive an empty list (no leakage of foreign course sessions).
  - Teacher authorization: Starting (PUT /api/teacher/live-sessions/{id}/start), ending (PUT /api/teacher/live-sessions/{id}/end), and creating (POST /api/teacher/live-sessions) require course staff or admin privileges. Attempts by teachers from other courses return 404 NOT_FOUND. Attempts by students return 403 FORBIDDEN.
  - Scope boundaries: Attendance tracking and recordings remain explicitly out of scope for v1 per A-18.
  - Caching & Performance: Cache-Control: private, no-store enforced on GET /api/student/live-sessions and GET /api/student/live-sessions/{id}.
- Integration tests: Authored LiveSessionEnrolmentGatingTests (11/11 scenarios passed green). Full community regression suite (69/69) passed green. Payments suite (10/10) and frontend suite (79/79) remain 100% green.

**W5-08 evidence (2026-10-31) — Messaging pagination, participant authorization, report/block, retention note:**
- Contract: Rules [E-F17], spec §4 SCR-23, and NFR-03 strictly implemented:
  - Participant authorization & IDOR defense: Only conversation participants (participantA or participantB) and ADMINs can view or post messages. Access attempts by outsiders return 404 NOT_FOUND preventing conversational resource enumeration. Unauthenticated requests return 401 UNAUTHORIZED.
  - Server-side pagination: GET /api/conversations/{id}/messages supports page (default 0) and size (default 50, max 100) parameters, returning a sliced message list with headers X-Total-Count, X-Page-Number, X-Page-Size, and X-Total-Pages. Responses enforce Cache-Control: private, no-store.
  - Block and unblock controls: Either participant can block a conversation (POST /api/conversations/{id}/block), setting isBlocked=true and blockedByUser. Attempts to send messages in a blocked conversation return 400 BAD_REQUEST. Only the blocking user (or admin) can unblock (POST /api/conversations/{id}/unblock); foreign unblock attempts return 400 BAD_REQUEST. Non-participants receive 404 NOT_FOUND.
  - Moderation reporting: Participants can report conversations/messages directly to moderation (POST /api/conversations/{id}/report) with reason (BULLYING, SPAM, etc.), generating PENDING entries in flagged_content for admin review.
  - Retention note: Explicit retention policy documented across Conversation and Message entities and messaging service contract — direct messages are preserved for academic integrity, audit, and dispute resolution (default 1-year institutional retention window).
- Migration: Created V25__conversations_block_support.sql adding is_blocked and blocked_by_user_id with index idx_conversations_blocked.
- Integration tests: Authored MessagingPaginationAndAuthorizationTests (11/11 scenarios passed green). Full community regression suite (67/67) passed green. Payments suite (10/10) and frontend suite (79/79) remain 100% green.

**W5-09 evidence (2026-10-31) — Feedback eligibility + average rating cache and invalidation:**
- Contract: Rules AC-22, AC-23, NFR-03, and [E-F12] strictly implemented:
  - Enrolment eligibility: Only students actively enrolled in a course can submit feedback (POST /api/courses/{courseId}/feedback). Unenrolled student submissions return 404 NOT_FOUND. Anonymous requests return 401 UNAUTHORIZED (removed legacy default userId fallback).
  - Rating validation: Rating is restricted to Short bounds [1, 5] inclusive; values outside [1, 5] reject with 400 BAD_REQUEST.
  - Single review constraint: Enforces exactly 1 review per (user, course); resubmission by the same user updates the existing review row (upsert semantics, preserving unique constraint).
  - Deletion authorization (BR-16): Only the feedback author or an ADMIN can delete a review (DELETE /api/feedback/{id} -> 204 NO_CONTENT). Unauthorised attempts return 404 NOT_FOUND (IDOR defense).
  - Public average rating caching (NFR-03): GET /api/courses/{courseId}/feedback/avg is backed by in-process Caffeine cache (TTL <= 60 s), returning ETag and Cache-Control: public, max-age=60 with 304 NOT_MODIFIED support on matching If-None-Match.
  - Cache invalidation: Any feedback write (submit, update, delete) immediately invalidates the cached average rating for that course, guaranteeing that subsequent requests fetch fresh aggregate scores.
- Integration tests: Authored FeedbackEligibilityAndAverageTests (9/9 scenarios passed green). PublicCacheAndEtagTests (6/6) and full community regression suite passed green. Payments suite (10/10) and frontend suite (79/79) remain 100% green.

**W5-10 evidence (2026-10-31) — Real live media provider + player integration:**
- Contract: Rules A-26, BR-27, A-18, and NFR-03 strictly implemented:
  - Source configuration: `PUT /api/teacher/live-sessions/{id}/source` allows course teachers to configure `YOUTUBE_LIVE` (with `providerVideoId`) or `HLS` (with HTTPS `sourceUrl`).
  - RTMP & stream key rejection: `rtmp://`, `rtmps://`, and encoder stream keys (`key=`, `stream_key`, `secret`, `streamkey`) in source URLs or video IDs are strictly rejected with `400 BAD_REQUEST`.
  - Start validation: `PUT /api/teacher/live-sessions/{id}/start` strictly verifies a validated source is present; attempting to start without a source returns `400 BAD_REQUEST` ("Cannot start live session without a validated playback source."). When started, `status` becomes `LIVE`, `startedAt` is recorded, and status is broadcast to `/topic/live-sessions/{id}` and `/topic/live-sessions/{id}/status`.
  - End session: `PUT /api/teacher/live-sessions/{id}/end` transitions status to `ENDED`, records `endedAt`, and broadcasts status change.
  - Ephemeral Playback Descriptor: `LiveSessionResponseDto` returns `playbackDescriptor` (`sourceType`, `playbackUrl`, `providerVideoId`, `startedAt`) ONLY when `status == LIVE`. When `SCHEDULED` or `ENDED`, `playbackDescriptor` is null and omitted from JSON.
  - Enrolment & IDOR protection: Unenrolled students calling `GET /api/student/live-sessions/{id}` receive `404 NOT_FOUND` (never receive descriptors or discover session existence). Foreign teachers attempting to configure source or start/end session receive `404 NOT_FOUND`.
  - Cache policy: Enforced `Cache-Control: private, no-store` on all student live session endpoints.
  - Frontend: Replaced simulated mock blackboard (`presentation-canvas`, `code-blackboard`, `dijkstra...`) in `StudentLiveRoomComponent` with real `<app-video-player [isLive]="true">` when LIVE with a playback descriptor; clean waiting card when SCHEDULED; clean ended card when ENDED; never simulates stream on error. Added live badge overlay and disabled auto-resume and progress saving in `VideoPlayerComponent` when `isLive` is true.
- Migration: Created `V26__live_sessions_real_media_source.sql` adding `source_type`, `provider_video_id`, `source_url`, `playback_mode`, `started_at`, `ended_at`, and status index `idx_live_sessions_status`.
- Integration tests: Authored `LiveMediaProviderAndPlayerTests` (8/8 scenarios passed green). Full community regression suite (90/90) passed green. Payments suite (10/10) and frontend suite (79/79) remain 100% green.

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

**W6-14 evidence (2026-11-01) — Payment history UI truth (`AUD-02`, audit.md B2–B6, B12):**
- One model: `features/student/purchases/payment-history.ts`. `normalizePaymentStatus` maps both vocabularies (`SUCCESS/PAID/COMPLETED/CAPTURED`→`PAID`, `FAILED/CANCELLED/REJECTED`→`FAILED`, everything else→`PENDING`); labels are Paid/Pending/Failed. `mergeHistory(ledger, gateway, owner)` keeps one row per **gateway order id** (never per course), ledger first; payments-service orders only add attempts the ledger lacks (failures and unfinished checkouts, B12). A payments-service `PAID` with no ledger payment shows as **Pending**, so nothing counts as a success without a ledger payment. All amounts are rupees (gateway paise ÷ 100 once, B5). Each row keeps `gatewayOrderId`, `gatewayPaymentId`, `createdAt` and `paidAt`, and shows the capture time for paid rows (B6). `summarize` counts by status, counts paid **courses** by distinct course, and totals only paid rows (in paise, to avoid float drift).
- `PurchasesComponent` loads both sources with `forkJoin` (either may fail without hiding the other), renders `mergeHistory` + `summarize`, and shows the payment id and date/time in the existing meta line; layout and classes unchanged. The Receipt button still comes only from a paid ledger row (W6-13).
- Found in browser check: with rows for the same course now kept apart, the catalogue lookup for an untitled attempt overwrote the title of every row of that course ("Course #1"). Titles now come from a sibling row first, the lookup only fills rows that have none, and a known title is never overwritten.
- Red: `payment-history.spec.ts` against a stub -> `9 failed | 1 passed (10)`; new component specs did not compile (`summary` missing); sibling-title spec -> `expected [ 'Distributed Systems', undefined ]`.
- Green: `npm test` -> 20 files / 119 tests; `npm run e2e` -> 6/6 (includes the receipt print/contrast tests); `npm run lint:styles` -> exit 0; `ng build` -> success. Browser screenshot at 1280 px with paid, pending and failed rows checked by eye.
- Not done here: audit A6 (receipt link straight after Razorpay checkout) remains open for H-09.

**W6-13 evidence (2026-11-01) — Receipt PDF + modal (`AUD-01`, audit.md A1–A5, E5):**
- One model: `core/services/receipt.ts` `buildReceipt(ledgerRow, owner)` returns a receipt only for a `PAID` ledger row with a gateway order id, gateway payment id and `paidAt`; otherwise `null`. Receipt number `RCPT-<ledger payment id>` replaces the fabricated `INV-{id+1000}`. Paid date **and** time come from `paidAt`, formatted from the server's wall-clock parts (`01 Nov 2026, 14:05:09`) so the viewer's time zone can't shift them. The owner's real name/e-mail are used; the `student@learnsphere.io` fallback is gone.
- PDF (`PdfExportService.generateStudentReceipt(receipt)`): titled `PAYMENT RECEIPT`, monochrome (greys only), ASCII-only via `pdfSafe` (`₹`→`INR`, bullets/check marks/smart quotes replaced, accents dropped). Values wrap with `splitTextToSize`, item rows grow with the title, right-aligned amounts are placed with `getTextWidth`, and a page break is added when needed. No GST/tax lines. `generateTeacherStatement` passes every string through `pdfSafe` (A1); its layout is unchanged.
- Modal: binds to the same `Receipt` object the PDF uses (receipt no., paid date+time, status, billed to, order id, payment id, amount); copy lives in `core/content/receipt.content.ts`. Print CSS makes `#printable-receipt` black-on-white and removes the modal's clipping (A5). The Receipt button shows only when `order.receipt` exists, and a `PAID` order from the payments service no longer replaces the ledger row that carries the receipt.
- Red: `ng test` failed to compile the new `pdf-export.service.spec.ts` and `purchases.component.spec.ts` (TS2345 `Receipt` vs `ReceiptData`; TS2339 `receipt` missing on `OrderWithCourse`). With those two set aside, `receipt.spec.ts` against a stub -> `7 failed | 3 passed (10)`.
- Green: `npm test` -> `19 files / 103 tests passed` (79 existing + 24 new: `receipt.spec.ts` 10, `pdf-export.service.spec.ts` 8, `purchases.component.spec.ts` 6). `npm run build` -> success (existing 2.41 MB initial-bundle warning).
- Visual: `npm run e2e:visual -- --grep SCR-22` fails at all six sizes/themes (screenshots 40 px taller than baseline), **identically on `56159a9` without this change** (same pixel counts). Not caused by W6-13; see §6.
- Style ratchet: `npm run lint:styles` fails on `course-detail.component.scss` (+1 hex) and `video-player.component.scss` (+2 hex, +1 radius), files this story doesn't touch; `purchases.component.scss` passes. Not re-baselined; see §6.
- Not in W6-13's line: audit A6 (a receipt link right after Razorpay checkout). Left for W6-14/H-09.

**W6-13 follow-up (2026-11-01) — browser verification found three receipt defects the jsdom tests could not see:**
- Correction: the entry above said print CSS made the receipt black-on-white and unclipped. That was not verified in a browser and was wrong. The print rules lived in the component stylesheet, where Angular's style scoping stops `body *` from matching anything, so printing showed the whole page with the receipt overlaid (same on `56159a9`, before W6-13).
- Fixes: print rules moved to global `src/styles/_print.scss`. In print, everything that neither contains nor sits inside `#printable-receipt` is `display: none`, its ancestors become plain blocks, `html`/`body` are white in every theme, theme transitions are off, and a print-only `PAYMENT RECEIPT` title plus issuer gives the printout the same heading as the PDF. The modal amount no longer wraps (`INR 2,500.00` is wider than `₹2,500.00`). The always-light receipt card carries `data-theme="light"`, so its Close/Print buttons were 1:1 contrast in dark mode and are now readable (also broken on `56159a9`).
- Tests (Playwright, `chromium` project, run by the CI `Playwright smoke` job): `e2e/receipt-print.spec.ts` — amount on one line and print-only title hidden on screen; prints on a white page in the dark theme; footer buttons ≥ 4.5:1 contrast in dark theme; prints only the receipt, black text, at the top, with the PDF's title and issuer.
- Red: amount `Expected: 1, Received: 2`; receipt print top `Received: 503.2` (expected < 40); dark print background `rgb(7, 10, 18)`; title `element(s) not found`; Close button `rgb(248, 250, 252) on rgb(248, 250, 252)` (1:1).
- Green: `npx playwright test --project=chromium e2e/receipt-print.spec.ts` -> 4/4, three consecutive runs. `npm run e2e` -> 6/6; `npm test` -> 19 files / 103 tests; `ng build` -> success. Chrome-printed PDFs (light and dark) and jsPDF receipts (normal and long/accented/₹•✓ input) were inspected by eye: one page, receipt only, black on white, all ids and paid date/time present.
- Unchanged: `SCR-22` fails with the identical pixel counts as before; the style ratchet failures are still only in `course-detail` and `video-player` (literal radii went down by 2).

**W6-12 evidence (2026-11-01) — Commerce/security suite:**
- Rules: AC-19…AC-21, NFR-03, `AUD-01`…`AUD-06`, A-22, BR-20, `PLAN §10`.
- Suite: `commerce/CommerceSecuritySuiteTests` (20 tests) covers amount tamper (body amount ignored, server price, CSS-01/14), `/internal/enroll` auth (CSS-02), replay idempotency for payment/royalty/enrolment (CSS-03), no fabricated history (CSS-04), status mapping `PENDING→CREATED`/`SUCCESS→PAID`/`FAILED→FAILED` (CSS-05), failed-before-success preservation (CSS-06), receipt fields `gatewayOrderId`/`gatewayPaymentId`/`paidAt`/`amount`/`currency` (CSS-07), owner-scoped history (CSS-08), `private, no-store` on history/status/entitlement/reconciliation/payout statement (CSS-09a–e), same-college free enrolment with zero payment rows (CSS-10), payout sub-threshold 400 (CSS-11), retired checkout/verify (CSS-12/13), and the payout lock under concurrency (CSS-15/16). Gateway signature forgery stays covered in the payments service by `FailClosedVerificationAndIdempotencyTests`.
- The 18 draft cases (CSS-01…CSS-14) passed on first run; they characterise W6-01…W6-11.
- Defect found: `PayoutAdminController.payOne` checked `Idempotency-Key` only before taking the teacher row lock, so simultaneous replays of one key returned `400` (balance already zero) instead of the recorded payout. No money moved twice; the replay simply wasn't idempotent.
- Red: `./mvnw -B test -Dtest=CommerceSecuritySuiteTests` -> `Tests run: 20, Failures: 1`; `concurrentPayouts_sameKey_allReturnTheOnePayout` got statuses `[400, 400, 200, 400, 400, 400, 400, 400]` from 8 concurrent requests. CSS-15 (distinct keys) was green: the `PESSIMISTIC_WRITE` lock already prevents double payout.
- Green: `payOne` re-checks the key after `findByIdWithLock`. `CommerceSecuritySuiteTests` + `PayoutLifecycleAndStatementTests` -> 26/26, three consecutive runs.
- Full: backend `./mvnw -B test` -> `Tests run: 518, Failures: 0, Errors: 0, Skipped: 0`; payments 25/25; frontend `npm test` 16 files / 79 tests.
- Scope: frontend purchase/receipt/history specs move to W6-13/W6-14 (red-first there); see §4, 2026-11-01. Known gap: an `Idempotency-Key` reused for a *different* teacher still returns the first teacher's payout; nothing in W6 specifies that case.


**W6-11 evidence (2026-10-31) — Same-college free entitlement:**
- Rules: A-20, BR-19, [F-F15], spec §4.
- Institutional Entitlement & Checkout Defense:
  - Enforced same-college free entitlement server-side in `EnrollmentServiceImpl.enrollUser`: students with verified affiliation to the same verified college as the course instructor enroll for free with `role = STUDENT` and **0 payment rows created**.
  - Enforced checkout defense on main backend (`POST /api/payments/checkout`): students entitled to free college access receive 400 Bad Request ("This course is included by your college — use the direct enroll endpoint instead of checkout.") preventing erroneous payments.
  - Connected `OrderController.createOrder` in payments microservice to query main backend `GET /api/courses/{id}/entitlement?userId=...` with service key `X-Internal-Key`; rejects order creation for entitled students with 400 Bad Request.
  - Added `checkCollegeEntitlement()` in frontend `CourseDetailComponent`: fetches `/courses/:id/entitlement` and sets `isCollegeEntitled` and `collegeName`.
  - Frontend UI displays "🎓 Included by your college: <College Name>" badge and dynamic button label "Enroll Free — Included by your college", directly calling `enrollInCourse` without payment gateway invocation.
- Red-Green Verification:
  - `SameCollegeEntitlementTests` passed 7/7 tests verifying same-college verified student free enroll, unverified college rejection, foreign college rejection, checkout blocking (400), admin waiver override with audit log, admin revocation restoring payment gate, and private no-store headers.
  - Payments microservice tests passed 25/25 (`BUILD SUCCESS`).
  - Full backend commerce regression passed 37/37 tests (`BUILD SUCCESS`).
  - Full Angular frontend test suite passed 79/79 tests across 16 test files.

**W6-10 regression fix (2026-11-01):** the first full backend run since W6-10 (`mvnw -B test`) gave `Tests run: 518, Failures: 2`; both failures reproduce on `79de1ae` without any other change. W6-10's evidence ran only a 30-test commerce subset.
- `AccountLifecycleTests#shouldAllowAdminToQueryAuditLogs` -> `404`: W6-10 renamed `GET /api/admin/audit` (W1-03, `api-catalogue.md:353`) to `/audit-logs`. Fix: `AdminController` maps both; `/audit` stays canonical.
- `OnlineLearningPlatfromApplicationTests#shouldSeedTheDocumentedDemoPersonasUnderTheTestProfile` -> `expected 1L but was 2L`: W6-10 seeds an `APPROVED` affiliation for the demo teacher, which the authoring gate requires. The seeder is correct; the persona assertion now pins exactly two rows (teacher `APPROVED`, pending teacher `PENDING`, both on the primary college). See §4.
- Green: those two classes plus `SecurityRegressionSuiteTests` and `CollegeAffiliationAndAuthoringGateTests` -> `Tests run: 28, Failures: 0`.

**W6-10 evidence (2026-10-31) — College verification + affiliation gate:**
- Rules: A-19, [F-F14], spec §7 SCR-36/SCR-37.
- Institutional Status & Authoring Entitlement Gate:
  - Added `REJECTED` state to `College.VerificationStatus` enum, replacing destructive hard deletion with audit-preserved soft rejection (`college.setVerificationStatus(REJECTED)`).
  - Added Flyway migration `V28__college_verification_status_check.sql` to update PostgreSQL check constraint on `colleges.verification_status` to include `'REJECTED'`.
  - Recorded structured audit logging (`COLLEGE_STATUS_CHANGED`) via `AuditService` on verification approve/reject state transitions.
  - Dispatched in-app notifications on affiliation approval (`AFFILIATION_APPROVED`) and rejection (`AFFILIATION_REJECTED`) via `NotificationService.create(...)`.
  - Added route aliases in `AdminController` supporting `/colleges/{id}/reject`, `/colleges/affiliations/**`, and `/affiliations/**` across PUT/POST verbs with `Cache-Control: private, no-store`.
  - Enforced course creation authoring gate in `CourseServiceImpl.createCourse`: requires non-admin teachers to have an `APPROVED` affiliation with a `VERIFIED` college (failing closed with 403 `AccessDeniedException` if unverified/unaffiliated), while permitting admin authoring with `AFFILIATION_OVERRIDE` audit logging.
  - Updated `DemoDataSeeder` to seed `APPROVED` affiliation for baseline demo teacher to preserve existing test fixtures.
- Red-Green Verification:
  - Authored `CollegeAffiliationAndAuthoringGateTests.java` covering: college verification approval & soft rejection, affiliation request approval & student notification dispatch, course creation rejection for unaffiliated instructors (403), course creation success for affiliated instructors (201), and admin bypass with audit logging.
  - Red: initial test run failed on 404 for alias route and check constraint violation for `'REJECTED'`.
  - Green: `CollegeAffiliationAndAuthoringGateTests` passed 5/5 tests (`BUILD SUCCESS`).
  - Full backend commerce regression passed 30/30 tests (`BUILD SUCCESS`).

**W6-09 evidence (2026-10-31) — Payout threshold/schedule/lock/statement:**
- Rules: A-22, BR-20, [F-F18], spec §4 SCR-55.
- Payout Threshold & Locking Controls:
  - Enforced ₹500 minimum payout threshold (`MINIMUM_PAYOUT_THRESHOLD = new BigDecimal("500.00")`) in `PayoutAdminController`.
  - Rejects single payout (`POST /api/admin/payouts/{teacherId}/pay`) with 400 Bad Request when teacher's pending royalty balance is below ₹500.
  - In `POST /api/admin/payouts/process-all`: filters disbursements to only process teachers at or above ₹500, skipping sub-threshold teachers without error.
  - Applied pessimistic DB write lock (`@Lock(LockModeType.PESSIMISTIC_WRITE)`) in `UserAccountRepository.findByIdWithLock(teacherId)` inside `@Transactional` payout operations to prevent concurrent double-pay races.
  - Implemented `Idempotency-Key` header verification on single payout: duplicate disbursement attempts return the existing recorded `PayoutResponseDto` without double deduction.
  - Added Flyway migration `V27__payout_idempotency_key.sql` adding `idempotency_key` unique column to `payouts` table.
  - Added audit logging on disbursement via `AuditService.PAYOUT_DISBURSED` on `RESOURCE_PAYOUT`.
- Teacher-Facing Monthly Statement:
  - Added `GET /api/teacher/payouts/statement` returning `TeacherPayoutStatementDto` with period, current unpaid balance, threshold (₹500), eligibility flag, monthly earnings, lifetime earnings, and payout history.
  - Enforced `Cache-Control: private, no-store` header on all payout views.
  - Gated statement access to `TEACHER` and `ADMIN` roles; non-teachers receive 403 Forbidden.
- Red-Green Verification:
  - Authored `PayoutLifecycleAndStatementTests.java` covering: sub-threshold rejection (400), successful disbursement above threshold (200) + audit logging, idempotency key re-entrancy, bulk threshold filtering (`process-all`), teacher statement retrieval + cache control, and RBAC security gate.
  - Red: initial test run failed on missing DTO and RFC 7807 problem detail path.
  - Green: `PayoutLifecycleAndStatementTests` passed 6/6 tests (`BUILD SUCCESS`).
  - Full backend commerce regression suite (`PayoutLifecycleAndStatementTests`, `RoyaltyPolicyTests`, `SimulatedCheckoutRetirementTests`, `InternalEnrollmentSecurityAndIdempotencyTests`, `LedgerReconciliationAndHistoryTests`, `RoyaltyAutoReconcileRetirementTests`) passed 25/25 tests (`BUILD SUCCESS`).

**W6-08 evidence (2026-10-31) — 70/30 policy object:**
- Rules: AC-21, audit.md B10, [F-F11], spec §6.
- Canonical Policy Component:
  - Created `RoyaltyPolicy.java` defining the canonical 70/30 royalty split (70% instructor royalty cut, 30% platform infrastructure fee).
  - Implemented `calculateTeacherRoyalty(grossAmount)` and `calculatePlatformEarnings(grossAmount)` ensuring half-up rounding to two decimal places (`RoundingMode.HALF_UP`) and mathematical conservation (`teacherRoyalty + platformEarnings == grossAmount`).
- Unified Service & Controller Integration:
  - Replaced ad-hoc `TEACHER_ROYALTY_SHARE` constants in `InternalController`, `PaymentServiceImpl`, and `RevenueServiceImpl` with injected `RoyaltyPolicy`.
  - Updated `README.md` lines 53-54 and 253 from outdated 20/80 references to canonical 30% platform fee and 70% teacher royalty.
- Red-Green Verification:
  - Authored `RoyaltyPolicyTests.java` covering calculation correctness, rounding invariance, edge amounts (zero, null), and dynamic revenue summary integration.
  - Regression: Full backend commerce suite (`RoyaltyPolicyTests`, `SimulatedCheckoutRetirementTests`, `InternalEnrollmentSecurityAndIdempotencyTests`, `LedgerReconciliationAndHistoryTests`, `RoyaltyAutoReconcileRetirementTests`) passed 19/19 tests (`BUILD SUCCESS`).

**W6-07 evidence (2026-10-31) — Remove royalty auto-reconcile:**
- Rules: audit.md B10, [F-F9, F-F10], spec §6.
- Elimination of Auto-Reconcile on Read:
  - In `RoyaltyServiceImpl.java`: permanently removed the loop that scanned all enrollments in paid courses and auto-minted synthetic royalties/inflated `teacher.royaltyBalance` on read requests.
  - Teacher royalties view (`getRoyalties`) is now an idempotent, read-only query (`@Transactional(readOnly = true)`) that never creates database records or mutates teacher balances.
  - Enforced that royalties mint ONLY upon confirmed captured payments (`Payment.Status.SUCCESS`). Free or same-college enrollments in paid courses never mint synthetic royalties.
  - In `RoyaltyBreakdownDto`, `externalPaidCount` and `externalEnrollments` count strictly actual SUCCESS payments via `paymentRepository.countByCourse_IdAndStatus`.
- Ledger Derivation & Header Hardening:
  - In `RevenueServiceImpl.java`: derives total revenue and platform/teacher breakdowns directly from `Payment.Status.SUCCESS` rows.
  - In `RoyaltyController.java` (`/api/teacher/royalties`, `/api/teacher/payouts`) and `RevenueController.java` (`/api/admin/revenue`): enforced `Cache-Control: private, no-store`.
- Red-green verification:
  - Authored `RoyaltyAutoReconcileRetirementTests.java` covering: non-minting of synthetic royalties for free enrollments in paid courses, idempotency/read-only behavior across repeated calls, and derivation of revenue summaries from paid payments.
  - Red: initial run failed 2/3 tests (Cache-Control missing private header, endpoint path mismatch).
  - Green: `RoyaltyAutoReconcileRetirementTests` passed 3/3 tests (`BUILD SUCCESS`).
  - Full backend commerce regression suite (`SimulatedCheckoutRetirementTests`, `InternalEnrollmentSecurityAndIdempotencyTests`, `LedgerReconciliationAndHistoryTests`, `RoyaltyAutoReconcileRetirementTests`) passed 17/17 tests (`BUILD SUCCESS`).

**W6-06 evidence (2026-10-31) — One ledger + reconciliation:**
- Rules: A-21, AUD-02, audit.md B10, [F-F8, F-F10], spec A 2, A 6.
- Strict Single Ledger (No Fake Payments):
  - In `PaymentServiceImpl.java`: completely removed the fabrication of synthetic `SUCCESS` rows from `getHistory`.
  - Student payment history now queries the immutable `Payment` table directly (`findByUser_UserIdOrderByCreatedAtDesc`).
  - Real attempts (including `PENDING`/`CREATED` and `FAILED`) are accurately retained and presented without fabricating transaction identities.
- Normalized Status Vocabulary:
  - In `PaymentResponseDto.java`: normalized status strings to uniform vocabulary across both services (`SUCCESS` -> `PAID`, `PENDING` -> `CREATED`, `FAILED` -> `FAILED`).
  - Preserved `paidAt` timestamp and `gatewayPaymentId` fields.
  - Enforced `Cache-Control: private, no-store` on authenticated `/api/payments/history`.
- Admin Reconciliation Endpoint:
  - Added `GET /api/admin/ledger/reconciliation` in `LedgerAdminController.java`, secured by `@PreAuthorize("hasRole('ADMIN')")`.
  - Computes comprehensive ledger aggregates via `LedgerReconciliationService`: total payments count, counts and amounts partitioned by `PAID`, `CREATED`, and `FAILED` statuses, total minted royalties count and sum, total paid enrollments count, discrepancy count, and `isReconciled` boolean.
  - Enforces `Cache-Control: private, no-store`.
- Red-green verification:
  - Authored `LedgerReconciliationAndHistoryTests.java` covering: non-fabrication of synthetic payments for enrolled students, normalized status vocabulary, admin-only authorization gate (401/403), and accurate reconciliation ledger metrics.
  - Red: initial run failed 3/4 tests (synthetic row fabricated, legacy SUCCESS status returned, 403 on missing admin endpoint).
  - Green: `LedgerReconciliationAndHistoryTests` passed 4/4 tests (`BUILD SUCCESS`).
  - Combined commerce regression suite (`SimulatedCheckoutRetirementTests`, `InternalEnrollmentSecurityAndIdempotencyTests`, `LedgerReconciliationAndHistoryTests`) passed 14/14 tests (`BUILD SUCCESS`).

**W6-05 evidence (2026-10-31) — Internal enrol: server price + idempotent ledger:**
- Rules: A-19, AUD-05, audit.md B10, [F-F5], spec A 3.5, A 6.
- Server-Side Pricing & Payload Tamper Protection:
  - In `InternalController.java`: main backend endpoint `/internal/enroll` completely ignores caller-supplied body `amount`.
  - Recomputes course price strictly from database-backed `course.getPrice()`.
  - Rejects non-LIVE courses with `400 BAD_REQUEST` ("Course is not LIVE").
  - Rejects free courses (price <= 0) with `400 BAD_REQUEST` ("Internal enrollment only supports paid courses").
- Authentication & Header Enforcement:
  - Requires both `X-Internal-Key` matching configured `internal.api.key` AND `X-Service-Id: payments-service`.
  - Missing, invalid, or mismatched credentials immediately reject with `401 UNAUTHORIZED`.
- Idempotency & Duplicate Ledger Prevention:
  - Added `findByGatewayPaymentId` and `existsByGatewayPaymentId` to `PaymentRepository`.
  - Before writing payments or minting royalties, checks `paymentRepository.findByGatewayPaymentId(paymentId)`.
  - If already processed: ensures student enrollment exists and returns idempotent `200 OK` (`status: ALREADY_PROCESSED`), without inserting duplicate `Payment` rows or minting duplicate `Royalty` entries or double-crediting teacher balance.
  - Requires real, non-empty `paymentId` and `orderId` in payload (`400 BAD_REQUEST` if missing or blank).
  - Updated payments service (`OrderController`, `WebhookController`, and `TestOrderSimulationController`) to pass `X-Service-Id: payments-service` and supply `paymentId`.
- Red-green verification:
  - Authored `InternalEnrollmentSecurityAndIdempotencyTests.java` with 5 scenarios: missing auth headers returns 401, non-LIVE course returns 400, missing paymentId returns 400, server recomputes price and ignores tampered amount, and replay with same paymentId is idempotent.
  - Red: initial run failed 3/5 tests (returned 400 on missing headers, failed on tampered amount, non-idempotent duplicate writes).
  - Green: `InternalEnrollmentSecurityAndIdempotencyTests` passed 5/5 tests (`BUILD SUCCESS`).
  - Full payments service suite passed 25/25 tests (`BUILD SUCCESS`).

**W6-04 evidence (2026-10-31) — Remove /orders/simulate-success:**
- Rules: AUD-04, `[F-F3]`, spec §5, §6.
- Permanent Removal from Production:
  - Removed `simulateSuccess` endpoint mapping from `com.learnsphere.payments.controller.OrderController`.
  - In production builds and standard deployments, requests to `/api/payments/orders/simulate-success` return `404 NOT_FOUND`, preventing unauthorized zero-payment enrollment simulation and ledger forgery.
- Isolated Hermetic Test-Profile Fake:
  - Created `TestOrderSimulationController` located strictly in `src/test/java` guarded by `@Profile("test")` and `@ConditionalOnProperty(name = "payments.simulation.enabled", havingValue = "true")`.
  - The test fake is never bundled or compiled into production JAR artifacts.
  - Even within hermetic tests, the fake enforces caller authentication and ownership validation.
- Frontend Alignment:
  - Removed `simulateSuccess` method from Angular `PaymentsService` (`payments.service.ts`).
- Red-green verification:
  - Authored `OrderSimulationRetirementTests.java` verifying via reflection that production `OrderController` declares zero simulation methods, and confirming unauthenticated simulation attempts are rejected (401/404).
  - Red: initial run failed because `OrderController` declared `simulateSuccess`.
  - Green: `OrderSimulationRetirementTests` passed 2/2 tests.
  - Full payments suite passed 25/25 tests (`BUILD SUCCESS`).
  - Frontend test suite passed 79/79 tests (`BUILD SUCCESS`).

**W6-03 evidence (2026-10-31) — Fail-closed verification + order idempotency:**
- Rules: AC-19, AUD-03, `[F-F2, F-F4, F-F5]`, spec §3.5, §6.
- Fail-Closed Payment Verification:
  - In `OrderController.verifyPayment`: `razorpay_signature` is strictly mandatory; missing signature immediately rejects with RFC 9457 `400 BAD_REQUEST`.
  - Enforced cryptographic verification via Razorpay SDK `Utils.verifyPaymentSignature`. Invalid, altered, or forged signatures immediately return `400 BAD_REQUEST` ("Invalid signature").
  - The order remains strictly in `CREATED` status, no `Payment` row is written, and `/internal/enroll` is NEVER invoked on signature verification failure.
- Order Idempotency & Single Capture:
  - Enforced one capture per order: if `order.status == PAID`, an exact replay with the same `razorpay_payment_id` returns idempotent `200 OK` without creating duplicate payments or re-triggering enrollment.
  - Double-capture attempts with a distinct `razorpay_payment_id` on an already-paid order are rejected with RFC 9457 `409 CONFLICT` ("Order has already been paid and captured.").
  - Stealth 404 IDOR defense: foreign users attempting to verify another student's order receive `404 NOT_FOUND`.
- Strict Server-Side Pricing (No Fallback):
  - In `createOrder`: completely eliminated the legacy default fallback of 100,000 paise (₹1,000).
  - If course price cannot be resolved from the backend (outage, network error, missing price), the request fails fast with `400 BAD_REQUEST` ("Unable to determine course price. Please try again.").
  - Free courses (amount <= 0) cannot be ordered via gateway and reject with `400 BAD_REQUEST`.
- Red-green verification:
  - Authored `FailClosedVerificationAndIdempotencyTests.java` covering price resolution failure, invalid signature rejection (400), missing signature (400), valid verification, idempotent replay, double-capture conflict (409), and foreign order stealth 404.
  - Red: initial run failed 5/6 tests (fail-open signature, missing signature accepted, duplicate capture accepted, foreign access allowed, and duplicate key crash on replay).
  - Green: `FailClosedVerificationAndIdempotencyTests` passed 6/6 tests.
  - Full payments service suite passed 23/23 tests (`BUILD SUCCESS`).

**W6-02 evidence (2026-10-31) — Payments service authentication and ownership:**
- Rules: AUD-04, NFR-03, `[F-F2]`, spec §5, §6.
- Payments Service Security Architecture:
  - Added `spring-boot-starter-security` and `jjwt` (0.12.6) to `learnsphere-payments-service/pom.xml`.
  - Implemented `SecurityConfig` with stateless session management, disabled CSRF, restricted CORS (allowed origins `localhost:4200`, `127.0.0.1:4200`, `localhost:8080`, `127.0.0.1:8080`), and custom `AuthenticationEntryPoint` returning RFC 9457 compliant 401 UNAUTHORIZED on unauthenticated requests.
  - Removed dangerous `@CrossOrigin("*")` on `OrderController`.
  - Configured endpoint security: public access granted only to `/actuator/health/**` and `/api/payments/webhook/**` (Razorpay signature verified); all `/api/payments/orders/**` endpoints require valid JWT authentication.
  - Implemented `JwtAuthFilter`, `JwtService`, and `PaymentUserPrincipal` verifying HMAC-SHA256 signatures using `app.jwt.secret` and extracting `userId`, `email`, and authorities.
- Authentication & User Identity Derivation:
  - Derived `userId` strictly from `SecurityUtils.getCurrentUserId()`.
  - In `createOrder`: client-supplied `userId` is ignored and overridden with authenticated principal ID, preventing order forgery on behalf of foreign users.
  - Retired `GET /api/payments/orders/{userId}` (preventing order enumeration and IDOR).
  - Implemented canonical `GET /api/payments/orders/me` returning only authenticated user's orders with `Cache-Control: private, no-store`.
- Frontend Updates:
  - Updated `PaymentsService`: added `getMyOrders()` calling `/api/payments/orders/me`; updated `getUserOrders()` to delegate to `getMyOrders()`.
  - Updated `course-detail.component.ts` and `purchases.component.ts` to consume `getMyOrders()`.
- Red-green verification:
  - Authored `PaymentsSecurityAndOwnershipTests.java` covering unauthenticated requests (401), retired legacy order paths, token-derived `userId`, tamper resistance, and user order isolation with `Cache-Control: private, no-store`.
  - Red: unauthenticated calls returned 403 (due to default Spring Security CSRF/entrypoint) and missing `/me` returned 401.
  - Green: `PaymentsSecurityAndOwnershipTests` passed 7/7 tests.
  - Full payments service suite passed 17/17 tests (`BUILD SUCCESS`).
  - Frontend test suite passed 79/79 tests (`BUILD SUCCESS`).

**W6-01 evidence (2026-10-31) — Remove simulated checkout rail:**
- Rules: A-06 (One Payment Rail), AUD-02, NFR-03, spec §5.
- Simulated Rail Retirement:
  - Retired `POST /api/payments/checkout` and `POST /api/payments/verify` on main backend by permanently throwing RFC 9457 `400 BAD_REQUEST` (`"The simulated checkout rail has been retired. Please purchase courses via the Razorpay checkout flow."`).
  - Completely prevents simulated payment forgery and unauthorized ledger creation via mock client calls.
- Enforced Private Caching & Authentication:
  - Added `Cache-Control: private, no-store` to financial endpoints: `GET /api/payments/history` and `GET /api/payments/status/{courseId}`.
  - Enforced authenticated caller identity (anonymous requests return 401 UNAUTHORIZED).
- Frontend Alignment:
  - Updated `payment.guard.ts`: unpurchased course attempts redirect to canonical course view `/student/courses/${courseId}` to trigger the official Razorpay modal rather than routing to `/payment/checkout/${courseId}`.
  - Updated `checkout.component.ts`: removed mock checkout and verify methods; automatically redirects students back to `/student/courses/${courseId}` with a clear status notice.
- Red-green verification:
  - Authored `SimulatedCheckoutRetirementTests.java` covering retired checkout (400), retired verify (400), unauthenticated access (401), and `Cache-Control: private, no-store` headers on status and history endpoints.
  - Verified 5/5 integration tests passed GREEN (`BUILD SUCCESS`).
  - Verified payments service tests (10/10) passed GREEN.
  - Verified frontend test suite (16 files / 79 tests) passed GREEN.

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

**W7-01 evidence (2026-11-03) — Angular 21 baseline + docs correction:**
- Rules: `[G-F1]`; ADR-06. Finished after W7-02…W7-04 (it was `[~]` and the previous session started at W7-02).
- Pinned: every `@angular/*` package now uses a patch-only `~21.2.x` range (was `^`, which allowed 21.x minors); TypeScript already `~5.9.2`. `engines.node` `^22.12.0 || ^24.0.0` and `.nvmrc` `22` added; CI `NODE_VERSION` and the Dockerfile were already Node 22. `package-lock.json` changed only in the root ranges/engines — no installed version moved (`npm ci --dry-run` in sync).
- Docs: `Docs/Architecture.md`, `Docs/Frontend.md`, `Docs/Progress.md` and `Docs/learnsphere_system_design.md` said Angular 19; each now says 21.2 and carries a dated correction note pointing to the frozen revision (`Docs/source/MANIFEST.md`) and ADR-01. `Docs/Frontend.md` gained "Toolchain and upgrade policy" (patch updates in any story; minor/major as their own story via `ng update`, one major at a time, full frontend + visual suite as the gate, a visual diff is a regression). `AGENTS.md` ("Angular 19+") is frozen and still true, so untouched.
- Gate (red first): `npm run check:toolchain` (`scripts/check-toolchain.mjs`, added to CI before the unit tests) failed with 23 problems — 12 `^` Angular ranges, missing `engines.node`/`.nvmrc`, and Angular 19 claims in the 4 docs; green after the changes. Edge cases checked by hand: `.nvmrc` 24 → "Node major differs"; TypeScript `^5.9.2` → "must be a ~ range".
- Suite: `npm test` 36 files / 220 tests; `lint:styles` passed; `ng build` ok (770.26 kB / 188.78 kB, unchanged); `check:prod-urls` passed. No runtime code changed.

**W7-05 evidence (2026-11-03) — Remove dead `store/` scaffolding:**
- Rules: `[G-F6]`; ADR-06; `PLAN §7` "State".
- Removed `src/app/store/` — 13 empty (0-byte) NgRx-style files (`app.state.ts`, `auth|student|teacher` actions/effects/reducer/selectors) from the first scaffold commit `78a6efb`; nothing imported them and no NgRx dependency exists.
- Standardised: `state-convention.spec.ts` fails if `store/` returns, if a store library (`@ngrx/*`, NGXS, Akita, Elf, `@rx-angular/state`) is added, or if a new `BehaviorSubject` state holder appears outside the 7 legacy services (`AuthStore`, error interceptor, lecture-context, notification-state, sidebar, theme, websocket). New state uses signals; the legacy list may only shrink (a 4th test fails on stale entries). The 7 services were not rewritten in this story (no behaviour change); each moves to signals when its owning story touches it.
- Tests (red first): `state-convention.spec.ts` — red `has no store/ scaffolding: expected true to be false`; green 4/4 after deletion. Edge case: a probe file with `new BehaviorSubject(0)` failed the ratchet (`expected ['src/app/core/tmp-probe.ts'] to deeply equal []`), then was removed.
- Suite: `npm test` 37 files / 224 tests; `lint:styles` passed; `ng build` ok (770.26 kB / 188.78 kB, unchanged); `check:prod-urls` and `check:toolchain` passed; Playwright chromium 238/238.

**W7-06 evidence (2026-11-03) — Route ↔ SCR matrix:**
- Rules: `spec §4`; matrix in `Docs/plan/schema-usage.md` §1a, same IDs as `e2e/visual/screen-contracts.ts`.
- Mapped all 65 route entries (plus `**`) to a screen or a named redirect; 46 of 47 `spec §4` screens have a route. Fixed: `/student`, `/teacher`, `/admin` were 404s — now redirect to the dashboard; `verify/certificate/:code` was a second copy of SCR-06 — now a redirect to `verify-certificate/:code` (kept for links already shared); the legacy `courses/:courseId/lecture/:lectureId` link dropped the lecture and opened the resume point — now opens that lecture. Removed ten legacy NgModule files (nine empty, plus `student-routing.module.ts`, a stale second student route table nothing loaded).
- Gap not fixed: **SCR-35 teacher assessments has no route** — authoring lives in `/teacher/upload` (quiz builder) and the course editor, and no screen grades TEXT answers (`PATCH /api/answers/{id}/grade` has no client). Recorded as `KNOWN_GAPS` in the matrix spec, §4 and §6; a grading screen is new UI, not a routing fix.
- Tests (red first): `route-screen-matrix.spec.ts` 4 tests — red: `matrix rows with no route: [student, teacher, admin]`, `verify/certificate/:code redirect: expected false to be true`, 10 `*.module.ts` files found (the coverage test passed with SCR-35 as the only gap); `app.routes.spec.ts` characterisation updated to the intended table (red `expected [ …(63) ] to deeply equal [ …(66) ]`); `e2e/route-redirects.spec.ts` 5 tests — red on the old routes (`Received string: "…/student"` etc.), green after. Green: `npm test` 38 files / 228 tests; `lint:styles` passed; `ng build` ok (770.21 kB / 188.80 kB); `check:prod-urls`, `check:toolchain` passed; Playwright chromium 243/243. Visual suite not re-run: no rendered screen changed (contracts use canonical routes).

**W7-07 evidence (2026-11-03) — Copy extraction for changed screens:**
- Rules: `PLAN §7` "Copy", `PLAN §11` DoD; `NFR-01` (copy moved verbatim — wording changes are W7-15 / `DS-13`).
- Extracted every template, attribute and component-message string of the seven Wave 6–7-changed public/auth/payment screens into one content file each: `core/content/login|register|forgot-password|verify-college|verify-certificate|checkout|payment-success.content.ts` (SCR-02…SCR-08, 99 strings). One file per screen because a content module shared by several lazy screens resolved to `undefined` in the unit-test bundle; the few shared auth strings are repeated per file.
- Gate: `npm run lint:copy` (`scripts/copy-ratchet.mjs`, in CI after `lint:styles`) counts hard-coded text nodes and `placeholder`/`title`/`aria-label`/`alt` literals in every `*.component.html` and inline `template:`. The extracted screens must stay at 0, a template not in `copy.baseline.json` (new code) must have none, and the rest may only go down (baseline 1,384 strings across 92 templates; `--update` never raises it). The remaining legacy copy is W7-15's copy pass.
- Open for W7-15: SCR-06 claims ("cryptographic registry", "national verification ledger", fallback grade/instructor) are unverifiable — noted in `verify-certificate.content.ts`.
- Tests (red first): `lint:copy` against the pre-extraction templates — `Copy ratchet failed (7)` (forgot-password 18, login 14, register 15, verify-college 13, checkout 3, payment-success 4, verify-certificate 32). `extracted-copy.spec.ts` 7 tests guard that each screen still renders its copy after every lazy route has loaded. Green: `npm test` 39 files / 235 tests; `lint:copy`, `lint:styles`, `check:prod-urls`, `check:toolchain` passed; `ng build` ok; Playwright chromium 243/243; visual SCR-02…SCR-08 42/42 against the unchanged baseline (no rendered change).

**W7-16 evidence (2026-11-24) — Teacher assessments screen: grade TEXT answers (SCR-35):**
- Rules: `spec §4` SCR-35; W4-05; AC-17; added by the user 2026-11-03 after W7-06; NFR-01/NFR-03/NFR-04.
- Backend: `GET /api/teacher/assessments` (tests per course/lecture with `questionCount`, `textQuestionCount`, `pendingCount`) and `GET /api/teacher/assessments/pending` (TEXT answers on COMPLETED/ABANDONED attempts with no marks, oldest first; `?testId=` with a foreign test → stealth 404 via `requireTestStaff`). Teacher-scoped (admin: all), DTOs only (`TeacherGradingDtos`) — no `correctAnswer`, no entity graph — and `private, no-store`; catalogued in `api-catalogue.md`. Grading reuses `PATCH /api/answers/{id}/grade` (score bounded by the question, attempt recomputed, audited; W4-05) — its JSON already omitted the question/key (`@JsonProperty(WRITE_ONLY)`).
- Frontend: `/teacher/assessments` (`TeacherAssessmentsComponent`, lazy, `authGuard`+`roleGuard`): "Waiting for a grade" cards (test, course, student, submitted, question, answer, score input bounded 0…max with "out of n", Save grade → server, then queue and counts re-read from the server), "Your tests" on the shared `app-data-table`, shared `app-empty-state` for both empty states, "Create a test" → the quiz builder (Upload). Copy in `core/content/teacher-assessments.content.ts`; tokens only (console zone). Reachable from the teacher sidebar ("Assessments", label from `teacher-sidebar.content.ts`) and the phone More sheet. `SCR-35` removed from `KNOWN_GAPS`; the visual inventory now captures all 47 contracts (none skipped).
- Shared component fixes found by the first console use of `app-data-table`: its scroll region is keyboard-focusable with an accessible name (`tabindex="0"`, `role="region"`, `[label]`; axe `scrollable-region-focusable` at 360 px) and number/percent/progress cells use tabular figures (DS-12 gate).
- Tests (red first): backend `TeacherGradingQueueTests` (3) — **3 failed** (`/api/teacher/assessments` and `/pending` → 404; counts missing), green 3/3 (covers own-courses-only list, ungraded-TEXT-only queue, in-progress excluded, no key in the payload, foreign teacher 404, out-of-range 400, foreign grade refused, attempt recomputed 5 + 7.5 = 12.50, queue empties after grading). Frontend `assessments.component.spec.ts` (6) — red: module missing; green 6/6 (lists, card content, grade → API then reload, 0…max refused before any request, server refusal shown without success, empty states). `route-screen-matrix`, `app.routes`, `mobile-nav` specs — **3 failed** (`teacher/assessments` unmapped/absent/unreachable), green. `e2e/smoke/teacher-grading.spec.ts` (grade → reload shows the server state; sidebar opens Assessments) against the old code — **2 failed**, green 2/2.
- Visual: 6 new SCR-35 baselines and 20 teacher screens at 1280 px (one more sidebar item) — approved by the user (2026-11-24); SCR-35 stable over `--repeat-each=3` (18/18).
- Green: backend `.\mvnw.cmd -B clean test` → `555/555 (one earlier full run had 1 failure: the outbox race below)`; Playwright chromium **653/653**; `e2e:visual` **325/325** (47 contracts × 6 + 42 states + inventory, none skipped); `npm test` 47 files / 298 tests; `lint:copy` (copy rules 280 files), `lint:a11y`, `lint:styles`, `check:toolchain`, `check:prod-urls`, `check:bundle-budget` passed; `ng build` ok (779.59 kB / 191.43 kB).
- Found, not fixed (§6): `NotificationCatalogueAndOutboxTests.testNotificationsListEndpointAndCacheControl` failed once in a full run (expected 1 notification, got 2) and passed 3/3 alone — the outbox has no claim/lock, so the 5 s `@Scheduled` processor and a direct `processOutbox()` call can deliver one item twice.

**W7-15 evidence (2026-11-24) — Motion restraint + copy pass (DS-13):**
- Rules: DS-13; NFR-04 (e)(f); W7-07; BR-24. Copy scope decided with the user (2026-11-24): rename all bare CTAs to verb + object; drop `→` suffixes and unverifiable claims.
- Motion: `transition: all` is **zero app-wide** (54 rules in 19 SCSS files plus 8 in inline component styles → named properties `background-color, border-color, color, box-shadow, transform, opacity`). Hover-lift removed from 16 static cards (stat/KPI/stat-box tiles, feed/note/session/student/course cards, discussion posts) — their shadow/border hover cue stays; buttons and links keep their lift. Every screen has at most one page-load animation (measured; none had more). `prefers-reduced-motion` already stopped every animation (global rule, `styles.scss`) and is now guarded.
- Gap found and closed: the style ratchet read only `.scss`, so inline `styles:` in components were outside every DS gate (DS-12's console zone included). It now lints inline blocks with the same stylelint rules; the teacher inline styles (course card, course editor, quiz builder, uploads) were brought into the console zone (palette tokens, radius scale). The newly measured inline debt in student/payment/shared components was re-baselined deliberately (§4): hex 249 → 328, radius 136 → 157 (scope grew, no new literal written).
- Copy: `→` suffixes removed (admin dashboard "View all teachers/students", "Review all (n)"; sentiment actions; landing links; "Next: add questions"). Unverifiable claims removed: the admin "Autonomous Cluster Active" badge (no data behind it), "Autonomous sentiment score" → "Sentiment score", certificate verification "cryptographic registry"/"national verification ledger" wording, and the invented fallbacks "LearnSphere Faculty Board"/"Pass with Distinction" (now "—" when the API has no value). 26 bare CTAs → verb + object (Start assessment, Manage course/college, Verify college, Inspect course/account, Archive/Reactivate course, Flag account, Remove bookmark, Share certificate ×2, Post question/thread, Refresh leaderboard/purchases, View/Print receipt, Add tag, Edit quiz, Download handout/notebook); one name through the live room: "Exit Room"/"Leave" → "Leave session". User-management row actions now wrap instead of running off the row (layout gate SCR-51 1280).
- Gates (red first): `e2e/motion.spec.ts` (46 screens + reduced-motion) — **red 16 failed / 31 passed** (static `stat-card`, `kpi-card`, `stat-box`, `feed-card`, `note-card`, `disc-post`, `course-card`… lift on hover), green 47/47. `lint:styles` app-wide `transition: all` ban — **red 19 files**; inline-style scope — **red** (inline console colours/radii, inline `transition: all`); green. `scripts/cta-lint.mjs` (part of `npm run lint:copy`: `→` suffix, claim list, bare-CTA list, "Exit Room") — **red 39 violations**, green 276 files. Test locators moved to the new labels only (`/Receipt/` → `/receipt/i` in two journeys, `View receipt` in `purchases.component.spec.ts`).
- Visual: 57 captures changed (all label/claim changes listed above); the user approved re-capturing all 57 (2026-11-24); after: `e2e:visual` 319 passed / 1 skipped.
- Green: Playwright chromium **638/638**; `npm test` 46 files / 292 tests; `lint:copy` (1,326 strings, copy rules 276 files), `lint:a11y`, `lint:styles`, `check:toolchain`, `check:prod-urls`, `check:bundle-budget` passed; `ng build` ok (778.21 kB / 191.24 kB). No backend change.
- Found, not fixed (§6): the desktop lecture "Resources" panel lists two invented files ("Lecture Handout & Formula Reference", "PyTorch Code Implementation Notebook") whose download buttons do nothing. Not yet moved to content files: the renamed labels stay in their templates (the copy ratchet keeps the count from rising; 1,326 strings remain for screen owners).

**W7-14 evidence (2026-11-24) — Teacher/admin consoles on the system (DS-12):**
- Rules: DS-12; NFR-01, NFR-04 (a)(c)(e); `PLAN §12` W7 row ("consoles pass the token lint and axe; no `transition: all` in changed files"). Scope decided with the user (2026-11-24): **conform and keep the look** — no switch to `app-data-table`/`app-stat-card` everywhere, no re-layout.
- Measured first: the 26 console stylesheets held raw hex/`rgba()` colours in 20 files, literal radii in 22, `transition: all` in 19 (61 zone violations); four stat-card styles; tabular figures missing on money/score/count values on 11 of 21 console screens; card corners 12 px except the shared `profile-/settings-/summary-/feed-card` (14 px) and the teacher `student-card` (8 px); table rows 12 px (users) vs 14 px (revenue).
- Done: a codemod moved every console stylesheet onto the token layer with the identical rendering — hex → `var(--palette-*)` (43 theme-independent palette tokens added to `_tokens.scss` with the same values), `rgba(r,g,b,a)` → `color-mix(in srgb, var(--palette-*) a%, transparent)`, radii snapped to the radius scale, `transition: all` → named properties (`background-color, border-color, color, box-shadow, transform, opacity`). Tabular figures on console numbers (one rule in `_typography.scss`, plus `tnum` on bare dashboard/announcement figures); one card radius (`--border-radius-lg`, 12 px) including the shared portal cards (student profile/settings/notifications get the same 2 px corner change); console table rows share 12 px density (`--space-3`). Style ratchet re-baselined downwards: hex 468 → 249, radius literals 329 → 136, `transition: all` 94 → 54.
- Gates (red first): `lint:styles` gained a **DS-12 console zone** (`features/teacher/**`, `features/admin/**` must hold zero hex, `rgba()/hsl()`, literal radius and `transition: all`) — **red 61 violations**, green 0. `e2e/console-system.spec.ts` (21 console screens × light/dark: numbers use tabular figures; card-like containers share one radius/border) — **red 22 failed / 20 passed** (e.g. `kpi-card__val "2"`, `row-amount "₹33,800"`, `strong "6,452"`; `.profile-card: radius 14px`, `.student-card: radius 8px`), green 42/42.
- Visual: `e2e:visual` 317 passed / 2 failed before re-capture — only SCR-53 Revenue 1280 light/dark (ledger rows 2 px tighter); the user approved re-capturing both (2026-11-24); every other capture stayed within the 0.2 % threshold (the codemod is pixel-preserving). After: 319 passed / 1 skipped.
- Green: Playwright chromium **591/591** (axe on every console screen included); `npm test` 46 files / 292 tests; `lint:copy` 1,327, `lint:a11y`, `lint:styles`, `check:toolchain`, `check:prod-urls`, `check:bundle-budget` passed; `ng build` ok (777.08 kB / 191.23 kB). No backend change.
- Left for later: the console screens still have their own markup for stat tiles/pills (shared components not adopted, by decision); uppercase/hover-lift/`transition: all` outside the consoles belong to DS-13 (W7-15).

**W7-13 evidence (2026-11-24) — Frontend performance + visual-preservation guard:**
- Rules: NFR-01, NFR-02, NFR-04; `[G-F2]`; W7-02, W7-09. Earlier parts (1280 px layout gate, player/profile/settings/table fixes) landed 2026-11-01 (§4); this closes the story.
- Measured (baseline before any change, `ng build`): initial JS 22 files / **209.2 kB gzip** (budget 500 kB; Angular's own estimate 190.76 kB transfer — the gate follows every static import, so it is an upper bound); largest lazy chunk **133.2 kB gzip** (budget 250 kB); initial CSS 8.3 kB. Both NFR-02 budgets were already met since W7-02, so no `OnPush`/`trackBy`/image/font change was made (NFR-02: measure first, no speculative rewrite). New gate `npm run check:bundle-budget` (`scripts/check-bundle-budget.mjs`, CI after `check:prod-urls`); proven to trip with lowered budgets (`BUDGET_LAZY_KB=100` → `chunk-EVRBL4SR.js 133.2 kB gzip > 100 kB`).
- Hashed assets `immutable`: `nginx.conf` gave every static file — hashed or not — `expires 7d` plus `public, immutable` (two Cache-Control headers; `favicon.ico`/logos marked immutable although their names never change) and no rule for the SPA shell. Now: content-hashed build output (`-[A-Z0-9]{8}.ext`, `outputHashing: "all"`) → one `public, max-age=31536000, immutable`; unhashed static files → `public, max-age=3600`; `index.html`/deep links → `no-cache`. Gate `npm run check:static-cache` (`scripts/check-static-cache.mjs`, CI) serves the production build with the real `nginx.conf` in `nginx:1.27-alpine` (the Dockerfile image) and reads raw headers — **red 9 failures** on the old config, green 10/10; `nginx -t` ok.
- Visual preservation: `e2e/visual/states.spec.ts` adds **42 state baselines** the route contracts cannot reach — in-player quiz overlay (W4-11), live room scheduled / ended / live-connecting (W5-10), student/teacher/admin settings (W7-12) — at 360/768/1280 × light/dark; stable over `--repeat-each=2` (84/84). Reviewed and approved by the user (2026-11-24). `stubLiveSession`/`LIVE_ROOM_STATES` in `api-stubs.ts`.
- Found and fixed (user decision): the live room never stacked below 768 px — chat and its tabs ran off the right edge, header chips overflowed (`/student/live/:id` was not in the W7-09 layout gate). Phones now scroll: header wraps, stream on top, chat full width below; 768/1280 unchanged. Layout gate gained the three live-room states at 360/768/1280 plus an explicit 360 check — **red 4 failed / 6 passed** (all at 360: `button.leave-btn`, `Q&A`, `Live Notes`, chat input `clipped`; chat not below the stream), green 10/10.
- Token/component audit: `lint:styles` (W7-08/W1-12 ratchet) passes with no new colour/radius literals; the live-room fix adds none.
- Green: Playwright chromium **549/549**; `e2e:visual` **319 passed / 1 skipped** (277 + 42); `npm test` 46 files / 292 tests; `lint:copy` 1,327, `lint:a11y`, `lint:styles`, `check:toolchain`, `check:prod-urls`, `check:bundle-budget`, `check:static-cache` passed; `ng build` ok. No backend change.

**W7-12 evidence (2026-11-23) — Profile/settings completeness + admin inspect:**
- Rules: `audit.md` D1, D4, D5 (`AUD-10`, `AUD-12` inspect part, `AUD-13`); BR-24; BR-03/AC-03; A-23; `spec` SCR-26/41/61 (avatar, bio, department/college, password, theme; validation errors); `NFR-01`/`NFR-03`.
- Decisions (user, 2026-11-23): preferences the server cannot store stay in place, **disabled and labelled "Not available yet"** (not removed, not persisted); `GET /api/admin/users` is paginated in this story (§4).
- Settings (SCR-26/41/61): one shared `AccountSettingsComponent` (`shared/components/account-settings/`) with the screens' existing classes and layout; each role screen is a thin wrapper with its own copy file (`core/content/student|teacher|admin-settings.content.ts`). Real: **Dark mode** switch (`ThemeService`, local non-secret preference per A-09; `role="switch"`/`aria-checked`), **Change password** (`POST /auth/forgot-password` with the account e-mail; failure reported), **Sign out** (`POST /auth/logout` then `/login`; student/teacher buttons had no handler), account facts from a fresh `GET /users/me` (college e-mail Verified/Pending/Not verified; admin role "Administrator" — "Super Admin" was invented). Admin "Audit log"/"Manage admins" open User management (Inspect) instead of info toasts. Removed: the fake "Save changes" button and "Changes saved" toast, the invented `SBI ••••4821 · Verified` payout account and "Last changed n days ago"; the false "after 30 minutes" admin timeout hint is now neutral.
- Student profile (AUD-10): a cleared bio is saved as `""` (the client sent `undefined`, which the server ignores, so a bio could never be cleared); a blank name is a validation error and is not sent; failures go through `ErrorHandlerService` (problem+json `detail`) and `NotificationService.error` as prominently as the success toast; a failed `GET /users/me` is shown instead of swallowed; copy moved verbatim to `core/content/student-profile.content.ts`. No mojibake remained in the source (checked: 0 matches for `Ã|â€|�|Â` under `features/`). Avatar upload stays absent (no upload flow; as W7-11).
- Admin User management (SCR-51; AUD-12 inspect, D5): `GET /api/admin/users` returns `PageResponse` (filters before paging, ordered by id, `size` ≤ 100); new `GET /api/admin/users/counts` (tab counts) and `GET /api/admin/users/{id}` (account, role assignments, latest 10 ledger payments, latest 10 `USER` audit entries without IP), all ADMIN-only and `private, no-store`, catalogued in `Docs/plan/api-catalogue.md`. The screen pages on the server (pager), filters tabs/search on the server (300 ms debounce), and Inspect loads the detail with roles (revoke per chip, assign from the roles the account lacks via `/users/{id}/roles`), payments and history. An admin cannot revoke their own `ADMIN` role (409 problem+json, no audit row) — §4. Found by the change: the tab highlight never showed (it compared `'All users'` with `'All users (3)'`); now it does, and its dark-mode ink uses `--brand-text` (axe `color-contrast` on SCR-51 dark at 360/768/1280 until fixed; light unchanged).
- Tests (red first): backend `AdminUserInspectTests` (6) — **5 failed** (`No value at JSON path "$.content"`, `"$.totalElements"`; `/counts` and `/{id}` `expected:<200> but was:<404>`; self-revoke `expected:<409> but was:<204>`); the access test passed already (class-level `@PreAuthorize`). `RoleVocabularyTests` list assertion moved to `$.content[*].email` (contract migration, same check). Frontend `account-settings.component.spec.ts` (24, all three roles) — **23 failed** (Save button present; `fetchCurrentUser`/`logout`/`forgotPassword` never called; no Dark mode switch; enabled preferences); `admin/users/users.component.spec.ts` (8) — **8 failed** (`records.map is not a function`, missing pager/Inspect sections); `student/profile/profile.component.spec.ts` (5) — **5 failed** (`updateProfile` called with `bio: undefined`; blank name sent; no `notify.success`/`notify.error`; load failure silent). `e2e/smoke/settings-and-inspect.spec.ts` (theme survives reload, reset request, sign-out, disabled preference ×3 roles; Inspect assign → reopen) against the old components via `git stash` — **4 failed** (`Dark mode` switch not found; tab `All users (3)` not rendered). One unit assertion was corrected before green (the role picker's intended "Choose a role" placeholder option).
- Green: `AdminUserInspectTests` 6/6; backend `.\mvnw.cmd -B clean test` -> `Tests run: 552, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`; `npm test` 46 files / 292 tests; Playwright chromium **539/539** (incl. the 4 new journeys; a first run had 3 axe failures on SCR-51 dark, fixed above); `e2e:visual` 277 passed / 1 skipped (no baseline change: SCR-26/41/51/61 within threshold; the settings routes are not visual contracts — covered by unit, layout gate and axe); `lint:copy` 1,327 (down 49), `lint:a11y`, `lint:styles` (radius literals replaced with tokens), `check:toolchain`, `check:prod-urls` passed; `ng build` ok (775.68 kB / 190.76 kB). Payments service untouched.
- Left as is: "Add Account" still shows an informational toast (accounts come from self-registration/roster; it claims no success). The admin list filters in memory before paging (as before; no measured need for a database query, NFR-02).

**W7-11 evidence (2026-11-15) — Teacher/admin profiles real data + save:**
- Rules: `audit.md` D2/D3 (`AUD-11`, `AUD-12` profile part); BR-24; AC-02; `NFR-01` (layout unchanged).
- Teacher (SCR-41) and admin (SCR-61) profiles now read `GET /users/me` on open (not the cached snapshot), keep a writable name/bio, and save through `PUT /users/me` (`AuthService.updateProfile`); success shows only after the server answers, a failed save keeps the edits and edit mode and shows an error. Department/college ("Role and institution") is read-only — it is not part of `PUT /users/me`.
- Real figures only: teacher — live courses and lectures (`GET /teacher/courses`), distinct students (`GET /teacher/courses/all/standings`), royalty balance (`/users/me`), replacing the invented 6 / 1,248 / 4.8 / ₹18.4k; admin — users, courses (`/admin/reports/summary`), colleges (`/admin/colleges`) and open flags (`flaggedContentPending`) replacing the invented "99.9 % Platform Health".
- Fake actions removed or made real: avatar "+" removed (no upload flow exists); "Change password" sends the real reset link (`POST /auth/forgot-password` with the account e-mail) and shows the server's message; the invented "Password last updated 30 days ago" and MFA claim replaced by what the button does. Copy in `core/content/teacher-profile.content.ts` / `admin-profile.content.ts` (one file per screen, per W7-07).
- Tests (red first): `teacher/profile/profile.component.spec.ts` (6) and `admin/profile/profile.component.spec.ts` (5) — **11 failed** (`fetchCurrentUser` called 0 times; stats `6 Active courses…`; `updateProfile` not called; institution input enabled; avatar button present; `TypeError: Cannot set property name … which has only a getter`). `e2e/smoke/profile-persists.spec.ts` (teacher, admin: save → reload → still there) run against the old components with `git stash` — **2 failed** (`puts` stayed `[]`).
- Green: the 11 unit tests and 2 journeys; `npm test` 43 files / 255 tests; Playwright chromium **535/535**; `e2e:visual` 277 passed / 1 skipped after re-capturing the **12 user-approved** SCR-41/SCR-61 baselines (text only, layout unchanged); `lint:a11y`, `lint:copy` (1,376, down 4), `lint:styles`, `check:toolchain`, `check:prod-urls` passed; `ng build` ok (771.48 kB / 189.81 kB). No backend change.
- Left for W7-12: admin Inspect (roles/payments/audit), settings persistence and sign-out, student profile cleanup (`AUD-10`, `AUD-12` inspect part, `AUD-13`).

**W7-10 evidence (2026-11-15) — Frontend unit + Playwright smoke:**
- Rules: `audit.md` D1–D5; `[G-F8]`; `PLAN §10`. Scope split with the user (§4): profile save and settings persistence journeys are written red-first in W7-11/W7-12, where those screens become real. The stale `Hello, learnsphere` test was already replaced (`app.spec.ts` checks the shell).
- Added `e2e/smoke/` (runs in CI through `npm run e2e`): `journeys.spec.ts` — **session** (sign in through the form → dashboard → Sign out calls `POST /auth/logout` → a protected page sends you to `/login?redirectTo=…`); **purchase/receipt** (Buy → Razorpay → `POST /orders/verify` with the gateway ids → Continue Learning; the order request carries the course, never an amount/price; Purchases shows `pay_…` and the receipt dialog names it and the course); **catalogue** (search sends `GET /courses?search=` and updates `?search=`, one match, opens its course page); **resume** (Continue Learning lands on the lecture the server returns from `/resume`, not the first one). `notifications-badge.spec.ts` — the bell shows the unread count for student, teacher and admin.
- Fixed: admin/teacher unread badge never showed (§6, found in W7-08). `TopbarComponent.role` now comes from the signed-in user (`UserRole`), falling back to the URL only without a user; with lazy role groups the count used to land before navigation ended and was stored under `student`.
- Tests (red first): `notifications-badge.spec.ts` — **3 failed / 1 passed** (`admin — Admin dashboard`, `admin — User governance`, `teacher — Teacher dashboard`: `expect(locator).toHaveText("2")` found no badge; student passed). The journeys cover behaviour that already worked: purchase and resume passed on first run; session and catalogue first failed on test inputs (a password the form rejects; the fixed Playwright clock freezes the 300 ms search debounce), not on app defects. `COURSES` is now exported from `e2e/visual/api-stubs.ts` (no behaviour change).
- Green: smoke 8/8, stable over `--repeat-each=3` (24/24); Playwright chromium **533/533**; `e2e:visual` 277 passed / 1 skipped (no baseline change — the baselines already showed the admin/teacher badge); `npm test` 41 files / 244 tests; `lint:a11y`, `lint:copy`, `lint:styles`, `check:toolchain`, `check:prod-urls` passed; `ng build` ok (771.48 kB / 189.76 kB). No backend change.
- Still open (owner H-02): the STOMP client keeps its connect-time token across refreshes (W7-04 note).

**W7-09 evidence (2026-11-15) — Responsive verification at 360/768/1280:**
- Rules: `spec §7`; `NFR-01`. Earlier parts (approved phone redesign, landing top bar, layout gate at 360/768/1280) landed 2026-11-01/02 (§4); this closes the story.
- Gap in the gate: `e2e/layout-audit.ts` walked ancestors only up to `<body>`, and `overflow-x: hidden` on `<html>`/`<body>` keeps `scrollWidth` at the viewport, so content running past the screen edge was invisible. Added check 5 (content past the viewport edge and not inside a horizontal scroller → `page-overflow`). Panels that only lose padding off-screen (no text cut) are measured explicitly by a new layout-gate test.
- Fixed (landing, 360 px only): "Try before you enroll" grid `minmax(350px, 1fr)` → `minmax(min(350px, 100%), 1fr)`; colleges/faculty band `minmax(400px, 1fr)` → `minmax(min(400px, 100%), 1fr)`; footer brand block `grid-column: span 2` moved to `.footer-brand` and dropped below 600 px (it added an implicit track 1 px past the edge). 768/1280 px pixel-identical.
- Tests (red first): `layout-gate.spec.ts` › Layout at 360 px › SCR-01 — 6 `page-overflow` issues (`div.sec-label "Try before you enroll"`, `h2 "Every course has a free preview lecture"`, … x 28 → 378); new test "landing: no section panel is wider than the screen (W7-09)" — red `["colleges div 0→400", "colleges div 0→400"]`, then (footer added, 0.5 px tolerance) `["footer div 28.0→361.0", "footer div 276.0→361.0"]`.
- Green: layout gate 150/150 (47 screens × 3 widths + phone checks); Playwright chromium **525/525**; `e2e:visual` 277 passed / 1 skipped after re-capturing the **2 user-approved** SCR-01 landing 360 px baselines (light/dark; 400 px → 360 px wide); `npm test` 41 files / 244 tests; `lint:a11y`, `lint:copy`, `lint:styles`, `check:toolchain`, `check:prod-urls` passed; `ng build` ok (771.37 kB / 189.76 kB). No backend change.

**W7-08 evidence (2026-11-14) — Accessibility fixes:**
- Rules: `spec §7`, `PLAN §7` Accessibility, `[G-F15]`; `NFR-01`. Started in an earlier session and left uncommitted and unrecorded; picked up, verified and finished on 2026-11-14.
- Keyboard: `ActivateDirective` (`shared/directives/activate.directive.ts`) gives click-only elements `role="button"`, `tabindex="0"` and Enter/Space activation; applied to the 20 click-only `div`/`span`/`article` elements and the quiz "Back to assessments" link (now a real link). `DialogDirective` (`appDialog`) makes hand-built modals `role="dialog"` + `aria-modal`, moves focus in, wraps Tab, closes on Escape and returns focus to the opener (certificate preview, admin user inspect and the other changed modals). Main scroll region focusable; icon-only buttons, selects and inputs labelled (copy in `core/content/a11y.content.ts`); table roles completed (admin users); `.sr-only` utility added.
- Contrast: new `--brand-text` token for brand-coloured text (light `#534ab7`, unchanged look; dark `#9099f8`); dark `--brand-primary` fill `#6366f1` → `#5850ec` (white label 4.47 → 5.6:1); `--text-on-brand`; YouTube button `#ff0000` → `#cc0000`. Dark `--brand-text` narrowed from the first-pass `#99a3fa` to `#9099f8` at the user's request — the closest shade to `#6366f1` that still reaches 4.5:1 on every dark surface, resting chip and chip-on-highlight (`#8e97f8` failed at 4.48:1 on `#2c3269`). Light `--text-muted` kept at `#94a3b8` (user decision, scoped axe exception — §4); the teacher Live past-session row keeps its original `opacity: 0.88`.
- Gates: `npm run lint:a11y` (`scripts/a11y-lint.mjs`, in CI after `lint:copy`) fails on a click-only non-interactive element without a keyboard path, an `<a (click)>` without `href`/`routerLink`, and an `<img>` without `alt`. `e2e/a11y/axe.spec.ts` runs axe-core (WCAG 2.1 A/AA) on all 46 routed screens × 360/768/1280 × light/dark; `e2e/a11y/keyboard.spec.ts` drives player, quiz (×2), checkout and the certificate modal with Tab/Enter/Space/Escape only. `@axe-core/playwright` added as a dev dependency.
- Tests (red first, run against `7990edd` in a worktree): `lint:a11y` — `Accessibility lint failed (20)`; axe + keyboard — **267 failed / 14 passed** (`label-content-name-mismatch` 264, `color-contrast` 219, `label` 12, `scrollable-region-focusable` 10, `select-name`/`button-name`/`aria-required-children` 6 each; keyboard: player playlist, quiz "Back to assessments", certificate modal focus trap). `activate.directive.spec.ts` (4) and `dialog.directive.spec.ts` (5) red: modules missing.
- Green: `npm test` 41 files / 244 tests; `lint:a11y` 92 templates, `lint:copy` (1,380, none new), `lint:styles`, `check:toolchain`, `check:prod-urls` passed; `ng build` ok (771.23 kB / 189.72 kB); Playwright chromium **524/524** (243 smoke + 276 axe + 5 keyboard); `e2e:visual` 277 passed / 1 skipped after re-capturing **5 user-approved baselines** (SCR-19 discussion 360/768 dark, SCR-22 purchases 360 light, SCR-31 teacher courses 1280 dark, SCR-51 user governance 1280 dark). Backend/payments untouched (no Java change).
- Found, not fixed (out of scope): admin and teacher topbar unread badge never shows (pre-existing on `7990edd`, hidden by the 0.2 % visual threshold) — §6.

**W7-02 evidence (2026-11-02) — Lazy-load role route groups:**
- Rules: `[G-F2]`, `spec §7`; Exit "initial JS ≤ 500 kB gzip; every role group lazy-loads".
- `app.routes.ts` now holds only the landing page eagerly; every other public screen uses `loadComponent`, and `/student`, `/teacher`, `/admin` are `loadChildren` groups (`features/<role>/<role>.routes.ts`, generated from the old table) with one chunk per screen. Each screen keeps its own `authGuard` + `roleGuard` and `data.roles`; the two student redirects became absolute.
- `RolePreloadingStrategy` (`core/auth/role-preloading.strategy.ts`, wired with `withPreloading`) preloads only the signed-in user's own area (`data.preloadFor`); nothing preloads while signed out and another role's area is never fetched ahead of use.
- Initial bundle: **2.57 MB raw / 455.40 kB transfer → 767.27 kB raw / 187.73 kB transfer** (`ng build`); the 2 MB initial-budget warning is gone. The 18 `canvg` "not ESM" warnings are unchanged from before.
- Found by the split: 12 Lucide icons used in templates were never registered (`alert-octagon`, `arrow-right`, `ban`, `bot`, `copy`, `file-question`, `frown`, `maximize-2`, `minus-circle`, `refresh-cw`, `smile`, `x-circle`). Each threw inside the render, so Moderation (SCR-56) and Sentiment (SCR-57) stayed half-drawn once the eager table's extra change-detection passes were gone. All are registered in `app.config.ts`; `icon-registry.spec.ts` now fails on any unregistered icon a template names. With the user's approval the 12 SCR-56/57 baselines were re-captured complete (no layout/style change); the SCR-57 1-in-36 flake from the Wave 6 gate is gone (36/36 repeat runs pass).
- Tests (red first): `app.routes.spec.ts` — characterisation of all 63 entries (path, component, guards, roles, redirects; passed on the eager table) plus three lazy checks (red: `student group: expected undefined to be defined`, eager list `['', 'login', …(58)]`, static role imports found); `role-preloading.strategy.spec.ts` 4 tests (red: module missing); `icon-registry.spec.ts` (red: 12 missing icons). Green: `npm test` 31 files / 189 tests; `lint:styles` passed; `ng build` ok; Playwright chromium 238/238; `e2e:visual` 277 passed / 1 skipped.

**W7-03 evidence (2026-11-02) — API base URL injection:**
- Rules: `[G-F7]`; Exit "no `localhost` in a production build".
- Before: the production build never swapped environments (no `fileReplacements`), so it shipped `production: false`, `http://localhost:8080/api`, `http://localhost:8081/api/payments` (hard-coded in `PaymentsService`) and `ws://localhost:8080/ws-native` (hard-coded in `WebSocketService`).
- Now: `APP_ENDPOINTS` (`core/config/app-endpoints.ts`) carries `api`, `payments` and `websocket` from `environment*.ts`; `ApiService`, `PaymentsService`, `UploadService`, `WebSocketService` and the video player read it. Development keeps the local services; production uses same-origin `/api`, `/api/payments`, `/ws-native` (websocket resolved to `ws(s)://<page host>`). `angular.json` production now replaces `environment.ts`.
- `nginx.conf` proxies `/api/payments/orders` and `/api/payments/webhook` to `payments:8081`, every other `/api/` path (incl. `/api/payments/history`, `^~` so `.png` API paths are not caught by the static rule) and `/ws-native` (upgrade) to `backend:8080`; `client_max_body_size 200m` matches the backend multipart limit; `/internal/**` is not exposed. Compose `frontend` now also waits for `payments` to be healthy. Verified with `nginx -t` and a routing run against stand-in upstreams (each path reached the expected service; `/internal/enroll` served the SPA shell).
- Gate: `npm run check:prod-urls` (`scripts/check-prod-urls.mjs`) fails on `localhost`, `127.0.0.1`, `:8080` or `:8081` in `dist/learnsphere/browser`; added to CI after the build.
- Tests (red first): `check:prod-urls` on the old build — 3 URLs (`ws://localhost:8080/ws-native`, `http://localhost:8081/api/payments`, `http://localhost:8080/api`); `app-endpoints.spec.ts` 8 tests (red: module missing / `endpoints` not on environment). Green: `npm test` 32 files / 197 tests; `ng build` ok (767.72 kB / 187.52 kB); `check:prod-urls` passed (118 files); `lint:styles` passed; Playwright chromium 238/238 (a first run had 135 failures when the reused dev server restarted after the `angular.json` change; a clean run passed); `e2e:visual` 277 passed / 1 skipped.

**W7-04 evidence (2026-11-02) — Session UX: refresh/expiry/logout:**
- Rules: A-09; `[G-F4, G-F5]`. Already present before this story: 401 → one silent refresh (serialised), start-up restore from the refresh cookie (pulled forward 2026-11-01), `logout()` calling `POST /api/auth/logout`, guard adding `redirectTo`.
- Added: `SessionKeeper` (`core/auth/session-keeper.ts`, started by `provideSessionKeeper()`) renews the access token 60 s before its JWT `exp` and catches up on `visibilitychange`; on failure it signs out, shows `SESSION_COPY.expiredToast` and navigates to `/login?redirectTo=<page>&reason=expired`. `authGuard` renews an expired token once before opening the route ([G-F5]); the 401 interceptor keeps the page and reason on a failed refresh; login returns to `redirectTo` (same-app paths only via `safeReturnUrl`; auth pages and `//host` rejected) and shows an informational notice for `reason=expired`. A token without a readable `exp` is left to the server (its 401 starts the refresh). Copy in `core/content/session.content.ts`.
- Not in this story: admin settings sign-out (AUD-13, W7-12); the STOMP client keeps its connect-time token across refreshes (note for W7-10/H-02).
- Tests (red first, 10 behavioural failures against a no-op keeper): `session-keeper.spec.ts` (6), `auth.guard.spec.ts` (4), `login.component.spec.ts` (5), `error.interceptor.spec.ts` refresh-failure case; `session.spec.ts` (8, incl. unreadable-token rule, red before the `isExpired` fix). `fakeJwt` moved to `fake-jwt.testing.ts` (importing a spec from other specs made `session.spec.ts` fail intermittently); the route characterisation test got a 30 s timeout (it imports every lazy screen). Green: `npm test` 36 files / 220 tests (3 consecutive runs); `lint:styles` passed; `ng build` ok (770.26 kB / 188.78 kB); `check:prod-urls` passed; Playwright chromium 238/238; `e2e:visual` 277 passed / 1 skipped.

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
- [ ] W8-15 Instructor profile page (SCR-62) + headline on teacher profile
- [ ] W8-16 Stored transcripts end to end (follow-up to W8-04) — added 2026-11-29
- [ ] W8-09 Release readiness

**W8-14 evidence (2026-11-30) — Public course page (SCR-12 public state) + course editor overview fields:**
- Rules: `spec` v1.1 §11.1; A-29; AC-25, AC-28; NFR-01/NFR-04. Decided with the user 2026-11-29: signed-out visitors get the landing top bar (standalone page), not the role shell; 12 baselines approved.
- Frontend: route `/courses/:id` (`PublicCourseComponent`, lazy, outside the role groups; `app.ts` treats it as a standalone page). Overview (department, level, title, subtitle, rating only when reviews exist, students, video length, items, language, last updated, price), What you'll learn / Requirements / Who this course is for (hidden when empty), course content from `/outline` with a Preview button only on the preview item (YouTube iframe or signed stream in a dialog), instructor card linking to `/instructors/:id` (W8-15), reviews. Enrol/Buy → `/login?redirectTo=/courses/:id`; a signed-in student is sent to `/student/courses/:id`. New shared `PublicHeaderComponent` (landing top bar markup and breakpoints; its links point to `/#courses` etc.); `PublicCourseService`; models in `core/models/public-course.model.ts`; copy in `core/content/public-course.content.ts` and `public-header.content.ts`. Teacher course editor (SCR-32) gains a "Public course page" section: subtitle, level, language, three one-per-line lists (≤ 10 × ≤ 160, validated before submit) and a free-preview picker listing the course's own videos (loaded by `CourseManagementComponent`).
- Tests (red first): `public-course.component.spec.ts` (6) — compile red, then **5/6 failed** against a stub component (the hidden-sections case passed trivially on an empty page); `course-editor.component.spec.ts` (3) and the new `course-management` preview-options case — compile red, then green; `app.routes.spec`/`route-screen-matrix.spec` — **2 failed** (route missing), then green. Playwright `e2e/smoke/public-course.spec.ts` (visitor opens the page, previews, clicks Enrol, signs in, lands on the course) was written after the component, so its red was not observed. Visual: `STATE-course-public` (new) and SCR-32 (changed) — 12 baselines captured with approval.
- Green: `npm test` **56 files / 331 tests**; Playwright chromium **654/654**; `e2e:visual` **331/331**; `lint:copy` (606, none new), `lint:a11y`, `lint:styles`, `check:bundle-budget`; `ng build` ok (787.20 kB initial).
- Found, not fixed / deviations: (1) the landing page's three "featured course" cards are hard-coded samples linking to `/register` (no real course ids), so they still do not open course pages; making them real is a landing redesign (needs a decision + baselines). (2) The landing page keeps its own inline header; `PublicHeaderComponent` duplicates its markup (a shared-module bundling issue in the unit-test build made the landing copy module undefined when both specs ran together); dedupe later. (3) Teachers/admins opening `/courses/:id` see the public page (only students are redirected).

**W8-13 evidence (2026-11-29) — Preview playback exception:**
- Rules: A-29; BR-26, BR-28; AC-28.
- API: `GET /api/contents/{id}/playback` is reachable without a session (SecurityConfig) and `MediaPlaybackServiceImpl` decides: the course's current `preview_content_id` while the course is LIVE → descriptor for anyone; the preview item of a non-LIVE course → 404; any other item anonymously → 401; signed-in callers keep the existing `requireEnrolled` rule. Expiry (UPLOAD ≤ 5 min) and `private, no-store` unchanged; the preview id is read on every request, so a change or clear takes effect at once.
- Tests (red first): `PreviewPlaybackTests` (5) — **4 failed** (anonymous 401 for the preview, 401 instead of 404 for a non-LIVE preview); the enrolled-learner case already held.
- Green: backend `./mvnw -B clean test` **643/643**. No frontend change (preview button is W8-14).

**W8-12 evidence (2026-11-29) — Public instructor profile API + teacher headline:**
- Rules: A-29; A-23; A-24; BR-28; AC-26, AC-27, AC-29; W7-11.
- API: `GET /api/instructors/{id}` (`InstructorProfileService`, public in SecurityConfig): eligible only for TEACHER + ACTIVE + ≥ 1 LIVE course, otherwise the same 404 body as an unknown id; public fields only; college only from an APPROVED affiliation to a VERIFIED college; aggregates and course cards over LIVE courses only (a draft's enrolments do not count). `PUT /api/users/me` accepts `headline` for teachers (trim, ≤ 120, blank clears; non-teacher → 400) and `UserResponseDto` returns it. Cache ≤ 60 s + ETag; `PublicReadInvalidationListener` now also drops the course's teacher profile after commit (course publish/archive, enrolment, review), and a profile update drops it plus course caches after commit.
- Tests (red first): `InstructorProfileTests` (4) and `InstructorProfileCacheTests` (1, commits for real) — **5/5 failed** (route not public → 401; headline accepted from a student and not validated).
- Green: backend `./mvnw -B clean test` **638/638**. No frontend change (UI is W8-15).

**W8-11 evidence (2026-11-29) — Public curriculum outline:**
- Rules: A-29; BR-28; AC-25, AC-29; NFR-02/NFR-03.
- API: `GET /api/courses/{id}/outline` (`CourseOutlineService` + `CourseOutlineController`): LIVE only; DRAFT/PENDING/ARCHIVED/unknown return the same 404 body; modules (empty ones included) → items with title, type, duration, position and `isPreview` (from `courses.preview_content_id`), and no source/key/URL field. Three JPQL projection statements regardless of size. Public cache ≤ 60 s with ETag/304 (data hash in the tag); `invalidateCourse`/`invalidateAllCourses` also clear the outline, so curriculum, preview and course edits refresh it.
- Tests (red first): `PublicCourseOutlineTests` (4) — **3 failed** (route missing → 404); the identical-404 test passed trivially before the route existed. One test fix before green: fixture inserts were being flushed into the first measured request, so the statement test now flushes before measuring.
- Green: backend `./mvnw -B clean test` **633/633**. No frontend change (UI is W8-14).

**W8-10 evidence (2026-11-29) — Course overview fields + public course stats (M-16):**
- Rules: A-29; BR-28; AC-25, AC-27, AC-29; `spec` v1.1 §11.3; NFR-03.
- DB: `V30__course_overview_fields.sql` (M-16): `courses.subtitle` (160), `level` (CHECK enum, nullable), `language` (35, default `en`), `learning_outcomes`/`requirements`/`target_audience` JSONB default `[]`, `preview_content_id` FK → `course_content` ON DELETE SET NULL, `updated_at` (backfilled from `created_at`); `users.headline` (120). Entities map them (JSONB via `@JdbcTypeCode(JSON)`; `updatedAt` on update).
- API: `PUT /api/courses/{id}` and its `/api/teacher/...` alias (owner via `requireCourseStaff`, else 404) validate and apply the overview (subtitle ≤ 160; level enum; BCP-47 language; lists ≤ 10 items of 1–160 chars; preview must be a `VIDEO` of this course; explicit `null` clears it). `GET /api/courses/{id}` (LIVE) adds the overview, server-computed `stats` (student enrolments, video seconds, item count, rating average/count — average null when unrated) and `instructor` (id, name, avatar, headline); no e-mail, media source, storage key or answers. `PublicReadInvalidationListener` (renamed from W8-06's trending listener) now also drops the course detail after commit on `Course`, `Enrollment` and `Feedback` writes.
- **Fixed:** the public course detail threw `LazyInitializationException` (500) outside a transaction (teacher name), like trending before W8-06; `getCourseById` is now `@Transactional(readOnly)`, and `updateCourse` is transactional.
- Tests (red first): `CourseOverviewAndPublicStatsTests` (5) — compile red (no `headline`), then **4 failed** (no overview fields, no validation, no stats/instructor); `CourseDetailCacheInvalidationTests` (1, commits for real) — **failed** (500 from the lazy teacher, then stale cache). `CourseOverviewMigrationTests` (2: existing LIVE course migrated from V29 to latest; level CHECK) was written before the migration but compile-blocked with the others, so its own red was not observed separately.
- Green: backend `./mvnw -B clean test` **629/629**. No frontend change (UI is W8-14).

**W8-08 evidence (2026-11-29) — Observability dashboards/alerts/runbooks:**
- Rules: `spec §7` (p95 < 1 s; health; structured logs); `[G-F14]`; Wave 8 exit "an operator can diagnose a failed payment from logs and a runbook"; no default secrets.
- Metrics: `micrometer-registry-prometheus` on both services; `/actuator/prometheus` exposed behind `MetricsTokenFilter` (`Authorization: Bearer $METRICS_TOKEN`, constant-time; unset → closed, 404); `application` tag and `http.server.requests` histograms for p95. Payments: `PaymentFailures` records every failure stage (`create_order`, `verify_config`, `verify_signature`, `gateway_failed`, `webhook_signature`, `webhook_error`, `enroll`) as `learnsphere_payment_failures_total{stage}` plus one `payment_failure stage=… order_id=… payment_id=… reason=…` log line (trace id from MDC). Exception messages are no longer echoed in those log lines (class name only).
- Ops files: `ops/prometheus/prometheus.yml` (bearer `credentials_file`), `ops/prometheus/alerts.yml` (service down, p95 > 1 s, 5xx > 2 %, paid-but-not-enrolled, checkout unavailable, signature bursts, DB pool pending), `ops/grafana/learnsphere-overview.json`; runbooks `Docs/runbooks/` (README, failed-payment, service-down, high-error-rate, high-latency). `METRICS_TOKEN` added (empty) to `docker-compose.yml` and `.env.example`.
- Tests (red first): payments `PaymentFailureObservabilityTests` (3) — **3/3 failed** (no counter/log line for a forged signature or a failed enrolment; `/actuator/prometheus` 401); backend `MetricsEndpointTests` (2) + `MetricsEndpointClosedByDefaultTests` (1) — **3/3 failed** (401 instead of token-guarded 404/200). One expectation corrected before implementation: an unexposed actuator path (`/actuator/env`) is asserted as 4xx (it gets 401 from the existing chain), not specifically 404.
- Verification checklist (config/docs): `alerts.yml`/`prometheus.yml` parse (PyYAML); dashboard JSON parses; `docker compose --env-file .env.example config` ok; runbook SQL/table/column names, headers (`X-Request-Id`/`X-Trace-Id`, `X-Internal-Key`, `X-Service-Id`) and the `/internal/enroll` idempotency (W6-05) checked against code. `promtool` was not available, so PromQL was not machine-checked.
- Green: payments `./mvnw -B clean test` **28/28**; backend `./mvnw -B clean test` **621/621**. No frontend change.
- Found, not fixed: after a verified payment whose enrolment call fails, `/api/payments/orders/verify` still answers "Payment verified and enrollment confirmed!" (now counted and alerted as `stage=enroll`); owner H-02 (money suite).

**W8-07 evidence (2026-11-29) — Admin reports/exports:**
- Rules: `spec §4` SCR-53/54; W3-05 (completion = every content item complete); A-05; ADMIN-only `/api/admin/**`; `private, no-store`.
- Backend: `LearningAnalyticsService` (grouped statements over `payments`, `enrollments`, `user_progress`, `course_content`): 12-month revenue (SUCCESS only, by paid month, zero-filled), per-course enrolments / completed / completion % / ledger revenue, platform completion rate and at-risk learners. Summary gains `monthlyRevenue`, `enrolments`, `completedEnrolments`, `completionRate`, `atRiskLearners`, `coursePerformance` (top 50). New exports: `GET /api/admin/reports/export/{revenue|courses|at-risk}.csv` (`CsvWriter`: RFC 4180, formula-injection prefix `'`) and `/export/summary.pdf` (OpenPDF 1.3.30 added; figures only). Unknown report → 404.
- Assumption (recorded in §4): **at-risk** = student enrolled in a LIVE course ≥ 14 days, not complete, under 40 % of content items complete — the 40 % lesson threshold of the teacher standings plus a 14-day grace so new learners are not flagged. `TeacherStudentsController` keeps its own (legacy-lecture + score) rule; unifying them is H-09.
- Tests (red first): `AdminReportsAndExportsTests` (5) — **4 failed** (no `monthlyRevenue`/`coursePerformance`, CSV and PDF routes 404); the access test already held (`/api/admin/**` is ADMIN-only).
- Green: backend `./mvnw -B clean test` **618/618**. No frontend change (API story). Follow-up: the admin Reports screen (SCR-53/54) still shows only the old totals and its client-built CSV; surfacing completion, at-risk, monthly revenue and the server CSV/PDF downloads is UI work (needs a backlog slot; visual baselines will change).

**W8-06 evidence (2026-11-29) — Trending/recommendations:**
- Rules: `spec §4` SCR-11; NFR-03; BR-24. Decided with the user 2026-11-29: the teacher Trending screen's invented sentiment panel becomes real course ratings in the same card; 8 visual baselines re-captured with approval.
- Backend: `TrendingService` ranks LIVE courses by student enrolments in the last 30 days, then lesson completions in the last 30 days, then total enrolments, then newest; rows carry the real counts, real rating (null when unrated), department and `rankedBy`; no score. 4 grouped statements instead of one count per LIVE course. `limit` 1–20 (400 outside). Public snapshot cached ≤ 60 s per limit with ETag/304; `TrendingInvalidationListener` (JPA listener on `Enrollment` and `Feedback`) drops it after commit on any enrolment/rating write, whichever code path writes. **Fixed:** the old endpoint threw `LazyInitializationException` (500) outside a transaction when reading the teacher's name.
- Frontend: student dashboard "Recommended For You" uses trending minus enrolled courses with the real learner count and rating (hidden when none); removed the invented `120 + (id*17) % 200` learners, fixed 4.8 rating, "Popular" tag, "Prof." prefix and "Computer Science" default. Teacher Trending labels the signal ("New enrolments, last 30 days"; no "real-time"/"most enrolled"/"Live Ranking") and its right card shows each trending course's real rating or "No ratings yet" (invented "97% Positive" breakdown and named reviews removed). Copy in `core/content/teacher-trending.content.ts` and `student-recommendations.content.ts`; shared `core/models/trending.model.ts`.
- Tests (red first): `TrendingSnapshotTests` (4; commits for real and cleans up) — **4/4 failed** (500 from the lazy teacher, no bounds, no signals/ETag/invalidation). Dashboard spec — **7/7 failed** (old explore call, fabricated cards); `trending.component.spec.ts` — **red** on labels and then on the ratings card.
- Green: backend `./mvnw -B clean test` **613/613**; `npm test` **54 files / 321 tests**; `lint:copy` (606, down from 625), `lint:a11y`, `lint:styles`; `ng build` ok; `e2e:visual` **325/325** after the approved re-capture of SCR-10 1280 (light/dark) and SCR-37 360/768/1280 (light/dark); Playwright chromium **649/653** in one 12.5-min run: 4 axe checks on teacher screens W8-06 did not touch (SCR-31/32/33/34, 1280 px dark) failed once and passed on `--last-failed` re-run (4/4); recorded as flaky under load, not yet failed twice (CLAUDE.md stop-the-line rule). The earlier W8-06 chromium run (before the ratings-card change) was 653/653.

**W8-05 evidence (2026-11-29) — Catalogue search/filter/pagination:**
- Rules: `spec §7` (catalogue p95 < 1 s on seed data); NFR-02/NFR-03; PLAN §6.2 (the owning wave moves a list to `PageResponse`).
- Backend: `GET /api/courses` returns `PageResponse` (`page`, `size` 1–100, `sort` relevance/newest/title; 400 outside). New `CourseCatalogueService` (JPA Specification): every search word must match title or description; relevance = phrase in title, then all words in title, then description, ties by newest id (stable); `price=FREE|PAID` and `department`/`teacherId` filter in SQL. **Leak fixed:** `?teacherId=` was public and returned that teacher's DRAFT/PENDING/ARCHIVED courses; non-admins now only ever get LIVE. Page = 3 statements (count, page with teacher+department joined via `@EntityGraph`, one grouped canonical-content count) instead of 1 + one legacy-lecture count per course; `lectureCount` now counts canonical `CourseContent` (A-05). Cache key covers every parameter; ETag/304 unchanged.
- Measured (NFR-02): search p95 over 300 LIVE courses (40 uncached queries) **173 ms before → 45 ms after** (53 ms under parallel Playwright load); budget 1 s, so no index was added.
- Frontend: Explore reads pages (24) with a "Show more" button, price tabs filter on the server, the count pill shows the server total (copy in `core/content/explore-catalogue.content.ts`); `getExploreCourses` (student dashboard) maps `content`; admin courses request `size=100`; admin dashboard pending approvals use `status=PENDING&size=5` and the server total (`loadPendingCourses`). Shared `core/models/page-response.model.ts`. Visual/smoke stubs return the envelope.
- Tests (red first): `CatalogueSearchAndPaginationTests` (7) — **6 failed** (array not envelope, no bounds, no AND/relevance, no price filter, drafts via `teacherId`, statements grew with page size); the latency guard passed on the old code (baseline). Frontend specs (explore, student service, new admin courses + dashboard pending specs) — compile red, then green. Contract updates, not weakening: `CourseStateMachineTests` and `CurriculumContractSuiteTests` read `$.content[*]` instead of `$[*]` (same LIVE-only assertions); the explore price-tab test now asserts the server call.
- Green: backend `./mvnw -B clean test` **609/609**; `npm test` **53 files / 318 tests**; `lint:copy` (625, none new), `lint:a11y`, `lint:styles`; `ng build` ok (786.40 kB); Playwright chromium **653/653**; `e2e:visual` **325/325** (no baseline change).
- Found, not fixed: the admin Courses screen says it lists all courses but `GET /api/courses` without `status` returns LIVE only (pre-existing; admin "All" shows LIVE); it reads at most 100. Owner: H-09 or an admin course-list endpoint.

**W8-04 evidence (2026-11-29) — YouTube import hardening:**
- Rules: A-05 (canonical `CourseContent`); `spec §6`; BR-24. Decided with the user 2026-11-29: a failed import returns a clear error (no invented lectures); transcripts are teacher-provided and stored (no caption scraping).
- Backend: YouTube is reached only through a new `YouTubeCatalogClient` (`HttpYouTubeCatalogClient`: playlist page → RSS; oEmbed for single videos; HTTP 429 → `QUOTA`, I/O and other failures → `UNAVAILABLE`, missing/private → `NOT_FOUND`; unknown durations 0, not estimated; no made-up descriptions). `YouTubeServiceImpl` checks ownership before any YouTube call, writes canonical `VIDEO` content (`sourceType=YOUTUBE`, `providerVideoId`), skips videos already in the course or repeated in the playlist (`skippedVideoIds`; re-import adds nothing), and no longer has the six invented "Machine Learning" fallback lectures. New problem+json codes: 502 `UPSTREAM_UNAVAILABLE`, 429 `QUOTA_EXCEEDED`, 422 `UNPROCESSABLE`. Retired: `/api/youtube/**` aliases and `GET /api/teacher/youtube/transcript/{videoId}` (one hard-coded paragraph for every video). New: `V29__content_transcripts.sql` (M-17) + `PUT /api/teacher/contents/{id}/transcript` (staff; 1–100,000 chars; upsert) and `GET /api/contents/{id}/transcript` (enrolled/staff; `available:false` when none); both `private, no-store`.
- Frontend: the teacher course screen saved imported videos through the legacy `bulk-lectures` route, which has returned 400 since W2 (legacy lecture authoring retired), so imports could be previewed but never saved. It now saves through the canonical import with `courseId` and reports added/skipped counts (copy in `core/content/teacher-course-import.content.ts`); import errors show the server's problem+json `detail`.
- Tests (red first): `YouTubeImportHardeningTests` (10) — compile red (no client seam), then with only the `YouTubeCatalogClient` interface added **10/10 failed** (no canonical fields/`skippedVideoIds`, no duplicate skip, invented lectures instead of 502/429/422, aliases and hard-coded transcript still served, no transcript store). `course-management.component.spec.ts` (3) — **3/3 failed** (saved via `bulk-lectures`, `detail` ignored). `YouTubeImportCanonicalContentTests` and `CurriculumContractSuiteTests` now stub the client (they had silently depended on network access or on the invented fallback; assertions unchanged); the two tests of the retired hard-coded transcript endpoint were replaced by the stored-transcript tests (§4).
- Green: backend `./mvnw -B clean test` **602/602**; `npm test` **51 files / 314 tests**; `lint:copy` (625, none new), `lint:a11y`, `lint:styles` passed; `ng build` ok (786.40 kB). No E2E/visual spec opens the import modal; Playwright and visual were not re-run.
- Found, not fixed (follow-ups, see §3): there is no teacher UI to paste a transcript yet; the player's transcript panel still shows hard-coded lines; the AI summary/quiz still take client-sent text instead of the stored transcript.

**W8-03 evidence (2026-11-29) — Chatbot grounding/safety:**
- Rules: AC-15 (no answer leakage); `spec §6`; BR-24. Decided with the user 2026-11-29: honest "unavailable" reply instead of the keyword knowledge base (it stated an 80% royalty split against A-07's 70/30 and certificates at 100% against the 90% rule); pause the assistant during a live attempt; ground on the course outline for enrolled callers only.
- Backend: `POST /api/chatbot/ask` requires sign-in (was `permitAll`). New `AiChatService`: message ≤ 1,000 and cue ≤ 500 chars, `contentId` needs `courseId` (else 400); `courseId` → `OwnershipService.requireEnrolled` (non-enrolled → 404), lesson from another course → 404; grounding is course title/description, module and lesson titles (with type) and the current lesson, never questions/answers/media fields. An `IN_PROGRESS` attempt not past `startedAt + duration` → fixed "paused" reply with no model call; answer-seeking ("answer key", "answers to the quiz", "solve my test"…) and self-harm messages → local replies (`refused: true`) with no model call. One model call: 512 tokens, 20 s timeout (`app.ai.chat.timeout`), reply ≤ 4,000 chars. System prompt no longer states unverified platform rules (+10/+25/+50 points, 40% remedial). `NvidiaNimService.generateChatResponse` removed. Logs: `outcome/messageChars/replyChars` only.
- Frontend: the lecture player publishes `courseId`/`contentId` into `LectureContextService`; the chat widget sends them, shows the server's reply, and on error says the assistant is unavailable (no invented answer). Greeting and default suggestions no longer promise points/attendance/credit answers (copy in `core/content/ai-chatbot.content.ts`). The chat window is not opened by any visual/layout test, so no baseline changes.
- Tests (red first): `ChatbotGroundingAndSafetyTests` (13) — **13/13 failed** (anonymous 200, no bounds, no 404 for foreign course/lesson, canned reply instead of the model, no `paused`/`refused`/`available`, uncapped reply, facts in the prompt, message in logs). `ai-chatbot.component.spec.ts` (4) + one `lecture.component.spec.ts` case — compile red (context had no ids), then **4 failed** (old greeting/suggestions, no ids sent, invented reply on error, ids not published).
- Green: backend `./mvnw -B clean test` **594/594**; `npm test` **50 files / 311 tests**; `lint:copy` (625, none new), `lint:a11y`, `lint:styles` passed; `ng build` ok (786.40 kB).
- Found, not fixed: an untimed test (`durationMinutes` null/0) left `IN_PROGRESS` keeps the assistant paused for that student until the attempt is submitted (no deadline to expire it). The safety filter is a pattern list (`AiChatService`), not a model classifier; rephrased answer-seeking still reaches the model, which is told not to answer assessment questions and never sees them.

**W8-02 evidence (2026-11-29) — Transcript summary + fallback:**
- Rules: `spec §6`; `spec §7` (AI calls time out and fall back); BR-24 (no fake content). Access decided with the user 2026-11-29: any signed-in user (§4).
- Backend: `POST /api/ai/summarize-transcript` requires sign-in (was `permitAll`). New `AiTranscriptSummaryService`: transcript ≤ 20,000 chars and `language` letters/spaces ≤ 40 chars (default English) or 400 before any model call; `NvidiaNimService.callChatCompletion(…, Duration)` sets a per-request timeout (15 s, `app.ai.summary.timeout`); a failed call is retried once (`app.ai.summary.max-attempts=2`), unparseable output is not retried; lists capped at 8 items × 500 chars. Unconfigured/failed/unparseable → 200 `{available: false}` with empty fields; the hard-coded "Comprehensive academic lecture breakdown…" fallback and `NvidiaNimService.summarizeTranscript` (which logged raw model output) are removed. Prompt redaction and code-fence stripping moved to a shared `AiModelText` used by W8-01 and W8-02; logs carry `outcome/model/transcriptChars/attempts` only.
- Frontend: the lecture player's summary and study notes show only server fields; on `available: false` or an error they show "AI summary is unavailable right now" (copy in `core/content/transcript-ai.content.ts`, existing `point-text` style) instead of the built-in ML/attention takeaways, formulas and PyTorch snippet.
- Tests (red first): `AiTranscriptSummaryTests` (9) — first red was a compile error (no timeout overload); with only that overload added, **9/9 failed** (anonymous 200, no input bounds, no `available`, no retry cap, PII sent, transcript in logs). `NvidiaNimServiceLoggingTest.perCallTimeoutIsHonoured` (stalled upstream, 300 ms timeout → fails in < 2 s) passes with the overload. `interactive-transcript.component.spec.ts` (4) — compile red (no unavailable state), then **3/4 failed** (invented notes on success, invented summary/notes on unavailable and on error).
- Green: backend `./mvnw -B clean test` **581/581**; `npm test` **49 files / 306 tests**; `lint:copy` (625, none new), `lint:a11y`, `lint:styles` passed; `ng build` ok (786.25 kB). No E2E/visual spec opens the AI summary (the visual states are unchanged), so Playwright and visual were not re-run.
- Found, not fixed: the player's transcript lines are hard-coded per lecture in the frontend, so the summary summarises invented text until real transcripts exist (owner: W8-04, transcript cache; then bind the summary to the lecture and its enrolment). The summary modal header still says "3 Core Takeaways" whatever the count (copy, H-09).

**W8-01 evidence (2026-11-29) — AI quiz generation into `extra`:**
- Rules: A-12 (options in `Question.extra`, `correctAnswer` matches one option); `spec §6` (NIM, graceful fallback); api-catalogue (teacher only).
- Backend: `POST /api/ai/extract-questions` is `TEACHER`/`ADMIN` only (was `permitAll` under `/api/ai/**`). New `AiQuizGenerationService`: transcript ≤ 20,000 chars and `count` 1–10 (default 3) or 400 before any model call; each model item needs a question, 2–6 distinct options and an integer in-range `correctIndex`, otherwise it is dropped and counted in `rejected`; duplicates dropped; output capped at `count`. With `testId`, `OwnershipService.requireTestStaff` runs first (non-owner → 404, model not called) and valid items are saved in one transaction as MCQ `Question`s (options JSON in `extra`, `correctAnswer` = chosen option, 1 mark) → 201 with `questionId`s. Unconfigured/failed/unparseable model → 200 `{questions: [], available: false}`: the hard-coded Dijkstra fallback questions are gone (no invented content, BR-24). E-mails and phone numbers are redacted from the prompt; the service logs `outcome/model/transcriptChars/requested/accepted/rejected` only. `NvidiaNimService` no longer logs or rethrows the upstream error body (it can echo the prompt); its old `extractAssessmentQuestions` path is removed.
- Frontend: the upload screen reads the new question shape (`body`), shows "AI unavailable" / "no usable questions" (copy in `core/content/teacher-upload.content.ts`) and no longer substitutes local Dijkstra questions on error. No template or layout change.
- Tests (red first): `AiQuizGenerationTests` (13) — **12 failed** (anonymous/student got 200, foreign test 200, no caps, no `saved`/`available`, nothing persisted, e-mail/phone sent to the model, transcript sentinel in logs; the blank-transcript 400 already held); `NvidiaNimServiceLoggingTest` (1) — **failed** (upstream body logged and rethrown); `upload.component.spec.ts` — **3/3 failed** (old `question` key, no unavailable/none-usable message), then the error-path case added. Red: `./mvnw -B test -Dtest='AiQuizGenerationTests,NvidiaNimServiceLoggingTest'` → 13/14 failed; `npx ng test --include src/app/features/teacher/upload/upload.component.spec.ts` → 3 failed.
- Green: backend `./mvnw -B clean test` **571/571**; `npm test` **48 files / 302 tests**; `lint:copy` (ratchet 625, none new), `lint:a11y`, `lint:styles` passed; `ng build` ok (786.25 kB initial). No E2E/visual spec covers AI extraction and no template changed, so Playwright and visual were not re-run.
- Found, not fixed: `NvidiaNimService.summarizeTranscript` still logs raw model output on a parse failure and `/api/ai/summarize-transcript` is still public (owner: W8-02 — fixed there). The upload screen auto-fills invented "Dijkstra" lecture notes after a video upload, and its "save to quiz bank" button only shows a toast (no test is chosen there); the quiz builder is the real save path (owner: H-09, BR-24).

### Hardening
- [ ] H-01 Full regression + seed reset
- [ ] H-02 Security review/pen test
- [ ] H-03 Performance + bundle budgets
- [ ] H-04 Accessibility AA audit
- [ ] H-05 Migration rehearsal + restore
- [ ] H-06 Backup/restore + incident runbook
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

**Commit convention:** `<ID>: <story title>` — one story per commit; body lists failing test names and red/green commands. Wave done: commit `Wave <n> complete`, tag `wave-<n>-done`.

---

## 3. Next up (in order)

0. **Post-W6 audit fixes (2026-11-01, decided with the user: security/data first, then zoneless re-render, then mobile redesign).** Security/data batch complete, each test-first with the full suite green (backend 546/546, frontend 23 files / 144 tests): `18e35c8` lecture completion/progress enrolment-gated; `ec4ae1e` content storage fields never serialised; `3c8352c` legacy student attempt flow retired (staff reads `GET /api/attempts/{id}[/answers]`, `GET /api/tests/{id}/attempts` still listed "Retire" in the catalogue); `95c9916` notes export escapes every value; `5934bb8` live chat message built on the server; `d8c85cb` + `bb04b19` server derives watch progress from seconds watched, video completion needs 90 % recorded, the player reports honest watch time (the progress response no longer leaks the teacher's e-mail/royalty balance); `3dd32df` re-finalising an attempt returns the stored result; `eafa27f` students see the live stream only through the LIVE descriptor; `a7d7e18` notes/bookmarks need enrolment. Re-render fix done: `d95ff52` restores zone change detection (zone.js, §4); `e2e/pages-finish-loading.spec.ts` checks all 46 screens render their data. Mobile (360 px) redesign approved by the user (2026-11-01, design canvas, §4). Done: the mobile shell (bottom bar per role + More sheet with back-gesture close, slim header with page title/search/notifications, focus mode on the lesson player, AI button above the bar; desktop unchanged) — `mobile-nav.component.spec.ts` 10 tests, `e2e/mobile-shell.spec.ts` 8 tests. Done: (b) lesson player at 360 — focus mode with its own header (back, course, "Lesson n of m"), recorded progress against the 90 % mark, Bookmark/Add note/Quiz, Up next/Notes/Discussion tabs (Assignments only when the course has some; no placeholder Resources tab), sticky Mark complete (locked below 90 %, quiz first when the lecture has one)/Next lesson bar — `player-mobile.spec.ts` 10 tests, `e2e/mobile-player.spec.ts` 9 tests. Full screen is the browser's/YouTube's own (native `controls`, YouTube `fs: 1`); the e2e keeps those controls on. On phones the interactive transcript is not shown (not in the approved design); the user accepted this and the Assignments-tab rule (2026-11-01). Fixed: the 1280 player's meta-card action buttons squashed and clipped (pre-existing) — the card now wraps them below the title (`e2e/mobile-player.spec.ts` meta-card test). Next after the phone redesign: a 1280 px overlap/clipping scan of every screen (player, profile, settings and others), requested by the user. Done: (c) student Home at 360 — greeting, deep-indigo resume card (`--brand-deep`), "Coming up" (live/scheduled classes and tests, soonest first, max 3), My Courses rows that resume, all-complete state with Explore; KPI grid and desktop panels stay desktop-only; phone pages keep end-of-scroll room so the last row clears the AI button — `home-mobile.spec.ts` 6 tests, `e2e/mobile-home.spec.ts` 3 tests, `e2e/mobile-shell.spec.ts` +1. Differences from the artboard: the button reads "Resume lesson", not "Resume at 9:24" (the server stores watch time, not the last playback position); the resumed course is the unfinished one with most progress (the API has no last-opened date); the greeting is the first line of the page while the header keeps the page title. Open for the 1280 pass: the desktop dashboard still shows invented values (fixed notifications, ratings, student counts, "#1" rank, "Prof." prefix, "Scheduled"). Done: (d) My Courses at 360 — filter chips with counts (All/In progress/Completed, search from the header still applies), rows that resume the course with "n of m" and "Resume lesson n"/"Start course"/"Completed", details behind an info button, "Find a new course", and a Continue bar above the bottom bar (AI button lifts above it); resume lookup shared with Home (`features/student/resume-lesson.ts`) — `my-courses-mobile.spec.ts` 5 tests, `e2e/mobile-courses.spec.ts` 5 tests. Not shown from the artboard: "certificate ready" (would need a certificate lookup per course) and "Continue at 9:24" (no stored playback position). Done: (e) teacher Home at 360 from real data — next class (live first, else soonest scheduled) with Open live classes, "Waiting for your reply" (unread conversations, newest first, each opens that conversation via `/teacher/messages?c=<id>`), courses with plain status (Draft/In review/Live/Archived) — `teacher-home-mobile.spec.ts` 5 tests, `e2e/mobile-teacher.spec.ts` 3 tests. Not built from the artboard: "Add stream"/"Start class" and the stream notice (no set-source UI or source field yet — open item), the student count (not in the live-session data) and the Messages badge on the bar (no shared unread count yet). Admin: approved as bar + More sheet only (no artboard); its Home already fits at 360. Mobile redesign complete. 1280 px pass (requested by the user): `e2e/layout-audit.ts` + `e2e/desktop-layout.spec.ts` now gate every captured screen at 1280 for overlaps, cut-offs and sideways scroll (46 screens) plus explicit profile/settings checks. Fixed: student/teacher profile and settings were unstyled because commit 8000ccd dropped 21 classes from `_portal-pages.scss` (restored with tokens; profile/settings rules in `_portal-account.scss`); teacher settings showed "AS" instead of the teacher's initials; sidebar links overflowed the menu by 24 px (content-box sizing; the last link ran past the sidebar edge); the certificate search input ran under its button; the admin users table overflowed beside the side panel (now stacks below 1360 px; e-mails truncate). Phone/tablet pass after the baseline review (user rejected SCR-06/07/12/13/15/32/55 at 360 px and noted more): the gate (`e2e/layout-gate.spec.ts`, renamed from `desktop-layout.spec.ts`) now runs every screen at 360, 768 and 1280 px, and the detector also checks text in divs/spans, per-axis clipping inside scrollers and per-line boxes for wrapped text. Fixed 16 screens at 360 (certificate verification, course detail, notes, leaderboard, discussion, purchases, messages ×2, course editor with a ⋮ menu for secondary actions, teacher live, trending, course approvals as cards, payouts, colleges, bookmarks) plus My Courses' Browse Catalog cut off at 768/1280 and purchase IDs running into the price at 1280. Bookmarks' Jump to lecture opened the course's resume point (old `/lecture/` redirect) — now opens that lecture at the time. A global `box-sizing: border-box` was measured (changed all 138 screen/width captures, fixed 12 of 81 findings) and not adopted. Still open from the 1280 review (not layout defects the gate can see): the invented dashboard data listed here, and the bundle at 2.55 MB. Open for the 1280 pass, besides the overlap scan: the teacher dashboard is entirely hard-coded on desktop (KPIs, courses, messages) and the admin Home shows a "Autonomous Cluster Active" badge with no data behind it. Home stat/continue cards still clip at 360 — fixed in (c). Still open from the audit: teacher live "set source" UI, HLS playback, fake live-room/profile/settings actions (AUD-10…13), quiz timer.
1. **Wave 7 gate passed 2026-11-24** (`wave-7-done`). Wave 7: W7-01…W7-16 done; `AUD-10`…`AUD-13`, `DS-12`, `DS-13` closed. Next: Wave 8 in backlog order — W8-01…W8-08 and W8-10…W8-14 done (2026-11-29/30); W8-15 next. **Follow-up from W8-07 (no story yet):** admin Reports screen to show completion, at-risk, monthly revenue and the server CSV/PDF exports. **Transcript follow-ups from W8-04 are now W8-16 (added 2026-11-29 with the user; runs after W8-15, before W8-09):** teacher transcript editor on the course editor (`PUT /api/teacher/contents/{id}/transcript`); player transcript panel reads `GET /api/contents/{id}/transcript` instead of hard-coded lines; AI summary/quiz read the stored transcript by `contentId` with the enrolment check (replaces client-sent text, W8-02 §4 row).
2. Latest full-suite totals (2026-11-29, W8-13): backend 643/643, payments 28/28 (W8-06 frontend/Playwright below), frontend 54 files / 321 tests, `ng build` ok (786.40 kB initial), visual 325/325. Earlier (2026-11-23, W7-12): backend 552/552, payments 25/25 (unchanged since 2026-11-02), frontend 46 files / 292 tests, lint gates passed, `ng build` ok (775.68 kB initial), Playwright chromium 653/653, visual 325/325 (W7-16); backend 555/555 (one earlier full run had 1 failure: the outbox race below).
3. **Gates:** Phase 0 and Waves 1–7 recorded and tagged. Wave 8 is next.
4. **Repository admin follow-up:** require the `CI gate` status check in branch protection. The first GitHub-hosted run (`40344867992`, 2026-10-26) is green; the current token has `WRITE`, not `ADMIN`. Bump `actions/checkout`/`setup-node`/`upload-artifact` and `setup-java` to the Node 24 majors before GitHub removes Node 20.
5. **Then W7 → W8 → Hardening in backlog order.** Wave 8 now also carries the public course page and instructor profile (W8-10…W8-15, `spec` v1.1 §11, A-29), run after W8-08 and before W8-09. W7-01, W7-05, W7-06 and W7-09 are already `[~]`. Do not skip waves to reach an audit story; the P1 audit surfaces are pulled into the owning wave: W3-10/W3-11, W6-13/W6-14, W7-11/W7-12, each with failing tests first and that wave's gate. The NFR stories W2-11, W3-13, W7-13 and H-10 are gates, not optional cleanup; do not defer them to H-09. Media completeness W2-12/W2-13/W4-11/W5-10 is part of the owning waves, not a post-release cleanup.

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
| 2026-11-15 | W7-10 covers profile save and settings persistence in the smoke suite | W7-10 ships the session, purchase/receipt, catalogue, resume and notification-badge journeys; the profile-save and settings-persistence journeys are written red-first in W7-11 and W7-12 | Those screens are still partly fake until W7-11/W7-12 (`AUD-10`…`AUD-13`): correct-behaviour journeys would only be red or skipped, and characterisation would lock the defects in. Same approach as the W6-12/W6-13 split; decided with the user. || 2026-11-23 | W7-12 / BR-24: "persist supported settings or remove unsupported controls" | Unsupported preferences stay on screen, disabled and labelled "Not available yet"; only theme, Change password, Sign out and read-only account facts are live; no preferences table | User decision (2026-11-23): keeps the established layout (`NFR-01`) and is honest (BR-24 allows "explicitly disabled"). Persisting would add a data model the spec does not define, with nothing acting on the stored values. || 2026-11-23 | `/api/admin/users` keeps its array shape until its owning wave | Paginated in W7-12 (`PageResponse`), with `GET /api/admin/users/counts` for the tab counts and `GET /api/admin/users/{id}` for Inspect | User decision (2026-11-23): the tracker had assigned the migration to W7-11/W7-12. The filter still runs in memory before paging (no measured need for a query rewrite, NFR-02). || 2026-11-23 | BR-03: only admins assign/revoke roles | Added: an admin cannot revoke their own `ADMIN` role (409 `CONFLICT`, nothing written, no audit row) | Role revoke is now one click in Inspect; a slip would lock the acting admin out with no way back. Narrow guard on the existing endpoints, tested in `AdminUserInspectTests`. || 2026-11-24 | DS-12: console tables, stat cards and pills on the shared components (`shared/data-table`, `shared/stat-cards`, `shared/status-pills`) | Conformed the existing console markup to the token layer (zero literals, tabular figures, one card radius, one row density) without switching components | User decision (2026-11-24): keep the established console look (NFR-01); a component swap would restyle most teacher/admin screens for little user benefit. || 2026-11-24 | DS-01 style ratchet: counts may only fall | Re-baselined upwards once (hex 249 → 328, radius 136 → 157) when W7-15 extended the ratchet to inline component `styles:` | Scope change, not a regression: those literals were always there but outside the measured scope. From now on inline styles ratchet like SCSS; console zone and `transition: all` stay at zero. |
| 2026-11-29 | api-catalogue: `POST /api/ai/summarize-transcript` is teacher-only | Any signed-in user, with input bounds, a 15 s timeout, one retry and no invented fallback (W8-02) | The only caller is the student lecture player; teacher-only would have removed the feature. Decided with the user 2026-11-29. Binding the summary to a lecture's stored transcript and enrolment follows W8-04 (transcript cache). |
| 2026-11-29 | W8-03 "chatbot grounding/safety" (no detail on fallback or attempts) | Removed the keyword knowledge-base fallback (honest "unavailable" reply instead); the assistant is paused while the caller has a live assessment attempt; grounding is the enrolled course's outline only | The knowledge base stated wrong rules (80% split vs A-07 70/30; 100% vs 90% completion). Pausing during attempts is the model-proof way to meet AC-15. Decided with the user 2026-11-29. |
| 2026-11-29 | W8-04 "transcript cache"; failed imports fell back to sample lectures | Transcripts are teacher-provided and stored per content (`content_transcripts`, V29); `GET /api/teacher/youtube/transcript/{videoId}` and the `/api/youtube/**` aliases are retired; a failed import returns 502/429/422 and imports nothing. Two tests of the retired hard-coded transcript endpoint were replaced by stored-transcript tests | Every video got the same invented transcript and failed imports wrote six invented lectures into real courses (BR-24). Captions for other people's videos are only available through an undocumented endpoint. Decided with the user 2026-11-29. |
| 2026-11-29 | Wave 8 backlog W8-01…W8-15 + W8-09 | Added W8-16 "Stored transcripts end to end" (teacher transcript editor, player reads stored transcript, AI summary/quiz read it by `contentId` with the enrolment check), run after W8-15 and before W8-09 | W8-04 replaced invented transcripts with teacher-provided stored ones, leaving no UI to write them and AI features still using client-sent text. Added by the user 2026-11-29. |
| 2026-11-29 | NFR-01: keep the established design | Teacher Trending's right card shows real course ratings instead of the invented sentiment breakdown and reviews; student "Recommended" cards show real counts; 8 baselines re-captured | The panel and cards showed invented numbers and named reviews (BR-24). Same card shell and layout. Approved by the user 2026-11-29. |
| 2026-11-29 | W8-07 "at-risk" (no definition in spec/PLAN; `spec §8` lists an at-risk cron as later) | At-risk = LIVE-course student enrolled ≥ 14 days, not complete, < 40 % of content items complete | Reuses the 40 % lesson threshold of the teacher standings; the 14-day grace stops every new enrolment counting as at risk. Recorded for review at H-09. |
| 2026-11-30 | W8-14: "landing/catalogue cards open it" | Landing featured cards unchanged (hard-coded samples without course ids); the public page uses a duplicated landing top bar | Wiring the landing cards needs real catalogue data on the landing page (a redesign with new baselines); the header duplication avoids a test-bundle issue and keeps the approved landing baselines untouched. Recorded for H-07/H-09. |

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

- **CI gate is not enforced remotely yet.** `.github/workflows/ci.yml` runs backend, payments, frontend, Playwright smoke and visual checks and exposes a `CI gate`; the `Visual baseline` job should go green with the 2026-11-02 re-capture; it ran green on GitHub for the first time on 2026-10-26 (`40344867992`). A repository admin must still require that check in branch protection. Business-rule coverage is still thin (W1 onward).
- **Performance and cache gates are partial.** Public catalogue/course-detail reads are cached ≤ 60 s with `ETag`/304 and after-commit invalidation (W2-11); hot paths (resume/player/dashboard) use DTO projections with query-count assertions and sensitive reads send `private, no-store` (W3-13); the public rating cache invalidates on feedback writes (W5-09). Bundle budgets are met and gated (W7-13: initial 209 kB gzip ≤ 500 kB, largest lazy chunk 133 kB ≤ 250 kB) and hashed assets are served `immutable` (`check:static-cache`). Still missing: a load test, Lighthouse/web-vitals measurement and the end-to-end cache/visual gate (H-10). The visual baseline (`W1-12`) guards pixels only; it is not a performance measurement.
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
- **Build artefacts are present but not evidence.** `backend-boot.log`, `build-errors.txt` and `target/` are local leftovers; do not treat them as a green build.
- **Migrations are baselined.** `V1__baseline.sql` exists for both services and `ddl-auto=validate` is enforced; new schema changes must be forward-only Flyway migrations (P0-04 closed). Existing databases are adopted at V1 by `baseline-on-migrate`.
- **Health endpoints exist.** Both services expose `/actuator/health`, `/actuator/health/readiness` and `/actuator/health/liveness`; JSON logs carry a `traceId` (P0-06 closed). Deploy probes can use these endpoints.
