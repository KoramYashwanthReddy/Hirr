-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 15: SECURITY, PERFORMANCE & CONCURRENCY HARDENING
-- =========================================================================

-- 1. Idempotency Key for Calendar Events
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(255);
CREATE UNIQUE INDEX IF NOT EXISTS uk_cal_events_idempotency ON calendar_events (idempotency_key) WHERE idempotency_key IS NOT NULL;

-- 2. Performance indexes for scheduling, reminders, and synchronization
CREATE INDEX IF NOT EXISTS idx_cal_events_cal_times ON calendar_events (calendar_id, start_time, end_time);
CREATE INDEX IF NOT EXISTS idx_cal_reminders_status_remind ON calendar_reminders (status, remind_at);
CREATE INDEX IF NOT EXISTS idx_cal_participants_event_status ON calendar_participants (event_id, status);
CREATE INDEX IF NOT EXISTS idx_cal_conn_provider_status ON calendar_connections (provider, status);
