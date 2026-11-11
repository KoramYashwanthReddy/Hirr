-- ==========================================================================================
-- HIRRAPP REFERRAL ROADMAP — MODULE 93: BACKGROUND WORKER COORDINATION & RELIABLE CREDIT LIFECYCLE PROCESSING
-- Migration: V220_22__background_worker_coordination_and_credit_lifecycle_processing.sql
--
-- Scope:
-- 1. Creates worker_task_leases table to provide durable PostgreSQL-backed mutual exclusion,
--    worker leases, attempt counters, and monotonically increasing fencing tokens across instances.
-- 2. Indexes for high-throughput batch claiming, retry scheduling, and expired lease recovery.
-- 3. Ensures 100% backward compatibility with PostgreSQL and existing schemas.
-- ==========================================================================================

CREATE TABLE IF NOT EXISTS worker_task_leases (
    id BIGSERIAL PRIMARY KEY,
    task_key VARCHAR(128) NOT NULL,
    worker_type VARCHAR(64) NOT NULL,
    aggregate_type VARCHAR(64),
    aggregate_id BIGINT,
    tenant_id VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'READY',
    owner_instance_id VARCHAR(128),
    claim_token VARCHAR(64),
    fencing_token BIGINT NOT NULL DEFAULT 1,
    claimed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_expires_at TIMESTAMP WITHOUT TIME ZONE,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    last_error_category VARCHAR(64),
    last_error_message VARCHAR(1000),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_worker_task_lease_key UNIQUE (task_key)
);

-- 1. Index for worker lease retry and eligibility claiming
CREATE INDEX IF NOT EXISTS idx_worker_task_lease_status_retry
    ON worker_task_leases (status, next_retry_at);

-- 2. Index for expired lease discovery and recovery
CREATE INDEX IF NOT EXISTS idx_worker_task_lease_status_expiry
    ON worker_task_leases (status, lease_expires_at);

-- 3. Index for worker type and aggregate correlation
CREATE INDEX IF NOT EXISTS idx_worker_task_lease_type_agg
    ON worker_task_leases (worker_type, aggregate_type, aggregate_id);

-- 4. Table comments documenting invariants
COMMENT ON TABLE worker_task_leases IS 'Stores distributed worker task leases, fencing tokens, and execution states (Module 93)';

