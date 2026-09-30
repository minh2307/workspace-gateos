#!/usr/bin/env bash

set -Eeuo pipefail

cd "$(dirname "$0")/../.."

mkdir -p runtime-evidence/analytics
log_file="runtime-evidence/analytics/analytics-backfill-$(date +%Y%m%d-%H%M%S).log"

mysql_file() {
  local file=$1
  echo "===== Running MySQL: $file =====" | tee -a "$log_file"
  docker compose exec -T mysql \
    sh -lc 'exec mysql --show-warnings -u root -p"$MYSQL_ROOT_PASSWORD" smartpark_db' \
    < "$file" 2>&1 | tee -a "$log_file"
  local status=${PIPESTATUS[0]}
  if [[ $status -ne 0 ]]; then
    echo "FAILED: $file" | tee -a "$log_file"
    exit "$status"
  fi
  echo "PASS: $file" | tee -a "$log_file"
}

mysql_scalar() {
  local query=$1
  docker compose exec -T mysql sh -lc \
    'exec mysql -N -s -u root -p"$MYSQL_ROOT_PASSWORD" smartpark_db -e "$1"' shell "$query" 2>/dev/null
}

postgres_file() {
  local file=$1
  echo "===== Running PostgreSQL: $file =====" | tee -a "$log_file"
  docker compose exec -T postgres-analytics \
    psql -v ON_ERROR_STOP=1 -U smartpark_analytics -d smartpark_analytics \
    < "$file" 2>&1 | tee -a "$log_file"
  local status=${PIPESTATUS[0]}
  if [[ $status -ne 0 ]]; then
    echo "FAILED: $file" | tee -a "$log_file"
    exit "$status"
  fi
  echo "PASS: $file" | tee -a "$log_file"
}

mysql_file database/dev-seed/01_validate_environment.sql
mysql_file database/dev-seed/08_seed_outbox_or_backfill.sql

expected_warehouse_events=$(mysql_scalar \
  "SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-%' AND topic IN ('payment.success','ticket.issued','ticket.used','incident.created','maintenance.created')")

echo "===== Waiting for deterministic outbox delivery =====" | tee -a "$log_file"
for attempt in $(seq 1 180); do
  remaining=$(mysql_scalar \
    "SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-%' AND status <> 'PUBLISHED'")
  if [[ $remaining == 0 ]]; then
    echo "Outbox delivery complete." | tee -a "$log_file"
    break
  fi
  if (( attempt % 10 == 0 )); then
    echo "Outbox events remaining: $remaining" | tee -a "$log_file"
  fi
  sleep 1
done

remaining=$(mysql_scalar \
  "SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-%' AND status <> 'PUBLISHED'")
if [[ $remaining != 0 ]]; then
  echo "FAILED: $remaining DEV backfill outbox events were not published" | tee -a "$log_file"
  exit 1
fi

echo "===== Waiting for PostgreSQL warehouse consumption =====" | tee -a "$log_file"
for attempt in $(seq 1 120); do
  processed=$(docker compose exec -T postgres-analytics psql -U smartpark_analytics \
    -d smartpark_analytics -Atq -c \
    "SELECT COUNT(*) FROM analytics.processed_analytics_event WHERE event_id LIKE 'dev-bf-%'" 2>/dev/null)
  if [[ $processed == "$expected_warehouse_events" ]]; then
    echo "Warehouse consumption complete: $processed events." | tee -a "$log_file"
    break
  fi
  if (( attempt % 10 == 0 )); then
    echo "Warehouse events: $processed / $expected_warehouse_events" | tee -a "$log_file"
  fi
  sleep 1
done

processed=$(docker compose exec -T postgres-analytics psql -U smartpark_analytics \
  -d smartpark_analytics -Atq -c \
  "SELECT COUNT(*) FROM analytics.processed_analytics_event WHERE event_id LIKE 'dev-bf-%'" 2>/dev/null)
if [[ $processed != "$expected_warehouse_events" ]]; then
  echo "FAILED: warehouse processed $processed of $expected_warehouse_events expected events" | tee -a "$log_file"
  exit 1
fi

mysql_file database/dev-seed/12_validate_analytics_backfill_mysql.sql
postgres_file database/dev-seed/postgres/04_validate_analytics_backfill.sql

echo "Analytics DEV backfill completed." | tee -a "$log_file"
echo "Log: $log_file" | tee -a "$log_file"
