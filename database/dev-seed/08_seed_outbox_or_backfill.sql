-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

-- Canonical DEV analytics backfill. Business-key-derived event IDs remain
-- stable even when auto-increment IDs change after fixture cleanup/recreation.
-- Source timestamps are copied verbatim; no execution-time value is generated.

DROP TEMPORARY TABLE IF EXISTS dev_analytics_event_plan;
CREATE TEMPORARY TABLE dev_analytics_event_plan (
  event_id VARCHAR(36) NOT NULL PRIMARY KEY,
  aggregate_type VARCHAR(80) NOT NULL,
  aggregate_key VARCHAR(100) NOT NULL,
  canonical_event_type VARCHAR(100) NOT NULL,
  compatibility_event_type VARCHAR(40) NOT NULL,
  topic VARCHAR(120) NOT NULL,
  resource_id BIGINT NULL,
  user_id BIGINT NULL,
  amount DECIMAL(15,2) NULL,
  occurred_at DATETIME(6) NOT NULL,
  payload_json JSON NOT NULL
);

-- Orders. The warehouse consumer does not currently materialize analytics.order,
-- but the canonical event is retained for status and total-order BI validation.
INSERT INTO dev_analytics_event_plan
SELECT
  CONCAT('dev-bf-order-', SUBSTRING(o.order_code, 11)),
  'Order',
  o.order_code,
  'order.created',
  'BOOKING_CREATED',
  'analytics.order',
  o.id,
  c.user_id,
  o.total_amount,
  o.created_at,
  JSON_OBJECT(
    'sourceKey', o.order_code,
    'orderId', o.id,
    'orderCode', o.order_code,
    'orderStatus', o.status,
    'customerId', o.customer_id,
    'customerSegmentCode', CONCAT('DEV-', c.gender),
    'customerSegmentName', CONCAT('DEV ', c.gender),
    'parkId', p.code,
    'parkName', p.name,
    'ticketTypeId', tt.id,
    'ticketTypeCode', tt.name,
    'ticketTypeName', tt.name,
    'grossAmount', o.subtotal,
    'discountAmount', o.discount_amount,
    'amount', o.total_amount,
    'currency', 'VND',
    'occurredAt', DATE_FORMAT(o.created_at, '%Y-%m-%dT%H:%i:%s.%f')
  )
FROM orders o
JOIN customers c ON c.id = o.customer_id
JOIN order_items oi ON oi.order_id = o.id AND oi.item_type = 'TICKET_TYPE'
JOIN ticket_types tt ON tt.id = oi.reference_id
JOIN parks p ON p.id = tt.park_id
WHERE o.order_code LIKE 'DEV-ORDER-D%';

-- Every payment is represented. Successful payments use the warehouse topic;
-- failed and pending statuses stay on analytics.order because the warehouse fact
-- is explicitly defined at successful-payment grain.
INSERT INTO dev_analytics_event_plan
SELECT
  CONCAT('dev-bf-payment-', SUBSTRING(pay.payment_code, 9)),
  'Payment',
  pay.payment_code,
  CASE pay.status
    WHEN 'SUCCESS' THEN 'payment.success'
    WHEN 'FAILED' THEN 'payment.failed'
    ELSE 'payment.pending'
  END,
  CASE pay.status WHEN 'SUCCESS' THEN 'PAYMENT_COMPLETED' ELSE 'PAYMENT_FAILED' END,
  CASE pay.status WHEN 'SUCCESS' THEN 'payment.success' ELSE 'analytics.order' END,
  pay.id,
  c.user_id,
  pay.amount,
  COALESCE(pay.payment_time, ir.released_at, pay.expires_at, o.created_at),
  JSON_OBJECT(
    'sourceKey', pay.payment_code,
    'paymentId', pay.id,
    'paymentCode', pay.payment_code,
    'paymentStatus', pay.status,
    'orderId', o.id,
    'orderCode', o.order_code,
    'orderStatus', o.status,
    'customerId', o.customer_id,
    'customerSegmentCode', CONCAT('DEV-', c.gender),
    'customerSegmentName', CONCAT('DEV ', c.gender),
    'paymentMethodCode', pm.code,
    'paymentMethodName', pm.name,
    'paymentProvider', pm.provider,
    'parkId', p.code,
    'parkName', p.name,
    'ticketTypeId', tt.id,
    'ticketTypeCode', tt.name,
    'ticketTypeName', tt.name,
    'amount', pay.amount,
    'currency', pay.currency,
    'occurredAt', DATE_FORMAT(COALESCE(pay.payment_time, ir.released_at, pay.expires_at, o.created_at), '%Y-%m-%dT%H:%i:%s.%f')
  )
FROM payments pay
JOIN orders o ON o.id = pay.order_id
JOIN customers c ON c.id = o.customer_id
JOIN payment_methods pm ON pm.id = pay.payment_method_id
JOIN order_items oi ON oi.order_id = o.id AND oi.item_type = 'TICKET_TYPE'
JOIN ticket_types tt ON tt.id = oi.reference_id
JOIN parks p ON p.id = tt.park_id
LEFT JOIN ticket_inventory_reservations ir ON ir.order_id = o.id AND ir.ticket_type_id = tt.id
WHERE pay.payment_code LIKE 'DEV-PAY-D%';

