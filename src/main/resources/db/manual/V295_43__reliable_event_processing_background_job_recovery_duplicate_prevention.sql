-- =============================================================================
-- Module 129 — Reliable Event Processing, Background Job Recovery & Duplicate Prevention
-- Phase 26 — Continuous Compliance, Automated Auditing & Enterprise Governance
-- Flyway Database Migration: V295_43
-- =============================================================================

-- 1. Transactional Outbox Events
CREATE TABLE IF NOT EXISTS app_processing_outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    aggregate_type VARCHAR(64) NOT NULL,
    aggregate_id VARCHAR(64) NOT NULL,
    schema_version INT NOT NULL DEFAULT 1,
    payload_json TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    next_attempt_at TIMESTAMPTZ,
    last_error_category VARCHAR(64),
    last_error_message TEXT,
    claimed_by VARCHAR(128),
    lease_expires_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_app_proc_outbox_status ON app_processing_outbox_events(status, next_attempt_at);
CREATE INDEX IF NOT EXISTS idx_app_proc_outbox_agg ON app_processing_outbox_events(aggregate_type, aggregate_id);

-- 2. Consumer Inbox (Duplicate Prevention Ledger)
CREATE TABLE IF NOT EXISTS app_processing_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    consumer_id VARCHAR(100) NOT NULL,
    event_id VARCHAR(64) NOT NULL,
    handler_name VARCHAR(100) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PROCESSING',
    response_hash VARCHAR(64),
    tenant_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMPTZ,
    CONSTRAINT uq_proc_consumer_event UNIQUE (consumer_id, event_id, handler_name)
);

CREATE INDEX IF NOT EXISTS idx_app_proc_inbox_lookup ON app_processing_consumer_inbox(consumer_id, event_id);
CREATE INDEX IF NOT EXISTS idx_app_proc_inbox_tenant ON app_processing_consumer_inbox(tenant_id);

-- 3. Persistent Background Jobs
CREATE TABLE IF NOT EXISTS app_processing_background_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(64) UNIQUE NOT NULL,
    job_type VARCHAR(100) NOT NULL,
    business_operation_id VARCHAR(64),
    tenant_id BIGINT,
    priority INT NOT NULL DEFAULT 5,
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    next_attempt_at TIMESTAMPTZ,
    claimed_by VARCHAR(128),
    claim_token VARCHAR(64),
    lease_expires_at TIMESTAMPTZ,
    payload_json TEXT NOT NULL,
    payload_checksum VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(128),
    correlation_id VARCHAR(100),
    last_error_category VARCHAR(64),
    safe_error_summary VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ
);

CREATE INDEX IF NOT EXISTS idx_app_proc_job_queue ON app_processing_background_jobs(status, priority DESC, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_app_proc_job_tenant ON app_processing_background_jobs(tenant_id);
CREATE INDEX IF NOT EXISTS idx_app_proc_job_idem ON app_processing_background_jobs(idempotency_key);

-- 4. Job Execution Attempts History
CREATE TABLE IF NOT EXISTS app_processing_job_attempts (
    id BIGSERIAL PRIMARY KEY,
    attempt_id VARCHAR(64) UNIQUE NOT NULL,
    job_id VARCHAR(64) NOT NULL,
    attempt_number INT NOT NULL,
    worker_id VARCHAR(128) NOT NULL,
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    outcome VARCHAR(32) NOT NULL,
    error_category VARCHAR(64),
    error_message TEXT,
    duration_ms BIGINT,
    CONSTRAINT fk_app_proc_attempt_job FOREIGN KEY (job_id) REFERENCES app_processing_background_jobs(job_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_proc_attempt_job ON app_processing_job_attempts(job_id);

-- 5. Scheduled Task Locks & Catch-Up Metadata
CREATE TABLE IF NOT EXISTS app_processing_scheduled_locks (
    id BIGSERIAL PRIMARY KEY,
    lock_key VARCHAR(100) UNIQUE NOT NULL,
    task_name VARCHAR(100) NOT NULL,
    last_execution_start TIMESTAMPTZ,
    last_execution_end TIMESTAMPTZ,
    last_execution_status VARCHAR(32) NOT NULL DEFAULT 'IDLE',
    locked_by VARCHAR(128),
    lock_expires_at TIMESTAMPTZ,
    logical_period_key VARCHAR(64),
    missed_executions_count INT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_proc_sched_lock ON app_processing_scheduled_locks(lock_key);

-- 6. Dead-Letter Queue (DLQ)
CREATE TABLE IF NOT EXISTS app_processing_dead_letter (
    id BIGSERIAL PRIMARY KEY,
    dlq_id VARCHAR(64) UNIQUE NOT NULL,
    entity_type VARCHAR(32) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    failure_category VARCHAR(64) NOT NULL,
    failure_reason TEXT NOT NULL,
    sanitized_stack_summary TEXT,
    original_payload_json TEXT NOT NULL,
    replay_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    replayed_by VARCHAR(128),
    replayed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_proc_dlq_status ON app_processing_dead_letter(replay_status);
CREATE INDEX IF NOT EXISTS idx_app_proc_dlq_entity ON app_processing_dead_letter(entity_type, entity_id);

-- 7. Processing Cryptographic Audit Ledger
CREATE TABLE IF NOT EXISTS app_processing_audit_ledger (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    actor VARCHAR(128) NOT NULL,
    actor_role VARCHAR(64),
    sha256_checksum VARCHAR(64) NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_proc_audit_entity ON app_processing_audit_ledger(entity_id);

-- Baseline Seed Data for Verification
INSERT INTO app_processing_background_jobs (
    job_id, job_type, business_operation_id, tenant_id, priority,
    status, attempt_count, max_attempts, payload_json, payload_checksum,
    idempotency_key, correlation_id
) VALUES (
    'JOB-2026-BASELINE-01',
    'SUBSCRIPTION_RENEWAL_CHECK',
    'OP-SUB-RENEW-01',
    10,
    8,
    'SUCCEEDED',
    1,
    5,
    '{"subscriptionReference":"SUB-ENT-01","tenantId":10}',
    'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    'idem_sched_renew_01',
    'CORR-2026-0001'
) ON CONFLICT (job_id) DO NOTHING;

INSERT INTO app_processing_scheduled_locks (
    lock_key, task_name, last_execution_status, logical_period_key, missed_executions_count
) VALUES (
    'LOCK_NIGHTLY_FINANCIAL_RECONCILIATION',
    'NightlyFinancialReconciliationTask',
    'COMPLETED',
    '2026-11-15',
    0
) ON CONFLICT (lock_key) DO NOTHING;

