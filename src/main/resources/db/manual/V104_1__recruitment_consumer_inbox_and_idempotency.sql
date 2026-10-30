-- V104_1__recruitment_consumer_inbox_and_idempotency.sql
-- Module 30: Recruitment Inter-Service Messaging, Idempotency & Event Processing

-- 1. Ensure composite operational indexes for fast status filtering & quarantine management
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_tenant_status
    ON outbox_consumer_inbox (tenant_id, status);

CREATE INDEX IF NOT EXISTS idx_consumer_inbox_status_started
    ON outbox_consumer_inbox (status, processing_started_at);

-- 2. Index for dead-letter and retry recovery queries
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_retry_lease
    ON outbox_consumer_inbox (status, lease_until, attempt_count)
    WHERE status IN ('PROCESSING', 'RETRY_PENDING', 'QUARANTINED', 'DEAD_LETTER');

