-- DEV/LOCAL ONLY - DO NOT RUN IN PRODUCTION

-- D001..D090 and S01..S18 are stable business-key components. Calendar dates
-- are attributes derived from the current seed day and are updated in place.
SET @seed_anchor_date := CURRENT_DATE;
SET @seed_fixture_timestamp := TIMESTAMP('2020-01-01', '00:00:00');

DROP TEMPORARY TABLE IF EXISTS dev_seed_days;
CREATE TEMPORARY TABLE dev_seed_days AS
WITH RECURSIVE seq AS (
  SELECT 1 AS day_offset
  UNION ALL
  SELECT day_offset + 1 FROM seq WHERE day_offset < 90
)
SELECT
  day_offset,
  DATE_SUB(@seed_anchor_date, INTERVAL day_offset DAY) AS sales_date
FROM seq;

DROP TEMPORARY TABLE IF EXISTS dev_seed_slots;
CREATE TEMPORARY TABLE dev_seed_slots AS
WITH RECURSIVE seq AS (
  SELECT 1 AS slot_no
  UNION ALL
  SELECT slot_no + 1 FROM seq WHERE slot_no < 18
)
SELECT slot_no FROM seq;

DROP TEMPORARY TABLE IF EXISTS dev_order_plan;
CREATE TEMPORARY TABLE dev_order_plan AS
SELECT
  CONCAT('DEV-ORDER-D', LPAD(d.day_offset, 3, '0'), '-S', LPAD(s.slot_no, 2, '0')) AS order_code,
  CONCAT('DEV-CHECKOUT-D', LPAD(d.day_offset, 3, '0'), '-S', LPAD(s.slot_no, 2, '0')) AS checkout_key,
  CONCAT('DEV-BOOK-D', LPAD(d.day_offset, 3, '0'), '-S', LPAD(s.slot_no, 2, '0')) AS booking_code,
  CONCAT('DEV-INV-D', LPAD(d.day_offset, 3, '0'), '-S', LPAD(s.slot_no, 2, '0')) AS reservation_code,
  CONCAT('DEV-PAY-D', LPAD(d.day_offset, 3, '0'), '-S', LPAD(s.slot_no, 2, '0')) AS payment_code,
  d.day_offset,
  d.sales_date,
  s.slot_no,
  CASE
    WHEN DATE_FORMAT(d.sales_date, '%m%d') IN ('0101', '0430', '0501', '0902') THEN 18
    WHEN DAYOFWEEK(d.sales_date) IN (1, 7) THEN 14 + (d.day_offset MOD 3)
    WHEN DAYOFWEEK(d.sales_date) = 6 THEN 10
    ELSE 7 + (d.day_offset MOD 3)
  END AS target_orders,
  CASE
    WHEN DATE_FORMAT(d.sales_date, '%m%d') IN ('0101', '0430', '0501', '0902') THEN 1
    ELSE 0
  END AS is_holiday,
  ELT(((d.day_offset + s.slot_no) MOD 6) + 1,
      '+840911000201', '+840911000202', '+840911000203',
      '+840911000204', '+840911000205', '+840911000206') AS customer_phone,
  CASE
    WHEN DATE_FORMAT(d.sales_date, '%m%d') IN ('0101', '0430', '0501', '0902')
      AND s.slot_no MOD 4 = 0 THEN 'DEV-TICKET-VIP'
    WHEN s.slot_no MOD 6 = 0 THEN 'DEV-TICKET-FAMILY'
    WHEN s.slot_no MOD 5 = 0 THEN 'DEV-TICKET-CHILD'
    WHEN DAYOFWEEK(d.sales_date) IN (1, 7) THEN 'DEV-TICKET-WEEKEND'
    WHEN (d.day_offset + s.slot_no) MOD 3 = 0 THEN 'DEV-TICKET-DAY-BAY'
    WHEN (d.day_offset + s.slot_no) MOD 3 = 1 THEN 'DEV-TICKET-DAY-HILL'
    ELSE 'DEV-TICKET-DAY'
  END AS ticket_name,
  CASE
    WHEN s.slot_no MOD 6 = 0 THEN 4
    WHEN s.slot_no MOD 4 = 0 THEN 3
    WHEN s.slot_no MOD 5 = 0 THEN 1
    ELSE 2
  END AS quantity,
  CASE
    WHEN s.slot_no MOD 13 = 0 THEN 'FAILED'
    WHEN s.slot_no MOD 9 = 0 THEN 'PENDING'
    ELSE 'SUCCESS'
  END AS payment_status,
  CASE
    WHEN s.slot_no MOD 13 = 0 THEN 'PAYMENT_FAILED'
    WHEN s.slot_no MOD 9 = 0 THEN 'AWAITING_PAYMENT'
    ELSE 'COMPLETED'
  END AS order_status,
  CASE
    WHEN s.slot_no MOD 13 = 0 THEN 'FAILED'
    WHEN s.slot_no MOD 9 = 0 THEN 'PENDING'
    ELSE 'PAID'
  END AS booking_payment_status,
  CASE
    WHEN s.slot_no MOD 13 = 0 THEN 'CANCELLED'
    WHEN s.slot_no MOD 9 = 0 THEN 'PENDING'
    WHEN (d.day_offset + s.slot_no) MOD 10 = 0 THEN 'PAID'
    ELSE 'CHECKED_IN'
  END AS booking_status,
  CASE
    WHEN s.slot_no MOD 13 = 0 THEN 'RELEASED'
    WHEN s.slot_no MOD 9 = 0 THEN 'RESERVED'
    ELSE 'CONFIRMED'
  END AS reservation_status,
  TIMESTAMP(d.sales_date, '07:10:00')
    + INTERVAL (((s.slot_no - 1) * 37) + (d.day_offset MOD 11)) MINUTE AS order_created_at,
  CASE
    WHEN s.slot_no MOD 13 = 0 OR s.slot_no MOD 9 = 0 THEN NULL
    ELSE TIMESTAMP(d.sales_date, '07:10:00')
      + INTERVAL (((s.slot_no - 1) * 37) + (d.day_offset MOD 11) + 4 + (s.slot_no MOD 8)) MINUTE
  END AS payment_time,
  TIMESTAMP(d.sales_date, '07:10:00')
    + INTERVAL (((s.slot_no - 1) * 37) + (d.day_offset MOD 11) + 45 + ((s.slot_no MOD 4) * 17)) MINUTE AS checkin_time,
  CASE
    WHEN s.slot_no MOD 6 = 0 THEN 120000
    WHEN s.slot_no MOD 8 = 0 THEN 80000
    ELSE 0
  END AS discount_amount,
  CASE WHEN s.slot_no MOD 2 = 0 THEN 'PAYOS_QR' ELSE 'PAYOS' END AS payment_method_code
