-- V103_1__recruitment_transactional_outbox.sql
-- Module 29: Recruitment Transactional Outbox & Reliable Event Publishing Indexes

-- 1. High-throughput claiming index for pending/retryable outbox events
CREATE INDEX IF NOT EXISTS idx_outbox_events_recruitment_claim
    ON outbox_events (status, available_at, claim_until)
    WHERE status IN ('PENDING', 'FAILED');

-- 2. Tenant and aggregate lookup index for aggregate ordering & consistency verification
CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_agg
    ON outbox_events (tenant_id, aggregate_type, aggregate_id);

