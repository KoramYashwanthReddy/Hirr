-- V35_1__calendar_video_meetings_and_locations.sql
-- Module 13: Video Meetings, Locations & Meeting Links

-- 1. Extend calendar_events table with meeting configuration & provider details
ALTER TABLE calendar_events
    ADD COLUMN IF NOT EXISTS meeting_mode VARCHAR(32) DEFAULT 'VIDEO',
    ADD COLUMN IF NOT EXISTS meeting_provider VARCHAR(32) DEFAULT 'MANUAL',
    ADD COLUMN IF NOT EXISTS meeting_status VARCHAR(32) DEFAULT 'CONFIRMED',
    ADD COLUMN IF NOT EXISTS conference_id VARCHAR(255),
    ADD COLUMN IF NOT EXISTS dial_in_number VARCHAR(64),
    ADD COLUMN IF NOT EXISTS dial_in_pin VARCHAR(32),
    ADD COLUMN IF NOT EXISTS meeting_instructions TEXT,
    ADD COLUMN IF NOT EXISTS provider_error VARCHAR(1000);

-- Indexes for meeting mode and provider lookups
CREATE INDEX IF NOT EXISTS idx_cal_ev_meeting_mode ON calendar_events(meeting_mode);
CREATE INDEX IF NOT EXISTS idx_cal_ev_meeting_prov ON calendar_events(meeting_provider);
CREATE INDEX IF NOT EXISTS idx_cal_ev_meeting_status ON calendar_events(meeting_status);

-- 2. Extend interviews table with matching meeting configuration & provider details
ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS meeting_mode VARCHAR(32) DEFAULT 'VIDEO',
    ADD COLUMN IF NOT EXISTS meeting_provider VARCHAR(32) DEFAULT 'MANUAL',
    ADD COLUMN IF NOT EXISTS meeting_status VARCHAR(32) DEFAULT 'CONFIRMED',
    ADD COLUMN IF NOT EXISTS conference_id VARCHAR(255),
    ADD COLUMN IF NOT EXISTS dial_in_number VARCHAR(64),
    ADD COLUMN IF NOT EXISTS dial_in_pin VARCHAR(32),
    ADD COLUMN IF NOT EXISTS meeting_instructions TEXT,
    ADD COLUMN IF NOT EXISTS provider_error VARCHAR(1000);

-- Indexes for interview meeting lookups
CREATE INDEX IF NOT EXISTS idx_interview_meeting_mode ON interviews(meeting_mode);
CREATE INDEX IF NOT EXISTS idx_interview_meeting_prov ON interviews(meeting_provider);
CREATE INDEX IF NOT EXISTS idx_interview_meeting_status ON interviews(meeting_status);
