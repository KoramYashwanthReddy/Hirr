# Database Migration Specification — Section 79

## 1. Overview
Module 39 database migrations are appended to `src/main/resources/schema.sql` under Section 79, using the standard HirrApp statement delimiter `^^^`.

---

## 2. DDL Schema

```sql
-- ============================================================
-- 79. BACKGROUND JOB SCHEDULING & RETRY ORCHESTRATION ENGINE (MODULE 39)
-- ============================================================

-- 79.1 Durable Background Jobs Table
CREATE TABLE IF NOT EXISTS background_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(128) NOT NULL,
    job_type VARCHAR(100) NOT NULL,
    job_name VARCHAR(200),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    priority INT NOT NULL DEFAULT 5,
    aggregate_type VARCHAR(100),
    aggregate_id BIGINT,
    tenant_id VARCHAR(128),
    payload TEXT,
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    next_attempt_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    initial_delay_seconds INT NOT NULL DEFAULT 5,
    max_delay_seconds INT NOT NULL DEFAULT 3600,
    backoff_multiplier DOUBLE PRECISION NOT NULL DEFAULT 2.0,
    retry_jitter_seconds INT NOT NULL DEFAULT 3,
    claim_token VARCHAR(128),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    owner_worker_id VARCHAR(128),
    execution_version BIGINT NOT NULL DEFAULT 1,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    last_heartbeat_at TIMESTAMP WITHOUT TIME ZONE,
    error_category VARCHAR(100),
    failure_reason VARCHAR(1000),
    idempotency_key VARCHAR(150),
    correlation_id VARCHAR(128),
    cron_expression VARCHAR(100),
    recurring BOOLEAN NOT NULL DEFAULT FALSE,
    paused BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_background_jobs_job_id UNIQUE (job_id)
)^^^

-- 79.2 Background Job Execution History Table
CREATE TABLE IF NOT EXISTS background_job_executions (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(128) NOT NULL,
    attempt_number INT NOT NULL,
    worker_id VARCHAR(128),
    fencing_token BIGINT,
    status VARCHAR(30) NOT NULL,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    duration_ms BIGINT,
    error_category VARCHAR(100),
    error_details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 79.3 Background Job Definitions (Recurring Schedule Metadata) Table
CREATE TABLE IF NOT EXISTS background_job_definitions (
    id BIGSERIAL PRIMARY KEY,
    job_type VARCHAR(100) NOT NULL,
    job_name VARCHAR(200) NOT NULL,
    description VARCHAR(500),
    cron_expression VARCHAR(100),
    fixed_delay_seconds BIGINT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    max_attempts INT NOT NULL DEFAULT 5,
    timeout_seconds INT NOT NULL DEFAULT 300,
    last_run_at TIMESTAMP WITHOUT TIME ZONE,
    next_run_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_bg_job_definitions_type UNIQUE (job_type)
)^^^

-- 79.4 Performance, Lease Claiming, and Operational Indexes
CREATE INDEX IF NOT EXISTS idx_bg_jobs_status_next_attempt ON background_jobs (status, next_attempt_at)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_type_status ON background_jobs (job_type, status)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_tenant_status ON background_jobs (tenant_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_claim_lease ON background_jobs (status, claim_until)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_idempotency ON background_jobs (idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_agg ON background_jobs (aggregate_type, aggregate_id)^^^
CREATE INDEX IF NOT EXISTS idx_bg_exec_job_attempt ON background_job_executions (job_id, attempt_number)^^^
CREATE INDEX IF NOT EXISTS idx_bg_exec_created ON background_job_executions (created_at DESC)^^^
```
