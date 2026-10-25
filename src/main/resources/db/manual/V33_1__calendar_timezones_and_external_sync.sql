-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 11: TIME ZONES, EXTERNAL SYNC & PROVIDERS
-- Migration: V33_1__calendar_timezones_and_external_sync.sql
-- =========================================================================

-- 1. ALTER external_calendar_events to support calendar_events and advanced sync
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS event_id BIGINT;
ALTER TABLE external_calendar_events ALTER COLUMN interview_id DROP NOT NULL;
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS etag VARCHAR(255);
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS sync_direction VARCHAR(30) DEFAULT 'OUTBOUND';

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.table_constraints 
        WHERE constraint_name = 'fk_ext_cal_event' AND table_name = 'external_calendar_events'
    ) THEN
        ALTER TABLE external_calendar_events ADD CONSTRAINT fk_ext_cal_event FOREIGN KEY (event_id) REFERENCES calendar_events(id) ON DELETE CASCADE;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_ext_cal_events_event_id ON external_calendar_events (event_id);
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_sync_status ON external_calendar_events (sync_status);

-- 2. ALTER calendar_connections to support sync configuration, health and cursors
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_enabled BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS inbound_sync_enabled BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_interval_minutes INT DEFAULT 30;
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_error VARCHAR(1000);
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_attempt_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_error_category VARCHAR(100);
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS granted_scopes VARCHAR(500);
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_cursor VARCHAR(500);
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0;

-- 3. CREATE calendar_sync_history table
CREATE TABLE IF NOT EXISTS calendar_sync_history (
    id BIGSERIAL PRIMARY KEY,
    connection_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    direction VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    events_synced INT NOT NULL DEFAULT 0,
    events_failed INT NOT NULL DEFAULT 0,
    error_message VARCHAR(2000),
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_cal_sync_hist_conn FOREIGN KEY (connection_id) REFERENCES calendar_connections(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_sync_hist_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cal_sync_hist_conn ON calendar_sync_history (connection_id);
CREATE INDEX IF NOT EXISTS idx_cal_sync_hist_user ON calendar_sync_history (user_id);
CREATE INDEX IF NOT EXISTS idx_cal_sync_hist_started ON calendar_sync_history (started_at DESC);
