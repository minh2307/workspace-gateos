ALTER TABLE payments ADD COLUMN provider VARCHAR(20) NULL;
ALTER TABLE payments ADD COLUMN payment_code VARCHAR(50) NULL;
ALTER TABLE payments ADD COLUMN payos_order_code BIGINT NULL;
ALTER TABLE payments ADD COLUMN payment_link_id VARCHAR(100) NULL;
ALTER TABLE payments ADD COLUMN checkout_url VARCHAR(500) NULL;
ALTER TABLE payments ADD COLUMN qr_code VARCHAR(4096) NULL;
ALTER TABLE payments ADD COLUMN currency VARCHAR(3) NOT NULL DEFAULT 'VND';

CREATE UNIQUE INDEX uk_payments_payment_code ON payments(payment_code);
CREATE UNIQUE INDEX uk_payments_payos_order_code ON payments(payos_order_code);
CREATE UNIQUE INDEX uk_payments_payment_link_id ON payments(payment_link_id);

INSERT INTO payment_methods(code, name, provider, status)
SELECT 'PAYOS', 'PayOS', 'PAYOS', 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM payment_methods WHERE code = 'PAYOS');
