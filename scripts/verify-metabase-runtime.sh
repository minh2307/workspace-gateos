#!/usr/bin/env sh
set -eu

ROOT_DIR=$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)
cd "$ROOT_DIR"

if [ ! -f .env ]; then
  echo "Missing local .env; copy .env.example and provide non-placeholder secrets." >&2
  exit 1
fi

set -a
# shellcheck disable=SC1091
. ./.env
set +a

wait_healthy() {
  container=$1
  attempts=0
  while [ "$attempts" -lt 90 ]; do
    status=$(docker inspect -f '{{if .State.Health}}{{.State.Health.Status}}{{else}}{{.State.Status}}{{end}}' "$container" 2>/dev/null || true)
    if [ "$status" = "healthy" ] || [ "$status" = "running" ]; then
      return 0
    fi
    attempts=$((attempts + 1))
    sleep 2
  done
  echo "Container did not become healthy: $container" >&2
  return 1
}

docker compose up -d postgres-analytics analytics-readonly-init postgres-metabase metabase
wait_healthy smartpark-postgres-analytics
wait_healthy smartpark-postgres-metabase
wait_healthy smartpark-metabase

docker compose up --force-recreate --no-deps metabase-provisioner
docker compose up --force-recreate --no-deps metabase-provisioner

METABASE_URL=http://localhost:3001 python3 metabase/verify_runtime.py \
  --label baseline --evidence runtime-evidence/metabase-runtime-baseline.json

docker compose restart metabase >/dev/null
wait_healthy smartpark-metabase
METABASE_URL=http://localhost:3001 python3 metabase/verify_runtime.py \
  --label metabase-restart --evidence runtime-evidence/metabase-recovery-metabase.json

docker compose restart postgres-metabase >/dev/null
wait_healthy smartpark-postgres-metabase
wait_healthy smartpark-metabase
METABASE_URL=http://localhost:3001 python3 metabase/verify_runtime.py \
  --label metadata-db-restart --evidence runtime-evidence/metabase-recovery-metadata-db.json

docker compose restart postgres-analytics >/dev/null
wait_healthy smartpark-postgres-analytics
docker compose up --force-recreate --no-deps analytics-readonly-init >/dev/null
METABASE_URL=http://localhost:3001 python3 metabase/verify_runtime.py \
  --label analytics-db-restart --evidence runtime-evidence/metabase-recovery-analytics-db.json

echo "Metabase runtime, idempotency, accuracy, security and recovery verification PASS."
