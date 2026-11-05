-- =============================================================================
-- Module 12: Notification Data Integrity, Tenant Isolation & Retention Indexes (V2)
-- Forward-compatible, additive schema evolution preserving existing records.
-- =============================================================================

-- 1. Composite index for tenant-scoped user notification retrieval and pagination
CREATE INDEX IF NOT EXISTS idx_notifications_tenant_user_created
    ON notifications (tenant_id, user_id, created_at);

-- 2. Composite index for expiration sweeps (active lifecycle states + expires_at)
CREATE INDEX IF NOT EXISTS idx_notifications_lifecycle_expires
    ON notifications (lifecycle_status, expires_at);

-- 3. Composite index for bounded-batch retention purge of terminal notifications
CREATE INDEX IF NOT EXISTS idx_notifications_retention_cleanup
    ON notifications (lifecycle_status, updated_at);

-- 4. Index for delivery record idempotency lookup and parent notification correlation
CREATE INDEX IF NOT EXISTS idx_deliv_rec_idempotency
    ON notification_delivery_records (idempotency_key);

CREATE INDEX IF NOT EXISTS idx_deliv_rec_notification_id
    ON notification_delivery_records (notification_id);

