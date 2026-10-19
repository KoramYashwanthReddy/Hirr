-- ============================================================
-- Module 29: Calendar Foundation, Database & Domain Architecture
-- ============================================================

-- 1. CALENDARS TABLE
CREATE TABLE IF NOT EXISTS calendars (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    scope VARCHAR(30) NOT NULL,
    owner_user_id BIGINT,
    company_id BIGINT,
    timezone VARCHAR(50) NOT NULL DEFAULT 'UTC',
    color VARCHAR(30) DEFAULT '#4F46E5',
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_calendars_owner_user FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_calendars_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_calendars_owner_user ON calendars (owner_user_id);
CREATE INDEX IF NOT EXISTS idx_calendars_company ON calendars (company_id);
CREATE INDEX IF NOT EXISTS idx_calendars_scope ON calendars (scope);
CREATE INDEX IF NOT EXISTS idx_calendars_owner_scope ON calendars (owner_user_id, scope);
CREATE INDEX IF NOT EXISTS idx_calendars_company_scope ON calendars (company_id, scope);

-- 2. CALENDAR EVENTS TABLE
CREATE TABLE IF NOT EXISTS calendar_events (
    id BIGSERIAL PRIMARY KEY,
    calendar_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(2000),
    event_type VARCHAR(40) NOT NULL,
    start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    end_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    is_all_day BOOLEAN NOT NULL DEFAULT FALSE,
    timezone VARCHAR(50) DEFAULT 'UTC',
    status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
    created_by_user_id BIGINT NOT NULL,
    interview_id BIGINT,
    location VARCHAR(500),
    meeting_link VARCHAR(1000),
    color VARCHAR(30),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_events_calendar FOREIGN KEY (calendar_id) REFERENCES calendars(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_events_creator FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_cal_events_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_cal_events_calendar_id ON calendar_events (calendar_id);
CREATE INDEX IF NOT EXISTS idx_cal_events_start_end ON calendar_events (start_time, end_time);
CREATE INDEX IF NOT EXISTS idx_cal_events_calendar_dates ON calendar_events (calendar_id, start_time, end_time);
CREATE INDEX IF NOT EXISTS idx_cal_events_interview_id ON calendar_events (interview_id);
CREATE INDEX IF NOT EXISTS idx_cal_events_created_by ON calendar_events (created_by_user_id);
CREATE INDEX IF NOT EXISTS idx_cal_events_status ON calendar_events (status);

-- 3. CALENDAR PARTICIPANTS TABLE
CREATE TABLE IF NOT EXISTS calendar_participants (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT NOT NULL,
    user_id BIGINT,
    email VARCHAR(150) NOT NULL,
    name VARCHAR(150),
    role VARCHAR(30) NOT NULL DEFAULT 'ATTENDEE',
    status VARCHAR(30) NOT NULL DEFAULT 'NEEDS_ACTION',
    invited_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    responded_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_parts_event FOREIGN KEY (event_id) REFERENCES calendar_events(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_parts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT uk_cal_parts_event_email UNIQUE (event_id, email)
);

CREATE INDEX IF NOT EXISTS idx_cal_parts_event_id ON calendar_participants (event_id);
CREATE INDEX IF NOT EXISTS idx_cal_parts_user_id ON calendar_participants (user_id);
CREATE INDEX IF NOT EXISTS idx_cal_parts_email ON calendar_participants (email);
CREATE INDEX IF NOT EXISTS idx_cal_parts_status ON calendar_participants (status);

-- 4. CALENDAR PERMISSIONS TABLE
CREATE TABLE IF NOT EXISTS calendar_permissions (
    id BIGSERIAL PRIMARY KEY,
    calendar_id BIGINT NOT NULL,
    grantee_user_id BIGINT,
    grantee_role VARCHAR(30),
    permission_level VARCHAR(30) NOT NULL,
    granted_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_perms_cal FOREIGN KEY (calendar_id) REFERENCES calendars(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_perms_grantee_user FOREIGN KEY (grantee_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_perms_granted_by FOREIGN KEY (granted_by_user_id) REFERENCES users(id),
    CONSTRAINT uk_cal_perms_cal_user UNIQUE (calendar_id, grantee_user_id)
);

CREATE INDEX IF NOT EXISTS idx_cal_perms_cal_id ON calendar_permissions (calendar_id);
CREATE INDEX IF NOT EXISTS idx_cal_perms_grantee_user ON calendar_permissions (grantee_user_id);
CREATE INDEX IF NOT EXISTS idx_cal_perms_level ON calendar_permissions (permission_level);
