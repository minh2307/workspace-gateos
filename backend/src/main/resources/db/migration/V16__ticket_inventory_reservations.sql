ALTER TABLE ticket_types ADD COLUMN reserved_quantity INT NOT NULL DEFAULT 0;
ALTER TABLE ticket_types ADD COLUMN sold_quantity INT NOT NULL DEFAULT 0;
ALTER TABLE ticket_types ADD COLUMN version BIGINT NOT NULL DEFAULT 0;

UPDATE ticket_types
SET sold_quantity = GREATEST(total_quantity - available_quantity, 0),
    reserved_quantity = 0;

ALTER TABLE orders MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE orders ADD COLUMN checkout_idempotency_key VARCHAR(100) NULL;
ALTER TABLE orders ADD CONSTRAINT uk_orders_customer_checkout_key UNIQUE (customer_id, checkout_idempotency_key);

ALTER TABLE payments MODIFY COLUMN status VARCHAR(30) NOT NULL;
ALTER TABLE payments ADD COLUMN expires_at DATETIME(6) NULL;
ALTER TABLE payments ADD COLUMN provider_transaction_id VARCHAR(100) NULL;
ALTER TABLE payments ADD CONSTRAINT uk_payments_order UNIQUE (order_id);

CREATE TABLE ticket_inventory_reservations (
    id BIGINT NOT NULL AUTO_INCREMENT,
    reservation_code VARCHAR(50) NOT NULL,
    order_id BIGINT NOT NULL,
    ticket_type_id BIGINT NOT NULL,
    quantity INT NOT NULL,
    visit_date DATE NOT NULL,
    status ENUM('RESERVED','CONFIRMED','RELEASED','EXPIRED','CANCELLED') NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    confirmed_at DATETIME(6) NULL,
    released_at DATETIME(6) NULL,
    release_reason VARCHAR(255) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_inventory_reservation_code UNIQUE (reservation_code),
    CONSTRAINT uk_inventory_order_ticket_type UNIQUE (order_id, ticket_type_id),
    CONSTRAINT fk_inventory_reservation_order FOREIGN KEY (order_id) REFERENCES orders(id),
    CONSTRAINT fk_inventory_reservation_ticket_type FOREIGN KEY (ticket_type_id) REFERENCES ticket_types(id),
    CONSTRAINT chk_inventory_reservation_quantity CHECK (quantity > 0),
    INDEX idx_inventory_reservation_order (order_id),
    INDEX idx_inventory_reservation_ticket_type (ticket_type_id),
    INDEX idx_inventory_reservation_status (status),
    INDEX idx_inventory_reservation_expires (expires_at)
) ENGINE=InnoDB;
