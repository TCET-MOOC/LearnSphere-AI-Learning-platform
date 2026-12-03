#!/usr/bin/env bash
#
# H-05 migration rehearsal (runbook: Docs/runbooks/migration-rehearsal.md).
#
# Rehearses a release that carries a Flyway migration, on a disposable Compose stack with
# production-like volume, and proves the way back:
#   1. start the PREVIOUS release (PREV_BACKEND_IMAGE) on an empty database → its schema version;
#   2. load production-like data (scripts/rehearsal/prod-like-data.sql, SCALE) and snapshot it;
#   3. pg_dump -Fc MOOC (the pre-release backup);
#   4. build and start the NEW backend; Flyway migrates at boot → time, Flyway's own execution time;
#   5. verify the new schema version, the ledger invariants (M-07) and the row counts the
#      migration is allowed to change (exact duplicate ledger rows only);
#   6. roll back: stop the backend, drop MOOC, restore the step-3 dump, start the PREVIOUS release
#      again → version, counts and health must equal step 2.
# Each step is timed into $REHEARSAL_OUT/timings.txt. Exit 0 only when every check passes.
#
# DESTRUCTIVE for the target stack. Use a disposable project and shifted ports, e.g.:
#   cp .env.example /tmp/h05.env   # POSTGRES_PORT=5442 BACKEND_PORT=8090 PAYMENTS_PORT=8091
#   COMPOSE_PROJECT=ls-h05 ENV_FILE=/tmp/h05.env PREV_BACKEND_IMAGE=ls-h03-backend:latest \
#     scripts/migration-rehearsal.sh
#   docker compose -p ls-h05 --env-file /tmp/h05.env down -v
# It refuses an env file that selects the prod profile.
#
set -euo pipefail

project="${COMPOSE_PROJECT:?COMPOSE_PROJECT is required (use a disposable project name)}"
env_file="${ENV_FILE:?ENV_FILE is required}"
prev_image="${PREV_BACKEND_IMAGE:?PREV_BACKEND_IMAGE is required (the backend image of the release in production)}"
out_dir="${REHEARSAL_OUT:-./rehearsal-out}"
scale="${SCALE:-1}"
here="$(cd "$(dirname "$0")" && pwd)"

profile="$(sed -n 's/^[[:space:]]*SPRING_PROFILES_ACTIVE[[:space:]]*=[[:space:]]*//p' "$env_file" | tail -n 1 | tr -d '\r')"
case "${profile,,}" in
  prod | production) echo "Refusing: $env_file selects $profile." >&2; exit 1 ;;
esac

compose=(docker compose -p "$project" --env-file "$env_file")
pg_user="$(sed -n 's/^[[:space:]]*POSTGRES_USER[[:space:]]*=[[:space:]]*//p' "$env_file" | tail -n 1 | tr -d '\r')"
pg_user="${pg_user:-postgres}"
psql_in() { "${compose[@]}" exec -T db psql -U "$pg_user" -v ON_ERROR_STOP=1 -At "$@"; }
now() { date +%s.%N; }
elapsed() { awk -v a="$1" -v b="$2" 'BEGIN { printf "%.1f", b - a }'; }
version() { psql_in -d MOOC -c "select max(version::int) from flyway_schema_history where success and version is not null"; }
ledger() { # status, rows, distinct gateway ids — one line per status
  psql_in -d MOOC -F ' ' -c "select status, count(*), count(distinct gateway_payment_id) from payments group by status order by status"
}
counts() { # "table count" for every base table except the Flyway history
  local tables
  tables="$(psql_in -d MOOC -c "select tablename from pg_tables where schemaname='public' and tablename <> 'flyway_schema_history' order by 1")"
  for t in $tables; do printf '%s %s\n' "$t" "$(psql_in -d MOOC -c "select count(*) from \"$t\"")"; done
}
use_image() { docker tag "$1" "${project}-backend:latest"; }
mkdir -p "$out_dir"
fail() { echo "REHEARSAL FAILED: $*" >&2; exit 1; }

echo "== 1. previous release ($prev_image) on an empty database"
"${compose[@]}" down -v --remove-orphans >/dev/null 2>&1 || true
use_image "$prev_image"
"${compose[@]}" up -d --no-build --wait --wait-timeout 300 db backend
prev_version="$(version)"
echo "previous release schema: V$prev_version"

echo "== 2. production-like data (scale $scale)"
"${compose[@]}" stop backend
t0="$(now)"
"${compose[@]}" exec -T db psql -U "$pg_user" -d MOOC -v ON_ERROR_STOP=1 -q -v scale="$scale" < "$here/rehearsal/prod-like-data.sql"
load_s="$(elapsed "$t0" "$(now)")"
counts > "$out_dir/counts.before.txt"
ledger > "$out_dir/ledger.before.txt"
dupes="$(psql_in -d MOOC -c "select count(*) from payments p where exists (select 1 from payments q where q.gateway_payment_id = p.gateway_payment_id and q.id < p.id)")"
cat "$out_dir/ledger.before.txt"
echo "exact duplicate ledger rows: $dupes"

