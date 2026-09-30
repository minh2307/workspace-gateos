CREATE TABLE forecast_requests (
    id BIGINT NOT NULL AUTO_INCREMENT,
    forecast_code VARCHAR(40) NOT NULL,
    forecast_type VARCHAR(40) NOT NULL,
    park_id BIGINT NOT NULL,
    forecast_from DATE NOT NULL,
    forecast_to DATE NOT NULL,
    history_days INT NOT NULL,
    status VARCHAR(40) NOT NULL,
    requested_by BIGINT NOT NULL,
    requested_at DATETIME(6) NOT NULL,
    started_at DATETIME(6),
    completed_at DATETIME(6),
    failed_at DATETIME(6),
    error_code VARCHAR(80),
    error_message VARCHAR(500),
    input_hash CHAR(64) NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    PRIMARY KEY (id),
    CONSTRAINT uk_forecast_requests_code UNIQUE (forecast_code),
    CONSTRAINT fk_forecast_requests_user FOREIGN KEY (requested_by) REFERENCES users(id),
    CONSTRAINT ck_forecast_request_dates CHECK (forecast_from <= forecast_to),
    CONSTRAINT ck_forecast_history_days CHECK (history_days BETWEEN 14 AND 365)
) ENGINE=InnoDB;

CREATE INDEX idx_forecast_requests_status_requested ON forecast_requests(status, requested_at);
CREATE INDEX idx_forecast_requests_user_requested ON forecast_requests(requested_by, requested_at);
CREATE INDEX idx_forecast_requests_input_hash ON forecast_requests(input_hash, requested_at);

CREATE TABLE forecast_results (
    id BIGINT NOT NULL AUTO_INCREMENT,
    forecast_request_id BIGINT NOT NULL,
    forecast_date DATE NOT NULL,
    park_id BIGINT NOT NULL,
    forecast_type VARCHAR(40) NOT NULL,
    expected_value DECIMAL(19,4) NOT NULL,
    lower_bound DECIMAL(19,4) NOT NULL,
    upper_bound DECIMAL(19,4) NOT NULL,
    confidence DECIMAL(5,4) NOT NULL,
    source VARCHAR(40) NOT NULL,
    model_name VARCHAR(120),
    risk_level VARCHAR(20),
    peak_hours_json JSON,
    recommendations_json JSON,
    reasoning_summary VARCHAR(1000),
    input_snapshot_json JSON,
    created_at DATETIME(6) NOT NULL,
    PRIMARY KEY (id),
    CONSTRAINT uk_forecast_result_request_date UNIQUE (forecast_request_id, forecast_date),
    CONSTRAINT fk_forecast_result_request FOREIGN KEY (forecast_request_id) REFERENCES forecast_requests(id) ON DELETE CASCADE,
    CONSTRAINT ck_forecast_result_confidence CHECK (confidence BETWEEN 0 AND 1),
    CONSTRAINT ck_forecast_result_expected CHECK (expected_value >= 0),
    CONSTRAINT ck_forecast_result_bounds CHECK (lower_bound >= 0 AND lower_bound <= expected_value AND expected_value <= upper_bound)
) ENGINE=InnoDB;

CREATE INDEX idx_forecast_results_park_type_date ON forecast_results(park_id, forecast_type, forecast_date);
