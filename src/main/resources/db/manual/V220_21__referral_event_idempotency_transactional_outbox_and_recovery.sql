-- ==========================================================================================
-- HIRRAPP REFERRAL ROADMAP — MODULE 92: REFERRAL EVENT IDEMPOTENCY, TRANSACTIONAL OUTBOX & RECOVERY
-- Migration: V220_21__referral_event_idempotency_transactional_outbox_and_recovery.sql
--
-- Scope:
-- 1. Creates composite indexes on outbox_events for referral and credit lifecycle batch dispatch.
-- 2. Optimizes consumer inbox unique index and consumer lookup performance.
-- 3. Ensures 100% backward compatibility with PostgreSQL and existing schemas.
-- ==========================================================================================

-- 1. Index for referral event type and dispatch scheduling
CREATE INDEX IF NOT EXISTS idx_outbox_events_ref_status_avail
    ON outbox_events (event_type, status, available_at);

-- 2. Index for tenant and aggregate correlation in referral domain operations
CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_agg
    ON outbox_events (tenant_id, aggregate_type, aggregate_id);

-- 3. Index for high-throughput consumer deduplication checks
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_consumer_event
    ON outbox_consumer_inbox (consumer_name, event_id);

-- 4. Comment metadata documenting Module 92 outbox invariants
COMMENT ON TABLE outbox_events IS 'Stores transactional outbox domain events committed atomically with business transactions (Module 92)';
COMMENT ON TABLE outbox_consumer_inbox IS 'Enforces consumer idempotency and prevents duplicate side effects from at-least-once outbox deliveries (Module 92)';

