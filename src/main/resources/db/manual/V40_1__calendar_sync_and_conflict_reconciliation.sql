-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 21: CALENDAR SYNCHRONIZATION & CONFLICT RECONCILIATION
-- =========================================================================

-- 1. Extend external_calendar_events with series, occurrence, retry, and optimistic versioning
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS external_series_id VARCHAR(100);
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS external_occurrence_id VARCHAR(100);
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS last_external_modified_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS retry_count INT NOT NULL DEFAULT 0;
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS next_retry_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_ext_cal_retry ON external_calendar_events (sync_status, next_retry_at);
CREATE INDEX IF NOT EXISTS idx_ext_cal_series ON external_calendar_events (external_series_id);

-- 2. Create calendar_sync_conflicts table
CREATE TABLE IF NOT EXISTS calendar_sync_conflicts (
    id BIGSERIAL PRIMARY KEY,
    connection_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    event_id BIGINT,
    interview_id BIGINT,
    provider VARCHAR(30) NOT NULL,
    external_calendar_id VARCHAR(255),
    external_event_id VARCHAR(255),
    conflict_type VARCHAR(50) NOT NULL,
    conflict_reason VARCHAR(500),
    internal_data TEXT,
    external_data TEXT,
    resolution_strategy VARCHAR(50) NOT NULL DEFAULT 'UNRESOLVED',
    resolution_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    resolved_by_user_id BIGINT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolution_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_conflict_conn FOREIGN KEY (connection_id) REFERENCES calendar_connections(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_conflict_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_conflict_event FOREIGN KEY (event_id) REFERENCES calendar_events(id) ON DELETE SET NULL,
    CONSTRAINT fk_cal_conflict_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL,
    CONSTRAINT fk_cal_conflict_resolver FOREIGN KEY (resolved_by_user_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_cal_conflict_user_status ON calendar_sync_conflicts (user_id, resolution_status);
CREATE INDEX IF NOT EXISTS idx_cal_conflict_conn ON calendar_sync_conflicts (connection_id);
CREATE INDEX IF NOT EXISTS idx_cal_conflict_event ON calendar_sync_conflicts (event_id);
CREATE INDEX IF NOT EXISTS idx_cal_conflict_interview ON calendar_sync_conflicts (interview_id);
CREATE INDEX IF NOT EXISTS idx_cal_conflict_created ON calendar_sync_conflicts (created_at DESC);
