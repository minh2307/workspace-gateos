ALTER TABLE ticket_types
    ADD CONSTRAINT chk_ticket_inventory_available_nonnegative CHECK (available_quantity >= 0);

ALTER TABLE ticket_types
    ADD CONSTRAINT chk_ticket_inventory_reserved_nonnegative CHECK (reserved_quantity >= 0);

ALTER TABLE ticket_types
    ADD CONSTRAINT chk_ticket_inventory_sold_nonnegative CHECK (sold_quantity >= 0);

ALTER TABLE ticket_types
    ADD CONSTRAINT chk_ticket_inventory_total
        CHECK (total_quantity = available_quantity + reserved_quantity + sold_quantity);
