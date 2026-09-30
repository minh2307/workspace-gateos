#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "$ROOT_DIR"
mkdir -p runtime-evidence/forecast

if [[ -f .env ]]; then
  set -a
  # shellcheck disable=SC1091
  source ./.env
  set +a
fi

ANALYTICS_OWNER=${ANALYTICS_DB_USERNAME:-smartpark_analytics}
FORECAST_READER=${ANALYTICS_FORECAST_READER_USER:-forecast_reader}
FORECAST_READER_PASSWORD=${ANALYTICS_FORECAST_READER_PASSWORD:?missing forecast reader password}
MYSQL_USER=${SPRING_DATASOURCE_USERNAME:?missing MySQL user}
MYSQL_PASSWORD=${SPRING_DATASOURCE_PASSWORD:?missing MySQL password}
FORECAST_FROM=$(date -I -d tomorrow)
FORECAST_TO=$(date -I -d 'tomorrow + 6 days')

psql_owner() {
  docker compose exec -T postgres-analytics psql -v ON_ERROR_STOP=1 -At -U "$ANALYTICS_OWNER" \
    -d smartpark_analytics -c "SET search_path=analytics; $1"
}

publish_history() {
  local park_id=$1 park_name=$2 days=$3 prefix=$4
  local temp_dir payments issued used
  temp_dir=$(mktemp -d)
  payments="$temp_dir/payments.tsv"
  issued="$temp_dir/issued.tsv"
  used="$temp_dir/used.tsv"
  for offset in $(seq $((days - 1)) -1 0); do
    local day day_index visitors amount occurred
    day=$(date -I -d "today - ${offset} days")
    day_index=$((days - offset))
    if [[ $(date -d "$day" +%u) -ge 6 ]]; then visitors=6; else visitors=3; fi
    amount=$((1000000 + day_index * 10000 + visitors * 100000))
    occurred="${day}T15:00:00+07:00"
    printf 'event_id:%s0000000-0000-0000-%04d-%012d,event_type:payment.success\t{"paymentId":"%s-PAY-%d","paymentCode":"%s-PAY-%d","orderId":"%s-ORD-%d","orderCode":"%s-ORD-%d","amount":%d,"currency":"VND","paymentMethodCode":"PAYOS","paymentMethodName":"PayOS","customerSegmentCode":"ANONYMOUS","customerSegmentName":"Anonymous","parkId":"%s","parkName":"%s","occurredAt":"%s"}\n' \
      "$prefix" "$day_index" "$day_index" "$prefix" "$day_index" "$prefix" "$day_index" "$prefix" "$day_index" "$prefix" "$day_index" "$amount" "$park_id" "$park_name" "$occurred" >> "$payments"
    printf 'event_id:%s1000000-0000-0000-%04d-%012d,event_type:ticket.issued\t{"ticketId":"%s-TKT-%d","ticketCode":"%s-TKT-%d","unitPrice":200000,"quantity":%d,"ticketTypeId":"DAY-PASS","ticketTypeName":"Day Pass","customerSegmentCode":"ANONYMOUS","customerSegmentName":"Anonymous","parkId":"%s","parkName":"%s","zoneId":"FORECAST-ZONE","zoneName":"Main Gate","occurredAt":"%s"}\n' \
      "$prefix" "$day_index" "$day_index" "$prefix" "$day_index" "$prefix" "$day_index" "$visitors" "$park_id" "$park_name" "$occurred" >> "$issued"
    for visit in $(seq 1 "$visitors"); do
      local hour
      if [[ $visit -le $((visitors - 1)) ]]; then hour=15; else hour=10; fi
      printf 'event_id:%s2000000-0000-%04d-%04d-%012d,event_type:ticket.used\t{"ticketId":"%s-USE-%d-%d","ticketCode":"%s-USE-%d-%d","ticketTypeId":"DAY-PASS","ticketTypeName":"Day Pass","customerSegmentCode":"ANONYMOUS","customerSegmentName":"Anonymous","parkId":"%s","parkName":"%s","zoneId":"FORECAST-ZONE","zoneName":"Main Gate","occurredAt":"%sT%02d:00:00+07:00"}\n' \
        "$prefix" "$day_index" "$visit" "$((day_index * 100 + visit))" "$prefix" "$day_index" "$visit" "$prefix" "$day_index" "$visit" "$park_id" "$park_name" "$day" "$hour" >> "$used"
    done
  done
  docker compose exec -T kafka kafka-console-producer --bootstrap-server localhost:29092 --topic payment.success --property parse.headers=true < "$payments" >/dev/null
  docker compose exec -T kafka kafka-console-producer --bootstrap-server localhost:29092 --topic ticket.issued --property parse.headers=true < "$issued" >/dev/null
  docker compose exec -T kafka kafka-console-producer --bootstrap-server localhost:29092 --topic ticket.used --property parse.headers=true < "$used" >/dev/null
  rm -rf "$temp_dir"
}

