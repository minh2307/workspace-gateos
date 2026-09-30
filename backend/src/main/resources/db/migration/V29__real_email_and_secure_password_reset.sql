ALTER TABLE password_reset_tokens
    ADD COLUMN invalidated_at DATETIME(6) NULL AFTER used_at,
    ADD INDEX idx_password_reset_expires (expires_at);

ALTER TABLE users
    ADD COLUMN credentials_changed_at DATETIME(6) NULL AFTER locked_until;

ALTER TABLE email_notifications
    DROP CHECK chk_email_notification_retry;

ALTER TABLE email_notifications
    MODIFY COLUMN status ENUM(
        'PENDING', 'QUEUED', 'PROCESSING', 'SENT',
        'RETRYING', 'RETRY', 'FAILED', 'DEAD_LETTER'
    ) NOT NULL,
    ADD COLUMN business_key VARCHAR(180) NULL AFTER notification_code,
    CHANGE COLUMN retry_count attempts INT NOT NULL DEFAULT 0,
    CHANGE COLUMN next_retry_at next_attempt_at DATETIME(6) NULL,
    ADD COLUMN last_error_code VARCHAR(80) NULL AFTER last_error,
    ADD COLUMN provider_message_id VARCHAR(255) NULL AFTER last_error_code;

UPDATE email_notifications
SET business_key = CONCAT(template_code, ':', reference_type, ':', reference_id),
    status = CASE status
        WHEN 'PENDING' THEN 'QUEUED'
        WHEN 'RETRYING' THEN 'RETRY'
        WHEN 'DEAD_LETTER' THEN 'FAILED'
        ELSE status
    END;

ALTER TABLE email_notifications
    MODIFY COLUMN business_key VARCHAR(180) NOT NULL,
    MODIFY COLUMN status ENUM('QUEUED', 'PROCESSING', 'SENT', 'RETRY', 'FAILED') NOT NULL,
    ADD CONSTRAINT uk_email_notification_business_key UNIQUE (business_key),
    ADD CONSTRAINT chk_email_notification_attempts CHECK (attempts >= 0 AND max_retry > 0),
    ADD INDEX idx_email_notification_attempt (status, next_attempt_at);
