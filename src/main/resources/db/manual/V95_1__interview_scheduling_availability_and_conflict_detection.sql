-- ==============================================================================
-- MODULE 21: INTERVIEW SCHEDULING, AVAILABILITY & CONFLICT DETECTION
-- Migration: V95_1__interview_scheduling_availability_and_conflict_detection.sql
-- ==============================================================================

-- 1. Alter interviews table to add timezone and cancellation_reason
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS timezone VARCHAR(50) DEFAULT 'UTC';
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(1000);

-- 2. Alter interview_status_history table to add status change reason
ALTER TABLE interview_status_history ADD COLUMN IF NOT EXISTS reason VARCHAR(1000);

-- 3. Composite index for time-zone aware scheduling queries
CREATE INDEX IF NOT EXISTS idx_interviews_scheduled_tz ON interviews(scheduled_at, timezone);

