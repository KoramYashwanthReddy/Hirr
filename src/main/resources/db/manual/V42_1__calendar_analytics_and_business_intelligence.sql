-- ============================================================================
-- V42_1__calendar_analytics_and_business_intelligence.sql
-- HirrApp Calendar Module 23 — Advanced Analytics, Reports & Business Intelligence
-- Indexes and optimization for analytics aggregation and reporting
-- ============================================================================

-- Index on interviews for interviewer workload and date-range queries
CREATE INDEX IF NOT EXISTS idx_interviews_interviewer_sched
    ON interviews (interviewer_id, scheduled_at);

-- Index on calendar_reminders for user-scoped delivery reporting
CREATE INDEX IF NOT EXISTS idx_cal_reminders_user_status_remind
    ON calendar_reminders (user_id, status, remind_at);

-- Index on calendar_sync_history for synchronization health aggregation
CREATE INDEX IF NOT EXISTS idx_cal_sync_hist_started_status
    ON calendar_sync_history (started_at, status);

-- Index on calendar_sync_conflicts for conflict resolution analytics
CREATE INDEX IF NOT EXISTS idx_cal_conflicts_status_created
    ON calendar_sync_conflicts (resolution_status, created_at);
