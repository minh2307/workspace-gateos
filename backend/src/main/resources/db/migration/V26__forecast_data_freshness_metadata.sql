ALTER TABLE forecast_requests
    ADD COLUMN data_through DATE NULL,
    ADD COLUMN warehouse_lag_days BIGINT NULL,
    ADD COLUMN qualifying_day_count INT NULL,
    ADD COLUMN forecast_method VARCHAR(80) NULL,
    ADD COLUMN explanation_provider VARCHAR(80) NULL;
