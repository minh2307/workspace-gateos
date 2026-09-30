-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

SELECT 'analytics_backfill_counts' AS section_name;

SELECT source_event_type, source_rows, analytics_event_rows, outbox_rows,
       source_rows - analytics_event_rows AS analytics_gap,
       source_rows - outbox_rows AS outbox_gap
FROM (
  SELECT 'order.created' source_event_type,
         (SELECT COUNT(*) FROM orders WHERE order_code LIKE 'DEV-ORDER-D%') source_rows,
         (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE 'dev-ae-order-%') analytics_event_rows,
         (SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-order-%') outbox_rows
  UNION ALL
  SELECT 'payment.created',
         (SELECT COUNT(*) FROM payments WHERE payment_code LIKE 'DEV-PAY-D%'),
         (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE 'dev-ae-payment-%'),
         (SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-payment-%')
  UNION ALL
  SELECT 'ticket.issued',
         (SELECT COUNT(*) FROM tickets WHERE ticket_code LIKE 'DEV-ORDER-D%'),
         (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE 'dev-ae-ticket-%'),
         (SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-ticket-%')
  UNION ALL
  SELECT 'ticket.used',
         (SELECT COUNT(*) FROM check_ins ci JOIN tickets t ON t.id = ci.ticket_id WHERE t.ticket_code LIKE 'DEV-ORDER-D%'),
         (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE 'dev-ae-usage-%'),
         (SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-usage-%')
  UNION ALL
  SELECT 'incident.created',
         (SELECT COUNT(*) FROM incidents WHERE description LIKE 'Sự cố demo số %'),
         (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE 'dev-ae-incident-%'),
         (SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-incident-%')
  UNION ALL
  SELECT 'maintenance.created',
         (SELECT COUNT(*) FROM ride_maintenances WHERE reason LIKE 'Bảo dưỡng demo chu kỳ #%'),
         (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE 'dev-ae-maintenance-%'),
         (SELECT COUNT(*) FROM transaction_outbox WHERE event_id LIKE 'dev-bf-maintenance-%')
) coverage
ORDER BY source_event_type;

SELECT 'analytics_event_types' AS section_name;

SELECT
  JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.sourceEventType')) AS source_event_type,
  COUNT(*) AS event_count,
  MIN(created_at) AS first_event_at,
  MAX(created_at) AS last_event_at
FROM analytics_events
WHERE event_id LIKE 'dev-ae-%'
GROUP BY source_event_type
ORDER BY source_event_type;

SELECT
  COUNT(*) AS total_analytics_events,
  COUNT(DISTINCT event_id) AS distinct_event_ids,
  COUNT(DISTINCT DATE(created_at)) AS distinct_event_days,
  MIN(created_at) AS first_event_at,
  MAX(created_at) AS last_event_at
FROM analytics_events
WHERE event_id LIKE 'dev-ae-%';

SELECT 'duplicate_source_keys' AS section_name;

SELECT COUNT(*) AS duplicate_source_key_groups
FROM (
  SELECT
    JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.sourceEventType')) AS source_event_type,
    JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.sourceKey')) AS source_key
  FROM analytics_events
  WHERE event_id LIKE 'dev-ae-%'
  GROUP BY source_event_type, source_key
  HAVING COUNT(*) > 1
) duplicates;

SELECT COUNT(*) AS duplicate_outbox_source_key_groups
FROM (
  SELECT aggregate_type, aggregate_id, event_type
  FROM transaction_outbox
  WHERE event_id LIKE 'dev-bf-%'
  GROUP BY aggregate_type, aggregate_id, event_type
  HAVING COUNT(*) > 1
) duplicates;

SELECT 'outbox_delivery' AS section_name;

SELECT topic, event_type, status, COUNT(*) AS event_count,
       MIN(created_at) AS first_event_at, MAX(created_at) AS last_event_at
FROM transaction_outbox
WHERE event_id LIKE 'dev-bf-%'
GROUP BY topic, event_type, status
ORDER BY topic, event_type, status;

SELECT 'daily_orders_and_revenue' AS section_name;

SELECT
  DATE(created_at) AS event_date,
  SUM(JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.sourceEventType')) = 'order.created') AS order_count,
  SUM(CASE
        WHEN JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.sourceEventType')) = 'payment.success'
        THEN amount ELSE 0
      END) AS successful_revenue
FROM analytics_events
WHERE event_id LIKE 'dev-ae-%'
GROUP BY DATE(created_at)
ORDER BY event_date;

SELECT 'weekday_weekend_pattern' AS section_name;

SELECT day_type, COUNT(*) AS distinct_days,
       ROUND(AVG(order_count), 2) AS average_orders_per_day,
       MIN(order_count) AS minimum_orders_per_day,
       MAX(order_count) AS maximum_orders_per_day
FROM (
  SELECT DATE(created_at) event_date,
         CASE
           WHEN DATE_FORMAT(DATE(created_at), '%m%d') IN ('0101', '0430', '0501', '0902') THEN 'HOLIDAY'
           WHEN DAYOFWEEK(DATE(created_at)) IN (1, 7) THEN 'WEEKEND'
           ELSE 'WEEKDAY'
         END day_type,
         COUNT(*) order_count
  FROM analytics_events
  WHERE event_id LIKE 'dev-ae-order-%'
  GROUP BY DATE(created_at), day_type
) daily
GROUP BY day_type
ORDER BY FIELD(day_type, 'WEEKDAY', 'WEEKEND', 'HOLIDAY');

SELECT 'payment_distribution' AS section_name;

SELECT
  JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.payload.paymentStatus')) AS payment_status,
  COUNT(*) AS payment_count,
  SUM(amount) AS payment_amount
FROM analytics_events
WHERE event_id LIKE 'dev-ae-payment-%'
GROUP BY payment_status
ORDER BY payment_status;

SELECT 'ticket_and_checkin_metrics' AS section_name;

SELECT
  (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE 'dev-ae-ticket-%') AS tickets_issued,
  (SELECT COUNT(*) FROM analytics_events WHERE event_id LIKE 'dev-ae-usage-%') AS ticket_usages,
  (SELECT COUNT(DISTINCT JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.payload.zoneId')))
     FROM analytics_events WHERE event_id LIKE 'dev-ae-usage-%') AS usage_zones,
  (SELECT COUNT(DISTINCT JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.payload.ticketTypeCode')))
     FROM analytics_events WHERE event_id LIKE 'dev-ae-ticket-%') AS ticket_types,
  (SELECT COUNT(DISTINCT JSON_UNQUOTE(JSON_EXTRACT(metadata, '$.payload.parkId')))
     FROM analytics_events WHERE event_id LIKE 'dev-ae-ticket-%') AS parks;

SELECT 'dimension_completeness' AS section_name;

SELECT resource_type, COUNT(*) AS event_count,
       SUM(JSON_EXTRACT(metadata, '$.payload.parkId') IS NULL) AS missing_park,
       SUM(JSON_EXTRACT(metadata, '$.payload.zoneId') IS NULL) AS missing_zone,
       SUM(JSON_EXTRACT(metadata, '$.payload.ticketTypeCode') IS NULL) AS missing_ticket_type,
       SUM(JSON_EXTRACT(metadata, '$.payload.customerId') IS NULL) AS missing_customer
FROM analytics_events
WHERE event_id LIKE 'dev-ae-%'
GROUP BY resource_type
ORDER BY resource_type;
