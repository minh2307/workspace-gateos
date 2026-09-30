-- Read-only companion for V28. Run against the SmartPark MySQL database before
-- applying the migration. This script intentionally contains no data mutation.

WITH ticket_stats AS (
    SELECT oi.order_id,
           COUNT(DISTINCT t.id) AS ticket_count,
           SUM(NOT EXISTS (
               SELECT 1
               FROM transaction_outbox x
               WHERE x.event_type = 'ticket.issued'
                 AND x.aggregate_id IN (CAST(t.id AS CHAR), t.ticket_code)
           )) AS missing_ticket_events
    FROM order_items oi
    JOIN tickets t ON t.order_item_id = oi.id
    GROUP BY oi.order_id
), reservation_stats AS (
    SELECT order_id,
           COUNT(*) AS reservation_count,
           SUM(status = 'RESERVED') AS reserved_count,
           SUM(status = 'CONFIRMED') AS confirmed_count,
           SUM(status = 'RELEASED') AS released_count,
           SUM(status = 'EXPIRED') AS expired_count
    FROM ticket_inventory_reservations
    GROUP BY order_id
)
SELECT o.status AS legacy_status,
       COALESCE(p.status, 'NO_PAYMENT') AS payment_status,
       CASE WHEN p.amount = o.total_amount THEN 'MATCH' ELSE 'MISMATCH' END AS amount_check,
       COALESCE(ts.ticket_count, 0) AS ticket_count,
       COALESCE(rs.reservation_count, 0) AS reservation_count,
       COALESCE(rs.reserved_count, 0) AS reserved_count,
       COALESCE(rs.confirmed_count, 0) AS confirmed_count,
       COALESCE(rs.released_count, 0) AS released_count,
       COALESCE(rs.expired_count, 0) AS expired_count,
       COUNT(*) AS order_count
FROM orders o
LEFT JOIN payments p ON p.order_id = o.id
LEFT JOIN ticket_stats ts ON ts.order_id = o.id
LEFT JOIN reservation_stats rs ON rs.order_id = o.id
WHERE o.status IN ('AWAITING_PAYMENT', 'COMPLETED', 'PAYMENT_FAILED')
GROUP BY o.status, p.status, amount_check, ticket_count, reservation_count,
         reserved_count, confirmed_count, released_count, expired_count
ORDER BY o.status, p.status;

-- Every legacy order must match exactly one branch below. Expected: 0.
SELECT COUNT(*) AS ambiguous_legacy_orders
FROM orders o
LEFT JOIN payments p ON p.order_id = o.id
WHERE o.status IN ('AWAITING_PAYMENT', 'COMPLETED', 'PAYMENT_FAILED')
  AND NOT (
      (o.status = 'AWAITING_PAYMENT'
       AND p.status = 'PENDING'
       AND p.amount = o.total_amount
       AND p.expires_at < NOW(6)
       AND NOT EXISTS (
           SELECT 1 FROM order_items oi JOIN tickets t ON t.order_item_id = oi.id
           WHERE oi.order_id = o.id
       )
       AND EXISTS (SELECT 1 FROM ticket_inventory_reservations r WHERE r.order_id = o.id)
       AND NOT EXISTS (
           SELECT 1
           FROM ticket_inventory_reservations r
           JOIN ticket_types tt ON tt.id = r.ticket_type_id
           WHERE r.order_id = o.id
             AND (r.status <> 'RESERVED' OR tt.reserved_quantity <> 0)
       )
       AND EXISTS (
           SELECT 1 FROM transaction_outbox x
           WHERE x.event_type = 'payment.pending'
             AND x.aggregate_id IN (CAST(p.id AS CHAR), p.payment_code)
       ))
   OR (o.status = 'COMPLETED'
       AND p.status = 'SUCCESS'
       AND p.amount = o.total_amount
       AND p.payment_time IS NOT NULL
       AND EXISTS (
           SELECT 1 FROM order_items oi JOIN tickets t ON t.order_item_id = oi.id
           WHERE oi.order_id = o.id
       )
       AND EXISTS (SELECT 1 FROM ticket_inventory_reservations r WHERE r.order_id = o.id)
       AND NOT EXISTS (
           SELECT 1 FROM ticket_inventory_reservations r
           WHERE r.order_id = o.id AND r.status <> 'CONFIRMED'
       )
       AND EXISTS (
           SELECT 1 FROM transaction_outbox x
           WHERE x.event_type = 'payment.success'
             AND x.aggregate_id IN (CAST(p.id AS CHAR), p.payment_code)
       )
       AND NOT EXISTS (
           SELECT 1
           FROM order_items oi
           JOIN tickets t ON t.order_item_id = oi.id
           WHERE oi.order_id = o.id
             AND NOT EXISTS (
                 SELECT 1 FROM transaction_outbox x
                 WHERE x.event_type = 'ticket.issued'
                   AND x.aggregate_id IN (CAST(t.id AS CHAR), t.ticket_code)
             )
       ))
   OR (o.status = 'PAYMENT_FAILED'
       AND p.status = 'FAILED'
       AND p.amount = o.total_amount
       AND NOT EXISTS (
           SELECT 1 FROM order_items oi JOIN tickets t ON t.order_item_id = oi.id
           WHERE oi.order_id = o.id
       )
       AND EXISTS (SELECT 1 FROM ticket_inventory_reservations r WHERE r.order_id = o.id)
       AND NOT EXISTS (
           SELECT 1 FROM ticket_inventory_reservations r
           WHERE r.order_id = o.id AND r.status <> 'RELEASED'
       )
       AND EXISTS (
           SELECT 1 FROM transaction_outbox x
           WHERE x.event_type = 'payment.failed'
             AND x.aggregate_id IN (CAST(p.id AS CHAR), p.payment_code)
       ))
  );

-- Inventory counters must already be valid and legacy RESERVED rows must not
-- represent allocated counters; otherwise V28 refuses to classify them.
SELECT COUNT(*) AS invalid_ticket_type_invariants
FROM ticket_types
WHERE available_quantity < 0
   OR reserved_quantity < 0
   OR sold_quantity < 0
   OR available_quantity + reserved_quantity + sold_quantity <> total_quantity;

SELECT COUNT(*) AS legacy_reserved_rows_with_allocated_counter
FROM ticket_inventory_reservations r
JOIN orders o ON o.id = r.order_id
JOIN ticket_types tt ON tt.id = r.ticket_type_id
WHERE o.status = 'AWAITING_PAYMENT'
  AND r.status = 'RESERVED'
  AND tt.reserved_quantity <> 0;
