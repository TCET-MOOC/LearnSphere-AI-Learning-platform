# Runbook: back up and restore the databases

Use this for a lost or corrupted database, a bad deploy you need to roll back, or the scheduled
restore drill. Rules: migrations are forward-only (Flyway, `ddl-auto=validate`); never hand-edit
production schema. A restore brings back data **and** the Flyway history together.

## What there is to back up

| Database | Owner | Holds |
|---|---|---|
| `MOOC` | backend | everything except checkout orders, including the single money ledger `payments` and `enrollments` |
| `learnsphere_payments` | payments service | Razorpay `orders` and gateway `payments` |

Both live on one PostgreSQL 16 instance (`PLAN.md` §5: daily backups, no replica). Uploaded files
(`backend-uploads` volume / `APP_UPLOAD_DIR`) are **not** in the database; back them up with the volume.

## 1. Take a backup

```bash
docker compose exec -T db pg_dump -U "$POSTGRES_USER" -Fc MOOC > MOOC.$(date +%F).dump
docker compose exec -T db pg_dump -U "$POSTGRES_USER" -Fc learnsphere_payments > learnsphere_payments.$(date +%F).dump
```

`-Fc` is PostgreSQL's custom format (compressed; restore with `pg_restore`). Keep dumps off the
database host. On a managed instance use its daily snapshot plus these logical dumps.

## 2. Restore after a loss

1. **Stop writers:** `docker compose stop backend payments` (no request may write while you restore).
2. **Recreate the databases empty** (only the lost ones):
   ```bash
   docker compose exec -T db psql -U "$POSTGRES_USER" -d postgres -c 'drop database "MOOC" with (force)'
   docker compose exec -T db psql -U "$POSTGRES_USER" -d postgres -c 'create database "MOOC"'
   ```
3. **Restore:** `docker compose exec -T db pg_restore -U "$POSTGRES_USER" -d MOOC --no-owner --exit-on-error < MOOC.<date>.dump`
4. **Check before reopening:**
   - `select max(version) from flyway_schema_history where success;` matches the release you run
     (backend latest V30 at W8-09; payments V1).
   - Spot-check counts of `users`, `courses`, `enrollments`, `payments`.
5. **Start the services:** `docker compose up -d --wait backend payments`. They start only if the
   schema validates (`ddl-auto=validate`, Flyway validate), so a healthy service means schema and
   code agree. Then check `/actuator/health/readiness` on both and sign in once.
6. **Money after a restore:** payments captured by Razorpay after the backup's time are not in the
   restored ledger. Replay them from the Razorpay dashboard through the normal webhook /
   `POST /internal/enroll` path (idempotent per gateway payment id) — see
   [failed-payment.md](failed-payment.md) §2. Never insert ledger rows by hand.

## 3. The drill (`scripts/backup-restore-drill.sh`)

Runs steps 1–5 against a **disposable** Compose stack and fails unless every table count and the
Flyway history match and both services come back healthy:

```bash
cp .env.example /tmp/drill.env   # then shift POSTGRES_PORT/BACKEND_PORT/PAYMENTS_PORT if needed
docker compose -p ls-drill --env-file /tmp/drill.env up -d --build --wait db backend payments
COMPOSE_PROJECT=ls-drill ENV_FILE=/tmp/drill.env DRILL_OUT=./drill-out scripts/backup-restore-drill.sh
docker compose -p ls-drill --env-file /tmp/drill.env down -v
```

It refuses an env file whose `SPRING_PROFILES_ACTIVE` is `prod`. Results go to `DRILL_OUT`
(`timings.txt`, per-table counts before/after, the dumps).

**Last run (H-06, 2026-12-03, demo seed, schema V31):** passed — `MOOC` 45 tables and `learnsphere_payments`
3 tables restored with identical counts; Flyway V31 / V1 matched; backup 0.8 s, restore 2.8 s,
services healthy 42.9 s, total recovery 62.9 s.

**Earlier run (W8-09, 2026-11-30, demo seed, Spring Boot 3.5.16):** passed — `MOOC` 45 tables and
`learnsphere_payments` 3 tables restored with identical counts; Flyway V30 / V1 matched; backup
0.9 s, restore 2.0 s, services healthy 32.5 s, total recovery 53.9 s; sign-in 200 afterwards. (The
same drill on Spring Boot 3.3.5 earlier that day: 45.7 s total.) The demo
seed is small (5 users, empty ledger), so these timings prove the procedure, not production-scale
duration; H-05 repeats it on a production-like copy and records timing.
