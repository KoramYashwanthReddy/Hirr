-- ============================================================
-- Module 32 / Calendar Module 10: Rescheduling, Cancellation & Attendance Management
-- ============================================================

-- 1. CALENDAR EVENTS AUDIT & LIFECYCLE COLUMNS
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP WITHOUT TIME ZONE;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS cancelled_by_user_id BIGINT;
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS rescheduled_count INT NOT NULL DEFAULT 0;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_cal_events_cancelled_by'
    ) THEN
        ALTER TABLE calendar_events ADD CONSTRAINT fk_cal_events_cancelled_by FOREIGN KEY (cancelled_by_user_id) REFERENCES users(id) ON DELETE SET NULL;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_cal_events_cancelled_by ON calendar_events (cancelled_by_user_id);
CREATE INDEX IF NOT EXISTS idx_cal_events_cancelled_at ON calendar_events (cancelled_at);

-- 2. CALENDAR EVENT RESCHEDULE HISTORY TABLE
CREATE TABLE IF NOT EXISTS calendar_event_reschedule_history (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL,
    interview_id BIGINT,
    previous_start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    previous_end_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    new_start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    new_end_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    previous_timezone VARCHAR(50),
    new_timezone VARCHAR(50),
    reason VARCHAR(500),
    rescheduled_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cerh_event FOREIGN KEY (event_id) REFERENCES calendar_events(id) ON DELETE CASCADE,
    CONSTRAINT fk_cerh_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL,
    CONSTRAINT fk_cerh_rescheduled_by FOREIGN KEY (rescheduled_by_user_id) REFERENCES users(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_cerh_event_id ON calendar_event_reschedule_history (event_id);
CREATE INDEX IF NOT EXISTS idx_cerh_interview_id ON calendar_event_reschedule_history (interview_id);
CREATE INDEX IF NOT EXISTS idx_cerh_created_at ON calendar_event_reschedule_history (created_at);

-- 3. EVENT ATTENDANCE TABLE
CREATE TABLE IF NOT EXISTS event_attendances (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL,
    participant_id BIGINT,
    user_id BIGINT,
    email VARCHAR(150) NOT NULL,
    name VARCHAR(150),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    check_in_time TIMESTAMP WITHOUT TIME ZONE,
    check_out_time TIMESTAMP WITHOUT TIME ZONE,
    notes VARCHAR(1000),
    absence_reason VARCHAR(500),
    recorded_by_user_id BIGINT,
    recorded_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_att_event FOREIGN KEY (event_id) REFERENCES calendar_events(id) ON DELETE CASCADE,
    CONSTRAINT fk_att_participant FOREIGN KEY (participant_id) REFERENCES calendar_participants(id) ON DELETE CASCADE,
    CONSTRAINT fk_att_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_att_recorded_by FOREIGN KEY (recorded_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT uk_event_attendances_event_email UNIQUE (event_id, email)
);

CREATE INDEX IF NOT EXISTS idx_event_attendances_event_id ON event_attendances (event_id);
CREATE INDEX IF NOT EXISTS idx_event_attendances_participant_id ON event_attendances (participant_id);
CREATE INDEX IF NOT EXISTS idx_event_attendances_status ON event_attendances (status);
CREATE INDEX IF NOT EXISTS idx_event_attendances_user_id ON event_attendances (user_id);

-- 4. EVENT ATTENDANCE HISTORY TABLE
CREATE TABLE IF NOT EXISTS event_attendance_history (
    id BIGSERIAL PRIMARY KEY,
    attendance_id BIGINT NOT NULL,
    event_id BIGINT NOT NULL,
    participant_id BIGINT,
    previous_status VARCHAR(30),
    new_status VARCHAR(30) NOT NULL,
    changed_by_user_id BIGINT NOT NULL,
    changed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reason VARCHAR(500),
    CONSTRAINT fk_eah_attendance FOREIGN KEY (attendance_id) REFERENCES event_attendances(id) ON DELETE CASCADE,
    CONSTRAINT fk_eah_event FOREIGN KEY (event_id) REFERENCES calendar_events(id) ON DELETE CASCADE,
    CONSTRAINT fk_eah_participant FOREIGN KEY (participant_id) REFERENCES calendar_participants(id) ON DELETE SET NULL,
    CONSTRAINT fk_eah_changed_by FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_eah_attendance_id ON event_attendance_history (attendance_id);
CREATE INDEX IF NOT EXISTS idx_eah_event_id ON event_attendance_history (event_id);
CREATE INDEX IF NOT EXISTS idx_eah_changed_at ON event_attendance_history (changed_at);