wait_for_sql() {
  local sql=$1 expected=$2 actual=""
  for _ in $(seq 1 90); do
    actual=$(psql_owner "$sql" | tail -1)
    [[ "$actual" == "$expected" ]] && return 0
    sleep 1
  done
  echo "Timed out: expected $expected, actual $actual, sql=$sql" >&2
  return 1
}

login() {
  curl -fsS -H 'Content-Type: application/json' -d "{\"username\":\"$1\",\"password\":\"E2e-Only-Password-2026!\",\"deviceId\":\"forecast-e2e\"}" \
    http://localhost:8080/api/v1/auth/login | jq -er '.data.accessToken'
}

post_forecast() {
  local token=$1 park=$2 type=$3 history=$4
  curl -fsS -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d "{\"parkId\":$park,\"forecastType\":\"$type\",\"forecastFrom\":\"$FORECAST_FROM\",\"forecastTo\":\"$FORECAST_TO\",\"historyDays\":$history}" \
    http://localhost:8080/api/v1/admin/forecasts
}

poll_forecast() {
  local token=$1 code=$2 expected=$3 response=""
  for _ in $(seq 1 90); do
    response=$(curl -fsS -H "Authorization: Bearer $token" "http://localhost:8080/api/v1/admin/forecasts/$code")
    [[ $(jq -r '.data.status' <<<"$response") == "$expected" ]] && { printf '%s' "$response"; return 0; }
    [[ $(jq -r '.data.status' <<<"$response") == FAILED ]] && break
    sleep 1
  done
  echo "Forecast $code did not reach $expected: $response" >&2
  return 1
}

echo '[1/10] Reset warehouse facts; create 90-day evaluation history only through Kafka'
psql_owner "TRUNCATE fact_orders, fact_payments, fact_ticket_sales, fact_ticket_usage, fact_incidents, fact_maintenance, fact_daily_metrics, daily_revenue, daily_visitors, park_revenue, park_visitors, ticket_sales_summary, hourly_visitors, processed_analytics_event RESTART IDENTITY;" >/dev/null
publish_history FORECAST-PARK 'Forecast Evaluation Park' 90 7
publish_history SPARSE-PARK 'Sparse Evaluation Park' 1 8
wait_for_sql "SELECT COUNT(*) FROM fact_daily_metrics m JOIN dim_park p USING(park_key) WHERE p.park_id='FORECAST-PARK' AND visitor_count>0 AND gross_revenue>0 AND tickets_sold>0;" 90
PARK_KEY=$(psql_owner "SELECT park_key FROM dim_park WHERE park_id='FORECAST-PARK';" | tail -1)
SPARSE_KEY=$(psql_owner "SELECT park_key FROM dim_park WHERE park_id='SPARSE-PARK';" | tail -1)
psql_owner "SELECT json_build_object('historyDays',(SELECT COUNT(*) FROM fact_daily_metrics WHERE park_key=$PARK_KEY),'parkKey',$PARK_KEY,'sparseParkKey',$SPARSE_KEY);" > runtime-evidence/forecast/evaluation-dataset.json

echo '[2/10] Login ADMIN and submit all five mandatory forecast types'
ADMIN_TOKEN=$(login e2e-admin)
declare -A CODES
for type in VISITOR_DAILY REVENUE_DAILY PEAK_HOUR TICKET_DEMAND PARK_LOAD; do
  response=$(post_forecast "$ADMIN_TOKEN" "$PARK_KEY" "$type" 90)
  CODES[$type]=$(jq -er '.data.forecastCode' <<<"$response")
