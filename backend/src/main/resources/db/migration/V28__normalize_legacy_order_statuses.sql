-- Normalize legacy status vocabulary only when the complete payment, ticket,
-- reservation, amount and outbox evidence is internally consistent.
-- The guard is populated before any UPDATE and fails on ambiguous records.

START TRANSACTION;

CREATE TEMPORARY TABLE legacy_status_targets (
    order_id BIGINT NOT NULL PRIMARY KEY,
    target_order_status VARCHAR(30) NOT NULL,
    target_payment_status VARCHAR(30) NULL,
    target_reservation_status VARCHAR(30) NULL
);

-- These reservations are expired and their ticket type counter is already zero,
-- so changing the terminal status must not add/subtract inventory.
INSERT INTO legacy_status_targets
    (order_id, target_order_status, target_payment_status, target_reservation_status)
SELECT o.id, 'EXPIRED', 'EXPIRED', 'EXPIRED'
FROM orders o
JOIN payments p ON p.order_id = o.id
WHERE o.status = 'AWAITING_PAYMENT'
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
  );

INSERT INTO legacy_status_targets
    (order_id, target_order_status, target_payment_status, target_reservation_status)
SELECT o.id, 'PAID', NULL, NULL
FROM orders o
JOIN payments p ON p.order_id = o.id
WHERE o.status = 'COMPLETED'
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
  );

INSERT INTO legacy_status_targets
    (order_id, target_order_status, target_payment_status, target_reservation_status)
SELECT o.id, 'CANCELLED', NULL, NULL
FROM orders o
JOIN payments p ON p.order_id = o.id
WHERE o.status = 'PAYMENT_FAILED'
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
  );

CREATE TEMPORARY TABLE legacy_status_guard (
    ambiguous_count BIGINT NOT NULL CHECK (ambiguous_count = 0)
);

INSERT INTO legacy_status_guard (ambiguous_count)
SELECT COUNT(*)
FROM orders o
WHERE o.status IN ('AWAITING_PAYMENT', 'COMPLETED', 'PAYMENT_FAILED')
  AND NOT EXISTS (SELECT 1 FROM legacy_status_targets t WHERE t.order_id = o.id);

UPDATE ticket_inventory_reservations r
JOIN legacy_status_targets t ON t.order_id = r.order_id
SET r.status = 'EXPIRED',
    r.released_at = COALESCE(r.released_at, NOW(6)),
    r.release_reason = COALESCE(r.release_reason, 'Legacy normalization: expired without allocated inventory'),
    r.updated_at = NOW(6),
    r.version = r.version + 1
WHERE t.target_reservation_status = 'EXPIRED'
  AND r.status = 'RESERVED';

UPDATE payments p
JOIN legacy_status_targets t ON t.order_id = p.order_id
SET p.status = t.target_payment_status
WHERE t.target_payment_status IS NOT NULL
  AND p.status = 'PENDING';

UPDATE orders o
JOIN legacy_status_targets t ON t.order_id = o.id
SET o.status = t.target_order_status,
    o.updated_at = NOW(6);

DROP TEMPORARY TABLE legacy_status_guard;
DROP TEMPORARY TABLE legacy_status_targets;

COMMIT;