FROM dev_seed_days d
CROSS JOIN dev_seed_slots s;

DELETE FROM dev_order_plan WHERE slot_no > target_orders;

-- Reconcile obsolete rows created by the former date-based key scheme. Only
-- records owned by this DEV seed are considered, and FK dependents are removed
-- before their parents. Stable Dnnn/Snn records are retained and upserted below.
DELETE ci
FROM check_ins ci
JOIN tickets t ON t.id = ci.ticket_id
WHERE t.ticket_code LIKE 'DEV-ORDER-%'
  AND NOT EXISTS (
    SELECT 1 FROM dev_order_plan p
    WHERE t.ticket_code LIKE CONCAT(p.order_code, '-T%')
  );

DELETE t
FROM tickets t
WHERE t.ticket_code LIKE 'DEV-ORDER-%'
  AND NOT EXISTS (
    SELECT 1 FROM dev_order_plan p
    WHERE t.ticket_code LIKE CONCAT(p.order_code, '-T%')
  );

DELETE ir
FROM ticket_inventory_reservations ir
WHERE ir.reservation_code LIKE 'DEV-INV-%'
  AND NOT EXISTS (
    SELECT 1 FROM dev_order_plan p WHERE p.reservation_code = ir.reservation_code
  );

DELETE pay
FROM payments pay
WHERE pay.payment_code LIKE 'DEV-PAY-%'
  AND NOT EXISTS (
    SELECT 1 FROM dev_order_plan p WHERE p.payment_code = pay.payment_code
  );

DELETE oi
FROM order_items oi
JOIN orders o ON o.id = oi.order_id
WHERE o.order_code LIKE 'DEV-ORDER-%'
  AND NOT EXISTS (
    SELECT 1 FROM dev_order_plan p WHERE p.order_code = o.order_code
  );

