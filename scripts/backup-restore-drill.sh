#!/usr/bin/env bash
#
# W8-09 backup/restore drill (runbook: Docs/runbooks/backup-restore.md).
#
# Simulates losing the databases of a running Compose stack and recovering them from a
# pg_dump taken a moment earlier:
#   1. counts every table in MOOC and learnsphere_payments;
#   2. pg_dump -Fc both databases (the backup);
#   3. stops the backend and payments services, DROPS both databases and recreates them empty;
#   4. pg_restore from the backup;
#   5. compares every table count and the Flyway history with step 1;
#   6. starts both services again (ddl-auto=validate + Flyway validate) and waits for health UP.
# Each step is timed. Exit code 0 only when the counts match and the backend is healthy.
#
# DESTRUCTIVE for the target stack. Run it on a disposable stack, e.g.:
#   COMPOSE_PROJECT=ls-drill ENV_FILE=.env.example scripts/backup-restore-drill.sh
# It refuses an env file that selects the prod profile.
#
set -euo pipefail

project="${COMPOSE_PROJECT:?COMPOSE_PROJECT is required (use a disposable project name)}"
env_file="${ENV_FILE:?ENV_FILE is required}"
out_dir="${DRILL_OUT:-./drill-out}"
dbs=(MOOC learnsphere_payments)
services=(backend payments)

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
mkdir -p "$out_dir"

counts() { # $1 db, $2 file: "table count" for every base table, sorted
  local tables
  tables="$(psql_in -d "$1" -c "select tablename from pg_tables where schemaname='public' order by 1")"
  : > "$2"
  for t in $tables; do
    printf '%s %s\n' "$t" "$(psql_in -d "$1" -c "select count(*) from \"$t\"")" >> "$2"
  done
}

echo "== 1. counts before"
for db in "${dbs[@]}"; do counts "$db" "$out_dir/$db.before.txt"; done
for db in "${dbs[@]}"; do
  psql_in -d "$db" -c "select version from flyway_schema_history where success order by installed_rank" > "$out_dir/$db.flyway.before.txt"
done

echo "== 2. backup (pg_dump -Fc)"
t0="$(now)"
for db in "${dbs[@]}"; do
  "${compose[@]}" exec -T db pg_dump -U "$pg_user" -Fc "$db" > "$out_dir/$db.dump"
done
t1="$(now)"
backup_s="$(elapsed "$t0" "$t1")"
ls -l "$out_dir"/*.dump

echo "== 3. simulate loss: stop the services, drop and recreate the databases"
"${compose[@]}" stop "${services[@]}"
for db in "${dbs[@]}"; do
  psql_in -d postgres -c "drop database \"$db\" with (force)"
  psql_in -d postgres -c "create database \"$db\""
done
t2="$(now)"

echo "== 4. restore (pg_restore)"
for db in "${dbs[@]}"; do
  "${compose[@]}" exec -T db pg_restore -U "$pg_user" -d "$db" --no-owner --exit-on-error < "$out_dir/$db.dump"
done
t3="$(now)"
restore_s="$(elapsed "$t2" "$t3")"

echo "== 5. verify counts and Flyway history"
ok=1
for db in "${dbs[@]}"; do
  counts "$db" "$out_dir/$db.after.txt"
  if diff -u "$out_dir/$db.before.txt" "$out_dir/$db.after.txt"; then
    echo "$db: $(wc -l < "$out_dir/$db.after.txt") tables, counts match"
  else
    ok=0
  fi
done
for db in "${dbs[@]}"; do
  psql_in -d "$db" -c "select version from flyway_schema_history where success order by installed_rank" > "$out_dir/$db.flyway.after.txt"
  if diff -u "$out_dir/$db.flyway.before.txt" "$out_dir/$db.flyway.after.txt"; then
    echo "$db: Flyway history matches (latest V$(tail -n 1 "$out_dir/$db.flyway.after.txt"))"
  else
    ok=0
  fi
done

echo "== 6. restart the services on the restored data"
t4="$(now)"
"${compose[@]}" up -d --wait --wait-timeout 300 "${services[@]}"
t5="$(now)"
start_s="$(elapsed "$t4" "$t5")"

{
  echo "backup_seconds=$backup_s"
  echo "restore_seconds=$restore_s"
  echo "services_healthy_seconds=$start_s"
  echo "total_recovery_seconds=$(elapsed "$t2" "$t5")"
  for db in "${dbs[@]}"; do echo "${db}_dump_bytes=$(wc -c < "$out_dir/$db.dump")"; done
  echo "counts_match=$ok"
} | tee "$out_dir/timings.txt"

[[ "$ok" == 1 ]] || { echo "DRILL FAILED: restored data differs" >&2; exit 1; }
echo "DRILL PASSED"
