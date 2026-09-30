CREATE TABLE transaction_outbox (
    event_id VARCHAR(36) NOT NULL,
    aggregate_type VARCHAR(80) NOT NULL,
    aggregate_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    topic VARCHAR(120) NOT NULL,
    payload_json JSON NOT NULL,
    headers_json JSON NULL,
    status ENUM('NEW','PUBLISHED','FAILED','DEAD') NOT NULL DEFAULT 'NEW',
    retry_count INT NOT NULL DEFAULT 0,
    next_attempt_at DATETIME(6) NULL,
    published_at DATETIME(6) NULL,
    last_error VARCHAR(1000) NULL,
    created_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    updated_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (event_id),
    INDEX idx_outbox_dispatch (status, next_attempt_at, created_at),
    INDEX idx_outbox_aggregate (aggregate_type, aggregate_id),
    CONSTRAINT chk_outbox_retry CHECK (retry_count >= 0)
) ENGINE=InnoDB;

CREATE TABLE processed_event (
    event_id VARCHAR(36) NOT NULL,
    consumer_name VARCHAR(100) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    processed_at DATETIME(6) NOT NULL DEFAULT CURRENT_TIMESTAMP(6),
    PRIMARY KEY (event_id, consumer_name),
    INDEX idx_processed_event_time (processed_at)
) ENGINE=InnoDB;