-- One issued event per ticket. A known check-in zone is retained when available;
-- tickets without usage correctly keep zone dimensions absent/UNKNOWN downstream.
INSERT INTO dev_analytics_event_plan
SELECT
  CONCAT('dev-bf-ticket-', SUBSTRING(t.ticket_code, 11)),
  'Ticket',
  t.ticket_code,
  'ticket.issued',
  'TICKET_PURCHASED',
  'ticket.issued',
  t.id,
  c.user_id,
  oi.unit_price,
  t.created_at,
  JSON_OBJECT(
    'sourceKey', t.ticket_code,
    'ticketId', t.id,
    'ticketCode', t.ticket_code,
    'ticketStatus', t.status,
    'ticketTypeId', tt.id,
    'ticketTypeCode', tt.name,
    'ticketTypeName', tt.name,
    'orderId', o.id,
    'orderCode', o.order_code,
    'orderStatus', o.status,
    'customerId', t.customer_id,
    'customerSegmentCode', CONCAT('DEV-', c.gender),
    'customerSegmentName', CONCAT('DEV ', c.gender),
    'parkId', p.code,
    'parkName', p.name,
    'zoneId', z.code,
    'zoneName', z.name,
    'quantity', 1,
    'unitPrice', oi.unit_price,
    'currency', 'VND',
    'occurredAt', DATE_FORMAT(t.created_at, '%Y-%m-%dT%H:%i:%s.%f')
  )
FROM tickets t
JOIN customers c ON c.id = t.customer_id
JOIN ticket_types tt ON tt.id = t.ticket_type_id
JOIN parks p ON p.id = tt.park_id
JOIN order_items oi ON oi.id = t.order_item_id
JOIN orders o ON o.id = oi.order_id
LEFT JOIN check_ins ci ON ci.ticket_id = t.id
LEFT JOIN zones z ON z.id = ci.zone_id
WHERE t.ticket_code LIKE 'DEV-ORDER-D%';

-- Ticket usage/check-in events preserve scanner zone and exact check time.
INSERT INTO dev_analytics_event_plan
SELECT
  CONCAT('dev-bf-usage-', SUBSTRING(t.ticket_code, 11)),
  'CheckIn',
  t.ticket_code,
  'ticket.used',
  'CHECK_IN',
  'ticket.used',
  ci.id,
  c.user_id,
  NULL,
  ci.check_time,
  JSON_OBJECT(
    'sourceKey', t.ticket_code,
    'checkInId', ci.id,
    'ticketId', t.id,
    'ticketCode', t.ticket_code,
    'ticketStatus', t.status,
    'ticketTypeId', tt.id,
    'ticketTypeCode', tt.name,
    'ticketTypeName', tt.name,
    'customerId', t.customer_id,
    'customerSegmentCode', CONCAT('DEV-', c.gender),
    'customerSegmentName', CONCAT('DEV ', c.gender),
    'parkId', p.code,
    'parkName', p.name,
    'zoneId', z.code,
    'zoneName', z.name,
    'scannerId', ci.scanner_id,
    'occurredAt', DATE_FORMAT(ci.check_time, '%Y-%m-%dT%H:%i:%s.%f')
  )
FROM check_ins ci
JOIN tickets t ON t.id = ci.ticket_id
JOIN customers c ON c.id = t.customer_id
JOIN ticket_types tt ON tt.id = t.ticket_type_id
JOIN parks p ON p.id = tt.park_id
LEFT JOIN zones z ON z.id = ci.zone_id
WHERE t.ticket_code LIKE 'DEV-ORDER-D%';

-- analytics_events has no INCIDENT_CREATED enum value. RIDE_USED is only the
-- compatibility value; canonical_event_type and payload remain authoritative.
INSERT INTO dev_analytics_event_plan
SELECT
  CONCAT('dev-bf-incident-', LPAD(REGEXP_SUBSTR(i.description, '[0-9]+'), 3, '0')),
  'Incident',
  CONCAT('DEV-INC-', LPAD(REGEXP_SUBSTR(i.description, '[0-9]+'), 3, '0')),
  'incident.created',
  'RIDE_USED',
  'incident.created',
  i.id,
  u.id,
  NULL,
  i.created_at,
  JSON_OBJECT(
    'sourceKey', CONCAT('DEV-INC-', LPAD(REGEXP_SUBSTR(i.description, '[0-9]+'), 3, '0')),
    'incidentId', i.id,
    'incidentCode', CONCAT('DEV-INC-', LPAD(REGEXP_SUBSTR(i.description, '[0-9]+'), 3, '0')),
    'incidentType', 'SAFETY',
    'severity', i.severity,
    'status', i.status,
    'description', i.description,
    'reporterId', i.reporter_id,
    'parkId', p.code,
    'parkName', p.name,
    'zoneId', z.code,
    'zoneName', z.name,
    'occurredAt', DATE_FORMAT(i.created_at, '%Y-%m-%dT%H:%i:%s.%f')
  )
