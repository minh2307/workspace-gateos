-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

SELECT 'mysql_seed_counts' AS section_name;

SELECT 'roles' AS table_name, COUNT(*) AS row_count FROM roles WHERE code LIKE 'DEV_%'
UNION ALL SELECT 'departments', COUNT(*) FROM departments WHERE code LIKE 'DEV-%'
UNION ALL SELECT 'ride_categories', COUNT(*) FROM ride_categories WHERE name LIKE 'DEV-%'
UNION ALL SELECT 'payment_methods', COUNT(*) FROM payment_methods WHERE code IN ('PAYOS', 'PAYOS_QR')
UNION ALL SELECT 'users', COUNT(*) FROM users WHERE email LIKE 'dev.%@smartpark.local'
UNION ALL SELECT 'user_roles', COUNT(*) FROM user_roles ur JOIN users u ON u.id = ur.user_id WHERE u.email LIKE 'dev.%@smartpark.local'
UNION ALL SELECT 'customers', COUNT(*) FROM customers WHERE phone LIKE '+8409110002%'
UNION ALL SELECT 'employees', COUNT(*) FROM employees WHERE phone LIKE '+84090000010%'
UNION ALL SELECT 'employee_departments', COUNT(*) FROM employee_departments ed JOIN employees e ON e.id = ed.employee_id WHERE e.phone LIKE '+84090000010%'
UNION ALL SELECT 'employee_park_assignments', COUNT(*) FROM employee_park_assignments ep JOIN employees e ON e.id = ep.employee_id WHERE e.phone LIKE '+84090000010%'
UNION ALL SELECT 'parks', COUNT(*) FROM parks WHERE code LIKE 'DEV-PARK-%'
UNION ALL SELECT 'zones', COUNT(*) FROM zones WHERE code LIKE 'DEV-ZONE-%'
UNION ALL SELECT 'rides', COUNT(*) FROM rides WHERE code LIKE 'DEV-RIDE-%'
UNION ALL SELECT 'ticket_types', COUNT(*) FROM ticket_types WHERE name LIKE 'DEV-TICKET-%'
UNION ALL SELECT 'promotions', COUNT(*) FROM promotions WHERE name LIKE 'DEV-%'
UNION ALL SELECT 'coupons', COUNT(*) FROM coupons WHERE code LIKE 'DEV-%'
UNION ALL SELECT 'ticket_pricings', COUNT(*) FROM ticket_pricings WHERE override_reason = 'Weekend uplift for dev demo'
UNION ALL SELECT 'carts', COUNT(*) FROM carts c JOIN users u ON u.id = c.user_id WHERE u.email LIKE 'dev.customer%@smartpark.local'
UNION ALL SELECT 'cart_items', COUNT(*) FROM cart_items ci JOIN carts c ON c.id = ci.cart_id JOIN users u ON u.id = c.user_id WHERE u.email LIKE 'dev.customer%@smartpark.local'
UNION ALL SELECT 'bookings', COUNT(*) FROM bookings WHERE booking_code LIKE 'DEV-BOOK-%'
UNION ALL SELECT 'orders', COUNT(*) FROM orders WHERE order_code LIKE 'DEV-ORDER-%'
UNION ALL SELECT 'order_items', COUNT(*) FROM order_items oi JOIN orders o ON o.id = oi.order_id WHERE o.order_code LIKE 'DEV-ORDER-%'
UNION ALL SELECT 'payments', COUNT(*) FROM payments WHERE payment_code LIKE 'DEV-PAY-%'
UNION ALL SELECT 'ticket_inventory_reservations', COUNT(*) FROM ticket_inventory_reservations WHERE reservation_code LIKE 'DEV-INV-%'
UNION ALL SELECT 'tickets', COUNT(*) FROM tickets WHERE ticket_code LIKE 'DEV-ORDER-%'
UNION ALL SELECT 'check_ins', COUNT(*) FROM check_ins WHERE scanner_id LIKE 'DEV-SCANNER-%'
UNION ALL SELECT 'incidents', COUNT(*) FROM incidents WHERE description LIKE 'Sự cố demo số %'
UNION ALL SELECT 'ride_maintenances', COUNT(*) FROM ride_maintenances WHERE reason LIKE 'Bảo dưỡng demo chu kỳ #%'
UNION ALL SELECT 'knowledge_categories', COUNT(*) FROM knowledge_categories WHERE code LIKE 'DEV-KCAT-%'
UNION ALL SELECT 'knowledge_articles', COUNT(*) FROM knowledge_articles WHERE slug LIKE 'dev-%'
UNION ALL SELECT 'faq', COUNT(*) FROM faq f JOIN knowledge_categories kc ON kc.id = f.category_id WHERE kc.code LIKE 'DEV-KCAT-%';

SELECT 'duplicate_business_keys' AS section_name;

