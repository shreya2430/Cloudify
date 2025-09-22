CREATE TABLE IF NOT EXISTS health_checks (
                                             check_id BIGSERIAL PRIMARY KEY,
                                             check_datetime TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_health_checks_datetime ON health_checks (check_datetime);