DELETE o
FROM orders o
WHERE o.order_code LIKE 'DEV-ORDER-%'
  AND NOT EXISTS (
    SELECT 1 FROM dev_order_plan p WHERE p.order_code = o.order_code
  );

DELETE b
FROM bookings b
WHERE b.booking_code LIKE 'DEV-BOOK-%'
  AND NOT EXISTS (
    SELECT 1 FROM dev_order_plan p WHERE p.booking_code = b.booking_code
  );

INSERT INTO carts (created_at, updated_at, user_id)
SELECT @seed_fixture_timestamp, @seed_fixture_timestamp, u.id
FROM users u
WHERE u.email LIKE 'dev.customer%@smartpark.local'
  AND NOT EXISTS (SELECT 1 FROM carts c WHERE c.user_id = u.id);

INSERT INTO cart_items (quantity, cart_id, ticket_type_id)
SELECT 2, c.id, tt.id
FROM carts c
JOIN users u ON u.id = c.user_id
JOIN ticket_types tt ON tt.name = 'DEV-TICKET-DAY'
WHERE u.email = 'dev.customer01@smartpark.local'
  AND NOT EXISTS (
    SELECT 1 FROM cart_items ci WHERE ci.cart_id = c.id AND ci.ticket_type_id = tt.id
  );

INSERT INTO bookings (
  discount_amount, total_amount, created_at, customer_id, expires_at, updated_at,
  booking_code, coupon_code, payment_status, status
)
SELECT
  p.discount_amount,
  ((tt.standard_price * p.quantity) - p.discount_amount),
  p.order_created_at,
  c.id,
  DATE_ADD(p.order_created_at, INTERVAL 30 MINUTE),
  p.order_created_at,
  p.booking_code,
  CASE WHEN p.discount_amount > 0 THEN 'DEV-COUPON-100K' ELSE NULL END,
  p.booking_payment_status,
  p.booking_status
FROM dev_order_plan p
JOIN customers c ON c.phone = p.customer_phone
JOIN ticket_types tt ON tt.name = p.ticket_name
WHERE NOT EXISTS (SELECT 1 FROM bookings b WHERE b.booking_code = p.booking_code);

UPDATE bookings b
JOIN dev_order_plan p ON p.booking_code = b.booking_code
JOIN customers c ON c.phone = p.customer_phone
JOIN ticket_types tt ON tt.name = p.ticket_name
SET
  b.discount_amount = p.discount_amount,
  b.total_amount = (tt.standard_price * p.quantity) - p.discount_amount,
  b.created_at = p.order_created_at,
  b.customer_id = c.id,
  b.expires_at = DATE_ADD(p.order_created_at, INTERVAL 30 MINUTE),
  b.updated_at = COALESCE(p.payment_time, DATE_ADD(p.order_created_at, INTERVAL 30 MINUTE)),
  b.coupon_code = CASE WHEN p.discount_amount > 0 THEN 'DEV-COUPON-100K' ELSE NULL END,
  b.payment_status = p.booking_payment_status,
  b.status = p.booking_status;

INSERT INTO orders (
  discount_amount, subtotal, tax_amount, total_amount, booking_id, created_at,
  customer_id, updated_at, order_code, status, checkout_idempotency_key
)
SELECT
  p.discount_amount,
  (tt.standard_price * p.quantity),
  0,
  ((tt.standard_price * p.quantity) - p.discount_amount),
  b.id,
  p.order_created_at,
  c.id,
  COALESCE(p.payment_time, p.order_created_at),
  p.order_code,
  p.order_status,
  p.checkout_key
FROM dev_order_plan p
JOIN customers c ON c.phone = p.customer_phone
JOIN ticket_types tt ON tt.name = p.ticket_name
JOIN bookings b ON b.booking_code = p.booking_code
WHERE NOT EXISTS (SELECT 1 FROM orders o WHERE o.order_code = p.order_code);

UPDATE orders o
JOIN dev_order_plan p ON p.order_code = o.order_code
JOIN customers c ON c.phone = p.customer_phone
JOIN ticket_types tt ON tt.name = p.ticket_name
JOIN bookings b ON b.booking_code = p.booking_code
SET
  o.discount_amount = p.discount_amount,
  o.subtotal = tt.standard_price * p.quantity,
  o.tax_amount = 0,
  o.total_amount = (tt.standard_price * p.quantity) - p.discount_amount,
  o.booking_id = b.id,
  o.created_at = p.order_created_at,
  o.customer_id = c.id,
  o.updated_at = COALESCE(p.payment_time, p.order_created_at),
  o.status = p.order_status,
  o.checkout_idempotency_key = p.checkout_key;

