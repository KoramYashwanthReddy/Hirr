-- ============================================================================
-- V44_1__calendar_scalability_and_disaster_recovery.sql
-- HirrApp Calendar Module 25 — Scalability, Disaster Recovery & Operational Excellence
-- High-throughput composite indexes for high-volume scheduling, reminder claiming,
-- and disaster recovery verification
-- ============================================================================

-- Composite index for fast calendar event range queries filtering by status
CREATE INDEX IF NOT EXISTS idx_cal_events_comp_status_start
    ON calendar_events (calendar_id, status, start_time);

-- Composite index for high-throughput reminder claiming, retry scheduling, and recovery
CREATE INDEX IF NOT EXISTS idx_cal_reminders_status_retry
    ON calendar_reminders (status, remind_at, retry_count);

-- Composite index for participant lookup and attendance resolution
CREATE INDEX IF NOT EXISTS idx_cal_parts_event_status_email
    ON calendar_participants (event_id, status, email);

-- Index for external event mappings to accelerate sync conflict lookups
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_conn_provider_sync
    ON external_calendar_events (calendar_connection_id, external_event_id, sync_status);
