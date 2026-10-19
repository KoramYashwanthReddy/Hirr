-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 19: ADVANCED CALENDAR VIEWS & PERSONALIZATION
-- Migration: V38_1__calendar_views_and_personalization.sql
-- =========================================================================

-- 1. CALENDAR USER PREFERENCES TABLE
CREATE TABLE IF NOT EXISTS calendar_user_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    default_view VARCHAR(30) NOT NULL DEFAULT 'MONTH',
    week_start_day VARCHAR(20) NOT NULL DEFAULT 'MONDAY',
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    working_hours_start TIME NOT NULL DEFAULT '09:00:00',
    working_hours_end TIME NOT NULL DEFAULT '17:00:00',
    show_weekends BOOLEAN NOT NULL DEFAULT TRUE,
    compact_density BOOLEAN NOT NULL DEFAULT FALSE,
    default_landing_date VARCHAR(30) NOT NULL DEFAULT 'TODAY',
    highlight_conflicts BOOLEAN NOT NULL DEFAULT TRUE,
    show_declined_events BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_user_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cal_user_pref_user_id ON calendar_user_preferences (user_id);

-- 2. CALENDAR EVENTS ADDITIONAL SEARCH & VIEW INDEXES
CREATE INDEX IF NOT EXISTS idx_cal_events_meeting_mode ON calendar_events (meeting_mode);
CREATE INDEX IF NOT EXISTS idx_cal_events_status_start ON calendar_events (status, start_time);
