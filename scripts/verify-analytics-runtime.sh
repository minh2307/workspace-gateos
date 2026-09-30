#!/usr/bin/env bash
set -euo pipefail

ROOT_DIR=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)
cd "$ROOT_DIR"

ANALYTICS_USER=${ANALYTICS_DB_USERNAME:-smartpark_analytics}
ANALYTICS_DB=smartpark_analytics
TODAY_KEY=$(date +%Y%m%d)
OCCURRED_AT=$(date --iso-8601=seconds)

psql_analytics() {
  docker compose exec -T postgres-analytics psql -v ON_ERROR_STOP=1 -At \
    -U "$ANALYTICS_USER" -d "$ANALYTICS_DB" -c "SET search_path=analytics; $1"
}

produce_payments() {
  {
    for i in $(seq 1 100); do
      event_id=$(printf '10000000-0000-0000-0000-%012d' "$i")
      amount=$((i * 100))
      printf 'event_id:%s,event_type:payment.success\t{"paymentId":"PAY-%d","paymentCode":"PAY-%d","orderId":"ORD-%d","orderCode":"ORD-%d","customerId":%d,"amount":%d,"currency":"VND","paymentMethodCode":"PAYOS","paymentMethodName":"PayOS","customerSegmentCode":"STANDARD","customerSegmentName":"Standard","parkId":"VERIFY-PARK","parkName":"Verification Park","occurredAt":"%s"}\n' \
        "$event_id" "$i" "$i" "$i" "$i" "$i" "$amount" "$OCCURRED_AT"
    done
  } | docker compose exec -T kafka kafka-console-producer --bootstrap-server localhost:29092 \
      --topic payment.success --property parse.headers=true >/dev/null
}

produce_ticket_issued() {
  {
    for i in $(seq 1 100); do
      event_id=$(printf '20000000-0000-0000-0000-%012d' "$i")
      printf 'event_id:%s,event_type:ticket.issued\t{"ticketId":"TKT-%d","ticketCode":"TKT-%d","orderId":"ORD-%d","customerId":%d,"unitPrice":200000,"quantity":1,"ticketTypeId":"DAY-PASS","ticketTypeName":"Day Pass","customerSegmentCode":"STANDARD","customerSegmentName":"Standard","parkId":"VERIFY-PARK","parkName":"Verification Park","zoneId":"VERIFY-ZONE","zoneName":"Main Gate","occurredAt":"%s"}\n' \
        "$event_id" "$i" "$i" "$i" "$i" "$OCCURRED_AT"
    done
  } | docker compose exec -T kafka kafka-console-producer --bootstrap-server localhost:29092 \
      --topic ticket.issued --property parse.headers=true >/dev/null
}

produce_ticket_used() {
  {
    for i in $(seq 1 100); do
      event_id=$(printf '30000000-0000-0000-0000-%012d' "$i")
      printf 'event_id:%s,event_type:ticket.used\t{"ticketId":"TKT-%d","ticketCode":"TKT-%d","customerId":%d,"ticketTypeId":"DAY-PASS","ticketTypeName":"Day Pass","customerSegmentCode":"STANDARD","customerSegmentName":"Standard","parkId":"VERIFY-PARK","parkName":"Verification Park","zoneId":"VERIFY-ZONE","zoneName":"Main Gate","occurredAt":"%s"}\n' \
        "$event_id" "$i" "$i" "$i" "$OCCURRED_AT"
    done
  } | docker compose exec -T kafka kafka-console-producer --bootstrap-server localhost:29092 \
      --topic ticket.used --property parse.headers=true >/dev/null
}

produce_incident_created() {
  printf 'event_id:40000000-0000-0000-0000-000000000001,event_type:incident.created\t{"incidentId":"INC-1","incidentType":"SAFETY","severity":"MEDIUM","status":"OPEN","parkId":"VERIFY-PARK","parkName":"Verification Park","zoneId":"VERIFY-ZONE","zoneName":"Main Gate","attractionId":"VERIFY-ATTRACTION","attractionName":"Verification Ride","attractionType":"RIDE","occurredAt":"%s"}\n' "$OCCURRED_AT" |
    docker compose exec -T kafka kafka-console-producer --bootstrap-server localhost:29092 \
      --topic incident.created --property parse.headers=true >/dev/null
}

produce_maintenance_created() {
  printf 'event_id:50000000-0000-0000-0000-000000000001,event_type:maintenance.created\t{"maintenanceId":"MNT-1","maintenanceType":"PREVENTIVE","priority":"MEDIUM","status":"CREATED","estimatedCost":1500000,"parkId":"VERIFY-PARK","parkName":"Verification Park","zoneId":"VERIFY-ZONE","zoneName":"Main Gate","attractionId":"VERIFY-ATTRACTION","attractionName":"Verification Ride","attractionType":"RIDE","occurredAt":"%s"}\n' "$OCCURRED_AT" |
    docker compose exec -T kafka kafka-console-producer --bootstrap-server localhost:29092 \
      --topic maintenance.created --property parse.headers=true >/dev/null
}

wait_for_count() {
  local table=$1 expected=$2 actual=0
  for _ in $(seq 1 45); do
    actual=$(psql_analytics "SELECT COUNT(*) FROM $table;" | tail -1)
    [[ "$actual" == "$expected" ]] && return 0
    sleep 1
  done
  echo "Timed out waiting for $table=$expected (actual=$actual)" >&2
  return 1
}

