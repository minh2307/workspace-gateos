#!/usr/bin/env bash

set -Eeuo pipefail

cd "$(dirname "$0")/../.."

files=(
  database/dev-seed/01_validate_environment.sql
  database/dev-seed/02_seed_reference_data_mysql.sql
  database/dev-seed/03_seed_users_employees_mysql.sql
  database/dev-seed/04_seed_catalog_mysql.sql
  database/dev-seed/05_seed_operations_mysql.sql
  database/dev-seed/06_seed_knowledge_mysql.sql
  database/dev-seed/07_seed_orders_payments_tickets_mysql.sql
  database/dev-seed/09_validate_mysql_seed.sql
)

mkdir -p runtime-evidence/dev-seed
log_file="runtime-evidence/dev-seed/mysql-seed-$(date +%Y%m%d-%H%M%S).log"

for file in "${files[@]}"; do
  echo "===== Running: $file =====" | tee -a "$log_file"

  # Read the password only inside the MySQL container. This keeps the runner
  # usable when the stack is already running but the local .env is unavailable,
  # and avoids exposing the password in the host process arguments.
  docker compose exec -T mysql \
    sh -lc 'exec mysql --default-character-set=utf8mb4 --show-warnings -u root -p"$MYSQL_ROOT_PASSWORD" smartpark_db' \
    < "$file" 2>&1 | tee -a "$log_file"

  status=${PIPESTATUS[0]}

  if [[ "$status" -ne 0 ]]; then
    echo "FAILED: $file" | tee -a "$log_file"
    exit "$status"
  fi

  echo "PASS: $file" | tee -a "$log_file"
done

echo "MySQL DEV seed completed."
echo "Log: $log_file"
