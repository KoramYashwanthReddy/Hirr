-- Module 24: Background Job and Scheduling Service, Reminders, Cancellation, Escalations & Stale-Job Recovery

CREATE TABLE IF NOT EXISTS scheduled_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_key VARCHAR(64) NOT NULL UNIQUE,
    job_type VARCHAR(64) NOT NULL,
    tenant_id BIGINT,
    recipient_id BIGINT NOT NULL,
    recipient_email VARCHAR(255),
    business_entity_id VARCHAR(128),
    business_entity_type VARCHAR(64),
    scheduled_time TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_attempt_time TIMESTAMP WITH TIME ZONE,
    lease_owner VARCHAR(128),
    lease_expires_at TIMESTAMP WITH TIME ZONE,
    fencing_token BIGINT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(150) UNIQUE,
    correlation_id VARCHAR(64),
    payload VARCHAR(2048),
    last_error VARCHAR(1000),
    last_error_category VARCHAR(64),
    escalated BOOLEAN NOT NULL DEFAULT FALSE,
    escalation_level INT NOT NULL DEFAULT 0,
    escalated_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    cancelled_by VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sched_jobs_claim ON scheduled_jobs (status, scheduled_time);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_retry_claim ON scheduled_jobs (status, next_attempt_time);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_lease_stale ON scheduled_jobs (status, lease_expires_at);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_tenant_recip ON scheduled_jobs (tenant_id, recipient_id, created_at);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_type ON scheduled_jobs (job_type, status);
CREATE INDEX IF NOT EXISTS idx_sched_jobs_biz_entity ON scheduled_jobs (business_entity_type, business_entity_id);

CREATE TABLE IF NOT EXISTS scheduled_job_executions (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL REFERENCES scheduled_jobs(id) ON DELETE CASCADE,
    attempt_number INT NOT NULL,
    worker_id VARCHAR(128) NOT NULL,
    fencing_token BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    finished_at TIMESTAMP WITH TIME ZONE,
    error_message VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sched_job_exec_job ON scheduled_job_executions (job_id, attempt_number);

