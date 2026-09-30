ALTER TABLE payments ADD COLUMN payment_description VARCHAR(25) NULL;
ALTER TABLE payments ADD COLUMN recipient_bin VARCHAR(20) NULL;
ALTER TABLE payments ADD COLUMN recipient_account_number VARCHAR(50) NULL;
ALTER TABLE payments ADD COLUMN recipient_account_name VARCHAR(255) NULL;
