-- Supports the bounded quiet-hours release and calendar outbox existence queries.
CREATE INDEX IF NOT EXISTS idx_notifications_user_lifecycle
    ON notifications (user_id, lifecycle_status);

CREATE INDEX IF NOT EXISTS idx_outbox_type_aggregate
    ON outbox_events (event_type, aggregate_type, aggregate_id);