echo "== 3. pre-release backup (pg_dump -Fc MOOC)"
t0="$(now)"
"${compose[@]}" exec -T db pg_dump -U "$pg_user" -Fc MOOC > "$out_dir/MOOC.pre-release.dump"
backup_s="$(elapsed "$t0" "$(now)")"

echo "== 4. new release: build, start, Flyway migrates at boot"
"${compose[@]}" build backend
t0="$(now)"
"${compose[@]}" up -d --wait --wait-timeout 600 backend
deploy_s="$(elapsed "$t0" "$(now)")"
new_version="$(version)"
"${compose[@]}" logs backend > "$out_dir/backend.new.log" 2>&1
# JSON log lines escape quotes; drop them before matching Flyway's own summary.
flyway_line="$(sed 's/\\"//g' "$out_dir/backend.new.log" | grep -o 'Successfully applied [0-9]* migration.*execution time [0-9:.]*s' | tail -n 1 || true)"
echo "schema V$prev_version -> V$new_version; $flyway_line"
[[ "$new_version" -gt "$prev_version" ]] || fail "the new release applied no migration"

echo "== 5. verify"
counts > "$out_dir/counts.after.txt"
ledger > "$out_dir/ledger.after.txt"
cat "$out_dir/ledger.after.txt"
before_payments="$(awk '$1=="payments"{print $2}' "$out_dir/counts.before.txt")"
after_payments="$(awk '$1=="payments"{print $2}' "$out_dir/counts.after.txt")"
[[ "$after_payments" -eq $((before_payments - dupes)) ]] || fail "payments: $before_payments - $dupes duplicates != $after_payments"
diff <(grep -v '^payments ' "$out_dir/counts.before.txt") <(grep -v '^payments ' "$out_dir/counts.after.txt") \
  || fail "a table other than payments changed row count"
for c in payments_gateway_payment_id_key payments_amount_positive payments_status_check; do
  [[ "$(psql_in -d MOOC -c "select count(*) from pg_constraint where conname = '$c'")" == 1 ]] || fail "constraint $c missing"
done
[[ "$(psql_in -d MOOC -c "select count(*) from payments where status not in ('CREATED','PAID','FAILED') or user_id is null or course_id is null or amount is null")" == 0 ]] \
  || fail "ledger rows violate the new vocabulary or NOT NULL"
paid_before="$(awk '$1=="SUCCESS"{print $3}' "$out_dir/ledger.before.txt")"
paid_after="$(awk '$1=="PAID"{print $2}' "$out_dir/ledger.after.txt")"
[[ "$paid_after" -eq "$paid_before" ]] || fail "PAID rows ($paid_after) != distinct captured payments before ($paid_before)"
echo "verified: one row per captured payment ($paid_after), constraints present, other tables unchanged"

echo "== 6. roll back: restore the pre-release backup, run the previous release"
"${compose[@]}" stop backend
t0="$(now)"
psql_in -d postgres -c 'drop database "MOOC" with (force)'
psql_in -d postgres -c 'create database "MOOC"'
"${compose[@]}" exec -T db pg_restore -U "$pg_user" -d MOOC --no-owner --exit-on-error < "$out_dir/MOOC.pre-release.dump"
restore_s="$(elapsed "$t0" "$(now)")"
use_image "$prev_image"
"${compose[@]}" up -d --no-build --wait --wait-timeout 300 backend
rollback_s="$(elapsed "$t0" "$(now)")"
[[ "$(version)" == "$prev_version" ]] || fail "restored schema is V$(version), expected V$prev_version"
counts > "$out_dir/counts.restored.txt"
diff -u "$out_dir/counts.before.txt" "$out_dir/counts.restored.txt" || fail "restored counts differ from the pre-release snapshot"
echo "rolled back to V$prev_version with identical counts; previous release healthy"

{
  echo "scale=$scale"
  echo "previous_version=V$prev_version"
  echo "new_version=V$new_version"
  echo "payments_rows_before=$before_payments"
  echo "exact_duplicates_removed=$dupes"
  echo "load_seconds=$load_s"
  echo "backup_seconds=$backup_s"
  echo "deploy_to_healthy_seconds=$deploy_s"
  echo "flyway=\"$flyway_line\""
  echo "restore_seconds=$restore_s"
  echo "rollback_to_healthy_seconds=$rollback_s"
  echo "dump_bytes=$(wc -c < "$out_dir/MOOC.pre-release.dump")"
} | tee "$out_dir/timings.txt"
echo "REHEARSAL PASSED"
