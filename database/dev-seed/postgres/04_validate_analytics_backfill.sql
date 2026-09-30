-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

SET search_path TO analytics;

SELECT 'warehouse_dev_fact_counts' AS section_name;

SELECT 'fact_orders' fact_name, COUNT(*) fact_count FROM fact_orders WHERE event_id LIKE 'dev-bf-%'
UNION ALL SELECT 'fact_payments', COUNT(*) FROM fact_payments WHERE event_id LIKE 'dev-bf-%'
UNION ALL SELECT 'fact_ticket_sales', COUNT(*) FROM fact_ticket_sales WHERE event_id LIKE 'dev-bf-%'
UNION ALL SELECT 'fact_ticket_usage', COUNT(*) FROM fact_ticket_usage WHERE event_id LIKE 'dev-bf-%'
UNION ALL SELECT 'fact_incidents', COUNT(*) FROM fact_incidents WHERE event_id LIKE 'dev-bf-%'
UNION ALL SELECT 'fact_maintenance', COUNT(*) FROM fact_maintenance WHERE event_id LIKE 'dev-bf-%'
ORDER BY fact_name;

SELECT topic, COUNT(*) event_count, MIN(occurred_at) first_event_at, MAX(occurred_at) last_event_at
FROM processed_analytics_event
WHERE event_id LIKE 'dev-bf-%'
GROUP BY topic
ORDER BY topic;

SELECT COUNT(*) duplicate_fact_event_groups
FROM (
  SELECT event_id FROM (
    SELECT event_id FROM fact_payments WHERE event_id LIKE 'dev-bf-%'
    UNION ALL SELECT event_id FROM fact_ticket_sales WHERE event_id LIKE 'dev-bf-%'
    UNION ALL SELECT event_id FROM fact_ticket_usage WHERE event_id LIKE 'dev-bf-%'
    UNION ALL SELECT event_id FROM fact_incidents WHERE event_id LIKE 'dev-bf-%'
    UNION ALL SELECT event_id FROM fact_maintenance WHERE event_id LIKE 'dev-bf-%'
  ) facts
  GROUP BY event_id HAVING COUNT(*) > 1
) duplicates;

SELECT MIN(occurred_at) first_fact_at, MAX(occurred_at) last_fact_at,
       COUNT(DISTINCT occurred_at::date) distinct_fact_days
FROM (
  SELECT occurred_at FROM fact_payments WHERE event_id LIKE 'dev-bf-%'
  UNION ALL SELECT occurred_at FROM fact_ticket_sales WHERE event_id LIKE 'dev-bf-%'
  UNION ALL SELECT occurred_at FROM fact_ticket_usage WHERE event_id LIKE 'dev-bf-%'
  UNION ALL SELECT occurred_at FROM fact_incidents WHERE event_id LIKE 'dev-bf-%'
  UNION ALL SELECT occurred_at FROM fact_maintenance WHERE event_id LIKE 'dev-bf-%'
) facts;

SELECT 'warehouse_daily_revenue_and_orders' AS section_name;

SELECT d.calendar_date, COUNT(*) paid_order_count, SUM(fp.amount) successful_revenue
FROM fact_payments fp
JOIN dim_date d USING (date_key)
WHERE fp.event_id LIKE 'dev-bf-payment-%'
GROUP BY d.calendar_date
ORDER BY d.calendar_date;

SELECT CASE WHEN d.is_weekend THEN 'WEEKEND' ELSE 'WEEKDAY' END day_type,
       COUNT(DISTINCT d.calendar_date) distinct_days,
       ROUND(AVG(daily.paid_orders), 2) average_paid_orders
FROM (
  SELECT date_key, COUNT(*) paid_orders
  FROM fact_orders
  WHERE event_id LIKE 'dev-bf-payment-%'
  GROUP BY date_key
) daily
JOIN dim_date d USING (date_key)
GROUP BY d.is_weekend
ORDER BY d.is_weekend;

SELECT 'warehouse_ticket_usage' AS section_name;

SELECT
  (SELECT COALESCE(SUM(quantity), 0) FROM fact_ticket_sales WHERE event_id LIKE 'dev-bf-ticket-%') tickets_issued,
  (SELECT COALESCE(SUM(usage_count), 0) FROM fact_ticket_usage WHERE event_id LIKE 'dev-bf-usage-%') ticket_usages,
  (SELECT COUNT(DISTINCT zone_key) FROM fact_ticket_usage WHERE event_id LIKE 'dev-bf-usage-%') usage_zones,
  (SELECT COUNT(DISTINCT ticket_type_key) FROM fact_ticket_sales WHERE event_id LIKE 'dev-bf-ticket-%') ticket_types,
  (SELECT COUNT(DISTINCT park_key) FROM fact_ticket_sales WHERE event_id LIKE 'dev-bf-ticket-%') parks;

SELECT 'warehouse_aggregate_queryability' AS section_name;

SELECT
  (SELECT COUNT(*) FROM daily_revenue) daily_revenue_rows,
  (SELECT COUNT(*) FROM daily_visitors) daily_visitor_rows,
  (SELECT COUNT(*) FROM park_revenue) park_revenue_rows,
  (SELECT COUNT(*) FROM park_visitors) park_visitor_rows,
  (SELECT COUNT(*) FROM ticket_sales_summary) ticket_summary_rows,
  (SELECT COUNT(*) FROM fact_daily_metrics) daily_metric_rows;
