-- ============================================================
-- Module 30 / Calendar Module 06: Event Recurrence, Lifecycle & Concurrency
-- ============================================================

ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_pattern VARCHAR(30) DEFAULT 'NONE';
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_interval INT DEFAULT 1;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_end_date TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_count INT;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_days_of_week VARCHAR(100);
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS parent_event_id BIGINT;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS is_recurring BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(500);

CREATE INDEX IF NOT EXISTS idx_cal_events_parent_event_id ON calendar_events (parent_event_id);
CREATE INDEX IF NOT EXISTS idx_cal_events_is_recurring ON calendar_events (is_recurring);