INSERT INTO order_items (quantity, total_price, unit_price, order_id, reference_id, item_type)
SELECT
  p.quantity,
  ((tt.standard_price * p.quantity) - p.discount_amount),
  tt.standard_price,
  o.id,
  tt.id,
  'TICKET_TYPE'
FROM dev_order_plan p
JOIN orders o ON o.order_code = p.order_code
JOIN ticket_types tt ON tt.name = p.ticket_name
WHERE NOT EXISTS (
  SELECT 1 FROM order_items oi
  WHERE oi.order_id = o.id AND oi.item_type = 'TICKET_TYPE'
);

UPDATE order_items oi
JOIN orders o ON o.id = oi.order_id
JOIN dev_order_plan p ON p.order_code = o.order_code
JOIN ticket_types tt ON tt.name = p.ticket_name
SET
  oi.quantity = p.quantity,
  oi.total_price = (tt.standard_price * p.quantity) - p.discount_amount,
  oi.unit_price = tt.standard_price,
  oi.reference_id = tt.id,
  oi.item_type = 'TICKET_TYPE'
WHERE o.order_code LIKE 'DEV-ORDER-D%';

INSERT INTO ticket_inventory_reservations (
  reservation_code, order_id, ticket_type_id, quantity, visit_date, status,
  expires_at, confirmed_at, released_at, release_reason, created_at, updated_at, version
)
SELECT
  p.reservation_code,
  o.id,
  tt.id,
  p.quantity,
  p.sales_date,
  p.reservation_status,
  DATE_ADD(p.order_created_at, INTERVAL 30 MINUTE),
  CASE WHEN p.reservation_status = 'CONFIRMED' THEN p.payment_time ELSE NULL END,
  CASE WHEN p.reservation_status = 'RELEASED' THEN DATE_ADD(p.order_created_at, INTERVAL 18 MINUTE) ELSE NULL END,
  CASE WHEN p.reservation_status = 'RELEASED' THEN 'DEV payment failure release' ELSE NULL END,
  p.order_created_at,
  COALESCE(p.payment_time, DATE_ADD(p.order_created_at, INTERVAL 18 MINUTE)),
  0
FROM dev_order_plan p
JOIN orders o ON o.order_code = p.order_code
JOIN ticket_types tt ON tt.name = p.ticket_name
WHERE NOT EXISTS (
  SELECT 1 FROM ticket_inventory_reservations ir WHERE ir.reservation_code = p.reservation_code
);

UPDATE ticket_inventory_reservations ir
JOIN dev_order_plan p ON p.reservation_code = ir.reservation_code
JOIN orders o ON o.order_code = p.order_code
JOIN ticket_types tt ON tt.name = p.ticket_name
SET
  ir.order_id = o.id,
  ir.ticket_type_id = tt.id,
  ir.quantity = p.quantity,
  ir.visit_date = p.sales_date,
  ir.status = p.reservation_status,
  ir.expires_at = DATE_ADD(p.order_created_at, INTERVAL 30 MINUTE),
  ir.confirmed_at = CASE WHEN p.reservation_status = 'CONFIRMED' THEN p.payment_time ELSE NULL END,
  ir.released_at = CASE WHEN p.reservation_status = 'RELEASED' THEN DATE_ADD(p.order_created_at, INTERVAL 18 MINUTE) ELSE NULL END,
  ir.release_reason = CASE WHEN p.reservation_status = 'RELEASED' THEN 'DEV payment failure release' ELSE NULL END,
  ir.created_at = p.order_created_at,
  ir.updated_at = COALESCE(p.payment_time, DATE_ADD(p.order_created_at, INTERVAL 18 MINUTE)),
  ir.version = 0;