FROM incidents i
JOIN zones z ON z.id = i.zone_id
JOIN parks p ON p.id = z.park_id
JOIN employees e ON e.id = i.reporter_id
JOIN users u ON u.id = e.user_id
WHERE i.description LIKE 'Sự cố demo số %';

-- analytics_events has no MAINTENANCE_CREATED enum value; see note above.
INSERT INTO dev_analytics_event_plan
SELECT
  CONCAT('dev-bf-maintenance-', LPAD(REGEXP_SUBSTR(m.reason, '[0-9]+'), 3, '0')),
  'Maintenance',
  CONCAT('DEV-MNT-', LPAD(REGEXP_SUBSTR(m.reason, '[0-9]+'), 3, '0')),
  'maintenance.created',
  'RIDE_USED',
  'maintenance.created',
  m.id,
  u.id,
  m.cost,
  COALESCE(m.created_at, m.start_time),
  JSON_OBJECT(
    'sourceKey', CONCAT('DEV-MNT-', LPAD(REGEXP_SUBSTR(m.reason, '[0-9]+'), 3, '0')),
    'maintenanceId', m.id,
    'maintenanceCode', CONCAT('DEV-MNT-', LPAD(REGEXP_SUBSTR(m.reason, '[0-9]+'), 3, '0')),
    'maintenanceType', 'RIDE_MAINTENANCE',
    'priority', 'NORMAL',
    'status', m.status,
    'reason', m.reason,
    'estimatedCost', m.cost,
    'attractionId', r.code,
    'attractionName', r.name,
    'attractionType', COALESCE(rc.name, 'RIDE'),
    'rideId', r.code,
    'rideName', r.name,
    'parkId', p.code,
    'parkName', p.name,
    'zoneId', z.code,
    'zoneName', z.name,
    'occurredAt', DATE_FORMAT(COALESCE(m.created_at, m.start_time), '%Y-%m-%dT%H:%i:%s.%f')
  )
FROM ride_maintenances m
JOIN rides r ON r.id = m.ride_id
LEFT JOIN ride_categories rc ON rc.id = r.ride_category_id
JOIN zones z ON z.id = r.zone_id
JOIN parks p ON p.id = z.park_id
LEFT JOIN employees e ON e.id = m.technician_id
LEFT JOIN users u ON u.id = e.user_id
WHERE m.reason LIKE 'Bảo dưỡng demo chu kỳ #%';

-- Compatibility mirror. metadata.sourceEventType is authoritative for event
-- types absent from the legacy analytics_events enum.
INSERT INTO analytics_events (
  amount, retry_count, synced, created_at, resource_id, synced_at, user_id,
  event_id, resource_type, error_message, metadata, event_type
)
SELECT
  plan.amount,
  0,
  b'1',
  plan.occurred_at,
  plan.resource_id,
  plan.occurred_at,
  plan.user_id,
  REPLACE(plan.event_id, 'dev-bf-', 'dev-ae-'),
  plan.aggregate_type,
  NULL,
  CAST(JSON_OBJECT(
    'sourceKey', plan.aggregate_key,
    'sourceEventType', plan.canonical_event_type,
    'topic', plan.topic,
    'payload', plan.payload_json
  ) AS CHAR),
  plan.compatibility_event_type
FROM dev_analytics_event_plan plan
WHERE NOT EXISTS (
  SELECT 1 FROM analytics_events existing
  WHERE existing.event_id = REPLACE(plan.event_id, 'dev-bf-', 'dev-ae-')
);

-- Canonical transport. Existing outbox events are immutable and never replaced;
-- the source-derived event_id makes this insertion idempotent.
INSERT INTO transaction_outbox (
  event_id, aggregate_type, aggregate_id, event_type, topic, payload_json,
  headers_json, status, retry_count, next_attempt_at, published_at, last_error,
  created_at, updated_at, version
)
SELECT
  plan.event_id,
  plan.aggregate_type,
  plan.aggregate_key,
  plan.canonical_event_type,
  plan.topic,
  plan.payload_json,
  JSON_OBJECT('schemaVersion', 1, 'backfill', TRUE, 'deterministic', TRUE),
  'NEW',
  0,
  NULL,
  NULL,
  NULL,
  plan.occurred_at,
  plan.occurred_at,
  0
FROM dev_analytics_event_plan plan
WHERE NOT EXISTS (
  SELECT 1 FROM transaction_outbox existing WHERE existing.event_id = plan.event_id
);

SELECT
  COUNT(*) AS planned_events,
  COUNT(DISTINCT event_id) AS distinct_planned_event_ids,
  MIN(occurred_at) AS first_planned_event_at,
  MAX(occurred_at) AS last_planned_event_at
FROM dev_analytics_event_plan;

SELECT canonical_event_type AS event_type, COUNT(*) AS planned_count
FROM dev_analytics_event_plan
GROUP BY canonical_event_type
ORDER BY canonical_event_type;

DROP TEMPORARY TABLE IF EXISTS dev_analytics_event_plan;