SELECT 'bookings.booking_code' AS business_key, COUNT(*) AS duplicate_groups
FROM (SELECT booking_code FROM bookings WHERE booking_code LIKE 'DEV-BOOK-%' GROUP BY booking_code HAVING COUNT(*) > 1) duplicates
UNION ALL
SELECT 'orders.order_code', COUNT(*)
FROM (SELECT order_code FROM orders WHERE order_code LIKE 'DEV-ORDER-%' GROUP BY order_code HAVING COUNT(*) > 1) duplicates
UNION ALL
SELECT 'payments.payment_code', COUNT(*)
FROM (SELECT payment_code FROM payments WHERE payment_code LIKE 'DEV-PAY-%' GROUP BY payment_code HAVING COUNT(*) > 1) duplicates
UNION ALL
SELECT 'ticket_inventory_reservations.reservation_code', COUNT(*)
FROM (SELECT reservation_code FROM ticket_inventory_reservations WHERE reservation_code LIKE 'DEV-INV-%' GROUP BY reservation_code HAVING COUNT(*) > 1) duplicates
UNION ALL
SELECT 'tickets.ticket_code', COUNT(*)
FROM (SELECT ticket_code FROM tickets WHERE ticket_code LIKE 'DEV-ORDER-%' GROUP BY ticket_code HAVING COUNT(*) > 1) duplicates
UNION ALL
SELECT 'check_ins.ticket_id', COUNT(*)
FROM (
  SELECT ci.ticket_id FROM check_ins ci JOIN tickets t ON t.id = ci.ticket_id
  WHERE t.ticket_code LIKE 'DEV-ORDER-%' GROUP BY ci.ticket_id HAVING COUNT(*) > 1
) duplicates
UNION ALL
SELECT 'incidents.description', COUNT(*)
FROM (SELECT description FROM incidents WHERE description LIKE 'Sự cố demo số %' GROUP BY description HAVING COUNT(*) > 1) duplicates
UNION ALL
SELECT 'ride_maintenances.reason', COUNT(*)
FROM (SELECT reason FROM ride_maintenances WHERE reason LIKE 'Bảo dưỡng demo chu kỳ #%' GROUP BY reason HAVING COUNT(*) > 1) duplicates;

SELECT
  MIN(created_at) AS first_order_at,
  MAX(created_at) AS last_order_at,
  DATEDIFF(DATE(MAX(created_at)), DATE(MIN(created_at))) + 1 AS calendar_days_covered,
  COUNT(DISTINCT DATE(created_at)) AS distinct_order_days,
  COUNT(*) AS total_dev_orders,
  SUM(total_amount) AS total_dev_revenue
FROM orders
WHERE order_code LIKE 'DEV-ORDER-%';

SELECT
  day_type,
  COUNT(*) AS distinct_days,
  ROUND(AVG(orders_per_day), 2) AS average_orders_per_day,
  MIN(orders_per_day) AS minimum_orders_per_day,
  MAX(orders_per_day) AS maximum_orders_per_day
FROM (
  SELECT
    DATE(created_at) AS order_date,
    CASE
      WHEN DATE_FORMAT(DATE(created_at), '%m%d') IN ('0101', '0430', '0501', '0902') THEN 'HOLIDAY'
      WHEN DAYOFWEEK(DATE(created_at)) IN (1, 7) THEN 'WEEKEND'
      ELSE 'WEEKDAY'
    END AS day_type,
    COUNT(*) AS orders_per_day
  FROM orders
  WHERE order_code LIKE 'DEV-ORDER-%'
  GROUP BY DATE(created_at), day_type
) daily_distribution
GROUP BY day_type
ORDER BY FIELD(day_type, 'WEEKDAY', 'WEEKEND', 'HOLIDAY');

SELECT
  p.status,
  COUNT(*) AS payment_count
FROM payments p
WHERE p.payment_code LIKE 'DEV-PAY-%'
GROUP BY p.status
ORDER BY p.status;

SELECT
  t.status,
  COUNT(*) AS ticket_count
FROM tickets t
WHERE t.ticket_code LIKE 'DEV-ORDER-%'
GROUP BY t.status
ORDER BY t.status;

SELECT
  DATE(created_at) AS order_date,
  COUNT(*) AS orders_per_day,
  SUM(total_amount) AS revenue_per_day
FROM orders
WHERE order_code LIKE 'DEV-ORDER-%'
GROUP BY DATE(created_at)
ORDER BY order_date DESC
LIMIT 15;

SELECT
  SUM(CASE WHEN p.payment_time IS NOT NULL AND p.payment_time <= o.created_at THEN 1 ELSE 0 END) AS payment_not_after_order,
  SUM(CASE WHEN t.created_at IS NOT NULL AND p.payment_time IS NOT NULL AND t.created_at < p.payment_time THEN 1 ELSE 0 END) AS ticket_before_payment,
  SUM(CASE WHEN ci.check_time IS NOT NULL AND p.payment_time IS NOT NULL AND ci.check_time <= p.payment_time THEN 1 ELSE 0 END) AS checkin_not_after_payment
FROM orders o
JOIN payments p ON p.order_id = o.id
LEFT JOIN order_items oi ON oi.order_id = o.id
LEFT JOIN tickets t ON t.order_item_id = oi.id
LEFT JOIN check_ins ci ON ci.ticket_id = t.id
WHERE o.order_code LIKE 'DEV-ORDER-%';

SELECT
  MIN(created_at) AS first_incident_at,
  MAX(created_at) AS last_incident_at,
  COUNT(DISTINCT DATE(created_at)) AS distinct_incident_days
FROM incidents
WHERE description LIKE 'Sự cố demo số %';

SELECT
  MIN(start_time) AS first_maintenance_at,
  MAX(start_time) AS last_maintenance_at,
  COUNT(DISTINCT DATE(start_time)) AS distinct_maintenance_days
FROM ride_maintenances
WHERE reason LIKE 'Bảo dưỡng demo chu kỳ #%';

SELECT
  'schema_limitations' AS note_type,
  'incidents table in current metadata has created_at but no occurred_at; ride_maintenances exists instead of a generic maintenance table; bookings/ticket_inventory_reservations exist instead of reservations.' AS note_text;
