# Runbook: release a schema migration, and roll it back

Use this for any release that adds a Flyway migration. Rules: migrations are forward-only
(Flyway, `ddl-auto=validate`); never hand-edit production schema; a destructive change needs a
verified backfill (CLAUDE.md). There is no "down" migration: **the way back is the pre-release
backup plus the previous release**, which this runbook rehearses.

## 1. Before the release (rehearsal)

Run the rehearsal on a disposable stack with production-like volume. It starts the previous
release, loads data, backs up, deploys the new release (Flyway migrates at boot), checks the
result, then restores the backup and starts the previous release again.

```bash
cp .env.example /tmp/rehearsal.env   # shift POSTGRES_PORT/BACKEND_PORT/PAYMENTS_PORT if the dev stack runs
COMPOSE_PROJECT=ls-rehearsal ENV_FILE=/tmp/rehearsal.env \
  PREV_BACKEND_IMAGE=<backend image running in production> SCALE=1 \
  REHEARSAL_OUT=./rehearsal-out scripts/migration-rehearsal.sh
docker compose -p ls-rehearsal --env-file /tmp/rehearsal.env down -v
```

`SCALE=1` loads about 20 000 users, 400 courses, 60 000 enrolments and 50 000 ledger rows
(`scripts/rehearsal/prod-like-data.sql`); raise it to match production. The script refuses a
`prod` profile. Results: `rehearsal-out/timings.txt` (load, backup, deploy, Flyway time, restore,
rollback) and before/after counts. **Do not release if it fails.**

A migration that can find data it cannot fix safely must stop with a report instead of guessing
(V31 does, §3). A failed migration on PostgreSQL rolls back as a whole: the schema stays at the
previous version and the new release does not start (`ddl-auto=validate`).

## 2. The release

1. **Backup first:** `pg_dump -Fc` of `MOOC` (and `learnsphere_payments`), as in
   [backup-restore.md](backup-restore.md) §1. Note the time.
2. **Stop writers** of the old version: `docker compose stop backend payments`.
3. **Deploy** the new images: `docker compose up -d --wait backend payments`. Flyway migrates at
   boot; the log shows `Migrating schema "public" to version "<n> - …"` and
   `Successfully applied … (execution time …)`.
4. **Check:** `select max(version::int) from flyway_schema_history where success;` is the new
   version; `/actuator/health/readiness` is UP on both services; sign in once.

## 3. If the migration stops itself

V31 (`M-07`, payments ledger) stops before changing anything when it finds:

| Message | Meaning | Resolve (on the old release, then deploy again) |
|---|---|---|
| `… gateway payment id(s) with conflicting duplicate rows` | one Razorpay payment id on rows with different user, course, amount, status or order | look the payment up in the Razorpay dashboard; keep the row that matches it, delete the others with a reviewed SQL script; record it in the incident log |
| `… row(s) missing user_id, course_id or amount` | a ledger row that cannot be tied to a purchase | unpaid (`PENDING`/`FAILED`, no gateway id): delete; paid: restore the missing value from the Razorpay order notes |
| `… row(s) with amount <= 0` | a free enrolment written as a sale | free courses never create ledger rows: delete it |

Exact duplicates (same gateway payment id, user, course, amount, status and order id) are
removed automatically, keeping the earliest row; the count is logged (`M-07: removing …`).

## 4. Roll back

Use when the new release is broken after the migration, or the migration failed and must be
abandoned.

1. `docker compose stop backend payments`.
2. Restore the step-2.1 backup ([backup-restore.md](backup-restore.md) §2, steps 2–4): drop and
   recreate `MOOC`, `pg_restore --no-owner --exit-on-error`.
3. Start the **previous** images: `docker compose up -d --no-build --wait backend payments`. They
   validate against the restored schema; a healthy service means schema and code agree.
4. **Money written after the backup** (captured between backup and rollback) is not in the
   restored ledger: replay it from the Razorpay dashboard through `POST /internal/enroll`
   (idempotent per gateway payment id) — [failed-payment.md](failed-payment.md) §2.

Never "fix forward" a production schema by hand. If a forward fix is needed, ship it as the next
Flyway migration and rehearse it.

## 5. Rehearsal results

**H-05, 2026-12-03 — V30 → V31 (M-07, payments ledger), `SCALE=1`: passed.** Previous release
`ls-h03-backend` (H-03, V30); new release built from this tree.

| Step | Result |
|---|---|
| Data loaded | 20 200 users, 400 courses, 49 650 ledger rows (40 150 `SUCCESS` incl. 150 exact duplicate deliveries, 8 000 `PENDING`, 1 500 `FAILED`), enrolments for every purchase — 6.2 s |
| Pre-release backup | `pg_dump -Fc` 1.4 MB, 0.6 s |
| Deploy → healthy | 22.0 s; Flyway V31 execution time 0.585 s; log `M-07: removing 150 exact duplicate ledger row(s)` |
| After V31 | 40 000 `PAID` (one per captured payment), 8 000 `CREATED`, 1 500 `FAILED`; UNIQUE/CHECK constraints present; every other table's row count unchanged |
| Rollback | drop + `pg_restore` 2.5 s; previous release healthy on V30 with identical counts 24.6 s after the stop |

The demo-sized drill (W8-09) and this run prove the procedure; at production volume, re-run with
the matching `SCALE` before the release and record the times here.
