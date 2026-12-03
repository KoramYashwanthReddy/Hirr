CREATE TABLE IF NOT EXISTS iam_verification_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL,
    environment_id VARCHAR(80) NOT NULL,
    profile VARCHAR(80) NOT NULL,
    status VARCHAR(32) NOT NULL,
    triggered_by VARCHAR(160) NOT NULL,
    summary VARCHAR(1000) NOT NULL,
    checks_json TEXT NOT NULL,
    started_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT uk_iam_verification_run_id UNIQUE (run_id),
    CONSTRAINT chk_iam_verification_status CHECK (status IN ('PASS', 'PARTIAL', 'BLOCKED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_iam_verification_runs_started
    ON iam_verification_runs (started_at DESC, id DESC);