INSERT INTO payments (
  amount, order_id, payment_method_id, payment_time, transaction_reference, status,
  expires_at, provider_transaction_id, provider, payment_code, payos_order_code,
  payment_link_id, checkout_url, qr_code, currency
)
SELECT
  o.total_amount,
  o.id,
  pm.id,
  p.payment_time,
  CONCAT('DEV-TXN-D', LPAD(p.day_offset, 3, '0'), '-S', LPAD(p.slot_no, 2, '0')),
  p.payment_status,
  DATE_ADD(p.order_created_at, INTERVAL 30 MINUTE),
  CONCAT('DEV-PROVIDER-D', LPAD(p.day_offset, 3, '0'), '-S', LPAD(p.slot_no, 2, '0')),
  'PAYOS',
  p.payment_code,
  900000000 + (p.day_offset * 100) + p.slot_no,
  CONCAT('DEV-LINK-D', LPAD(p.day_offset, 3, '0'), '-S', LPAD(p.slot_no, 2, '0')),
  CONCAT('https://dev.smartpark.local/checkout/day/', LPAD(p.day_offset, 3, '0'), '/slot/', LPAD(p.slot_no, 2, '0')),
  CONCAT('PAYOSQR-DEV-D', LPAD(p.day_offset, 3, '0'), '-S', LPAD(p.slot_no, 2, '0')),
  'VND'
FROM dev_order_plan p
JOIN orders o ON o.order_code = p.order_code
JOIN payment_methods pm ON pm.code = p.payment_method_code
WHERE NOT EXISTS (SELECT 1 FROM payments pay WHERE pay.payment_code = p.payment_code);

UPDATE payments pay
JOIN dev_order_plan p ON p.payment_code = pay.payment_code
JOIN orders o ON o.order_code = p.order_code
JOIN payment_methods pm ON pm.code = p.payment_method_code
SET
  pay.amount = o.total_amount,
  pay.order_id = o.id,
  pay.payment_method_id = pm.id,
  pay.payment_time = p.payment_time,
  pay.transaction_reference = CONCAT('DEV-TXN-D', LPAD(p.day_offset, 3, '0'), '-S', LPAD(p.slot_no, 2, '0')),
  pay.status = p.payment_status,
  pay.expires_at = DATE_ADD(p.order_created_at, INTERVAL 30 MINUTE),
  pay.provider_transaction_id = CONCAT('DEV-PROVIDER-D', LPAD(p.day_offset, 3, '0'), '-S', LPAD(p.slot_no, 2, '0')),
  pay.provider = 'PAYOS',
  pay.payos_order_code = 900000000 + (p.day_offset * 100) + p.slot_no,
  pay.payment_link_id = CONCAT('DEV-LINK-D', LPAD(p.day_offset, 3, '0'), '-S', LPAD(p.slot_no, 2, '0')),
  pay.checkout_url = CONCAT('https://dev.smartpark.local/checkout/day/', LPAD(p.day_offset, 3, '0'), '/slot/', LPAD(p.slot_no, 2, '0')),
  pay.qr_code = CONCAT('PAYOSQR-DEV-D', LPAD(p.day_offset, 3, '0'), '-S', LPAD(p.slot_no, 2, '0')),
  pay.currency = 'VND';

DROP TEMPORARY TABLE IF EXISTS dev_ticket_plan;
CREATE TEMPORARY TABLE dev_ticket_plan AS
WITH RECURSIVE seq AS (
  SELECT 1 AS ticket_seq
  UNION ALL
  SELECT ticket_seq + 1 FROM seq WHERE ticket_seq < 4
)
SELECT
  p.order_code,
  p.booking_code,
  p.sales_date,
  p.customer_phone,
  p.ticket_name,
  p.day_offset,
  p.slot_no,
  p.payment_time,
  p.checkin_time,
  seq.ticket_seq,
  CONCAT(p.order_code, '-T', LPAD(seq.ticket_seq, 2, '0')) AS ticket_code,
  CASE
    WHEN (p.day_offset + p.slot_no) MOD 10 = 0 THEN 'PAID'
    WHEN (p.day_offset + p.slot_no) MOD 3 = 0 THEN 'CHECKED_IN'
    ELSE 'USED'
  END AS ticket_status
FROM dev_order_plan p
JOIN seq ON seq.ticket_seq <= p.quantity
WHERE p.payment_status = 'SUCCESS';

INSERT INTO tickets (
  valid_date, booking_id, created_at, customer_id, order_item_id,
  ticket_type_id, ticket_code, status
)
SELECT
  tp.sales_date,
  b.id,
  tp.payment_time,
  c.id,
  oi.id,
  tt.id,
  tp.ticket_code,
  tp.ticket_status
