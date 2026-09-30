#!/usr/bin/env bash
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$ROOT"
set -a
# shellcheck disable=SC1091
source .env
set +a

mysql_sql() {
  docker compose exec -T mysql mysql -u"${SPRING_DATASOURCE_USERNAME:-root}" \
    -p"${SPRING_DATASOURCE_PASSWORD:?set SPRING_DATASOURCE_PASSWORD}" smartpark_db -Nse "$1"
}

echo "[1/6] Kafka KRaft and dedicated topics"
for topic in payment.success ticket.issued notification.email audit.payment analytics.order; do
  docker compose exec -T kafka kafka-topics --bootstrap-server kafka:29092 --list | grep -Fx "$topic"
done

echo "[2/6] Kafka outage retains an outbox row"
EVENT_ID="$(cat /proc/sys/kernel/random/uuid)"
docker compose stop kafka
mysql_sql "INSERT INTO transaction_outbox(event_id,aggregate_type,aggregate_id,event_type,topic,payload_json,headers_json,status) VALUES('$EVENT_ID','RuntimeProbe','$EVENT_ID','payment.success','payment.success',JSON_OBJECT('probe',true),JSON_OBJECT('schemaVersion',1),'NEW');"
sleep 3
test "$(mysql_sql "SELECT COUNT(*) FROM transaction_outbox WHERE event_id='$EVENT_ID' AND status IN ('NEW','FAILED');")" = "1"

echo "[3/6] Kafka restart republishes the retained row"
docker compose start kafka
until docker compose exec -T kafka kafka-topics --bootstrap-server kafka:29092 --list >/dev/null 2>&1; do sleep 2; done
for _ in $(seq 1 30); do
  [ "$(mysql_sql "SELECT status FROM transaction_outbox WHERE event_id='$EVENT_ID';")" = "PUBLISHED" ] && break
  sleep 2
done
test "$(mysql_sql "SELECT status FROM transaction_outbox WHERE event_id='$EVENT_ID';")" = "PUBLISHED"

echo "[4/6] Idempotency uniqueness"
mysql_sql "INSERT INTO processed_event(event_id,consumer_name,event_type) VALUES('$EVENT_ID','runtime-probe','payment.success');"
if mysql_sql "INSERT INTO processed_event(event_id,consumer_name,event_type) VALUES('$EVENT_ID','runtime-probe','payment.success');" 2>/dev/null; then exit 1; fi

echo "[5/6] Runtime metrics"
for metric in outbox_pending kafka_publish_total consumer_lag; do
  curl -fsS "http://localhost:8080/actuator/metrics/$metric" >/dev/null
done

echo "[6/6] Event regression tests"
(cd backend && ./mvnw -Dtest='Outbox*,EventConsumersTest' test)
echo "EVENT-DRIVEN VERIFICATION PASSED"
