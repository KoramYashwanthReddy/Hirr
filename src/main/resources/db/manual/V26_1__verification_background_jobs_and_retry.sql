-- Module 26: Company Verification Background Jobs, Event Processing & Retry Management
-- Idempotent DDL script for PostgreSQL 18.4

CREATE TABLE IF NOT EXISTS verification_background_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(64) NOT NULL UNIQUE,
    job_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'QUEUED',
    priority INT NOT NULL DEFAULT 5,
    company_id BIGINT,
    reference_id VARCHAR(100),
    reference_type VARCHAR(64),
    payload_json TEXT,
    idempotency_key VARCHAR(255) UNIQUE,
    correlation_id VARCHAR(64),
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_token VARCHAR(64),
    lease_expires_at TIMESTAMP WITHOUT TIME ZONE,
    claimed_by VARCHAR(100),
    failure_category VARCHAR(50),
    failure_message TEXT,
    stack_trace TEXT,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_verif_job_id ON verification_background_jobs (job_id);
CREATE INDEX IF NOT EXISTS idx_verif_job_status_sched ON verification_background_jobs (status, scheduled_at);
CREATE INDEX IF NOT EXISTS idx_verif_job_status_lease ON verification_background_jobs (status, lease_expires_at);
CREATE INDEX IF NOT EXISTS idx_verif_job_company ON verification_background_jobs (company_id, created_at);
CREATE INDEX IF NOT EXISTS idx_verif_job_type_status ON verification_background_jobs (job_type, status);
CREATE INDEX IF NOT EXISTS idx_verif_job_idemp ON verification_background_jobs (idempotency_key);