FROM dev_ticket_plan tp
JOIN bookings b ON b.booking_code = tp.booking_code
JOIN customers c ON c.phone = tp.customer_phone
JOIN orders o ON o.order_code = tp.order_code
JOIN order_items oi ON oi.order_id = o.id AND oi.item_type = 'TICKET_TYPE'
JOIN ticket_types tt ON tt.name = tp.ticket_name
WHERE NOT EXISTS (SELECT 1 FROM tickets t WHERE t.ticket_code = tp.ticket_code);

UPDATE tickets t
JOIN dev_ticket_plan tp ON tp.ticket_code = t.ticket_code
JOIN bookings b ON b.booking_code = tp.booking_code
JOIN customers c ON c.phone = tp.customer_phone
JOIN orders o ON o.order_code = tp.order_code
JOIN order_items oi ON oi.order_id = o.id AND oi.item_type = 'TICKET_TYPE'
JOIN ticket_types tt ON tt.name = tp.ticket_name
SET
  t.valid_date = tp.sales_date,
  t.booking_id = b.id,
  t.created_at = tp.payment_time,
  t.customer_id = c.id,
  t.order_item_id = oi.id,
  t.ticket_type_id = tt.id,
  t.status = tp.ticket_status;

INSERT INTO check_ins (check_time, ticket_id, zone_id, scanner_id)
SELECT
  tp.checkin_time,
  t.id,
  z.id,
  CONCAT('DEV-SCANNER-', RIGHT(z.code, 3))
FROM dev_ticket_plan tp
JOIN tickets t ON t.ticket_code = tp.ticket_code
JOIN ticket_types tt ON tt.id = t.ticket_type_id
JOIN parks pk ON pk.id = tt.park_id
JOIN zones z ON z.park_id = pk.id
  AND z.code = CASE pk.code
    WHEN 'DEV-PARK-001' THEN CONCAT('DEV-ZONE-00', ((tp.slot_no - 1) MOD 3) + 1)
    WHEN 'DEV-PARK-002' THEN CONCAT('DEV-ZONE-00', ((tp.slot_no - 1) MOD 3) + 4)
    WHEN 'DEV-PARK-003' THEN CONCAT('DEV-ZONE-00', ((tp.slot_no - 1) MOD 3) + 7)
  END
WHERE tp.ticket_status IN ('CHECKED_IN', 'USED')
  AND NOT EXISTS (SELECT 1 FROM check_ins ci WHERE ci.ticket_id = t.id);

UPDATE check_ins ci
JOIN tickets t ON t.id = ci.ticket_id
JOIN dev_ticket_plan tp ON tp.ticket_code = t.ticket_code
JOIN ticket_types tt ON tt.id = t.ticket_type_id
JOIN parks pk ON pk.id = tt.park_id
JOIN zones z ON z.park_id = pk.id
  AND z.code = CASE pk.code
    WHEN 'DEV-PARK-001' THEN CONCAT('DEV-ZONE-00', ((tp.slot_no - 1) MOD 3) + 1)
    WHEN 'DEV-PARK-002' THEN CONCAT('DEV-ZONE-00', ((tp.slot_no - 1) MOD 3) + 4)
    WHEN 'DEV-PARK-003' THEN CONCAT('DEV-ZONE-00', ((tp.slot_no - 1) MOD 3) + 7)
  END
SET
  ci.check_time = tp.checkin_time,
  ci.zone_id = z.id,
  ci.scanner_id = CONCAT('DEV-SCANNER-', RIGHT(z.code, 3))
WHERE t.ticket_code LIKE 'DEV-ORDER-D%';

UPDATE ticket_types tt
LEFT JOIN (
  SELECT t.ticket_type_id, COUNT(*) AS sold_count
  FROM tickets t
  WHERE t.ticket_code LIKE 'DEV-ORDER-%'
  GROUP BY t.ticket_type_id
) agg ON agg.ticket_type_id = tt.id
SET
  tt.sold_quantity = COALESCE(agg.sold_count, 0),
  tt.reserved_quantity = 0,
  tt.available_quantity = tt.total_quantity - COALESCE(agg.sold_count, 0)
WHERE tt.name LIKE 'DEV-TICKET-%';

DROP TEMPORARY TABLE IF EXISTS dev_ticket_plan;
DROP TEMPORARY TABLE IF EXISTS dev_order_plan;
DROP TEMPORARY TABLE IF EXISTS dev_seed_slots;
DROP TEMPORARY TABLE IF EXISTS dev_seed_days;
