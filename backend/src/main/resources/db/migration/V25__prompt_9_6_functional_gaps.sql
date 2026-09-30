CREATE TABLE password_reset_tokens (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at DATETIME(6) NOT NULL,
    used_at DATETIME(6) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    CONSTRAINT fk_password_reset_user FOREIGN KEY (user_id) REFERENCES users(id),
    CONSTRAINT uq_password_reset_token_hash UNIQUE (token_hash)
);

CREATE INDEX idx_password_reset_user_expires ON password_reset_tokens(user_id, expires_at);

ALTER TABLE parks ADD COLUMN image_url VARCHAR(500) NULL;
ALTER TABLE parks ADD COLUMN image_alt VARCHAR(200) NULL;

ALTER TABLE rides ADD COLUMN image_url VARCHAR(500) NULL;
ALTER TABLE rides ADD COLUMN image_alt VARCHAR(200) NULL;
