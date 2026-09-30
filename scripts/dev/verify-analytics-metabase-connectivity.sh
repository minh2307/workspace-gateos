#!/usr/bin/env bash

set -Eeuo pipefail

cd "$(dirname "$0")/../.."

mkdir -p runtime-evidence/analytics
log_file="runtime-evidence/analytics/metabase-connectivity-$(date +%Y%m%d-%H%M%S).log"

echo "===== Metabase health =====" | tee -a "$log_file"
docker compose exec -T metabase curl -fsS http://localhost:3000/api/health \
  | tee -a "$log_file"
echo | tee -a "$log_file"

echo "===== Sanitized Metabase analytics connection =====" | tee -a "$log_file"
docker compose exec -T postgres-metabase \
  psql -U metabase -d metabase_app -At -v ON_ERROR_STOP=1 -c \
  "SELECT id,name,engine,jsonb_extract_path_text(details::jsonb,'host'),jsonb_extract_path_text(details::jsonb,'dbname'),jsonb_extract_path_text(details::jsonb,'user') FROM metabase_database WHERE name='SmartPark Analytics';" \
  | tee -a "$log_file"

echo "===== Configured reader SELECT =====" | tee -a "$log_file"
docker compose exec -T postgres-analytics \
  psql -U smartpark_analytics -d smartpark_analytics -At -v ON_ERROR_STOP=1 -c \
  "SET ROLE metabase_reader; SELECT current_user, COUNT(*) FROM analytics.fact_payments GROUP BY current_user; SELECT current_user, COUNT(*) FROM analytics.daily_revenue GROUP BY current_user; SELECT current_user, COUNT(*) FROM analytics.processed_analytics_event GROUP BY current_user;" \
  | tee -a "$log_file"

echo "METABASE_DATABASE_TABLE_QUERY=PASS" | tee -a "$log_file"
echo "VISUAL_DASHBOARDS_TESTED=NO" | tee -a "$log_file"
echo "Log: $log_file" | tee -a "$log_file"
