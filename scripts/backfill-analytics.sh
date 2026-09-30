#!/usr/bin/env bash

set -Eeuo pipefail

cd "$(dirname "$0")/.."

execute=false
type=all
from_date=1970-01-01
to_date=2999-12-31

while [[ $# -gt 0 ]]; do
  case "$1" in
    --type) type="${2:?}"; shift 2 ;;
    --from) from_date="${2:?}"; shift 2 ;;
    --to) to_date="${2:?}"; shift 2 ;;
    --execute) execute=true; shift ;;
    --dry-run) execute=false; shift ;;
    *) echo "Unknown argument: $1" >&2; exit 2 ;;
  esac
done

if [[ $type != all || $from_date != 1970-01-01 || $to_date != 2999-12-31 ]]; then
  echo "Partial/date-filtered execution is intentionally unsupported by the deterministic full-source backfill." >&2
  echo "Run with --type all and without --from/--to so completeness can be validated." >&2
  exit 2
fi

if [[ $execute == true ]]; then
  echo "Delegating to the canonical DEV analytics backfill runner."
  exec ./scripts/dev/run-analytics-backfill.sh
fi

echo "DRY_RUN=true"
docker compose exec -T mysql sh -lc \
  'exec mysql -N -s -u root -p"$MYSQL_ROOT_PASSWORD" smartpark_db -e "
    SELECT \"orders\", COUNT(*), (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE \"dev-ae-order-%\") FROM orders WHERE order_code LIKE \"DEV-ORDER-D%\";
    SELECT \"payments\", COUNT(*), (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE \"dev-ae-payment-%\") FROM payments WHERE payment_code LIKE \"DEV-PAY-D%\";
    SELECT \"tickets\", COUNT(*), (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE \"dev-ae-ticket-%\") FROM tickets WHERE ticket_code LIKE \"DEV-ORDER-D%\";
    SELECT \"check_ins\", COUNT(*), (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE \"dev-ae-usage-%\") FROM check_ins ci JOIN tickets t ON t.id=ci.ticket_id WHERE t.ticket_code LIKE \"DEV-ORDER-D%\";
    SELECT \"incidents\", COUNT(*), (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE \"dev-ae-incident-%\") FROM incidents WHERE description LIKE \"Sự cố demo số %\";
    SELECT \"ride_maintenances\", COUNT(*), (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE \"dev-ae-maintenance-%\") FROM ride_maintenances WHERE reason LIKE \"Bảo dưỡng demo chu kỳ #%\";
  "'
echo "Columns: source_type source_rows existing_analytics_events"
echo "Run with --execute to invoke the idempotent DEV backfill and validation pipeline."