done

echo '[3/10] Poll valid Gemini mock results and verify persistence'
for type in VISITOR_DAILY REVENUE_DAILY PEAK_HOUR TICKET_DEMAND PARK_LOAD; do
  poll_forecast "$ADMIN_TOKEN" "${CODES[$type]}" COMPLETED > "runtime-evidence/forecast/${type}.json"
  jq -e '.data.source=="GEMINI" and (.data.predictions|length)==7 and ([.data.predictions[]|select(.expectedValue<0 or .lowerBound>.expectedValue or .upperBound<.expectedValue)]|length)==0' \
    "runtime-evidence/forecast/${type}.json" >/dev/null
done
MYSQL_RESULTS=$(docker compose exec -T mysql mysql -N -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" smartpark_db -e "SELECT COUNT(*) FROM forecast_results WHERE forecast_request_id IN (SELECT id FROM forecast_requests WHERE forecast_code IN ('${CODES[VISITOR_DAILY]}','${CODES[REVENUE_DAILY]}','${CODES[PEAK_HOUR]}','${CODES[TICKET_DEMAND]}','${CODES[PARK_LOAD]}'));" 2>/dev/null)
[[ "$MYSQL_RESULTS" == 35 ]]

echo '[4/10] Duplicate request reuses cached record and does not call Gemini'
MOCK_BEFORE=$(curl -fsS http://localhost:8090/metrics | jq -r .requests)
DUPLICATE_CODE=$(post_forecast "$ADMIN_TOKEN" "$PARK_KEY" VISITOR_DAILY 90 | jq -er '.data.forecastCode')
MOCK_AFTER=$(curl -fsS http://localhost:8090/metrics | jq -r .requests)
[[ "$DUPLICATE_CODE" == "${CODES[VISITOR_DAILY]}" && "$MOCK_BEFORE" == "$MOCK_AFTER" ]]

echo '[5/10] Insufficient data short-circuits before Gemini'
MOCK_BEFORE=$(curl -fsS http://localhost:8090/metrics | jq -r .requests)
SPARSE_CODE=$(post_forecast "$ADMIN_TOKEN" "$SPARSE_KEY" VISITOR_DAILY 14 | jq -er '.data.forecastCode')
poll_forecast "$ADMIN_TOKEN" "$SPARSE_CODE" INSUFFICIENT_DATA > runtime-evidence/forecast/insufficient-data.json
MOCK_AFTER=$(curl -fsS http://localhost:8090/metrics | jq -r .requests)
[[ "$MOCK_BEFORE" == "$MOCK_AFTER" ]]
jq -e '.data.errorCode=="INSUFFICIENT_DATA" and (.data.errorMessage|contains("14 required"))' runtime-evidence/forecast/insufficient-data.json >/dev/null

echo '[6/10] Gemini unavailable triggers statistical fallback'
docker compose stop gemini-mock >/dev/null
FALLBACK_CODE=$(curl -fsS -H "Authorization: Bearer $ADMIN_TOKEN" -X POST "http://localhost:8080/api/v1/admin/forecasts/${CODES[REVENUE_DAILY]}/rerun" | jq -er '.data.forecastCode')
poll_forecast "$ADMIN_TOKEN" "$FALLBACK_CODE" FALLBACK_COMPLETED > runtime-evidence/forecast/fallback.json
jq -e '.data.source=="STATISTICAL_FALLBACK" and (.data.predictions|length)==7' runtime-evidence/forecast/fallback.json >/dev/null
docker compose up -d gemini-mock >/dev/null

echo '[7/10] CUSTOMER and EMPLOYEE receive HTTP 403'
for username in e2e-customer-a e2e-employee-a; do
  token=$(login "$username")
  status=$(curl -sS -o /dev/null -w '%{http_code}' -H "Authorization: Bearer $token" -H 'Content-Type: application/json' \
    -d "{\"parkId\":$PARK_KEY,\"forecastType\":\"VISITOR_DAILY\",\"forecastFrom\":\"$FORECAST_FROM\",\"forecastTo\":\"$FORECAST_TO\",\"historyDays\":90}" \
    http://localhost:8080/api/v1/admin/forecasts)
  [[ "$status" == 403 ]]
done

echo '[8/10] Analytics reader SELECT succeeds and writes are denied'
PGPASSWORD="$FORECAST_READER_PASSWORD" docker compose exec -T -e PGPASSWORD="$FORECAST_READER_PASSWORD" postgres-analytics \
  psql -v ON_ERROR_STOP=1 -U "$FORECAST_READER" -d smartpark_analytics -At -c 'SELECT COUNT(*) FROM analytics.fact_daily_metrics;' > runtime-evidence/forecast/readonly-select.txt
if docker compose exec -T -e PGPASSWORD="$FORECAST_READER_PASSWORD" postgres-analytics \
  psql -v ON_ERROR_STOP=1 -U "$FORECAST_READER" -d smartpark_analytics -c "INSERT INTO analytics.fact_daily_metrics(date_key,park_key) VALUES(20200101,$PARK_KEY);" >/dev/null 2>&1; then
  echo 'Forecast reader unexpectedly has INSERT permission' >&2; exit 1
fi

echo '[9/10] Restart recovery resets stale PROCESSING request and completes it'
ADMIN_ID=$(docker compose exec -T mysql mysql -N -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" smartpark_db -e "SELECT id FROM users WHERE username='e2e-admin';" 2>/dev/null)
RECOVERY_CODE="FC-RECOVERY-$(date +%s)"
curl -fsS -H "Authorization: Bearer $ADMIN_TOKEN" http://localhost:8080/actuator/prometheus > runtime-evidence/forecast/prometheus-before-restart.txt
for metric in forecast_request_total forecast_success_total forecast_fallback_total forecast_duration_seconds gemini_request_total forecast_processing_count forecast_stuck_count; do
  grep -q "^${metric}" runtime-evidence/forecast/prometheus-before-restart.txt
done
docker compose stop backend >/dev/null
docker compose exec -T mysql mysql -u"$MYSQL_USER" -p"$MYSQL_PASSWORD" smartpark_db -e "INSERT INTO forecast_requests(forecast_code,forecast_type,park_id,forecast_from,forecast_to,history_days,status,requested_by,requested_at,started_at,input_hash,version) VALUES('$RECOVERY_CODE','VISITOR_DAILY',$PARK_KEY,'$FORECAST_FROM','$FORECAST_TO',90,'PROCESSING',$ADMIN_ID,NOW(6),DATE_SUB(NOW(6),INTERVAL 30 MINUTE),REPEAT('a',64),0);" 2>/dev/null
SPRING_PROFILES_ACTIVE=e2e docker compose up -d backend >/dev/null
for _ in $(seq 1 90); do
  [[ $(docker inspect -f '{{.State.Health.Status}}' smartpark-backend 2>/dev/null || true) == healthy ]] && break
  sleep 2
done
ADMIN_TOKEN=$(login e2e-admin)
poll_forecast "$ADMIN_TOKEN" "$RECOVERY_CODE" COMPLETED > runtime-evidence/forecast/restart-recovery.json

echo '[10/10] Metrics, DB rows and lag evidence'
curl -fsS -H "Authorization: Bearer $ADMIN_TOKEN" http://localhost:8080/actuator/prometheus > runtime-evidence/forecast/prometheus.txt
for metric in forecast_request_total forecast_success_total forecast_fallback_total forecast_failure_total forecast_duration_seconds gemini_request_total gemini_failure_total gemini_rate_limited_total forecast_processing_count forecast_stuck_count; do
  grep -q "^${metric}" runtime-evidence/forecast/prometheus.txt
done
docker compose exec -T kafka kafka-consumer-groups --bootstrap-server localhost:29092 --describe --group smartpark-analytics-warehouse > runtime-evidence/forecast/kafka-lag.txt
LAG=$(awk 'NR>2 && $6 ~ /^[0-9]+$/ {sum += $6} END {print sum+0}' runtime-evidence/forecast/kafka-lag.txt)
[[ "$LAG" == 0 ]]
docker compose ps > runtime-evidence/forecast/docker-ps.txt

echo "FORECAST RUNTIME E2E PASS: history_days=90 mandatory_types=5 gemini_rows=35 duplicate_calls=0 fallback=PASS insufficient=PASS readonly=PASS recovery=PASS lag=$LAG"
