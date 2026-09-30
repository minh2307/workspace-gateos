-- Retire opaque reset-link tokens in favour of short-lived email OTPs.
ALTER TABLE password_reset_tokens
    DROP INDEX uq_password_reset_token_hash,
    CHANGE COLUMN token_hash otp_hash VARCHAR(100) NULL,
    ADD COLUMN email_normalized VARCHAR(254) NULL AFTER user_id,
    ADD COLUMN status ENUM('PENDING','SENT','FAILED','VERIFIED','USED','LOCKED','INVALIDATED') NOT NULL DEFAULT 'INVALIDATED' AFTER otp_hash,
    ADD COLUMN attempt_count INT NOT NULL DEFAULT 0 AFTER status,
    ADD COLUMN verified_at DATETIME(6) NULL AFTER expires_at,
    ADD COLUMN locked_at DATETIME(6) NULL AFTER verified_at,
    ADD COLUMN request_ip_hash CHAR(64) NULL AFTER invalidated_at;

UPDATE password_reset_tokens token
JOIN users user ON user.id = token.user_id
SET token.email_normalized = LOWER(TRIM(user.email)),
    token.status = CASE
        WHEN token.used_at IS NOT NULL THEN 'USED'
        ELSE 'INVALIDATED'
    END,
    token.invalidated_at = CASE
        WHEN token.used_at IS NULL AND token.invalidated_at IS NULL THEN NOW(6)
        ELSE token.invalidated_at
    END;

ALTER TABLE password_reset_tokens
    MODIFY COLUMN email_normalized VARCHAR(254) NOT NULL,
    MODIFY COLUMN otp_hash VARCHAR(100) NULL,
    ADD CONSTRAINT chk_password_reset_attempt_count CHECK (attempt_count >= 0 AND attempt_count <= 5),
    ADD INDEX idx_password_reset_email_status_expiry (email_normalized, status, expires_at),
    ADD INDEX idx_password_reset_user_status_expiry (user_id, status, expires_at);

CREATE TABLE password_reset_sessions (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    password_reset_token_id BIGINT NOT NULL,
    token_hash CHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_password_reset_session_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT fk_password_reset_session_otp FOREIGN KEY (password_reset_token_id) REFERENCES password_reset_tokens(id),
    CONSTRAINT uq_password_reset_session_hash UNIQUE (token_hash),
    INDEX idx_password_reset_session_user_expiry (user_id, expires_at),
    INDEX idx_password_reset_session_expiry (expires_at)
);
