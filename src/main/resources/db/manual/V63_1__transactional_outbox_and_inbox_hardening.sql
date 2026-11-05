-- ==========================================================================================
-- HIRRAPP MICROSERVICES MIGRATION: MODULE 16 — TRANSACTIONAL OUTBOX, INBOX, AND RELIABILITY
-- Migration: V63_1__transactional_outbox_and_inbox_hardening.sql
--
-- Scope:
-- 1. Verifies/ensures outbox_events schema contains all CloudEvents and transaction metadata.
-- 2. Verifies/ensures outbox_consumer_inbox table enforces unique constraint (event_id, consumer_name).
-- 3. Adds dedicated composite indexes for high-throughput batch claiming, lease recovery, and retention purging.
-- 4. Preserves 100% backward compatibility with existing populated databases.
-- ==========================================================================================

-- 1. OUTBOX EVENTS ENVELOPE COLUMNS (Idempotent alterations)
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS causation_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS event_version INT NOT NULL DEFAULT 1^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS aggregate_version BIGINT^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS claim_token VARCHAR(64)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS claim_until TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS failure_reason VARCHAR(1000)^^^

-- 2. CONSUMER INBOX / DEDUPLICATION TABLE
CREATE TABLE IF NOT EXISTS outbox_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_consumer_inbox_event_consumer UNIQUE (event_id, consumer_name)
)^^^
ALTER TABLE outbox_consumer_inbox ALTER COLUMN processed_at DROP NOT NULL^^^

-- 3. PERFORMANCE, LEASING, RECOVERY & RETENTION INDEXES
-- Outbox claim query: findByStatusAndAvailableAtBeforeAndClaimUntilIsNullOrderByAvailableAtAsc
CREATE INDEX IF NOT EXISTS idx_outbox_events_status_claim_avail
    ON outbox_events (status, claim_until, available_at)^^^

-- Outbox tenant isolation & filtering
CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_status
    ON outbox_events (tenant_id, status)^^^

-- Outbox aggregate ordering & concurrency
CREATE INDEX IF NOT EXISTS idx_outbox_events_agg_ver
    ON outbox_events (aggregate_type, aggregate_id, aggregate_version)^^^

-- Outbox retention purge index (strictly for PROCESSED records older than cutoff)
CREATE INDEX IF NOT EXISTS idx_outbox_events_status_processed
    ON outbox_events (status, processed_at)^^^

-- Consumer inbox deduplication lookup
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_event
    ON outbox_consumer_inbox (event_id)^^^

-- Consumer inbox consumer and tenant time-series lookup
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_consumer_time
    ON outbox_consumer_inbox (consumer_name, processed_at)^^^

CREATE INDEX IF NOT EXISTS idx_consumer_inbox_tenant
    ON outbox_consumer_inbox (tenant_id, processed_at)^^^

-- Consumer inbox retention purge index
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_status_processed
    ON outbox_consumer_inbox (status, processed_at)^^^
