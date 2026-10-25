-- ==========================================================================================
-- HIRRAPP MICROSERVICES MIGRATION: MODULE 17 — DISTRIBUTED TRANSACTIONS AND SAGA ORCHESTRATION
-- Migration: V64_1__saga_orchestration_foundation.sql
--
-- Scope:
-- 1. Creates saga_instances table tracking durable top-level Saga state and worker leases.
-- 2. Creates saga_step_executions table tracking individual local transactions and compensation states.
-- 3. Creates saga_execution_events table for append-only audit trail and operational accountability.
-- 4. Establishes unique constraints and performance indexes for zero-lock-wait concurrency.
-- 5. Preserves 100% backward compatibility with existing populated databases.
-- ==========================================================================================

-- 1. SAGA INSTANCES TABLE
CREATE TABLE IF NOT EXISTS saga_instances (
    id BIGSERIAL PRIMARY KEY,
    saga_id VARCHAR(100) NOT NULL,
    saga_type VARCHAR(100) NOT NULL,
    saga_version INT NOT NULL DEFAULT 1,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    current_step_index INT NOT NULL DEFAULT 0,
    tenant_id VARCHAR(128),
    correlation_id VARCHAR(128),
    causation_id VARCHAR(128),
    initiator VARCHAR(150),
    payload TEXT NOT NULL,
    current_failure_reason VARCHAR(1000),
    attempt_count INT NOT NULL DEFAULT 0,
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_saga_instance_id UNIQUE (saga_id)
)^^^

-- 2. SAGA STEP EXECUTIONS TABLE
CREATE TABLE IF NOT EXISTS saga_step_executions (
    id BIGSERIAL PRIMARY KEY,
    saga_id VARCHAR(100) NOT NULL,
    step_name VARCHAR(100) NOT NULL,
    step_sequence INT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(150) NOT NULL,
    step_result TEXT,
    failure_reason VARCHAR(1000),
    compensation_attempt_count INT NOT NULL DEFAULT 0,
    compensation_result TEXT,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_saga_step_seq UNIQUE (saga_id, step_sequence),
    CONSTRAINT uk_saga_step_idempotency UNIQUE (idempotency_key)
)^^^

-- 3. SAGA EXECUTION AUDIT EVENTS TABLE
CREATE TABLE IF NOT EXISTS saga_execution_events (
    id BIGSERIAL PRIMARY KEY,
    saga_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    step_name VARCHAR(100),
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 4. CONCURRENCY, LEASING, RETRIEVAL & RETENTION INDEXES
CREATE INDEX IF NOT EXISTS idx_saga_status_claim
    ON saga_instances (status, claim_until)^^^

CREATE INDEX IF NOT EXISTS idx_saga_type_created
    ON saga_instances (saga_type, created_at)^^^

CREATE INDEX IF NOT EXISTS idx_saga_tenant_status
    ON saga_instances (tenant_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_saga_correlation
    ON saga_instances (correlation_id)^^^

CREATE INDEX IF NOT EXISTS idx_saga_step_saga_id
    ON saga_step_executions (saga_id)^^^

CREATE INDEX IF NOT EXISTS idx_saga_step_status
    ON saga_step_executions (status)^^^

CREATE INDEX IF NOT EXISTS idx_saga_event_saga_time
    ON saga_execution_events (saga_id, created_at)^^^

CREATE INDEX IF NOT EXISTS idx_saga_event_type
    ON saga_execution_events (event_type)^^^
