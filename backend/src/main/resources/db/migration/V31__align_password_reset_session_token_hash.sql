-- Keep the physical type aligned with the JPA mapping used for SHA-256 session hashes.
ALTER TABLE password_reset_sessions
    MODIFY COLUMN token_hash VARCHAR(64) NOT NULL;