echo "[1/8] Building analytics consumer"
(cd backend && ./mvnw -q -f ../analytics-consumer/pom.xml clean package)

echo "[2/8] Starting Kafka, PostgreSQL analytics and consumer"
docker compose up -d postgres-analytics kafka
docker compose build analytics-consumer >/dev/null
docker compose up -d --force-recreate analytics-consumer
for _ in $(seq 1 45); do
  [[ $(docker inspect --format '{{.State.Health.Status}}' smartpark-analytics-consumer 2>/dev/null || true) == healthy ]] && break
  sleep 1
done
[[ $(docker inspect --format '{{.State.Health.Status}}' smartpark-analytics-consumer) == healthy ]]

echo "[3/8] Resetting runtime verification facts and aggregates"
psql_analytics "
  TRUNCATE fact_orders, fact_payments, fact_ticket_sales, fact_ticket_usage,
           fact_incidents, fact_maintenance, fact_daily_metrics,
           daily_revenue, daily_visitors, park_revenue, park_visitors,
           ticket_sales_summary, hourly_visitors, processed_analytics_event RESTART IDENTITY;
" >/dev/null

echo "[4/8] Publishing 100 payment, 100 ticket-issued, 100 ticket-used, 1 incident and 1 maintenance event"
produce_payments
produce_ticket_issued
produce_ticket_used
produce_incident_created
produce_maintenance_created
wait_for_count fact_payments 100
wait_for_count fact_ticket_sales 100
wait_for_count fact_ticket_usage 100
wait_for_count fact_incidents 1
wait_for_count fact_maintenance 1

echo "[5/8] Replaying all 302 event ids to verify idempotency"
produce_payments
produce_ticket_issued
produce_ticket_used
produce_incident_created
produce_maintenance_created
sleep 5

echo "[6/8] Verifying facts, dimensions, aggregates and KPI"
RESULT=$(psql_analytics "
  SELECT
    (SELECT COUNT(*) FROM fact_payments),
    (SELECT COUNT(*) FROM fact_orders),
    (SELECT COUNT(*) FROM fact_ticket_sales),
    (SELECT COUNT(*) FROM fact_ticket_usage),
    (SELECT COUNT(*) FROM fact_incidents),
    (SELECT COUNT(*) FROM fact_maintenance),
    (SELECT COUNT(*) FROM processed_analytics_event),
    (SELECT gross_revenue::BIGINT FROM daily_revenue WHERE date_key=$TODAY_KEY),
    (SELECT payment_count FROM daily_revenue WHERE date_key=$TODAY_KEY),
    (SELECT visitor_count FROM daily_visitors WHERE date_key=$TODAY_KEY),
    (SELECT SUM(tickets_sold) FROM ticket_sales_summary WHERE date_key=$TODAY_KEY),
    (SELECT COUNT(*) FROM dim_park WHERE park_id='VERIFY-PARK'),
    (SELECT COUNT(*) FROM dim_zone WHERE zone_id='VERIFY-ZONE'),
    (SELECT COUNT(*) FROM dim_ticket_type WHERE ticket_type_id='DAY-PASS'),
    (SELECT COUNT(*) FROM dim_payment_method WHERE method_code='PAYOS'),
    (SELECT revenue_today::BIGINT FROM vw_analytics_kpi),
    (SELECT average_order::BIGINT FROM vw_analytics_kpi),
    (SELECT ticket_usage FROM vw_analytics_kpi),
    (SELECT most_popular_ticket FROM vw_analytics_kpi),
    (SELECT most_popular_park FROM vw_analytics_kpi),
    (SELECT incident_rate FROM vw_analytics_kpi),
    (SELECT maintenance_frequency FROM vw_analytics_kpi);
" | tail -1)
EXPECTED="100|100|100|100|1|1|302|505000|100|100|100|1|1|1|1|505000|5050|100|Day Pass|Verification Park|1.0000|1"
if [[ "$RESULT" != "$EXPECTED" ]]; then
  echo "Warehouse verification mismatch" >&2
  echo "expected=$EXPECTED" >&2
  echo "actual=$RESULT" >&2
  exit 1
fi

echo "[7/8] Verifying consumer lag and Micrometer metrics"
for _ in $(seq 1 30); do
  LAG=$(docker compose exec -T kafka kafka-consumer-groups --bootstrap-server localhost:29092 \
    --describe --group smartpark-analytics-warehouse 2>/dev/null | awk 'NR>2 && $6 ~ /^[0-9]+$/ {sum += $6} END {print sum+0}')
  [[ "$LAG" == 0 ]] && break
  sleep 1
done
[[ "$LAG" == 0 ]]
METRICS=$(curl -fsS http://localhost:8082/actuator/prometheus)
for metric in analytics_consumer_lag analytics_insert_total analytics_insert_failed_total etl_duration_seconds_count fact_insert_rate_total; do
  grep -q "^${metric}" <<<"$METRICS"
done

echo "[8/8] Runtime verification PASS"
echo "facts=100 payments + 100 orders + 100 ticket sales + 100 ticket usages + 1 incident + 1 maintenance"
echo "processed_events=302 duplicate_fact_rows=0 lag=$LAG revenue_today=505000 average_order=5050"
