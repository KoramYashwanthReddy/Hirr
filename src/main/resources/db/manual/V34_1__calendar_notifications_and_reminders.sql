-- V34_1__calendar_notifications_and_reminders.sql
-- Module 12: Calendar Notifications, Reminders & Background Job Processing

-- 1. Create table for persistent calendar reminders
CREATE TABLE IF NOT EXISTS calendar_reminders (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT REFERENCES calendar_events(id) ON DELETE CASCADE,
    interview_id BIGINT REFERENCES interviews(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    remind_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reminder_minutes_before INTEGER NOT NULL DEFAULT 15,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    channel VARCHAR(32) NOT NULL DEFAULT 'BOTH',
    retry_count INTEGER NOT NULL DEFAULT 0,
    max_retries INTEGER NOT NULL DEFAULT 3,
    last_attempt_at TIMESTAMP WITH TIME ZONE,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    sent_at TIMESTAMP WITH TIME ZONE,
    error_message TEXT,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    schedule_version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

-- Indexes for performance and bounded batch polling
CREATE INDEX IF NOT EXISTS idx_cal_rem_due ON calendar_reminders(status, remind_at, next_retry_at);
CREATE INDEX IF NOT EXISTS idx_cal_rem_event ON calendar_reminders(event_id, status);
CREATE INDEX IF NOT EXISTS idx_cal_rem_interview ON calendar_reminders(interview_id, status);
CREATE INDEX IF NOT EXISTS idx_cal_rem_user ON calendar_reminders(user_id);
CREATE UNIQUE INDEX IF NOT EXISTS uk_cal_rem_idempotency ON calendar_reminders(idempotency_key);

-- 2. Extend notification_preferences for calendar events & reminders
ALTER TABLE notification_preferences
    ADD COLUMN IF NOT EXISTS calendar_event_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS calendar_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    ADD COLUMN IF NOT EXISTS calendar_reminder_lead_time_minutes INTEGER NOT NULL DEFAULT 15;
