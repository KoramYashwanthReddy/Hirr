-- V295_7: Module 93 - Background Job Processing, Retry Policies, Idempotency & Failure Recovery

CREATE TABLE IF NOT EXISTS support_background_jobs (
    job_id VARCHAR(64) PRIMARY KEY,
    job_type VARCHAR(100) NOT NULL,
    schema_version INT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    priority INT NOT NULL DEFAULT 50,
    payload_json TEXT NOT NULL,
    payload_checksum VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(255),
    tenant_id BIGINT,
    correlation_id VARCHAR(100),
    source_entity_type VARCHAR(64),
    source_entity_id VARCHAR(64),
    worker_id VARCHAR(100),
    lease_expiry TIMESTAMP WITH TIME ZONE,
    scheduled_at TIMESTAMP WITH TIME ZONE,
    next_attempt_at TIMESTAMP WITH TIME ZONE,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    terminal_failure_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    last_error_category VARCHAR(64),
    safe_error_summary VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100)
);

CREATE INDEX IF NOT EXISTS idx_sbj_status_eligible ON support_background_jobs(status, scheduled_at, next_attempt_at);
CREATE INDEX IF NOT EXISTS idx_sbj_lease ON support_background_jobs(worker_id, lease_expiry);
CREATE INDEX IF NOT EXISTS idx_sbj_tenant ON support_background_jobs(tenant_id);
CREATE INDEX IF NOT EXISTS idx_sbj_correlation ON support_background_jobs(correlation_id);
CREATE INDEX IF NOT EXISTS idx_sbj_type_status ON support_background_jobs(job_type, status);

CREATE UNIQUE INDEX IF NOT EXISTS uk_sbj_idempotency ON support_background_jobs(job_type, COALESCE(tenant_id, 0), idempotency_key)
WHERE idempotency_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS support_job_retry_policies (
    policy_id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    max_attempts INT NOT NULL DEFAULT 3,
    initial_delay_seconds BIGINT NOT NULL DEFAULT 5,
    backoff_multiplier DOUBLE PRECISION NOT NULL DEFAULT 2.0,
    max_delay_seconds BIGINT NOT NULL DEFAULT 3600,
    jitter_percent DOUBLE PRECISION NOT NULL DEFAULT 15.0,
    retryable_error_categories TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    version INT NOT NULL DEFAULT 1,
    description TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100),
    updated_by VARCHAR(100)
);

CREATE TABLE IF NOT EXISTS support_job_execution_history (
    history_id VARCHAR(64) PRIMARY KEY,
    job_id VARCHAR(64) NOT NULL REFERENCES support_background_jobs(job_id) ON DELETE CASCADE,
    attempt_number INT NOT NULL,
    worker_id VARCHAR(100) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITH TIME ZONE,
    outcome VARCHAR(32) NOT NULL,
    error_category VARCHAR(64),
    safe_error_summary VARCHAR(500),
    execution_duration_ms BIGINT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sjeh_job ON support_job_execution_history(job_id);

CREATE TABLE IF NOT EXISTS support_job_dead_letter (
    dead_letter_id VARCHAR(64) PRIMARY KEY,
    job_id VARCHAR(64) NOT NULL REFERENCES support_background_jobs(job_id) ON DELETE CASCADE,
    job_type VARCHAR(100) NOT NULL,
    tenant_id BIGINT,
    reason VARCHAR(255) NOT NULL,
    final_error_category VARCHAR(64),
    safe_error_summary VARCHAR(500),
    attempt_count INT NOT NULL,
    quarantined_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    requeued_at TIMESTAMP WITH TIME ZONE,
    requeued_by VARCHAR(100),
    requeue_reason VARCHAR(255)
);

CREATE INDEX IF NOT EXISTS idx_sjdl_job ON support_job_dead_letter(job_id);
CREATE INDEX IF NOT EXISTS idx_sjdl_tenant ON support_job_dead_letter(tenant_id);

CREATE TABLE IF NOT EXISTS support_job_audit_events (
    audit_id VARCHAR(64) PRIMARY KEY,
    action VARCHAR(64) NOT NULL,
    job_id VARCHAR(64) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    details TEXT,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sjae_job ON support_job_audit_events(job_id);

-- Seed Baseline Retry Policies
INSERT INTO support_job_retry_policies (
    policy_id, name, max_attempts, initial_delay_seconds, backoff_multiplier, max_delay_seconds, jitter_percent, retryable_error_categories, status, description, created_by
) VALUES
('SRP-DEFAULT', 'DEFAULT_EXPONENTIAL_BACKOFF', 3, 5, 2.0, 3600, 15.0, 'TIMEOUT,PROVIDER_UNAVAILABLE,CONNECTION_RESET,RATE_LIMITED,DATABASE_CONNECTIVITY', 'ACTIVE', 'Standard bounded exponential backoff for general background jobs.', 'SYSTEM'),
('SRP-NOTIFICATION', 'NOTIFICATION_DELIVERY_POLICY', 5, 2, 2.0, 1800, 10.0, 'TIMEOUT,PROVIDER_UNAVAILABLE,RATE_LIMITED', 'ACTIVE', 'High-frequency retry policy for support notifications.', 'SYSTEM'),
('SRP-SLA-CRITICAL', 'CRITICAL_SLA_BREACH_POLICY', 3, 1, 1.5, 300, 5.0, 'TIMEOUT,DATABASE_CONNECTIVITY', 'ACTIVE', 'Fast-retry policy for critical SLA breach checks.', 'SYSTEM')
ON CONFLICT (name) DO NOTHING;

