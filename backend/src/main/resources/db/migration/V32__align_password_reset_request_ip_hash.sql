-- Keep the physical type aligned with the JPA mapping for the hashed request IP.
ALTER TABLE password_reset_tokens
    MODIFY COLUMN request_ip_hash VARCHAR(64) NULL;
