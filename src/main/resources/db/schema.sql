-- ============================================================
-- CAREERTRACK - PRODUCTION POSTGRESQL DDL SCHEMA
-- Module 10: Database & Persistence
-- ============================================================

-- 1. USERS TABLE
CREATE TABLE IF NOT EXISTS users (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100),
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    email VARCHAR(100) NOT NULL,
    password VARCHAR(255) NOT NULL,
    security_profile JSONB NOT NULL DEFAULT '{}'::jsonb,
    failed_auth_count INTEGER NOT NULL DEFAULT 0,
    locked_until TIMESTAMP WITHOUT TIME ZONE,
    last_authenticated_at TIMESTAMP WITHOUT TIME ZONE,
    role VARCHAR(50) NOT NULL DEFAULT 'USER',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT chk_users_failed_auth_count_nonnegative CHECK (failed_auth_count >= 0)
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_email ON users (email)^^^
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check^^^
ALTER TABLE users ALTER COLUMN role TYPE VARCHAR(50)^^^

-- 2. JOB APPLICATIONS TABLE
CREATE TABLE IF NOT EXISTS job_applications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    company_name VARCHAR(100) NOT NULL,
    job_title VARCHAR(100) NOT NULL,
    job_url VARCHAR(500),
    location VARCHAR(100),
    employment_type VARCHAR(30),
    salary NUMERIC(15, 2),
    applied_date DATE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'APPLIED',
    notes VARCHAR(2000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_applications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_job_applications_salary CHECK (salary IS NULL OR salary >= 0)
)^^^

CREATE INDEX IF NOT EXISTS idx_job_applications_user_id ON job_applications (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_user_created ON job_applications (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_user_status ON job_applications (user_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_created_at ON job_applications (created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_company ON job_applications (company_name)^^^

-- 3. APPLICATION STATUS HISTORY TABLE
CREATE TABLE IF NOT EXISTS application_status_history (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30) NOT NULL,
    changed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    changed_by_user_id BIGINT,
    CONSTRAINT fk_app_status_hist_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_app_status_hist_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_status_history_app_id ON application_status_history (application_id)^^^
CREATE INDEX IF NOT EXISTS idx_status_history_app_changed ON application_status_history (application_id, changed_at ASC)^^^
CREATE INDEX IF NOT EXISTS idx_status_history_changed_at ON application_status_history (changed_at DESC)^^^

-- 4. INTERVIEWS TABLE
CREATE TABLE IF NOT EXISTS interviews (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    round VARCHAR(30) NOT NULL,
    interview_type VARCHAR(30) NOT NULL,
    stage VARCHAR(100),
    meeting_platform VARCHAR(100),
    interview_title VARCHAR(200),
    status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    duration_minutes INTEGER NOT NULL,
    location VARCHAR(500),
    meeting_link VARCHAR(1000),
    interviewer_name VARCHAR(150),
    interviewer_email VARCHAR(150),
    description VARCHAR(2000),
    key_focus_areas VARCHAR(2000),
    additional_interviewers_json VARCHAR(2000),
    notes VARCHAR(2000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_interviews_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT chk_interviews_duration CHECK (duration_minutes >= 15 AND duration_minutes <= 480)
)^^^

ALTER TABLE interviews ADD COLUMN IF NOT EXISTS interview_title VARCHAR(200)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS stage VARCHAR(100)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS meeting_platform VARCHAR(100)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS description VARCHAR(2000)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS key_focus_areas VARCHAR(2000)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS additional_interviewers_json VARCHAR(2000)^^^

CREATE INDEX IF NOT EXISTS idx_interviews_application_id ON interviews (application_id)^^^
CREATE INDEX IF NOT EXISTS idx_interviews_scheduled_at ON interviews (scheduled_at ASC)^^^
CREATE INDEX IF NOT EXISTS idx_interviews_status ON interviews (status)^^^
CREATE INDEX IF NOT EXISTS idx_interviews_app_scheduled ON interviews (application_id, scheduled_at ASC)^^^
CREATE INDEX IF NOT EXISTS idx_interviews_status_scheduled ON interviews (status, scheduled_at ASC)^^^

-- 5. INTERVIEW STATUS HISTORY TABLE
CREATE TABLE IF NOT EXISTS interview_status_history (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30) NOT NULL,
    changed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    changed_by_user_id BIGINT,
    CONSTRAINT fk_interview_status_hist_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_interview_status_hist_user FOREIGN KEY (changed_by_user_id) REFERENCES users(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_interview_status_hist_interview_id ON interview_status_history (interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_interview_status_hist_int_changed ON interview_status_history (interview_id, changed_at ASC)^^^
CREATE INDEX IF NOT EXISTS idx_interview_status_hist_changed_at ON interview_status_history (changed_at DESC)^^^

-- 6. NOTIFICATIONS TABLE
CREATE TABLE IF NOT EXISTS notifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    type VARCHAR(50) NOT NULL,
    title VARCHAR(200) NOT NULL,
    message VARCHAR(2000) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'UNREAD',
    related_resource_type VARCHAR(50),
    related_resource_id BIGINT,
    idempotency_key VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

ALTER TABLE notifications ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(255)^^^
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_related_resource_type_check^^^
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_type_check^^^
ALTER TABLE notifications DROP CONSTRAINT IF EXISTS notifications_status_check^^^

CREATE INDEX IF NOT EXISTS idx_notifications_user_id ON notifications (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_notifications_user_status_created ON notifications (user_id, status, created_at DESC)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_notifications_idempotency ON notifications (idempotency_key) WHERE idempotency_key IS NOT NULL^^^

-- 7. NOTIFICATION PREFERENCES TABLE
CREATE TABLE IF NOT EXISTS notification_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_status_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    general_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    in_app_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    verification_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    deadline_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_notification_pref_user UNIQUE (user_id)
)^^^

ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS email_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS in_app_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS verification_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS deadline_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE^^^

CREATE INDEX IF NOT EXISTS idx_notification_pref_user_id ON notification_preferences (user_id)^^^

-- 8. EMAIL MESSAGES TABLE
CREATE TABLE IF NOT EXISTS email_messages (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    email_type VARCHAR(50) NOT NULL,
    recipient_email VARCHAR(255) NOT NULL,
    recipient_name VARCHAR(150),
    subject VARCHAR(250) NOT NULL,
    template_code VARCHAR(100),
    rendered_body TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'QUEUED',
    provider_message_id VARCHAR(255),
    attempt_count INTEGER NOT NULL DEFAULT 0,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    next_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    sent_at TIMESTAMP WITHOUT TIME ZONE,
    failed_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    related_resource_type VARCHAR(50),
    related_resource_id BIGINT,
    idempotency_key VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_messages_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

ALTER TABLE email_messages DROP CONSTRAINT IF EXISTS email_messages_email_type_check^^^
ALTER TABLE email_messages ADD COLUMN IF NOT EXISTS next_attempt_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_email_messages_user_created ON email_messages (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_email_messages_user_status_created ON email_messages (user_id, status, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_email_messages_user_type_created ON email_messages (user_id, email_type, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_email_messages_status_created ON email_messages (status, created_at ASC)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_email_messages_idempotency ON email_messages (idempotency_key) WHERE idempotency_key IS NOT NULL^^^

-- 9. CALENDAR CONNECTIONS TABLE
CREATE TABLE IF NOT EXISTS calendar_connections (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    provider VARCHAR(30) NOT NULL,
    provider_account_id VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'CONNECTED',
    access_token TEXT,
    refresh_token TEXT,
    token_expires_at TIMESTAMP WITHOUT TIME ZONE,
    selected_calendar_id VARCHAR(255) DEFAULT 'primary',
    selected_calendar_name VARCHAR(255) DEFAULT 'Primary Calendar',
    last_synced_at TIMESTAMP WITHOUT TIME ZONE,
    sync_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    inbound_sync_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    sync_interval_minutes INT DEFAULT 30,
    last_sync_error VARCHAR(1000),
    last_sync_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    last_sync_error_category VARCHAR(100),
    granted_scopes VARCHAR(500),
    sync_cursor VARCHAR(500),
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_conn_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_conn_user_id ON calendar_connections (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_conn_user_provider ON calendar_connections (user_id, provider)^^^
CREATE INDEX IF NOT EXISTS idx_cal_conn_user_status ON calendar_connections (user_id, status)^^^

-- 10. EXTERNAL CALENDAR EVENTS TABLE
CREATE TABLE IF NOT EXISTS external_calendar_events (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    interview_id BIGINT NOT NULL,
    calendar_connection_id BIGINT NOT NULL,
    provider VARCHAR(30) NOT NULL,
    external_calendar_id VARCHAR(255),
    external_event_id VARCHAR(255),
    sync_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    last_synced_at TIMESTAMP WITHOUT TIME ZONE,
    last_sync_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ext_cal_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_ext_cal_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_ext_cal_conn FOREIGN KEY (calendar_connection_id) REFERENCES calendar_connections(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_ext_cal_events_user_interview ON external_calendar_events (user_id, interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_conn_event ON external_calendar_events (calendar_connection_id, external_event_id)^^^
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_interview_id ON external_calendar_events (interview_id)^^^

-- 11. OAUTH STATES TABLE
CREATE TABLE IF NOT EXISTS oauth_states (
    id BIGSERIAL PRIMARY KEY,
    state VARCHAR(255) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    provider VARCHAR(30) NOT NULL,
    redirect_uri VARCHAR(1000),
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_oauth_states_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_oauth_states_state ON oauth_states (state)^^^
CREATE INDEX IF NOT EXISTS idx_oauth_states_expires_at ON oauth_states (expires_at)^^^

-- 12. OUTBOX EVENTS TABLE
CREATE TABLE IF NOT EXISTS outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL UNIQUE,
    event_type VARCHAR(50) NOT NULL,
    aggregate_type VARCHAR(50) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    user_id BIGINT,
    payload TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    available_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_outbox_events_status_avail ON outbox_events (status, available_at)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_type_created ON outbox_events (event_type, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_event_id ON outbox_events (event_id)^^^

-- 13. AUTOMATION RULES TABLE
CREATE TABLE IF NOT EXISTS automation_rules (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    priority INT NOT NULL DEFAULT 10,
    conditions TEXT,
    action_config TEXT,
    owner_user_id BIGINT,
    workflow_version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE IF EXISTS automation_rules
    ADD COLUMN IF NOT EXISTS workflow_version INT NOT NULL DEFAULT 1^^^

CREATE INDEX IF NOT EXISTS idx_auto_rules_event_enabled ON automation_rules (event_type, enabled)^^^
CREATE INDEX IF NOT EXISTS idx_auto_rules_owner ON automation_rules (owner_user_id, enabled)^^^

-- 14. AUTOMATION EXECUTIONS TABLE
CREATE TABLE IF NOT EXISTS automation_executions (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    rule_id BIGINT NOT NULL,
    workflow_version INT,
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    action_type VARCHAR(50) NOT NULL,
    user_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_auto_exec_event_rule_action UNIQUE (event_id, rule_id, action_type)
)^^^

CREATE INDEX IF NOT EXISTS idx_auto_exec_status_next_attempt ON automation_executions (status, next_attempt_at)^^^
CREATE INDEX IF NOT EXISTS idx_auto_exec_event_id ON automation_executions (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_auto_exec_user_created ON automation_executions (user_id, created_at)^^^

-- 15. COMPANIES TABLE
CREATE TABLE IF NOT EXISTS companies (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(255) NOT NULL,
    domain VARCHAR(255) NOT NULL,
    website VARCHAR(255),
    industry VARCHAR(255),
    company_size VARCHAR(255),
    email VARCHAR(255),
    phone VARCHAR(255),
    address VARCHAR(255),
    country VARCHAR(255),
    state VARCHAR(255),
    city VARCHAR(255),
    postal_code VARCHAR(50),
    description VARCHAR(2000),
    contact_person_name VARCHAR(255),
    contact_job_title VARCHAR(255),
    contact_email VARCHAR(255),
    contact_phone VARCHAR(255),
    send_direct_message BOOLEAN DEFAULT TRUE,
    status VARCHAR(255) DEFAULT 'ACTIVE',
    verification VARCHAR(255) DEFAULT 'VERIFIED',
    deleted BOOLEAN DEFAULT FALSE,
    deleted_at TIMESTAMP WITHOUT TIME ZONE,
    admin_notes VARCHAR(1000),
    members_count INTEGER DEFAULT 1,
    jobs_count INTEGER DEFAULT 0,
    legal_registered_name VARCHAR(255),
    business_registration_no VARCHAR(100),
    tax_id_ein VARCHAR(100),
    founded_year INTEGER,
    company_type VARCHAR(100),
    social_linkedin VARCHAR(255),
    social_twitter VARCHAR(255),
    social_github VARCHAR(255),
    social_instagram VARCHAR(255),
    social_youtube VARCHAR(255),
    tagline VARCHAR(500),
    logo_url VARCHAR(255),
    banner_url TEXT,
    risk_score INTEGER DEFAULT 0,
    risk_level VARCHAR(20) DEFAULT 'LOW',
    verification_status VARCHAR(50) DEFAULT 'DRAFT',
    annual_hiring_volume VARCHAR(100),
    primary_hiring_regions VARCHAR(255),
    expected_recruiters INTEGER DEFAULT 1,
    expected_interviewers INTEGER DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE companies ADD COLUMN IF NOT EXISTS postal_code VARCHAR(50)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS logo_url VARCHAR(255)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS banner_url TEXT^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS tagline VARCHAR(500)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_instagram VARCHAR(255)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_youtube VARCHAR(255)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted BOOLEAN DEFAULT FALSE^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE^^^

-- 16. COMPANY MEMBERS TABLE
CREATE TABLE IF NOT EXISTS company_members (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    role VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    invited_by_user_id BIGINT,
    department VARCHAR(100),
    department_id BIGINT,
    title VARCHAR(100),
    work_email VARCHAR(150),
    employment_type VARCHAR(50),
    reports_to_member_id BIGINT,
    phone VARCHAR(30),
    location VARCHAR(100),
    time_zone VARCHAR(50),
    about TEXT,
    access_type VARCHAR(30) DEFAULT 'FULL',
    permissions TEXT,
    linkedin_url VARCHAR(255),
    twitter_url VARCHAR(255),
    github_url VARCHAR(255),
    website_url VARCHAR(255),
    experience VARCHAR(255),
    skills TEXT,
    emergency_contact_name VARCHAR(255),
    emergency_contact_phone VARCHAR(255),
    emergency_contact_relation VARCHAR(255),
    last_active TIMESTAMP WITHOUT TIME ZONE,
    joined_at TIMESTAMP WITHOUT TIME ZONE,
    removed_at TIMESTAMP WITHOUT TIME ZONE,
    removed_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_members_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_members_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_members_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT uk_company_members_user_company UNIQUE (user_id, company_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_company_members_company_id ON company_members (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_user_id ON company_members (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_role ON company_members (role)^^^

-- Ensure existing company_members tables receive all required columns
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS department VARCHAR(100)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS department_id BIGINT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS title VARCHAR(100)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS work_email VARCHAR(150)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS employment_type VARCHAR(50)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS reports_to_member_id BIGINT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS phone VARCHAR(30)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS location VARCHAR(100)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS time_zone VARCHAR(50)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS about TEXT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS access_type VARCHAR(30) DEFAULT 'FULL'^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS permissions TEXT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS linkedin_url VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS twitter_url VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS github_url VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS website_url VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS experience VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS skills TEXT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_name VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_phone VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_relation VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS last_active TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS removed_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS removed_by_user_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_company_members_dept_id ON company_members (department_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_reports_to ON company_members (reports_to_member_id)^^^

-- 16B. DEPARTMENTS TABLE
CREATE TABLE IF NOT EXISTS departments (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    code VARCHAR(10) NOT NULL,
    description TEXT,
    division VARCHAR(100),
    cost_center VARCHAR(50),
    department_head_id BIGINT,
    secondary_head_id BIGINT,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    hiring_quota INTEGER NOT NULL DEFAULT 0,
    budget_code VARCHAR(50),
    location VARCHAR(100),
    work_mode VARCHAR(20) DEFAULT 'HYBRID',
    visible_to_team_members BOOLEAN NOT NULL DEFAULT TRUE,
    restrict_job_creation BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_departments_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_departments_head FOREIGN KEY (department_head_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_departments_secondary_head FOREIGN KEY (secondary_head_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT uk_company_department_code UNIQUE (company_id, code)
)^^^

CREATE INDEX IF NOT EXISTS idx_departments_company_id ON departments (company_id)^^^

-- 16C. USER PREFERENCES TABLE
CREATE TABLE IF NOT EXISTS user_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    locale VARCHAR(16) NOT NULL DEFAULT 'en-US',
    date_format VARCHAR(20) NOT NULL DEFAULT 'YYYY_MM_DD',
    time_format VARCHAR(20) NOT NULL DEFAULT 'TWENTY_FOUR_HOUR',
    week_start_day VARCHAR(20) NOT NULL DEFAULT 'MONDAY',
    notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_status_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    general_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    application_status_email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_reminder_email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    general_email_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    realtime_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    calendar_sync_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_calendar_sync_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    quiet_hours_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    quiet_hours_start TIME WITHOUT TIME ZONE,
    quiet_hours_end TIME WITHOUT TIME ZONE,
    interview_reminders_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    reminder_lead_minutes INT NOT NULL DEFAULT 1440,
    digest_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    digest_frequency VARCHAR(20) NOT NULL DEFAULT 'NONE',
    demo_gender VARCHAR(30),
    demo_disability VARCHAR(30),
    identity_verified BOOLEAN NOT NULL DEFAULT FALSE,
    work_email_verified BOOLEAN NOT NULL DEFAULT TRUE,
    theme_mode VARCHAR(20) DEFAULT 'off',
    sound_effects_enabled BOOLEAN DEFAULT TRUE,
    profile_photo_visibility VARCHAR(30) DEFAULT 'all',
    preferred_feed_view VARCHAR(30) DEFAULT 'relevant',
    unfollowed_people VARCHAR(2000),
    contacts_sync_enabled BOOLEAN DEFAULT FALSE,
    subscription_type VARCHAR(30) DEFAULT 'FREE',
    microsoft_connected BOOLEAN DEFAULT FALSE,
    hibernated BOOLEAN DEFAULT FALSE,
    hibernate_reason VARCHAR(255),
    hibernate_feedback VARCHAR(1000),
    active_company_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_preferences_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_user_pref_user_id ON user_preferences (user_id)^^^

-- Ensure existing user_preferences tables receive all required columns
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS demo_gender VARCHAR(30)^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS demo_disability VARCHAR(30)^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS identity_verified BOOLEAN DEFAULT FALSE^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS work_email_verified BOOLEAN DEFAULT TRUE^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS theme_mode VARCHAR(20) DEFAULT 'off'^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS sound_effects_enabled BOOLEAN DEFAULT TRUE^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS profile_photo_visibility VARCHAR(30) DEFAULT 'all'^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS preferred_feed_view VARCHAR(30) DEFAULT 'relevant'^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS unfollowed_people VARCHAR(2000)^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS contacts_sync_enabled BOOLEAN DEFAULT FALSE^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS subscription_type VARCHAR(30) DEFAULT 'FREE'^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS microsoft_connected BOOLEAN DEFAULT FALSE^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS hibernated BOOLEAN DEFAULT FALSE^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS hibernate_reason VARCHAR(255)^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS hibernate_feedback VARCHAR(1000)^^^
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS active_company_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_user_pref_active_company_id ON user_preferences (active_company_id)^^^

-- 3A. MODULE 14 - OIDC identity configuration and one-time login transactions.
-- Client secrets are encrypted before persistence using the existing vault crypto service.
CREATE TABLE IF NOT EXISTS identity_provider_configurations (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    display_name VARCHAR(100) NOT NULL,
    issuer VARCHAR(500) NOT NULL,
    client_id VARCHAR(200) NOT NULL,
    encrypted_client_secret TEXT,
    redirect_uri VARCHAR(1000) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    allow_account_linking BOOLEAN NOT NULL DEFAULT TRUE,
    allow_just_in_time_provisioning BOOLEAN NOT NULL DEFAULT FALSE,
    allowed_email_domains VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    last_successful_authentication TIMESTAMP WITHOUT TIME ZONE,
    last_failed_authentication TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_identity_provider_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT uk_identity_provider_issuer UNIQUE (issuer)
)^^^
CREATE INDEX IF NOT EXISTS idx_identity_provider_company ON identity_provider_configurations(company_id)^^^

CREATE TABLE IF NOT EXISTS identity_login_states (
    id BIGSERIAL PRIMARY KEY,
    state VARCHAR(120) NOT NULL UNIQUE,
    nonce VARCHAR(120) NOT NULL,
    code_verifier VARCHAR(200) NOT NULL,
    provider_id BIGINT NOT NULL,
    user_id BIGINT,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    used BOOLEAN NOT NULL DEFAULT FALSE,
    purpose VARCHAR(20) NOT NULL DEFAULT 'LOGIN',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_identity_state_provider FOREIGN KEY (provider_id) REFERENCES identity_provider_configurations(id) ON DELETE CASCADE,
    CONSTRAINT fk_identity_state_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_identity_state_expires ON identity_login_states(expires_at)^^^

-- Existing deployments created this table from the auth entity. OIDC identity keys
-- are issuer + subject; retain legacy provider/subject uniqueness for old links.
-- (Index idx_external_identity_issuer_subject is created after external_identities table definition below.)

-- 17. INTERVIEW EVALUATIONS TABLE
CREATE TABLE IF NOT EXISTS interview_evaluations (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    interviewer_id BIGINT NOT NULL,
    technical_score INTEGER NOT NULL CHECK (technical_score >= 1 AND technical_score <= 5),
    communication_score INTEGER NOT NULL CHECK (communication_score >= 1 AND communication_score <= 5),
    problem_solving_score INTEGER NOT NULL CHECK (problem_solving_score >= 1 AND problem_solving_score <= 5),
    system_design_score INTEGER CHECK (system_design_score IS NULL OR (system_design_score >= 1 AND system_design_score <= 5)),
    overall_score NUMERIC(3, 1) NOT NULL CHECK (overall_score >= 1.0 AND overall_score <= 5.0),
    recommendation VARCHAR(30) NOT NULL,
    feedback VARCHAR(2000),
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_interview_eval_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_interview_eval_interviewer FOREIGN KEY (interviewer_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_interview_eval_interview_interviewer UNIQUE (interview_id, interviewer_id)
)^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS system_design_score INT^^^

CREATE INDEX IF NOT EXISTS idx_interview_eval_interview_id ON interview_evaluations (interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_interview_eval_interviewer_id ON interview_evaluations (interviewer_id)^^^

-- ADD INTERVIEWER_ID TO INTERVIEWS TABLE
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS interviewer_id BIGINT^^^
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1
        FROM pg_constraint
        WHERE conname = 'fk_interviews_interviewer'
    ) THEN
        ALTER TABLE interviews
            ADD CONSTRAINT fk_interviews_interviewer
            FOREIGN KEY (interviewer_id) REFERENCES users(id) ON DELETE SET NULL;
    END IF;
END $$^^^

-- Referral velocity compatibility baseline. Runtime upgrades use Flyway V1_51.
CREATE TABLE IF NOT EXISTS referral_velocity_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(100) NOT NULL UNIQUE,
    policy_name VARCHAR(255) NOT NULL,
    description TEXT,
    activity_type VARCHAR(64) NOT NULL,
    scope VARCHAR(64) NOT NULL,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    max_operations INTEGER NOT NULL CHECK (max_operations > 0),
    window_seconds INTEGER NOT NULL CHECK (window_seconds > 0),
    action VARCHAR(64) NOT NULL DEFAULT 'THROTTLE',
    block_duration_seconds INTEGER DEFAULT 0 CHECK (block_duration_seconds >= 0),
    enforcement_mode VARCHAR(32) NOT NULL DEFAULT 'ENFORCE',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE TABLE IF NOT EXISTS referral_velocity_events (
    id BIGSERIAL PRIMARY KEY,
    event_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    activity_type VARCHAR(64) NOT NULL,
    scope VARCHAR(64) NOT NULL,
    actor_id VARCHAR(100),
    resource_id VARCHAR(100),
    rate_limit_key VARCHAR(255) NOT NULL,
    observed_count INTEGER NOT NULL,
    max_limit INTEGER NOT NULL,
    window_seconds INTEGER NOT NULL,
    action_taken VARCHAR(64) NOT NULL,
    blocked_until TIMESTAMP WITHOUT TIME ZONE,
    decision_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE TABLE IF NOT EXISTS referral_velocity_enforcements (
    id BIGSERIAL PRIMARY KEY,
    enforcement_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    activity_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(100) NOT NULL,
    resource_id VARCHAR(100),
    rate_limit_key VARCHAR(255) NOT NULL,
    action VARCHAR(64) NOT NULL,
    blocked_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    blocked_until TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    released_at TIMESTAMP WITHOUT TIME ZONE,
    released_by VARCHAR(100),
    release_reason TEXT,
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_ref_vel_pol_company_activity ON referral_velocity_policies(company_id, activity_type, active)^^^
CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_company_created ON referral_velocity_events(company_id, created_at DESC, id DESC)^^^
CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_company_action ON referral_velocity_events(company_id, action_taken)^^^
CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_company_actor ON referral_velocity_enforcements(company_id, actor_id, activity_type, active, blocked_until)^^^
CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_company_active ON referral_velocity_enforcements(company_id, active, blocked_at DESC, id DESC)^^^

-- 18. COMPANY VERIFICATIONS TABLE
CREATE TABLE IF NOT EXISTS company_verifications (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE,
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    risk_level VARCHAR(20) NOT NULL DEFAULT 'LOW',
    risk_score INTEGER NOT NULL DEFAULT 0,
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    domain_matched BOOLEAN NOT NULL DEFAULT FALSE,
    website_verified BOOLEAN NOT NULL DEFAULT FALSE,
    duplicate_check_status VARCHAR(30) NOT NULL DEFAULT 'NO_MATCH',
    risk_reasons TEXT,
    additional_info_requested TEXT,
    rejection_reason TEXT,
    reviewed_by_user_id BIGINT,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    email_verification_token VARCHAR(255),
    email_verification_token_expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_verifications_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_verifications_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_company_verifications_status ON company_verifications (status)^^^
CREATE INDEX IF NOT EXISTS idx_company_verifications_risk ON company_verifications (risk_level)^^^

-- 19. VERIFICATION EVENTS TABLE
CREATE TABLE IF NOT EXISTS verification_events (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    actor_email VARCHAR(100) NOT NULL,
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verification_events_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_verification_events_company ON verification_events (company_id, created_at DESC)^^^

-- 20. COMPANY INVITATIONS TABLE
CREATE TABLE IF NOT EXISTS company_invitations (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    email VARCHAR(100) NOT NULL,
    full_name VARCHAR(100),
    department VARCHAR(100),
    role VARCHAR(30) NOT NULL,
    access_type VARCHAR(30) DEFAULT 'FULL',
    permissions TEXT,
    personal_message TEXT,
    token VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    invited_by_user_id BIGINT NOT NULL,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    reminder_sent_at TIMESTAMP WITHOUT TIME ZONE,
    expiring_soon_sent_at TIMESTAMP WITHOUT TIME ZONE,
    last_email_sent_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_invitations_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_invitations_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS full_name VARCHAR(100)^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS department VARCHAR(100)^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS access_type VARCHAR(30) DEFAULT 'FULL'^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS permissions TEXT^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS personal_message TEXT^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS reminder_sent_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS expiring_soon_sent_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS last_email_sent_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_company_invitations_token ON company_invitations (token)^^^
CREATE INDEX IF NOT EXISTS idx_company_invitations_company ON company_invitations (company_id)^^^

-- 21. COMPANY ONBOARDINGS TABLE
CREATE TABLE IF NOT EXISTS company_onboardings (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE,
    profile_completed BOOLEAN NOT NULL DEFAULT TRUE,
    verification_completed BOOLEAN NOT NULL DEFAULT FALSE,
    team_invited BOOLEAN NOT NULL DEFAULT FALSE,
    first_job_created BOOLEAN NOT NULL DEFAULT FALSE,
    workflow_configured BOOLEAN NOT NULL DEFAULT FALSE,
    notifications_configured BOOLEAN NOT NULL DEFAULT FALSE,
    progress_percentage INTEGER NOT NULL DEFAULT 35,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_onboardings_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

-- 22. COMPANY OWNERSHIP TRANSFERS TABLE
CREATE TABLE IF NOT EXISTS company_ownership_transfers (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    current_owner_id BIGINT NOT NULL,
    proposed_owner_id BIGINT NOT NULL,
    token VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ownership_transfer_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_ownership_transfer_current_owner FOREIGN KEY (current_owner_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_ownership_transfer_proposed_owner FOREIGN KEY (proposed_owner_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

-- 23. SUPER ADMIN AUDIT LOGS TABLE
CREATE TABLE IF NOT EXISTS super_admin_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    event_ref VARCHAR(64),
    actor_id BIGINT,
    actor_email VARCHAR(100) NOT NULL,
    target_id BIGINT,
    target_email VARCHAR(100),
    action VARCHAR(64) NOT NULL,
    category VARCHAR(64),
    outcome VARCHAR(32),
    severity VARCHAR(32),
    tenant_id BIGINT,
    correlation_id VARCHAR(64),
    details VARCHAR(1000),
    sanitized_metadata VARCHAR(2000),
    ip_address VARCHAR(45),
    integrity_hash VARCHAR(64),
    previous_hash VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- Migration compatibility for existing databases where super_admin_audit_logs was created prior to Module 31 / V72_1
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS event_ref VARCHAR(64)^^^
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS category VARCHAR(64)^^^
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS outcome VARCHAR(32)^^^
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS severity VARCHAR(32)^^^
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS tenant_id BIGINT^^^
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(64)^^^
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS sanitized_metadata VARCHAR(2000)^^^
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS integrity_hash VARCHAR(64)^^^
ALTER TABLE super_admin_audit_logs ADD COLUMN IF NOT EXISTS previous_hash VARCHAR(64)^^^
ALTER TABLE super_admin_audit_logs ALTER COLUMN action TYPE VARCHAR(64)^^^
ALTER TABLE super_admin_audit_logs ALTER COLUMN details TYPE VARCHAR(1000)^^^

CREATE INDEX IF NOT EXISTS idx_audit_timestamp ON super_admin_audit_logs (timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_audit_action ON super_admin_audit_logs (action)^^^
CREATE INDEX IF NOT EXISTS idx_audit_event_ref ON super_admin_audit_logs (event_ref)^^^
CREATE INDEX IF NOT EXISTS idx_audit_category ON super_admin_audit_logs (category)^^^
CREATE INDEX IF NOT EXISTS idx_audit_severity ON super_admin_audit_logs (severity)^^^
CREATE INDEX IF NOT EXISTS idx_audit_tenant_id ON super_admin_audit_logs (tenant_id)^^^
CREATE INDEX IF NOT EXISTS idx_audit_correlation_id ON super_admin_audit_logs (correlation_id)^^^
CREATE INDEX IF NOT EXISTS idx_audit_target_id ON super_admin_audit_logs (target_id)^^^
CREATE INDEX IF NOT EXISTS idx_audit_target_tenant ON super_admin_audit_logs (target_id, tenant_id)^^^

-- 24. USER PROFILES TABLE (Basic Profile Foundation)
CREATE TABLE IF NOT EXISTS user_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    first_name VARCHAR(50) NOT NULL,
    last_name VARCHAR(50) NOT NULL,
    country VARCHAR(100) NOT NULL,
    state VARCHAR(100) NOT NULL,
    city VARCHAR(100) NOT NULL,
    current_status VARCHAR(50) NOT NULL,
    headline VARCHAR(255),
    profile_photo_url TEXT,
    phone VARCHAR(30),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_profiles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_profiles_user_id ON user_profiles (user_id)^^^

-- 25. USER EXPERIENCE PROFILES TABLE (Career Foundation)
CREATE TABLE IF NOT EXISTS user_experience_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    experience_level VARCHAR(50) NOT NULL,
    current_job_title VARCHAR(100),
    current_company VARCHAR(100),
    years_of_experience NUMERIC(4, 1),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_exp_profiles_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_exp_profiles_user_id ON user_experience_profiles (user_id)^^^

-- 26. SKILLS CATALOGUE TABLE
CREATE TABLE IF NOT EXISTS skills (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    category VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_skills_name UNIQUE (name)
)^^^

CREATE INDEX IF NOT EXISTS idx_skills_name ON skills (name)^^^

-- 27. USER SKILLS TABLE
CREATE TABLE IF NOT EXISTS user_skills (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT TRUE,
    proficiency_level VARCHAR(30) DEFAULT 'INTERMEDIATE',
    years_of_experience DOUBLE PRECISION DEFAULT 1.0,
    verified_status VARCHAR(30) DEFAULT 'DECLARED',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_skills_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_skills_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_skills_user_skill UNIQUE (user_id, skill_id)
)^^^

ALTER TABLE user_skills ADD COLUMN IF NOT EXISTS is_primary BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE user_skills ADD COLUMN IF NOT EXISTS proficiency_level VARCHAR(30) DEFAULT 'INTERMEDIATE'^^^
ALTER TABLE user_skills ADD COLUMN IF NOT EXISTS years_of_experience DOUBLE PRECISION DEFAULT 1.0^^^
ALTER TABLE user_skills ALTER COLUMN years_of_experience TYPE DOUBLE PRECISION USING years_of_experience::DOUBLE PRECISION^^^
ALTER TABLE user_skills ADD COLUMN IF NOT EXISTS verified_status VARCHAR(30) DEFAULT 'DECLARED'^^^

CREATE INDEX IF NOT EXISTS idx_user_skills_user_id ON user_skills (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_skills_skill_id ON user_skills (skill_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_skills_user_verified ON user_skills (user_id, verified_status)^^^
CREATE INDEX IF NOT EXISTS idx_user_skills_proficiency ON user_skills (proficiency_level)^^^

-- 28. USER JOB PREFERENCES TABLE
CREATE TABLE IF NOT EXISTS user_job_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    job_category VARCHAR(100) NOT NULL,
    salary_min NUMERIC(15, 2),
    salary_max NUMERIC(15, 2),
    salary_currency VARCHAR(10),
    prefer_not_to_specify_salary BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_job_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_salary_bounds CHECK (salary_min IS NULL OR salary_max IS NULL OR salary_min <= salary_max)
)^^^

ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS notice_period VARCHAR(50)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS expected_salary VARCHAR(50)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS start_date VARCHAR(50)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS visibility VARCHAR(50) DEFAULT 'everyone'^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS career_objective VARCHAR(500)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS target_industry VARCHAR(100)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS preferred_seniority VARCHAR(50)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS willing_to_relocate BOOLEAN DEFAULT FALSE^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS work_authorization VARCHAR(100)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS compensation_period VARCHAR(20) DEFAULT 'ANNUAL'^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS recruiter_availability VARCHAR(50) DEFAULT 'OPEN'^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS preferred_contact_method VARCHAR(50) DEFAULT 'EMAIL'^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS available_time_window VARCHAR(100)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS time_zone VARCHAR(50) DEFAULT 'Asia/Kolkata'^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS contact_phone VARCHAR(50)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS availability_notes VARCHAR(500)^^^

CREATE INDEX IF NOT EXISTS idx_user_job_pref_user_id ON user_job_preferences (user_id)^^^

-- 29. USER PREFERRED JOB TITLES
CREATE TABLE IF NOT EXISTS user_preferred_job_titles (
    job_preference_id BIGINT NOT NULL,
    job_title VARCHAR(100) NOT NULL,
    CONSTRAINT fk_user_pref_titles_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_pref_titles_pref_id ON user_preferred_job_titles (job_preference_id)^^^

-- 30. USER PREFERRED WORK MODES
CREATE TABLE IF NOT EXISTS user_preferred_work_modes (
    job_preference_id BIGINT NOT NULL,
    work_mode VARCHAR(50) NOT NULL,
    CONSTRAINT fk_user_pref_modes_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_pref_modes_pref_id ON user_preferred_work_modes (job_preference_id)^^^

-- 31. USER PREFERRED LOCATIONS
CREATE TABLE IF NOT EXISTS user_preferred_locations (
    job_preference_id BIGINT NOT NULL,
    location VARCHAR(100) NOT NULL,
    CONSTRAINT fk_user_pref_locs_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_pref_locs_pref_id ON user_preferred_locations (job_preference_id)^^^

-- 32. USER PREFERRED EMPLOYMENT TYPES
CREATE TABLE IF NOT EXISTS user_preferred_employment_types (
    job_preference_id BIGINT NOT NULL,
    employment_type VARCHAR(50) NOT NULL,
    CONSTRAINT fk_user_pref_types_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_pref_types_pref_id ON user_preferred_employment_types (job_preference_id)^^^

-- 33. USER CAREER GOALS TABLE
CREATE TABLE IF NOT EXISTS user_career_goals (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    goal VARCHAR(150) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_career_goals_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_career_goals_user_goal UNIQUE (user_id, goal)
)^^^

CREATE INDEX IF NOT EXISTS idx_user_career_goals_user_id ON user_career_goals (user_id)^^^

-- 34. USER ONBOARDING PROGRESS TABLE
CREATE TABLE IF NOT EXISTS user_onboarding_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    current_step INTEGER NOT NULL DEFAULT 1,
    completed_steps VARCHAR(255) NOT NULL DEFAULT '',
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_onboarding_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_onboarding_user_id ON user_onboarding_progress (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_onboarding_status ON user_onboarding_progress (status)^^^

-- 35. ROLE ACTIVATION PROFILES TABLE
CREATE TABLE IF NOT EXISTS role_activation_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    invitation_id BIGINT NOT NULL,
    target_role VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'IN_PROGRESS',
    current_step INTEGER NOT NULL DEFAULT 1,
    completion_percentage INTEGER NOT NULL DEFAULT 25,
    role_data TEXT,
    verified BOOLEAN DEFAULT FALSE,
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    resume_email_sent_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_role_activation_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_activation_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_activation_invitation FOREIGN KEY (invitation_id) REFERENCES company_invitations(id) ON DELETE CASCADE
)^^^

ALTER TABLE role_activation_profiles ADD COLUMN IF NOT EXISTS resume_email_sent_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_role_activation_user_company ON role_activation_profiles (user_id, company_id)^^^
CREATE INDEX IF NOT EXISTS idx_role_activation_invitation ON role_activation_profiles (invitation_id)^^^
CREATE INDEX IF NOT EXISTS idx_role_activation_status ON role_activation_profiles (status)^^^

-- 36. COMPANY VERIFICATION CASES TABLE
CREATE TABLE IF NOT EXISTS company_verification_cases (
    id BIGSERIAL PRIMARY KEY,
    case_number VARCHAR(50) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL UNIQUE,
    owner_user_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'SUBMITTED',
    current_stage VARCHAR(50) NOT NULL DEFAULT 'COMPANY_INFORMATION',
    priority VARCHAR(20) NOT NULL DEFAULT 'MEDIUM',
    notes TEXT,
    rejection_reason TEXT,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_verif_cases_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_cases_owner FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_verif_cases_case_number ON company_verification_cases (case_number)^^^
CREATE INDEX IF NOT EXISTS idx_verif_cases_company_id ON company_verification_cases (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_cases_owner_id ON company_verification_cases (owner_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_cases_status ON company_verification_cases (status)^^^
CREATE INDEX IF NOT EXISTS idx_verif_cases_current_stage ON company_verification_cases (current_stage)^^^

ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS last_synced_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS sync_status VARCHAR(30) DEFAULT 'SYNCED'^^^
CREATE INDEX IF NOT EXISTS idx_verif_cases_sync ON company_verification_cases (sync_status, last_synced_at)^^^

-- 36b. COMPANY VERIFICATION SYNC EVENTS TABLE
CREATE TABLE IF NOT EXISTS company_verification_sync_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(100) NOT NULL UNIQUE,
    case_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    from_status VARCHAR(50),
    to_status VARCHAR(50) NOT NULL,
    aggregate_version BIGINT NOT NULL,
    actor_email VARCHAR(150),
    sync_status VARCHAR(30) NOT NULL DEFAULT 'SUCCESS',
    details TEXT,
    idempotency_key VARCHAR(150) UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_sync_company_case ON company_verification_sync_events (company_id, case_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_sync_created_at ON company_verification_sync_events (created_at DESC)^^^

-- 37. VERIFICATION STAGES TABLE
CREATE TABLE IF NOT EXISTS verification_stages (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    stage_type VARCHAR(50) NOT NULL,
    sequence INTEGER NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'LOCKED',
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    reviewed_by_user_id BIGINT,
    review_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_verif_stages_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_stages_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT uk_verif_stages_case_type UNIQUE (verification_case_id, stage_type)
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_stages_case_id ON verification_stages (verification_case_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_stages_status ON verification_stages (status)^^^

DO $$ 
BEGIN 
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'verification_documents' 
          AND column_name = 'file_data' 
          AND data_type != 'bytea'
    ) THEN 
        ALTER TABLE verification_documents DROP COLUMN file_data;
        ALTER TABLE verification_documents ADD COLUMN file_data BYTEA;
    END IF;
END $$^^^

-- 38. VERIFICATION DOCUMENTS TABLE
CREATE TABLE IF NOT EXISTS verification_documents (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    verification_stage_id BIGINT,
    document_type VARCHAR(50) NOT NULL,
    storage_reference VARCHAR(255),
    original_file_name VARCHAR(255) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    checksum VARCHAR(64),
    status VARCHAR(50) NOT NULL DEFAULT 'SUBMITTED',
    file_data BYTEA,
    uploaded_by_user_id BIGINT NOT NULL,
    uploaded_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by_user_id BIGINT,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_verif_docs_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_docs_stage FOREIGN KEY (verification_stage_id) REFERENCES verification_stages(id) ON DELETE SET NULL,
    CONSTRAINT fk_verif_docs_uploader FOREIGN KEY (uploaded_by_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_docs_reviewer FOREIGN KEY (reviewed_by_user_id) REFERENCES users(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_docs_case_id ON verification_documents (verification_case_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_docs_status ON verification_documents (status)^^^

-- 39. VERIFICATION REVIEWS TABLE
CREATE TABLE IF NOT EXISTS verification_reviews (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    reviewer_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    stage_type VARCHAR(50),
    notes TEXT,
    reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verif_reviews_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_reviews_reviewer FOREIGN KEY (reviewer_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_reviews_case_id ON verification_reviews (verification_case_id)^^^

-- 40. VERIFICATION AUDIT EVENTS TABLE
CREATE TABLE IF NOT EXISTS verification_audit_events (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    actor_email VARCHAR(100) NOT NULL,
    action VARCHAR(50) NOT NULL,
    stage VARCHAR(50),
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verif_audit_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_audit_case_id ON verification_audit_events (verification_case_id)^^^

-- 41. VERIFICATION SIGNALS TABLE
CREATE TABLE IF NOT EXISTS verification_signals (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    signal_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verif_signals_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_signals_case_id ON verification_signals (verification_case_id)^^^

-- 42. COMPANY REGISTRATION DRAFTS TABLE
CREATE TABLE IF NOT EXISTS company_registration_drafts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    current_step INTEGER NOT NULL DEFAULT 1,
    draft_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reg_drafts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_reg_drafts_user_id ON company_registration_drafts (user_id)^^^

-- 43. VERIFICATION CHANGE REQUESTS TABLE
CREATE TABLE IF NOT EXISTS verification_change_requests (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    target_stage VARCHAR(50) NOT NULL,
    category VARCHAR(50) NOT NULL,
    requested_fields TEXT,
    reason TEXT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'OPEN',
    requested_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_verif_change_req_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_change_req_user FOREIGN KEY (requested_by_user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_change_req_case_id ON verification_change_requests (verification_case_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_change_req_status ON verification_change_requests (status)^^^

ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS assigned_reviewer_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL^^^
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS version_number INTEGER NOT NULL DEFAULT 1^^^
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS parent_document_id BIGINT^^^

-- 44. COMPANY REGISTRATION EMAIL VERIFICATIONS TABLE
CREATE TABLE IF NOT EXISTS company_registration_email_verifications (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(150) NOT NULL,
    email_hash VARCHAR(64) NOT NULL,
    otp_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    verification_method VARCHAR(30) NOT NULL DEFAULT 'EMAIL_OTP',
    verification_session_token VARCHAR(100),
    attempt_count INTEGER NOT NULL DEFAULT 0,
    resend_count INTEGER NOT NULL DEFAULT 0,
    last_resend_at TIMESTAMP WITHOUT TIME ZONE,
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_reg_email_verif_hash ON company_registration_email_verifications (email_hash)^^^
CREATE INDEX IF NOT EXISTS idx_reg_email_verif_token ON company_registration_email_verifications (verification_session_token)^^^
CREATE INDEX IF NOT EXISTS idx_reg_email_verif_status ON company_registration_email_verifications (status)^^^

-- ============================================================
-- 45. BILLING SUBSCRIPTION PLANS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_subscription_plans (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    code VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(1000),
    audience VARCHAR(30) NOT NULL,
    billing_interval VARCHAR(30) NOT NULL,
    price NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    trial_period_days INTEGER DEFAULT 0,
    features_json TEXT,
    feature_limits_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    display_order INTEGER DEFAULT 1,
    effective_date TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100),
    updated_by VARCHAR(100)
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_plan_code ON billing_subscription_plans (code)^^^
CREATE INDEX IF NOT EXISTS idx_plan_audience_status ON billing_subscription_plans (audience, status)^^^

ALTER TABLE billing_subscription_plans ADD COLUMN IF NOT EXISTS current_version_number INTEGER DEFAULT 1^^^
ALTER TABLE billing_subscription_plans ADD COLUMN IF NOT EXISTS active_version_id BIGINT^^^

-- ============================================================
-- 45.1 BILLING PLAN VERSIONS TABLE (MODULE 04)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_plan_versions (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    plan_code VARCHAR(100) NOT NULL,
    version_number INTEGER NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    audience VARCHAR(30) NOT NULL,
    billing_interval VARCHAR(30) NOT NULL,
    price NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    trial_period_days INTEGER DEFAULT 0,
    features_json TEXT,
    feature_limits_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    effective_start_date TIMESTAMP WITHOUT TIME ZONE,
    effective_end_date TIMESTAMP WITHOUT TIME ZONE,
    change_summary VARCHAR(500),
    published_at TIMESTAMP WITHOUT TIME ZONE,
    published_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_plan_version_number UNIQUE (plan_id, version_number)
)^^^

CREATE INDEX IF NOT EXISTS idx_plan_version_plan_id ON billing_plan_versions (plan_id)^^^
CREATE INDEX IF NOT EXISTS idx_plan_version_status ON billing_plan_versions (status)^^^
CREATE INDEX IF NOT EXISTS idx_plan_version_effective ON billing_plan_versions (effective_start_date, effective_end_date)^^^

ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS approved_by VARCHAR(100)^^^
ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS approval_notes VARCHAR(500)^^^
ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS scheduled_publish_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_plan_versions ADD COLUMN IF NOT EXISTS scheduled_job_id VARCHAR(128)^^^
CREATE INDEX IF NOT EXISTS idx_plan_version_scheduled ON billing_plan_versions (status, scheduled_publish_at)^^^

ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS plan_version_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_sub_plan_version ON billing_subscriptions (plan_version_id)^^^

-- ============================================================
-- 45.2 BILLING PLAN PRICE HISTORY TABLE (MODULE 05)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_plan_price_history (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    plan_code VARCHAR(100) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    billing_interval VARCHAR(30) NOT NULL,
    pricing_type VARCHAR(30) NOT NULL DEFAULT 'STANDARD',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    effective_start_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_end_date TIMESTAMP WITHOUT TIME ZONE,
    change_reason VARCHAR(500) NOT NULL,
    superseded_price_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_price_history_plan_id ON billing_plan_price_history (plan_id)^^^
CREATE INDEX IF NOT EXISTS idx_price_history_plan_code ON billing_plan_price_history (plan_code)^^^
CREATE INDEX IF NOT EXISTS idx_price_history_effective ON billing_plan_price_history (plan_id, status, effective_start_date, effective_end_date)^^^
CREATE INDEX IF NOT EXISTS idx_price_history_status ON billing_plan_price_history (status)^^^

-- ============================================================
-- 45.3 BILLING ACCOUNTS TABLE (MODULE 06)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_accounts (
    id BIGSERIAL PRIMARY KEY,
    account_number VARCHAR(100) NOT NULL UNIQUE,
    account_type VARCHAR(30) NOT NULL,
    user_id BIGINT,
    company_id BIGINT,
    billing_name VARCHAR(150) NOT NULL,
    billing_email VARCHAR(150) NOT NULL,
    billing_phone VARCHAR(255),
    billing_address VARCHAR(500),
    tax_id VARCHAR(255),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_billing_account_user UNIQUE (user_id, account_type),
    CONSTRAINT uq_billing_account_company UNIQUE (company_id, account_type)
)^^^

CREATE INDEX IF NOT EXISTS idx_billing_account_user ON billing_accounts (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_billing_account_company ON billing_accounts (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_billing_account_type ON billing_accounts (account_type)^^^
CREATE INDEX IF NOT EXISTS idx_billing_account_status ON billing_accounts (status)^^^

ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_sub_billing_account ON billing_subscriptions (billing_account_id)^^^

ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_invoice_billing_account ON billing_invoices (billing_account_id)^^^

-- ============================================================
-- 45.4 FLEXIBLE BILLING INTERVAL & SCHEDULE ENGINE (MODULE 07)
-- ============================================================
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS interval_unit VARCHAR(30)^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS interval_count INT DEFAULT 1^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS billing_anchor_day INT^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS current_period_start TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS current_period_end TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS last_successful_renewal_date TIMESTAMP WITHOUT TIME ZONE^^^
CREATE INDEX IF NOT EXISTS idx_sub_renewal_status ON billing_subscriptions (status, next_billing_date, auto_renew)^^^

-- ============================================================
-- 45.5 SUBSCRIPTION TRIALS, ELIGIBILITY & CONVERSION (MODULE 08)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_trial_history (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT,
    user_id BIGINT,
    company_id BIGINT,
    subscription_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    trial_start_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    trial_end_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    converted_at TIMESTAMP WITHOUT TIME ZONE,
    converted_transaction_id VARCHAR(100),
    expired_at TIMESTAMP WITHOUT TIME ZONE,
    canceled_at TIMESTAMP WITHOUT TIME ZONE,
    notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_trial_history_user UNIQUE (user_id),
    CONSTRAINT uq_trial_history_company UNIQUE (company_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_trial_hist_user ON billing_trial_history (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_trial_hist_company ON billing_trial_history (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_trial_hist_sub ON billing_trial_history (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_trial_hist_status ON billing_trial_history (status)^^^
CREATE INDEX IF NOT EXISTS idx_trial_hist_end_date ON billing_trial_history (trial_end_date)^^^
CREATE INDEX IF NOT EXISTS idx_sub_trial_expiration ON billing_subscriptions (status, trial_expiration_date)^^^

ALTER TABLE billing_trial_history ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
ALTER TABLE billing_trial_history ADD COLUMN IF NOT EXISTS plan_version_id BIGINT^^^
ALTER TABLE billing_trial_history ADD COLUMN IF NOT EXISTS converted_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_trial_history ADD COLUMN IF NOT EXISTS converted_transaction_id VARCHAR(100)^^^
ALTER TABLE billing_trial_history ADD COLUMN IF NOT EXISTS expired_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_trial_history ADD COLUMN IF NOT EXISTS canceled_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_trial_history ADD COLUMN IF NOT EXISTS notes VARCHAR(500)^^^

-- ============================================================
-- 45.6 SUBSCRIPTION PLAN CHANGE & PRORATION ENGINE (MODULE 09)
-- ============================================================
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS pending_plan_id BIGINT^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS pending_plan_version_id BIGINT^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS pending_plan_change_operation_id BIGINT^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS pending_plan_effective_date TIMESTAMP WITHOUT TIME ZONE^^^
CREATE INDEX IF NOT EXISTS idx_sub_pending_plan ON billing_subscriptions (pending_plan_id)^^^

CREATE TABLE IF NOT EXISTS billing_plan_change_operations (
    id BIGSERIAL PRIMARY KEY,
    operation_key VARCHAR(100) NOT NULL UNIQUE,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    previous_plan_id BIGINT NOT NULL,
    previous_plan_version_id BIGINT,
    target_plan_id BIGINT NOT NULL,
    target_plan_version_id BIGINT,
    change_type VARCHAR(40) NOT NULL,
    change_timing VARCHAR(40) NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'REQUESTED',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    previous_plan_price NUMERIC(12, 2) NOT NULL,
    target_plan_price NUMERIC(12, 2) NOT NULL,
    prorated_unused_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    prorated_charge_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    net_amount_due NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    credit_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    period_start_snapshot TIMESTAMP WITHOUT TIME ZONE,
    period_end_snapshot TIMESTAMP WITHOUT TIME ZONE,
    effective_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    provider_payment_id VARCHAR(100),
    transaction_id BIGINT,
    invoice_id BIGINT,
    idempotency_key VARCHAR(100),
    initiated_by VARCHAR(150),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_plan_change_sub ON billing_plan_change_operations (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_plan_change_status ON billing_plan_change_operations (status)^^^
CREATE INDEX IF NOT EXISTS idx_plan_change_account ON billing_plan_change_operations (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_plan_change_idempotency ON billing_plan_change_operations (idempotency_key)^^^

-- ============================================================
-- 45.7 COUPONS, PROMOTIONS & DISCOUNT RULE ENGINE (MODULE 10)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_coupons (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    discount_type VARCHAR(30) NOT NULL,
    discount_value NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    max_discount_amount NUMERIC(12, 2),
    min_purchase_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    duration VARCHAR(30) NOT NULL DEFAULT 'ONCE',
    duration_in_months INT,
    global_redemption_limit INT,
    redemption_count INT NOT NULL DEFAULT 0,
    per_customer_redemption_limit INT NOT NULL DEFAULT 1,
    applicable_plan_ids VARCHAR(255),
    applicable_interval VARCHAR(30),
    applicable_audience VARCHAR(30),
    first_time_customer_only BOOLEAN NOT NULL DEFAULT FALSE,
    valid_from TIMESTAMP WITHOUT TIME ZONE,
    valid_until TIMESTAMP WITHOUT TIME ZONE,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_coupon_code ON billing_coupons (code)^^^
CREATE INDEX IF NOT EXISTS idx_coupon_status ON billing_coupons (status)^^^
CREATE INDEX IF NOT EXISTS idx_coupon_validity ON billing_coupons (valid_from, valid_until)^^^

CREATE TABLE IF NOT EXISTS billing_coupon_redemptions (
    id BIGSERIAL PRIMARY KEY,
    redemption_key VARCHAR(100) NOT NULL UNIQUE,
    coupon_id BIGINT NOT NULL,
    coupon_code VARCHAR(50) NOT NULL,
    billing_account_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    subscription_id BIGINT,
    transaction_id BIGINT,
    invoice_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'RESERVED',
    original_amount NUMERIC(12, 2) NOT NULL,
    discount_amount NUMERIC(12, 2) NOT NULL,
    final_amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    idempotency_key VARCHAR(100),
    reserved_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    applied_at TIMESTAMP WITHOUT TIME ZONE,
    released_at TIMESTAMP WITHOUT TIME ZONE,
    release_reason VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_redemption_coupon FOREIGN KEY (coupon_id) REFERENCES billing_coupons(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_redemption_coupon ON billing_coupon_redemptions (coupon_id)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_user ON billing_coupon_redemptions (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_company ON billing_coupon_redemptions (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_sub ON billing_coupon_redemptions (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_status ON billing_coupon_redemptions (status)^^^
CREATE INDEX IF NOT EXISTS idx_redemption_idempotency ON billing_coupon_redemptions (idempotency_key)^^^

-- ============================================================
-- 45.8 PAYMENT PROVIDER INTEGRATION & ADAPTER ARCHITECTURE (MODULE 11)
-- ============================================================
ALTER TABLE billing_payment_transactions ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
ALTER TABLE billing_payment_transactions ADD COLUMN IF NOT EXISTS subscription_id BIGINT^^^
ALTER TABLE billing_payment_transactions ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(100)^^^
ALTER TABLE billing_payment_transactions ADD COLUMN IF NOT EXISTS failure_code VARCHAR(100)^^^
ALTER TABLE billing_payment_transactions ADD COLUMN IF NOT EXISTS last_status_check_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_payment_transactions ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

CREATE INDEX IF NOT EXISTS idx_tx_billing_account ON billing_payment_transactions (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_tx_subscription ON billing_payment_transactions (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_tx_idempotency ON billing_payment_transactions (idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_tx_failure_code ON billing_payment_transactions (failure_code)^^^

-- ============================================================
-- 45.9 SECURE CHECKOUT & PAYMENT ORDER ORCHESTRATION ENGINE (MODULE 12)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_checkout_sessions (
    id BIGSERIAL PRIMARY KEY,
    checkout_reference VARCHAR(100) NOT NULL UNIQUE,
    billing_account_id BIGINT NOT NULL,
    user_id BIGINT,
    company_id BIGINT,
    operation_type VARCHAR(50) NOT NULL DEFAULT 'NEW_SUBSCRIPTION',
    subscription_id BIGINT,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    plan_code VARCHAR(100) NOT NULL,
    plan_name VARCHAR(150) NOT NULL,
    billing_interval VARCHAR(30) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'CREATED',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    base_amount NUMERIC(12, 2) NOT NULL,
    discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    proration_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    tax_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    payable_amount NUMERIC(12, 2) NOT NULL,
    coupon_code VARCHAR(50),
    pricing_snapshot_json TEXT,
    provider VARCHAR(50) NOT NULL DEFAULT 'RAZORPAY',
    provider_order_id VARCHAR(150),
    payment_transaction_id BIGINT,
    idempotency_key VARCHAR(128),
    failure_category VARCHAR(64),
    failure_reason VARCHAR(500),
    client_ip VARCHAR(64),
    user_agent VARCHAR(500),
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    confirmed_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    cancelled_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_chk_reference ON billing_checkout_sessions (checkout_reference)^^^
CREATE INDEX IF NOT EXISTS idx_chk_billing_account ON billing_checkout_sessions (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_chk_user_id ON billing_checkout_sessions (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_chk_company_id ON billing_checkout_sessions (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_chk_status ON billing_checkout_sessions (status)^^^
CREATE INDEX IF NOT EXISTS idx_chk_provider_order ON billing_checkout_sessions (provider_order_id)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_chk_account_idempotency
    ON billing_checkout_sessions (billing_account_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL^^^
CREATE INDEX IF NOT EXISTS idx_chk_expires ON billing_checkout_sessions (status, expires_at)^^^

-- ============================================================
-- 46. BILLING ADD-ON PRODUCTS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_addon_products (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    code VARCHAR(100) NOT NULL UNIQUE,
    description VARCHAR(1000),
    audience VARCHAR(30) NOT NULL,
    category VARCHAR(50),
    price NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    billing_type VARCHAR(30) NOT NULL DEFAULT 'ONE_TIME',
    quantity_units INTEGER DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    feature_code VARCHAR(100),
    entitlement_value_type VARCHAR(30) DEFAULT 'NUMERIC',
    requires_active_subscription BOOLEAN NOT NULL DEFAULT FALSE,
    allow_stacking BOOLEAN NOT NULL DEFAULT TRUE,
    max_quantity_per_redemption INTEGER NOT NULL DEFAULT 10,
    default_duration_days INTEGER,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_addon_code ON billing_addon_products (code)^^^

-- ============================================================
-- 47. BILLING SUBSCRIPTIONS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_subscriptions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    user_id BIGINT,
    plan_id BIGINT NOT NULL,
    subscriber_type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    billing_interval VARCHAR(30) NOT NULL,
    current_price NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    start_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    renewal_date TIMESTAMP WITHOUT TIME ZONE,
    trial_expiration_date TIMESTAMP WITHOUT TIME ZONE,
    next_billing_date TIMESTAMP WITHOUT TIME ZONE,
    payment_status VARCHAR(30) DEFAULT 'PAID',
    auto_renew BOOLEAN DEFAULT TRUE,
    grace_period_end_date TIMESTAMP WITHOUT TIME ZONE,
    retry_count INT DEFAULT 0,
    canceled_at TIMESTAMP WITHOUT TIME ZONE,
    cancellation_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS grace_period_end_date TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS retry_count INT DEFAULT 0^^^

CREATE INDEX IF NOT EXISTS idx_sub_company ON billing_subscriptions (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_sub_user ON billing_subscriptions (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_sub_status ON billing_subscriptions (status)^^^

-- ============================================================
-- 48. BILLING PAYMENT TRANSACTIONS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_payment_transactions (
    id BIGSERIAL PRIMARY KEY,
    transaction_no VARCHAR(100) NOT NULL UNIQUE,
    customer_id BIGINT NOT NULL,
    customer_type VARCHAR(30) NOT NULL,
    customer_name VARCHAR(150),
    customer_email VARCHAR(150),
    transaction_type VARCHAR(30) NOT NULL,
    plan_id BIGINT,
    addon_id BIGINT,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    provider VARCHAR(30) NOT NULL DEFAULT 'RAZORPAY',
    provider_order_id VARCHAR(100),
    provider_payment_id VARCHAR(100),
    provider_signature VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    failure_reason VARCHAR(500),
    raw_response_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_tx_no ON billing_payment_transactions (transaction_no)^^^
CREATE INDEX IF NOT EXISTS idx_tx_provider_order ON billing_payment_transactions (provider_order_id)^^^
CREATE INDEX IF NOT EXISTS idx_tx_provider_payment ON billing_payment_transactions (provider_payment_id)^^^
CREATE INDEX IF NOT EXISTS idx_tx_status ON billing_payment_transactions (status)^^^

-- Ensure transaction_type check constraint includes SUBSCRIPTION_RENEWAL
ALTER TABLE billing_payment_transactions DROP CONSTRAINT IF EXISTS billing_payment_transactions_transaction_type_check^^^
ALTER TABLE billing_payment_transactions ADD CONSTRAINT billing_payment_transactions_transaction_type_check CHECK (transaction_type IN ('SUBSCRIPTION_PAYMENT', 'SUBSCRIPTION_RENEWAL', 'ADDON_PURCHASE', 'REFUND', 'MANUAL_ADJUSTMENT'))^^^

-- Module 13 Cryptographic Payment Verification & Fail-Closed Security Engine schema migrations
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS subscription_id BIGINT^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS failure_code VARCHAR(100)^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(100)^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS last_status_check_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS verification_outcome VARCHAR(64)^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS verification_method VARCHAR(64)^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS verification_discrepancy VARCHAR(255)^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS verified_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS verified_by VARCHAR(150)^^^
ALTER TABLE IF EXISTS billing_payment_transactions ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

CREATE INDEX IF NOT EXISTS idx_tx_verification_outcome ON billing_payment_transactions (verification_outcome)^^^
CREATE INDEX IF NOT EXISTS idx_tx_idempotency ON billing_payment_transactions (idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_tx_billing_account ON billing_payment_transactions (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_tx_subscription ON billing_payment_transactions (subscription_id)^^^

-- ============================================================
-- 49. BILLING INVOICES TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_invoices (
    id BIGSERIAL PRIMARY KEY,
    invoice_number VARCHAR(100) NOT NULL UNIQUE,
    billing_account_id BIGINT,
    subscription_id BIGINT,
    transaction_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    billing_event_type VARCHAR(100),
    business_event_id VARCHAR(128),
    idempotency_key VARCHAR(128),
    customer_name VARCHAR(150) NOT NULL,
    customer_email VARCHAR(150) NOT NULL,
    billing_address VARCHAR(500),
    customer_tax_id VARCHAR(255),
    customer_tax_status VARCHAR(50) DEFAULT 'TAXABLE',
    seller_name VARCHAR(150),
    seller_address VARCHAR(500),
    seller_tax_id VARCHAR(100),
    seller_email VARCHAR(150),
    seller_phone VARCHAR(50),
    invoice_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    due_date TIMESTAMP WITHOUT TIME ZONE,
    period_start TIMESTAMP WITHOUT TIME ZONE,
    period_end TIMESTAMP WITHOUT TIME ZONE,
    payment_terms VARCHAR(100) DEFAULT 'Due Upon Receipt',
    subtotal NUMERIC(12, 2) NOT NULL,
    discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    taxable_subtotal NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    tax_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    credits_applied NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_amount NUMERIC(12, 2) NOT NULL,
    amount_paid NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    amount_refunded NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    amount_due NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    tax_rate NUMERIC(5, 2) DEFAULT 0.00,
    tax_label VARCHAR(50) DEFAULT 'GST',
    payment_status VARCHAR(30) NOT NULL DEFAULT 'PAID',
    status VARCHAR(30) NOT NULL DEFAULT 'ISSUED',
    line_items_json TEXT,
    snapshot_json TEXT,
    document_status VARCHAR(30) DEFAULT 'PENDING',
    document_hash VARCHAR(64),
    document_generated_at TIMESTAMP WITHOUT TIME ZONE,
    document_generation_error VARCHAR(500),
    pdf_url VARCHAR(500),
    void_reason VARCHAR(500),
    voided_at TIMESTAMP WITHOUT TIME ZONE,
    voided_by VARCHAR(128),
    correction_type VARCHAR(50),
    corrected_invoice_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS billing_event_type VARCHAR(100)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS business_event_id VARCHAR(128)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS period_start TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS period_end TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS payment_terms VARCHAR(100) DEFAULT 'Due Upon Receipt'^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_name VARCHAR(150)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_legal_name VARCHAR(150)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_trade_name VARCHAR(150)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_jurisdiction VARCHAR(50)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_address VARCHAR(500)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_tax_id VARCHAR(100)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_email VARCHAR(150)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_phone VARCHAR(50)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS additional_charges NUMERIC(12, 2) NOT NULL DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS customer_tax_id VARCHAR(100)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS customer_tax_status VARCHAR(50) DEFAULT 'TAXABLE'^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS taxable_subtotal NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS credits_applied NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_paid NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_refunded NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_due NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS snapshot_json TEXT^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_status VARCHAR(30) DEFAULT 'PENDING'^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_hash VARCHAR(64)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_generated_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_generation_error VARCHAR(500)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS void_reason VARCHAR(500)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS voided_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS voided_by VARCHAR(128)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS correction_type VARCHAR(50)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS corrected_invoice_id BIGINT^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_invoice_no ON billing_invoices (invoice_number)^^^
CREATE INDEX IF NOT EXISTS idx_invoice_status ON billing_invoices (status)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_invoice_event ON billing_invoices (billing_event_type, business_event_id) WHERE billing_event_type IS NOT NULL AND business_event_id IS NOT NULL^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_invoice_idempotency ON billing_invoices (idempotency_key) WHERE idempotency_key IS NOT NULL^^^
CREATE INDEX IF NOT EXISTS idx_invoice_billing_acc ON billing_invoices (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_invoice_created_at ON billing_invoices (created_at DESC)^^^

-- ============================================================
-- 50. BILLING REFUNDS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_refunds (
    id BIGSERIAL PRIMARY KEY,
    refund_no VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    transaction_no VARCHAR(100),
    billing_account_id BIGINT,
    subscription_id BIGINT,
    invoice_id BIGINT,
    customer_id BIGINT NOT NULL,
    customer_type VARCHAR(30) NOT NULL,
    customer_name VARCHAR(150),
    customer_email VARCHAR(150),
    amount NUMERIC(12, 2) NOT NULL,
    requested_amount NUMERIC(12, 2),
    refunded_amount NUMERIC(12, 2),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    provider_refund_id VARCHAR(100),
    provider_reference VARCHAR(150),
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'REQUESTED',
    cancellation_policy VARCHAR(50) DEFAULT 'CANCEL_IMMEDIATELY',
    admin_notes VARCHAR(1000),
    failure_reason VARCHAR(500),
    failure_category VARCHAR(64),
    idempotency_key VARCHAR(128),
    approval_status VARCHAR(32) DEFAULT 'NOT_REQUIRED',
    approved_by VARCHAR(128),
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    rejected_by VARCHAR(128),
    rejected_at TIMESTAMP WITHOUT TIME ZONE,
    rejection_reason VARCHAR(500),
    reconciliation_status VARCHAR(32),
    reconciliation_notes TEXT,
    requested_by_user_id BIGINT,
    initiated_by VARCHAR(100),
    processed_by VARCHAR(100),
    requested_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS subscription_id BIGINT^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS invoice_id BIGINT^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS provider_reference VARCHAR(150)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS failure_category VARCHAR(64)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approval_status VARCHAR(32) DEFAULT 'NOT_REQUIRED'^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approved_by VARCHAR(128)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejected_by VARCHAR(128)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(500)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS reconciliation_status VARCHAR(32)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS reconciliation_notes TEXT^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_refund_no ON billing_refunds (refund_no)^^^
CREATE INDEX IF NOT EXISTS idx_refund_tx_id ON billing_refunds (transaction_id)^^^
CREATE INDEX IF NOT EXISTS idx_refund_status ON billing_refunds (status)^^^
CREATE INDEX IF NOT EXISTS idx_refund_account ON billing_refunds (billing_account_id, created_at DESC)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_refund_transaction_idempotency ON billing_refunds (transaction_id, idempotency_key) WHERE idempotency_key IS NOT NULL^^^
CREATE INDEX IF NOT EXISTS idx_refund_sub_id ON billing_refunds (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_refund_approval ON billing_refunds (approval_status, status)^^^

-- ============================================================
-- 51. BILLING SETTINGS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_settings (
    id BIGSERIAL PRIMARY KEY,
    setting_key VARCHAR(100) NOT NULL UNIQUE,
    setting_value TEXT,
    category VARCHAR(50) NOT NULL,
    is_secret BOOLEAN DEFAULT FALSE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100)
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_billing_setting_key ON billing_settings (setting_key)^^^

-- ============================================================
-- 52. BILLING AUDIT LOGS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(100),
    actor_id BIGINT,
    actor_email VARCHAR(100) NOT NULL,
    actor_role VARCHAR(50),
    action VARCHAR(100) NOT NULL,
    target_entity VARCHAR(100),
    target_entity_id VARCHAR(100),
    safe_summary VARCHAR(500),
    reason VARCHAR(500),
    ip_address VARCHAR(45),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_billing_audit_created ON billing_audit_logs (created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_billing_audit_action ON billing_audit_logs (action)^^^

-- ============================================================
-- 53. BILLING ADD-ON PURCHASES TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_addon_purchases (
    id BIGSERIAL PRIMARY KEY,
    account_id BIGINT NOT NULL,
    audience VARCHAR(30) NOT NULL,
    addon_id BIGINT NOT NULL,
    addon_code VARCHAR(100) NOT NULL,
    total_credits INTEGER NOT NULL,
    remaining_credits INTEGER NOT NULL,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_addon_purch_account ON billing_addon_purchases (account_id, audience)^^^

-- ============================================================
-- 54. BILLING CREDIT LEDGER TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_credit_ledger (
    id BIGSERIAL PRIMARY KEY,
    account_id BIGINT NOT NULL,
    audience VARCHAR(30) NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    credits_amount INTEGER NOT NULL,
    balance_after INTEGER NOT NULL,
    description VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_credit_ledger_account ON billing_credit_ledger (account_id, audience)^^^

-- ============================================================
-- 54.1 BILLING WEBHOOK EVENTS TABLE (MODULE 14)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(100) NOT NULL UNIQUE,
    provider VARCHAR(50) NOT NULL DEFAULT 'RAZORPAY',
    provider_event_id VARCHAR(150) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACCEPTED',
    signature_valid BOOLEAN NOT NULL DEFAULT FALSE,
    signature VARCHAR(255),
    raw_payload TEXT,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    failure_category VARCHAR(64),
    failure_reason VARCHAR(500),
    payment_transaction_id BIGINT,
    provider_payment_id VARCHAR(150),
    provider_order_id VARCHAR(150),
    billing_account_id BIGINT,
    idempotency_key VARCHAR(128),
    payload_purged_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_billing_webhook_provider_event UNIQUE (provider, provider_event_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_bwh_provider_event ON billing_webhook_events (provider, provider_event_id)^^^
CREATE INDEX IF NOT EXISTS idx_bwh_status_retry ON billing_webhook_events (status, next_retry_at)^^^
CREATE INDEX IF NOT EXISTS idx_bwh_order_id ON billing_webhook_events (provider_order_id)^^^
CREATE INDEX IF NOT EXISTS idx_bwh_payment_id ON billing_webhook_events (provider_payment_id)^^^
CREATE INDEX IF NOT EXISTS idx_bwh_created_at ON billing_webhook_events (created_at DESC)^^^
ALTER TABLE IF EXISTS billing_webhook_events ADD COLUMN IF NOT EXISTS payload_purged_at TIMESTAMP WITHOUT TIME ZONE^^^
CREATE INDEX IF NOT EXISTS idx_bwh_purged_created ON billing_webhook_events (status, created_at, payload_purged_at)^^^

-- ============================================================
-- 55. BILLING IDEMPOTENCY RECORDS TABLE (MODULE 15)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_idempotency_records (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(128) NOT NULL,
    scope VARCHAR(128) NOT NULL,
    billing_account_id BIGINT,
    operation_type VARCHAR(64) NOT NULL,
    request_fingerprint VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    resource_id VARCHAR(128),
    response_payload TEXT,
    error_category VARCHAR(64),
    error_message VARCHAR(500),
    attempt_count INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_billing_idempotency_scope_key UNIQUE (scope, idempotency_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_idem_scope_key ON billing_idempotency_records (scope, idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_idem_status_expires ON billing_idempotency_records (status, expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_idem_resource_id ON billing_idempotency_records (resource_id)^^^
CREATE INDEX IF NOT EXISTS idx_idem_account_id ON billing_idempotency_records (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_idem_created_at ON billing_idempotency_records (created_at DESC)^^^

-- ============================================================
-- 56. BILLING SUBSCRIPTION ENTITLEMENTS & OVERRIDES (MODULE 16)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_subscription_entitlements (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT NOT NULL,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    feature_code VARCHAR(100) NOT NULL,
    feature_name VARCHAR(150),
    value_type VARCHAR(30) NOT NULL,
    boolean_value BOOLEAN,
    numeric_value BIGINT,
    source VARCHAR(50) NOT NULL DEFAULT 'PLAN',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    provisioned_operation_ref VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_sub_entitlement_feature UNIQUE (subscription_id, feature_code, source)
)^^^

CREATE INDEX IF NOT EXISTS idx_sub_ent_account_status ON billing_subscription_entitlements (billing_account_id, status, effective_from, effective_to)^^^
CREATE INDEX IF NOT EXISTS idx_sub_ent_subscription ON billing_subscription_entitlements (subscription_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_sub_ent_feature_code ON billing_subscription_entitlements (feature_code)^^^

CREATE TABLE IF NOT EXISTS billing_entitlement_overrides (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    subscription_id BIGINT,
    feature_code VARCHAR(100) NOT NULL,
    feature_name VARCHAR(150),
    value_type VARCHAR(30) NOT NULL,
    boolean_value BOOLEAN,
    numeric_value BIGINT,
    reason VARCHAR(500) NOT NULL,
    granted_by VARCHAR(100) NOT NULL,
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_ent_override_account_feature ON billing_entitlement_overrides (billing_account_id, feature_code, status)^^^
CREATE INDEX IF NOT EXISTS idx_ent_override_created_at ON billing_entitlement_overrides (created_at DESC)^^^

-- ============================================================
-- 57. BILLING SUBSCRIPTION RENEWALS & RECURRING PAYMENTS (MODULE 17)
-- ============================================================
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS recurring_consent_status VARCHAR(32) DEFAULT 'AUTHORIZED'^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS recurring_mandate_id VARCHAR(128)^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS stored_payment_method_id VARCHAR(128)^^^

CREATE TABLE IF NOT EXISTS billing_subscription_renewals (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT NOT NULL,
    renewal_occurrence_ref VARCHAR(128) NOT NULL,
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    scheduled_renewal_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    plan_code VARCHAR(100),
    billing_interval VARCHAR(30) NOT NULL,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    pricing_snapshot_json TEXT,
    payment_transaction_id BIGINT,
    provider VARCHAR(32) NOT NULL DEFAULT 'RAZORPAY',
    provider_order_id VARCHAR(128),
    provider_payment_id VARCHAR(128),
    idempotency_key VARCHAR(128),
    mandate_id VARCHAR(128),
    payment_method_token VARCHAR(128),
    attempt_count INT NOT NULL DEFAULT 0,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    locked_by VARCHAR(128),
    locked_until TIMESTAMP WITHOUT TIME ZONE,
    failure_category VARCHAR(64),
    failure_reason VARCHAR(500),
    reconciliation_status VARCHAR(32),
    reconciliation_notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sub_renewal_occurrence UNIQUE (subscription_id, period_start, period_end),
    CONSTRAINT uq_renewal_occurrence_ref UNIQUE (renewal_occurrence_ref)
)^^^

CREATE INDEX IF NOT EXISTS idx_renewal_sub_id ON billing_subscription_renewals (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_account_id ON billing_subscription_renewals (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_status ON billing_subscription_renewals (status, next_retry_at)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_scheduled ON billing_subscription_renewals (scheduled_renewal_time)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_lock ON billing_subscription_renewals (locked_until)^^^
CREATE INDEX IF NOT EXISTS idx_renewal_created ON billing_subscription_renewals (created_at DESC)^^^

-- ============================================================
-- 58. FAILED PAYMENT, DUNNING & RECOVERY ENGINE (MODULE 18)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_payment_recovery_cases (
    id BIGSERIAL PRIMARY KEY,
    recovery_case_ref VARCHAR(128) NOT NULL,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    customer_type VARCHAR(32) NOT NULL DEFAULT 'COMPANY',
    renewal_occurrence_ref VARCHAR(128),
    invoice_id BIGINT,
    payment_transaction_id BIGINT,
    provider VARCHAR(32) NOT NULL DEFAULT 'RAZORPAY',
    provider_order_id VARCHAR(128),
    provider_payment_id VARCHAR(128),
    failure_category VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    first_failed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    recovery_deadline TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    grace_period_end_date TIMESTAMP WITHOUT TIME ZONE,
    amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    customer_action_required BOOLEAN NOT NULL DEFAULT FALSE,
    customer_action_type VARCHAR(64),
    customer_safe_message VARCHAR(500),
    internal_error_details TEXT,
    locked_by VARCHAR(128),
    locked_until TIMESTAMP WITHOUT TIME ZONE,
    last_notification_type VARCHAR(64),
    last_notified_at TIMESTAMP WITHOUT TIME ZONE,
    reconciliation_notes TEXT,
    reconciled_by VARCHAR(128),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_recovery_case_ref UNIQUE (recovery_case_ref)
)^^^

CREATE INDEX IF NOT EXISTS idx_recovery_sub_id ON billing_payment_recovery_cases (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_recovery_account_id ON billing_payment_recovery_cases (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_recovery_status_retry ON billing_payment_recovery_cases (status, next_retry_at)^^^
CREATE INDEX IF NOT EXISTS idx_recovery_locked_until ON billing_payment_recovery_cases (locked_until)^^^
CREATE INDEX IF NOT EXISTS idx_recovery_created_at ON billing_payment_recovery_cases (created_at DESC)^^^

CREATE TABLE IF NOT EXISTS billing_payment_recovery_attempts (
    id BIGSERIAL PRIMARY KEY,
    recovery_case_id BIGINT NOT NULL REFERENCES billing_payment_recovery_cases(id) ON DELETE CASCADE,
    attempt_number INT NOT NULL,
    attempt_type VARCHAR(32) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    provider VARCHAR(32),
    provider_payment_id VARCHAR(128),
    status VARCHAR(32) NOT NULL,
    failure_category VARCHAR(64),
    failure_reason VARCHAR(500),
    executed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    duration_ms BIGINT,
    actor VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_recovery_attempt_idemp UNIQUE (idempotency_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_recovery_att_case_id ON billing_payment_recovery_attempts (recovery_case_id)^^^
CREATE INDEX IF NOT EXISTS idx_recovery_att_status ON billing_payment_recovery_attempts (status)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_recovery_attempt_case_number ON billing_payment_recovery_attempts (recovery_case_id, attempt_number)^^^

-- ============================================================
-- 59. CANCELLATION, EXPIRY & GRACE-PERIOD ENGINE (MODULE 19)
-- ============================================================
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS scheduled_cancellation_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS cancellation_effective_date TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS cancellation_feedback VARCHAR(1000)^^^

CREATE TABLE IF NOT EXISTS billing_subscription_cancellations (
    id BIGSERIAL PRIMARY KEY,
    cancellation_ref VARCHAR(128) NOT NULL,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT NOT NULL,
    customer_id BIGINT NOT NULL,
    cancellation_type VARCHAR(32) NOT NULL DEFAULT 'END_OF_PERIOD',
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    requested_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    scheduled_effective_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    executed_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    reason VARCHAR(500),
    feedback VARCHAR(1000),
    requested_by VARCHAR(128) NOT NULL,
    revoked_by VARCHAR(128),
    idempotency_key VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_cancellation_ref UNIQUE (cancellation_ref),
    CONSTRAINT fk_cancel_sub FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cancellation_sub_status ON billing_subscription_cancellations (subscription_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_cancellation_due ON billing_subscription_cancellations (status, scheduled_effective_date)^^^
CREATE INDEX IF NOT EXISTS idx_cancellation_account ON billing_subscription_cancellations (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_cancellation_created_at ON billing_subscription_cancellations (created_at DESC)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_cancellation_subscription_idempotency ON billing_subscription_cancellations (subscription_id, idempotency_key) WHERE idempotency_key IS NOT NULL^^^

CREATE TABLE IF NOT EXISTS billing_subscription_lifecycle_events (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT NOT NULL,
    billing_account_id BIGINT NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    from_status VARCHAR(32),
    to_status VARCHAR(32),
    effective_date TIMESTAMP WITHOUT TIME ZONE,
    reason VARCHAR(500),
    actor VARCHAR(128) NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_lifecycle_event_sub FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_lifecycle_event_sub ON billing_subscription_lifecycle_events (subscription_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_lifecycle_event_account ON billing_subscription_lifecycle_events (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_lifecycle_event_type ON billing_subscription_lifecycle_events (event_type)^^^

-- ============================================================
-- 60. SUBSCRIPTION RECONCILIATION & LIFECYCLE RECOVERY ENGINE (MODULE 20)
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_ref VARCHAR(128) NOT NULL,
    run_type VARCHAR(32) NOT NULL DEFAULT 'ON_DEMAND',
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_target_id BIGINT,
    is_dry_run BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    end_time TIMESTAMP WITHOUT TIME ZONE,
    items_scanned INT NOT NULL DEFAULT 0,
    discrepancies_detected INT NOT NULL DEFAULT 0,
    discrepancies_repaired INT NOT NULL DEFAULT 0,
    discrepancies_unresolved INT NOT NULL DEFAULT 0,
    discrepancies_requiring_review INT NOT NULL DEFAULT 0,
    category_counts_json TEXT,
    severity_counts_json TEXT,
    summary TEXT,
    triggered_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_rec_run_ref UNIQUE (run_ref)
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_run_status ON billing_reconciliation_runs (status, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_rec_run_type ON billing_reconciliation_runs (run_type, created_at DESC)^^^

CREATE TABLE IF NOT EXISTS billing_reconciliation_discrepancies (
    id BIGSERIAL PRIMARY KEY,
    discrepancy_ref VARCHAR(128) NOT NULL,
    run_id BIGINT,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'DETECTED',
    entity_type VARCHAR(64) NOT NULL,
    entity_id BIGINT,
    billing_account_id BIGINT,
    detection_rule VARCHAR(128) NOT NULL,
    evidence_summary VARCHAR(1000),
    evidence_details_json TEXT,
    recommended_action VARCHAR(500),
    auto_repair_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    repair_attempts INT NOT NULL DEFAULT 0,
    last_repair_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    last_repair_error VARCHAR(1000),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by VARCHAR(128),
    resolution_notes VARCHAR(1000),
    assigned_to VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_rec_disc_ref UNIQUE (discrepancy_ref),
    CONSTRAINT fk_rec_disc_run FOREIGN KEY (run_id) REFERENCES billing_reconciliation_runs(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_disc_status_sev ON billing_reconciliation_discrepancies (status, severity)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_cat_status ON billing_reconciliation_discrepancies (category, status)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_entity ON billing_reconciliation_discrepancies (entity_type, entity_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_run ON billing_reconciliation_discrepancies (run_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_account ON billing_reconciliation_discrepancies (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_created_at ON billing_reconciliation_discrepancies (created_at DESC)^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS fingerprint VARCHAR(128)^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS occurrence_count INT NOT NULL DEFAULT 1^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS first_seen_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS last_seen_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS sla_target_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS sla_breached BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM'^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS suppressed_until TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS suppression_reason VARCHAR(500)^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS suppressed_by VARCHAR(128)^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_action VARCHAR(128)^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_approval_required BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_approved_by VARCHAR(128)^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_approved_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS remediation_dry_run_json TEXT^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS investigation_notes_json TEXT^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'INR'^^^
ALTER TABLE billing_reconciliation_discrepancies ADD COLUMN IF NOT EXISTS amount_discrepancy NUMERIC(14, 2)^^^

CREATE INDEX IF NOT EXISTS idx_rec_disc_fingerprint ON billing_reconciliation_discrepancies (fingerprint)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_sla ON billing_reconciliation_discrepancies (sla_breached, sla_target_at)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_priority ON billing_reconciliation_discrepancies (priority)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_suppressed ON billing_reconciliation_discrepancies (suppressed_until)^^^

ALTER TABLE billing_reconciliation_runs ADD COLUMN IF NOT EXISTS checkpoint_json TEXT^^^
ALTER TABLE billing_reconciliation_runs ADD COLUMN IF NOT EXISTS rules_executed_count INT NOT NULL DEFAULT 0^^^
ALTER TABLE billing_reconciliation_runs ADD COLUMN IF NOT EXISTS failed_checks_count INT NOT NULL DEFAULT 0^^^
ALTER TABLE billing_reconciliation_runs ADD COLUMN IF NOT EXISTS provider_available BOOLEAN NOT NULL DEFAULT TRUE^^^

-- ============================================================
-- 61. PROVIDER-BACKED REFUND & REVERSAL ORCHESTRATION ENGINE (MODULE 21)
-- ============================================================
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS subscription_id BIGINT^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS invoice_id BIGINT^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS provider_reference VARCHAR(150)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS failure_category VARCHAR(64)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approval_status VARCHAR(32) DEFAULT 'NOT_REQUIRED'^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approved_by VARCHAR(128)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejected_by VARCHAR(128)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(500)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS reconciliation_status VARCHAR(32)^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS reconciliation_notes TEXT^^^
ALTER TABLE billing_refunds ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

CREATE INDEX IF NOT EXISTS idx_refund_account ON billing_refunds (billing_account_id, created_at DESC)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_refund_transaction_idempotency ON billing_refunds (transaction_id, idempotency_key) WHERE idempotency_key IS NOT NULL^^^
CREATE INDEX IF NOT EXISTS idx_refund_sub_id ON billing_refunds (subscription_id)^^^
CREATE INDEX IF NOT EXISTS idx_refund_approval ON billing_refunds (approval_status, status)^^^

-- ============================================================
-- 62. INVOICE GENERATION & IMMUTABLE FINANCIAL SNAPSHOT ENGINE (MODULE 22)
-- ============================================================
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS billing_event_type VARCHAR(100)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS business_event_id VARCHAR(128)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS period_start TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS period_end TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS payment_terms VARCHAR(100) DEFAULT 'Due Upon Receipt'^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_name VARCHAR(150)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_address VARCHAR(500)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_tax_id VARCHAR(100)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_email VARCHAR(150)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS seller_phone VARCHAR(50)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS customer_tax_id VARCHAR(100)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS customer_tax_status VARCHAR(50) DEFAULT 'TAXABLE'^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS discount_amount NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS taxable_subtotal NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS credits_applied NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_paid NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_refunded NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS amount_due NUMERIC(12, 2) DEFAULT 0.00^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS snapshot_json TEXT^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_status VARCHAR(30) DEFAULT 'PENDING'^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_hash VARCHAR(64)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_generated_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS document_generation_error VARCHAR(500)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS void_reason VARCHAR(500)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS voided_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS voided_by VARCHAR(128)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS correction_type VARCHAR(50)^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS corrected_invoice_id BIGINT^^^
ALTER TABLE billing_invoices ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

CREATE TABLE IF NOT EXISTS billing_invoice_lines (
    id BIGSERIAL PRIMARY KEY,
    invoice_id BIGINT NOT NULL,
    line_number INT NOT NULL,
    description VARCHAR(500) NOT NULL,
    product_id VARCHAR(100),
    product_name VARCHAR(200),
    product_code VARCHAR(100),
    plan_version_id BIGINT,
    quantity INT NOT NULL DEFAULT 1,
    unit_price NUMERIC(12, 2) NOT NULL,
    gross_amount NUMERIC(12, 2) NOT NULL,
    discount_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    taxable_amount NUMERIC(12, 2) NOT NULL,
    tax_rate NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    tax_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    line_total NUMERIC(12, 2) NOT NULL,
    net_total NUMERIC(12, 2),
    line_type VARCHAR(50) DEFAULT 'SUBSCRIPTION',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    period_start TIMESTAMP WITHOUT TIME ZONE,
    period_end TIMESTAMP WITHOUT TIME ZONE,
    discount_explanation VARCHAR(255),
    discount_description VARCHAR(255),
    tax_description VARCHAR(255),
    metadata_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_inv_line_invoice FOREIGN KEY (invoice_id) REFERENCES billing_invoices(id) ON DELETE CASCADE
)^^^

ALTER TABLE billing_invoice_lines ADD COLUMN IF NOT EXISTS line_type VARCHAR(50) DEFAULT 'SUBSCRIPTION'^^^
ALTER TABLE billing_invoice_lines ADD COLUMN IF NOT EXISTS product_code VARCHAR(100)^^^
ALTER TABLE billing_invoice_lines ADD COLUMN IF NOT EXISTS net_total NUMERIC(12, 2)^^^
ALTER TABLE billing_invoice_lines ADD COLUMN IF NOT EXISTS discount_explanation VARCHAR(255)^^^
ALTER TABLE billing_invoice_lines ADD COLUMN IF NOT EXISTS discount_description VARCHAR(255)^^^
ALTER TABLE billing_invoice_lines ADD COLUMN IF NOT EXISTS tax_description VARCHAR(255)^^^
ALTER TABLE billing_invoice_lines ADD COLUMN IF NOT EXISTS metadata_json TEXT^^^

CREATE INDEX IF NOT EXISTS idx_inv_line_invoice ON billing_invoice_lines (invoice_id, line_number)^^^

CREATE TABLE IF NOT EXISTS billing_invoice_sequences (
    sequence_key VARCHAR(50) PRIMARY KEY,
    current_val BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS uk_invoice_event ON billing_invoices (billing_event_type, business_event_id) WHERE billing_event_type IS NOT NULL AND business_event_id IS NOT NULL^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_invoice_idempotency ON billing_invoices (idempotency_key) WHERE idempotency_key IS NOT NULL^^^
CREATE INDEX IF NOT EXISTS idx_invoice_billing_acc ON billing_invoices (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_invoice_created_at ON billing_invoices (created_at DESC)^^^


-- ====================================================================
-- MODULE 01: FEATURE FLAG MANAGEMENT
-- ====================================================================
CREATE TABLE IF NOT EXISTS feature_flags (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    flag_key VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    category VARCHAR(50) NOT NULL,
    owner VARCHAR(100),
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL DEFAULT 'DISABLED',
    version BIGINT NOT NULL DEFAULT 0,
    environment VARCHAR(50) DEFAULT 'Production',
    targeting_scope VARCHAR(50) DEFAULT 'All Tenants',
    rollout_percentage INTEGER DEFAULT 0,
    tags VARCHAR(255),
    module_name VARCHAR(100),
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uq_feature_flag_key UNIQUE (flag_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_feature_flags_status ON feature_flags(status)^^^
CREATE INDEX IF NOT EXISTS idx_feature_flags_category ON feature_flags(category)^^^
CREATE INDEX IF NOT EXISTS idx_feature_flags_enabled ON feature_flags(enabled)^^^
CREATE INDEX IF NOT EXISTS idx_feature_flags_updated_at ON feature_flags(updated_at)^^^

-- ====================================================================
-- MODULE 02: ENVIRONMENT MANAGEMENT
-- ====================================================================
CREATE TABLE IF NOT EXISTS environments (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    env_key VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uq_environments_env_key UNIQUE (env_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_environments_status ON environments(status)^^^
CREATE INDEX IF NOT EXISTS idx_environments_is_default ON environments(is_default)^^^

CREATE TABLE IF NOT EXISTS feature_flag_environment_configs (
    id BIGSERIAL PRIMARY KEY,
    feature_flag_id BIGINT NOT NULL,
    environment_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_flag_env_config UNIQUE (feature_flag_id, environment_id),
    CONSTRAINT fk_flag_env_config_flag FOREIGN KEY (feature_flag_id) REFERENCES feature_flags(id) ON DELETE CASCADE,
    CONSTRAINT fk_flag_env_config_env FOREIGN KEY (environment_id) REFERENCES environments(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_flag_env_config_flag ON feature_flag_environment_configs(feature_flag_id)^^^
CREATE INDEX IF NOT EXISTS idx_flag_env_config_env ON feature_flag_environment_configs(environment_id)^^^
CREATE INDEX IF NOT EXISTS idx_flag_env_config_enabled ON feature_flag_environment_configs(enabled)^^^

-- ====================================================================
-- MODULE 03: TARGETING & SCOPE MANAGEMENT
-- ====================================================================
CREATE TABLE IF NOT EXISTS feature_flag_targeting_rules (
    id BIGSERIAL PRIMARY KEY,
    feature_flag_id BIGINT NOT NULL,
    environment_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    subject_type VARCHAR(50) NOT NULL,
    subject_reference VARCHAR(100),
    effect VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    priority INT NOT NULL DEFAULT 100,
    conditions_json TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_targeting_rule_flag FOREIGN KEY (feature_flag_id) REFERENCES feature_flags(id) ON DELETE CASCADE,
    CONSTRAINT fk_targeting_rule_env FOREIGN KEY (environment_id) REFERENCES environments(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_targeting_rules_flag_env ON feature_flag_targeting_rules(feature_flag_id, environment_id)^^^
CREATE INDEX IF NOT EXISTS idx_targeting_rules_status ON feature_flag_targeting_rules(status)^^^
CREATE INDEX IF NOT EXISTS idx_targeting_rules_subject ON feature_flag_targeting_rules(subject_type, subject_reference)^^^
CREATE INDEX IF NOT EXISTS idx_targeting_rules_priority ON feature_flag_targeting_rules(priority ASC)^^^

-- ====================================================================
-- MODULE 04: ROLLOUT MANAGEMENT
-- ====================================================================
CREATE TABLE IF NOT EXISTS feature_flag_rollouts (
    id BIGSERIAL PRIMARY KEY,
    feature_flag_id BIGINT NOT NULL,
    environment_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    rollout_percentage INT NOT NULL DEFAULT 0,
    rollout_unit VARCHAR(30) NOT NULL DEFAULT 'USER',
    assignment_salt VARCHAR(100) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    paused_at TIMESTAMP WITHOUT TIME ZONE,
    stopped_at TIMESTAMP WITHOUT TIME ZONE,
    archived_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_rollout_flag FOREIGN KEY (feature_flag_id) REFERENCES feature_flags(id) ON DELETE CASCADE,
    CONSTRAINT fk_rollout_env FOREIGN KEY (environment_id) REFERENCES environments(id) ON DELETE CASCADE,
    CONSTRAINT chk_rollout_percentage CHECK (rollout_percentage >= 0 AND rollout_percentage <= 100)
)^^^

CREATE INDEX IF NOT EXISTS idx_rollouts_flag_env ON feature_flag_rollouts(feature_flag_id, environment_id)^^^
CREATE INDEX IF NOT EXISTS idx_rollouts_status ON feature_flag_rollouts(status)^^^
CREATE INDEX IF NOT EXISTS idx_rollouts_unit ON feature_flag_rollouts(rollout_unit)^^^

-- ====================================================================
-- MODULE 06: SCHEDULING MANAGEMENT
-- ====================================================================
CREATE TABLE IF NOT EXISTS feature_flag_schedules (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    operation_type VARCHAR(50) NOT NULL,
    feature_flag_id BIGINT NOT NULL,
    environment_id BIGINT,
    rollout_id BIGINT,
    payload_json TEXT,
    scheduled_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    requested_timezone VARCHAR(50),
    status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
    attempt_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    executed_at TIMESTAMP WITHOUT TIME ZONE,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    last_error_code VARCHAR(100),
    failure_reason VARCHAR(1000),
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    created_by_id BIGINT,
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_schedule_flag FOREIGN KEY (feature_flag_id) REFERENCES feature_flags(id) ON DELETE CASCADE,
    CONSTRAINT fk_schedule_env FOREIGN KEY (environment_id) REFERENCES environments(id) ON DELETE SET NULL,
    CONSTRAINT fk_schedule_rollout FOREIGN KEY (rollout_id) REFERENCES feature_flag_rollouts(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_schedules_status_time ON feature_flag_schedules(status, scheduled_time)^^^
CREATE INDEX IF NOT EXISTS idx_schedules_flag_env ON feature_flag_schedules(feature_flag_id, environment_id)^^^
CREATE INDEX IF NOT EXISTS idx_schedules_created_at ON feature_flag_schedules(created_at)^^^

CREATE TABLE IF NOT EXISTS feature_flag_schedule_history (
    id BIGSERIAL PRIMARY KEY,
    schedule_id BIGINT NOT NULL,
    attempt_number INT NOT NULL,
    status VARCHAR(30) NOT NULL,
    executed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    error_code VARCHAR(100),
    error_message VARCHAR(1000),
    duration_ms BIGINT,
    executor VARCHAR(100),
    CONSTRAINT fk_schedule_history_schedule FOREIGN KEY (schedule_id) REFERENCES feature_flag_schedules(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_schedule_hist_schedule_id ON feature_flag_schedule_history(schedule_id)^^^
CREATE INDEX IF NOT EXISTS idx_schedule_hist_executed_at ON feature_flag_schedule_history(executed_at)^^^

-- ====================================================================
-- MODULE 07: COMPANY OVERRIDES MANAGEMENT
-- ====================================================================
CREATE TABLE IF NOT EXISTS feature_flag_company_overrides (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_flag_id BIGINT NOT NULL,
    environment_id BIGINT,
    override_type VARCHAR(30) NOT NULL,
    rollout_percentage INT,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    starts_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    reason VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    created_by_id BIGINT,
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_by VARCHAR(100),
    CONSTRAINT fk_company_override_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_override_flag FOREIGN KEY (feature_flag_id) REFERENCES feature_flags(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_override_env FOREIGN KEY (environment_id) REFERENCES environments(id) ON DELETE CASCADE,
    CONSTRAINT chk_override_percentage CHECK (rollout_percentage IS NULL OR (rollout_percentage >= 0 AND rollout_percentage <= 100))
)^^^

CREATE INDEX IF NOT EXISTS idx_company_overrides_company ON feature_flag_company_overrides(company_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_overrides_flag ON feature_flag_company_overrides(feature_flag_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_overrides_env ON feature_flag_company_overrides(environment_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_overrides_status ON feature_flag_company_overrides(status)^^^
CREATE INDEX IF NOT EXISTS idx_company_overrides_lookup ON feature_flag_company_overrides(company_id, feature_flag_id, environment_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_company_overrides_expires_at ON feature_flag_company_overrides(expires_at)^^^

CREATE TABLE IF NOT EXISTS feature_flag_company_override_history (
    id BIGSERIAL PRIMARY KEY,
    override_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    feature_flag_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    previous_type VARCHAR(30),
    new_type VARCHAR(30),
    details VARCHAR(500),
    actor VARCHAR(100),
    actor_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_override_hist_parent FOREIGN KEY (override_id) REFERENCES feature_flag_company_overrides(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_override_hist_override_id ON feature_flag_company_override_history(override_id)^^^
CREATE INDEX IF NOT EXISTS idx_override_hist_created_at ON feature_flag_company_override_history(created_at)^^^

-- ============================================================
-- HIRRAPP NETWORK SYSTEM — MODULE 1 SCHEMA
-- Table: follows
-- Directional follow relationship between individuals and companies
-- ============================================================
CREATE TABLE IF NOT EXISTS follows (
    id BIGSERIAL PRIMARY KEY,
    follower_type VARCHAR(20) NOT NULL DEFAULT 'USER',
    follower_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL,
    target_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_follower_target UNIQUE (follower_type, follower_id, target_type, target_id),
    CONSTRAINT chk_no_self_follow CHECK (NOT (follower_type = target_type AND follower_id = target_id)),
    CONSTRAINT chk_valid_follower_type CHECK (follower_type IN ('USER', 'COMPANY')),
    CONSTRAINT chk_valid_target_type CHECK (target_type IN ('USER', 'COMPANY', 'JOB', 'TOPIC'))
)^^^

-- Keep existing databases compatible before creating indexes on the expanded
-- follow relationship columns.
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS follower_type VARCHAR(20) NOT NULL DEFAULT 'USER'^^^
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS target_type VARCHAR(20) NOT NULL DEFAULT 'USER'^^^
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS follower_id BIGINT^^^
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS target_id BIGINT^^^

CREATE INDEX IF NOT EXISTS idx_follows_follower ON follows (follower_type, follower_id)^^^
CREATE INDEX IF NOT EXISTS idx_follows_target ON follows (target_type, target_id)^^^
CREATE INDEX IF NOT EXISTS idx_follows_lookup ON follows (follower_type, follower_id, target_type, target_id)^^^
CREATE INDEX IF NOT EXISTS idx_follows_created_at ON follows (created_at DESC)^^^

-- ============================================================
-- FEATURE FLAGS PLATFORM — MODULE 08: FEATURE DEPENDENCIES
-- ============================================================
CREATE TABLE IF NOT EXISTS feature_flag_dependencies (
    id BIGSERIAL PRIMARY KEY,
    dependent_flag_id BIGINT NOT NULL,
    required_flag_id BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    description VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    created_by_id BIGINT,
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_dep_dependent_flag FOREIGN KEY (dependent_flag_id) REFERENCES feature_flags(id) ON DELETE CASCADE,
    CONSTRAINT fk_dep_required_flag FOREIGN KEY (required_flag_id) REFERENCES feature_flags(id) ON DELETE CASCADE,
    CONSTRAINT uk_feature_dependency UNIQUE (dependent_flag_id, required_flag_id),
    CONSTRAINT chk_no_self_dependency CHECK (dependent_flag_id <> required_flag_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_feature_dependencies_dependent ON feature_flag_dependencies(dependent_flag_id)^^^
CREATE INDEX IF NOT EXISTS idx_feature_dependencies_required ON feature_flag_dependencies(required_flag_id)^^^
CREATE INDEX IF NOT EXISTS idx_feature_dependencies_status ON feature_flag_dependencies(status)^^^

CREATE TABLE IF NOT EXISTS feature_flag_dependency_history (
    id BIGSERIAL PRIMARY KEY,
    dependency_id BIGINT NOT NULL,
    dependent_flag_id BIGINT NOT NULL,
    required_flag_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    details VARCHAR(500),
    actor VARCHAR(100),
    actor_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_dep_history_parent FOREIGN KEY (dependency_id) REFERENCES feature_flag_dependencies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_dep_history_dependency_id ON feature_flag_dependency_history(dependency_id)^^^
CREATE INDEX IF NOT EXISTS idx_dep_history_created_at ON feature_flag_dependency_history(created_at)^^^

-- ============================================================
-- FEATURE FLAGS PLATFORM — MODULE 09: FEATURE ANALYTICS & MONITORING
-- ============================================================
CREATE TABLE IF NOT EXISTS feature_evaluation_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    feature_flag_id BIGINT,
    feature_key VARCHAR(100) NOT NULL,
    environment_id BIGINT,
    environment_key VARCHAR(50) NOT NULL,
    outcome VARCHAR(20) NOT NULL,
    reason_code VARCHAR(50) NOT NULL,
    reason VARCHAR(500),
    latency_ms BIGINT NOT NULL DEFAULT 0,
    company_id BIGINT,
    user_id BIGINT,
    rollout_id BIGINT,
    rollout_percentage INTEGER,
    matched_rule_id BIGINT,
    evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_eval_event_flag FOREIGN KEY (feature_flag_id) REFERENCES feature_flags(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_eval_events_evaluated_at ON feature_evaluation_events(evaluated_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_eval_events_feature_date ON feature_evaluation_events(feature_key, evaluated_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_eval_events_env_date ON feature_evaluation_events(environment_key, evaluated_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_eval_events_company_date ON feature_evaluation_events(company_id, evaluated_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_eval_events_outcome ON feature_evaluation_events(outcome)^^^
CREATE INDEX IF NOT EXISTS idx_eval_events_reason_code ON feature_evaluation_events(reason_code)^^^
CREATE INDEX IF NOT EXISTS idx_eval_events_rollout_id ON feature_evaluation_events(rollout_id)^^^

CREATE TABLE IF NOT EXISTS feature_evaluation_daily_aggregates (
    id BIGSERIAL PRIMARY KEY,
    bucket_date DATE NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    environment_key VARCHAR(50) NOT NULL,
    company_id BIGINT,
    total_evaluations BIGINT NOT NULL DEFAULT 0,
    enabled_evaluations BIGINT NOT NULL DEFAULT 0,
    disabled_evaluations BIGINT NOT NULL DEFAULT 0,
    error_evaluations BIGINT NOT NULL DEFAULT 0,
    dependency_failure_evaluations BIGINT NOT NULL DEFAULT 0,
    total_latency_ms BIGINT NOT NULL DEFAULT 0,
    min_latency_ms BIGINT NOT NULL DEFAULT 0,
    max_latency_ms BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_feature_eval_agg UNIQUE (bucket_date, feature_key, environment_key, company_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_eval_agg_date ON feature_evaluation_daily_aggregates(bucket_date DESC)^^^
CREATE INDEX IF NOT EXISTS idx_eval_agg_feature_date ON feature_evaluation_daily_aggregates(feature_key, bucket_date DESC)^^^
CREATE INDEX IF NOT EXISTS idx_eval_agg_env_date ON feature_evaluation_daily_aggregates(environment_key, bucket_date DESC)^^^
CREATE INDEX IF NOT EXISTS idx_eval_agg_company_date ON feature_evaluation_daily_aggregates(company_id, bucket_date DESC)^^^

-- ============================================================
-- FEATURE FLAGS PLATFORM — MODULE 10: FEATURE AUDIT & SECURITY
-- ============================================================
CREATE TABLE IF NOT EXISTS feature_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    category VARCHAR(30) NOT NULL,
    action VARCHAR(60) NOT NULL,
    resource_type VARCHAR(30) NOT NULL,
    resource_id VARCHAR(64),
    feature_key VARCHAR(100),
    environment_key VARCHAR(50),
    company_id BIGINT,
    actor_id BIGINT,
    actor_email VARCHAR(120),
    actor_role VARCHAR(50),
    ip_address VARCHAR(50),
    correlation_id VARCHAR(64),
    outcome VARCHAR(20) NOT NULL,
    reason_code VARCHAR(50),
    change_summary VARCHAR(1000),
    before_state TEXT,
    after_state TEXT,
    diff_summary TEXT,
    previous_hash VARCHAR(64),
    record_hash VARCHAR(64) NOT NULL,
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_fal_timestamp ON feature_audit_logs(timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_fal_action ON feature_audit_logs(action)^^^
CREATE INDEX IF NOT EXISTS idx_fal_feature_key ON feature_audit_logs(feature_key)^^^
CREATE INDEX IF NOT EXISTS idx_fal_resource ON feature_audit_logs(resource_type, resource_id)^^^
CREATE INDEX IF NOT EXISTS idx_fal_category ON feature_audit_logs(category)^^^
CREATE INDEX IF NOT EXISTS idx_fal_actor ON feature_audit_logs(actor_email)^^^
CREATE INDEX IF NOT EXISTS idx_fal_correlation ON feature_audit_logs(correlation_id)^^^
CREATE INDEX IF NOT EXISTS idx_fal_company ON feature_audit_logs(company_id)^^^
CREATE INDEX IF NOT EXISTS idx_fal_outcome ON feature_audit_logs(outcome)^^^

-- ============================================================
-- HIRRAPP NETWORK & FOLLOWING ECOSYSTEM (MODULES 1-14)
-- ============================================================
CREATE TABLE IF NOT EXISTS follows (
    id BIGSERIAL PRIMARY KEY,
    follower_type VARCHAR(20) NOT NULL DEFAULT 'USER',
    follower_id BIGINT NOT NULL,
    target_type VARCHAR(20) NOT NULL DEFAULT 'USER',
    target_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_follow_follower_target UNIQUE (follower_type, follower_id, target_type, target_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_follow_follower ON follows(follower_type, follower_id)^^^
CREATE INDEX IF NOT EXISTS idx_follow_target ON follows(target_type, target_id)^^^
CREATE INDEX IF NOT EXISTS idx_follow_composite ON follows(follower_type, follower_id, target_type, target_id)^^^

CREATE TABLE IF NOT EXISTS blocks (
    id BIGSERIAL PRIMARY KEY,
    blocker_type VARCHAR(20) NOT NULL DEFAULT 'USER',
    blocker_id BIGINT NOT NULL,
    blocked_type VARCHAR(20) NOT NULL DEFAULT 'USER',
    blocked_id BIGINT NOT NULL,
    reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_blocker_blocked UNIQUE (blocker_type, blocker_id, blocked_type, blocked_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_block_lookup ON blocks(blocker_type, blocker_id, blocked_type, blocked_id)^^^
CREATE INDEX IF NOT EXISTS idx_blocked_lookup ON blocks(blocked_type, blocked_id)^^^

-- ============================================================
-- INTEGRATION PLATFORM MODULE 01: ARCHITECTURE AUDIT RUNS
-- ============================================================
CREATE TABLE IF NOT EXISTS integration_audit_runs (
    id BIGSERIAL PRIMARY KEY,
    executed_by VARCHAR(100) NOT NULL,
    actor_role VARCHAR(50) NOT NULL,
    scope_filter VARCHAR(30),
    readiness_score INT NOT NULL,
    total_findings INT NOT NULL,
    critical_findings INT NOT NULL,
    execution_duration_ms BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_audit_runs_created ON integration_audit_runs (created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_integ_audit_runs_actor ON integration_audit_runs (executed_by)^^^

-- ============================================================
-- INTEGRATION PLATFORM MODULE 02: SHARED INTEGRATION PLATFORM CORE
-- ============================================================
CREATE TABLE IF NOT EXISTS integration_providers (
    id BIGSERIAL PRIMARY KEY,
    provider_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(1000),
    detailed_description VARCHAR(2000),
    category VARCHAR(50) NOT NULL,
    auth_type VARCHAR(30) NOT NULL,
    provider_type VARCHAR(50) NOT NULL DEFAULT 'EXTERNAL_SERVICE',
    supported_scopes VARCHAR(150) NOT NULL,
    supported_capabilities VARCHAR(500),
    docs_url VARCHAR(300),
    website_url VARCHAR(300),
    icon_key VARCHAR(50),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    adapter_implemented BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE integration_providers ADD COLUMN IF NOT EXISTS detailed_description VARCHAR(2000)^^^
ALTER TABLE integration_providers ADD COLUMN IF NOT EXISTS provider_type VARCHAR(50) NOT NULL DEFAULT 'EXTERNAL_SERVICE'^^^
ALTER TABLE integration_providers ADD COLUMN IF NOT EXISTS website_url VARCHAR(300)^^^
ALTER TABLE integration_providers ADD COLUMN IF NOT EXISTS adapter_implemented BOOLEAN NOT NULL DEFAULT FALSE^^^

CREATE INDEX IF NOT EXISTS idx_integ_prov_category ON integration_providers (category)^^^
CREATE INDEX IF NOT EXISTS idx_integ_prov_status ON integration_providers (status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_prov_type ON integration_providers (provider_type)^^^

CREATE TABLE IF NOT EXISTS integration_instances (
    id BIGSERIAL PRIMARY KEY,
    instance_key VARCHAR(64) NOT NULL UNIQUE,
    provider_id VARCHAR(64) NOT NULL,
    name VARCHAR(150) NOT NULL,
    scope VARCHAR(30) NOT NULL,
    company_id BIGINT,
    user_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_CONFIGURED',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    config_metadata TEXT,
    status_message VARCHAR(500),
    last_health_checked_at TIMESTAMP WITHOUT TIME ZONE,
    created_by VARCHAR(100) NOT NULL,
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_integ_inst_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_inst_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_integ_inst_ownership CHECK (
        (scope = 'COMPANY' AND company_id IS NOT NULL AND user_id IS NULL) OR
        (scope = 'PERSONAL_USER' AND user_id IS NOT NULL AND company_id IS NULL) OR
        (scope = 'PLATFORM' AND company_id IS NULL AND user_id IS NULL) OR
        (scope = 'SYSTEM' AND company_id IS NULL AND user_id IS NULL)
    )
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_inst_scope_company ON integration_instances (scope, company_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_inst_scope_user ON integration_instances (scope, user_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_inst_provider ON integration_instances (provider_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_inst_status ON integration_instances (status)^^^

CREATE TABLE IF NOT EXISTS integration_activity_logs (
    id BIGSERIAL PRIMARY KEY,
    instance_id BIGINT NOT NULL,
    provider_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    performed_by VARCHAR(100) NOT NULL,
    user_role VARCHAR(50) NOT NULL,
    scope VARCHAR(30) NOT NULL,
    details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_act_instance_created ON integration_activity_logs (instance_id, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_integ_act_performer ON integration_activity_logs (performed_by)^^^
CREATE INDEX IF NOT EXISTS idx_integ_act_event ON integration_activity_logs (event_type)^^^

-- Module 15: delivery intent and safe provider-acceptance tracking. Message bodies and credentials are never stored here.
CREATE TABLE IF NOT EXISTS integration_deliveries (
    id BIGSERIAL PRIMARY KEY,
    integration_id BIGINT NOT NULL REFERENCES integration_instances(id) ON DELETE CASCADE,
    provider_id VARCHAR(64) NOT NULL,
    scope VARCHAR(30) NOT NULL,
    company_id BIGINT,
    requested_by VARCHAR(100) NOT NULL,
    channel VARCHAR(30) NOT NULL,
    destination VARCHAR(320) NOT NULL,
    status VARCHAR(30) NOT NULL,
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 3,
    available_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    provider_reference VARCHAR(255),
    failure_summary VARCHAR(500),
    accepted_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    version BIGINT
)^^^
CREATE INDEX IF NOT EXISTS idx_integ_delivery_instance_created ON integration_deliveries (integration_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_integ_delivery_due ON integration_deliveries (status, available_at ASC)^^^

-- Module 06: Universal Add Integration Wizard Sessions
CREATE TABLE IF NOT EXISTS integration_wizard_sessions (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    provider_id VARCHAR(64),
    scope VARCHAR(30),
    company_id BIGINT,
    current_stage VARCHAR(30) NOT NULL DEFAULT 'SELECT_PROVIDER',
    config_draft TEXT,
    authorization_status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    oauth_state VARCHAR(64),
    validation_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    validation_message VARCHAR(500),
    completed_instance_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_integ_wiz_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_wiz_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_wiz_instance FOREIGN KEY (completed_instance_id) REFERENCES integration_instances(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_wiz_session_id ON integration_wizard_sessions (session_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_wiz_user ON integration_wizard_sessions (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_wiz_company ON integration_wizard_sessions (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_wiz_status ON integration_wizard_sessions (status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_wiz_expires ON integration_wizard_sessions (expires_at)^^^

-- Module 07: Integration Details & Lifecycle Management Schema Extensions
ALTER TABLE integration_instances ADD COLUMN IF NOT EXISTS last_validated_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE integration_instances ADD COLUMN IF NOT EXISTS last_validation_status VARCHAR(30)^^^
ALTER TABLE integration_instances ADD COLUMN IF NOT EXISTS last_error_summary VARCHAR(500)^^^
ALTER TABLE integration_instances ADD COLUMN IF NOT EXISTS health_status VARCHAR(30) NOT NULL DEFAULT 'UNKNOWN'^^^
ALTER TABLE integration_instances ADD COLUMN IF NOT EXISTS decommissioned_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE integration_instances ADD COLUMN IF NOT EXISTS decommission_reason VARCHAR(500)^^^

CREATE INDEX IF NOT EXISTS idx_integ_inst_health ON integration_instances (health_status)^^^

-- Module 09: Secure Credential Vault Schema
CREATE TABLE IF NOT EXISTS integration_credentials (
    id BIGSERIAL PRIMARY KEY,
    instance_id BIGINT NOT NULL UNIQUE,
    provider_id VARCHAR(64) NOT NULL DEFAULT 'UNKNOWN',
    credential_type VARCHAR(50) NOT NULL,
    encrypted_payload TEXT NOT NULL,
    nonce VARCHAR(64) NOT NULL,
    key_version VARCHAR(20) NOT NULL,
    algorithm VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_rotated_at TIMESTAMP WITHOUT TIME ZONE,
    last_validated_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_by VARCHAR(100) NOT NULL DEFAULT 'SYSTEM',
    updated_by VARCHAR(100),
    version BIGINT DEFAULT 0,
    CONSTRAINT fk_integration_credential_instance FOREIGN KEY (instance_id) REFERENCES integration_instances(id) ON DELETE CASCADE
)^^^

ALTER TABLE integration_credentials ADD COLUMN IF NOT EXISTS provider_id VARCHAR(64) DEFAULT 'UNKNOWN'^^^
ALTER TABLE integration_credentials ADD COLUMN IF NOT EXISTS last_validated_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE integration_credentials ADD COLUMN IF NOT EXISTS created_by VARCHAR(100) DEFAULT 'SYSTEM'^^^
ALTER TABLE integration_credentials ADD COLUMN IF NOT EXISTS updated_by VARCHAR(100)^^^

CREATE INDEX IF NOT EXISTS idx_int_cred_instance_id ON integration_credentials(instance_id)^^^
CREATE INDEX IF NOT EXISTS idx_int_cred_status ON integration_credentials(status)^^^
CREATE INDEX IF NOT EXISTS idx_int_cred_key_version ON integration_credentials(key_version)^^^

-- Module 10: OAuth 2.0 Transactions and External Account Connections
CREATE TABLE IF NOT EXISTS integration_oauth_transactions (
    id BIGSERIAL PRIMARY KEY,
    transaction_id VARCHAR(64) NOT NULL UNIQUE,
    state VARCHAR(128) NOT NULL UNIQUE,
    instance_id BIGINT,
    wizard_session_id VARCHAR(64),
    provider_id VARCHAR(64) NOT NULL,
    scope VARCHAR(30) NOT NULL,
    company_id BIGINT,
    user_id BIGINT NOT NULL,
    code_verifier VARCHAR(128),
    nonce VARCHAR(128),
    redirect_uri VARCHAR(500) NOT NULL,
    requested_scopes VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'INITIATED',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITHOUT TIME ZONE,
    error_message VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_oauth_tx_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_oauth_tx_instance FOREIGN KEY (instance_id) REFERENCES integration_instances(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_oauth_tx_state ON integration_oauth_transactions (state)^^^
CREATE INDEX IF NOT EXISTS idx_oauth_tx_status ON integration_oauth_transactions (status)^^^
CREATE INDEX IF NOT EXISTS idx_oauth_tx_expires ON integration_oauth_transactions (expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_oauth_tx_inst ON integration_oauth_transactions (instance_id)^^^

CREATE TABLE IF NOT EXISTS integration_external_accounts (
    id BIGSERIAL PRIMARY KEY,
    instance_id BIGINT NOT NULL UNIQUE,
    provider_id VARCHAR(64) NOT NULL,
    external_account_id VARCHAR(150) NOT NULL,
    display_name VARCHAR(150),
    email VARCHAR(150),
    granted_scopes VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'CONNECTED',
    connected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_authorized_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    token_expires_at TIMESTAMP WITHOUT TIME ZONE,
    last_refresh_at TIMESTAMP WITHOUT TIME ZONE,
    disconnected_at TIMESTAMP WITHOUT TIME ZONE,
    disconnection_reason VARCHAR(500),
    remote_revocation_status VARCHAR(30) NOT NULL DEFAULT 'NOT_SUPPORTED',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0,
    CONSTRAINT fk_ext_acc_instance FOREIGN KEY (instance_id) REFERENCES integration_instances(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_ext_acc_instance_id ON integration_external_accounts (instance_id)^^^
CREATE INDEX IF NOT EXISTS idx_ext_acc_provider_ext_id ON integration_external_accounts (provider_id, external_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_ext_acc_status ON integration_external_accounts (status)^^^

-- Module 11: Platform API Key Management
CREATE TABLE IF NOT EXISTS platform_api_keys (
    id BIGSERIAL PRIMARY KEY,
    key_identifier VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    ownership_scope VARCHAR(30) NOT NULL,
    company_id BIGINT,
    owner_user_id BIGINT NOT NULL,
    key_prefix VARCHAR(32) NOT NULL,
    key_hash VARCHAR(128) NOT NULL,
    scopes VARCHAR(500) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    environment VARCHAR(30) NOT NULL DEFAULT 'live',
    rate_limit_per_minute INTEGER,
    last_used_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_by_user_id BIGINT,
    revocation_reason VARCHAR(500),
    rotated_from_key_id BIGINT,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0,
    CONSTRAINT fk_pak_user FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_pak_identifier ON platform_api_keys (key_identifier)^^^
CREATE INDEX IF NOT EXISTS idx_pak_scope_company ON platform_api_keys (ownership_scope, company_id)^^^
CREATE INDEX IF NOT EXISTS idx_pak_owner_user ON platform_api_keys (owner_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_pak_status ON platform_api_keys (status)^^^
CREATE INDEX IF NOT EXISTS idx_pak_expires_at ON platform_api_keys (expires_at)^^^

-- Module 13: Integration Consent and Authorization Management
CREATE TABLE IF NOT EXISTS integration_consents (
    id BIGSERIAL PRIMARY KEY,
    consent_key VARCHAR(64) NOT NULL UNIQUE,
    instance_id BIGINT NOT NULL,
    provider_id VARCHAR(64) NOT NULL,
    scope VARCHAR(30) NOT NULL,
    company_id BIGINT,
    user_id BIGINT NOT NULL,
    requesting_user_id BIGINT NOT NULL,
    requested_scopes VARCHAR(1000) NOT NULL,
    granted_scopes VARCHAR(1000),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    access_purpose VARCHAR(500),
    disclosure_version VARCHAR(50) NOT NULL DEFAULT 'v1.0',
    authorization_method VARCHAR(50) NOT NULL DEFAULT 'OAUTH2_PKCE',
    provider_auth_status VARCHAR(50) NOT NULL DEFAULT 'PENDING_VERIFICATION',
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    approved_by_user_id BIGINT,
    rejected_at TIMESTAMP WITHOUT TIME ZONE,
    rejected_by_user_id BIGINT,
    rejection_reason VARCHAR(500),
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_by_user_id BIGINT,
    revocation_reason VARCHAR(500),
    remote_revocation_status VARCHAR(30) NOT NULL DEFAULT 'NOT_ATTEMPTED',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0,
    CONSTRAINT fk_integ_consent_instance FOREIGN KEY (instance_id) REFERENCES integration_instances(id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_consent_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_consent_req_user FOREIGN KEY (requesting_user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_consent_key ON integration_consents (consent_key)^^^
CREATE INDEX IF NOT EXISTS idx_integ_consent_instance_id ON integration_consents (instance_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_consent_status ON integration_consents (status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_consent_scope_company ON integration_consents (scope, company_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_consent_scope_user ON integration_consents (scope, user_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_consent_expires_at ON integration_consents (expires_at)^^^

CREATE TABLE IF NOT EXISTS integration_consent_history (
    id BIGSERIAL PRIMARY KEY,
    consent_id BIGINT NOT NULL,
    instance_id BIGINT NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30) NOT NULL,
    actor_id BIGINT,
    actor_email VARCHAR(150),
    action VARCHAR(50) NOT NULL,
    details VARCHAR(1000),
    granted_scopes_snapshot VARCHAR(1000),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_consent_hist_consent FOREIGN KEY (consent_id) REFERENCES integration_consents(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_consent_hist_consent_id ON integration_consent_history (consent_id)^^^
CREATE INDEX IF NOT EXISTS idx_consent_hist_instance_id ON integration_consent_history (instance_id)^^^

-- Module 16A: persistent, tenant-inherited synchronization foundation.
-- No provider credentials or external payloads are stored in these tables.
CREATE TABLE IF NOT EXISTS integration_sync_runs (
    id BIGSERIAL PRIMARY KEY,
    instance_id BIGINT NOT NULL REFERENCES integration_instances(id) ON DELETE CASCADE,
    provider_id VARCHAR(64) NOT NULL,
    scope VARCHAR(30) NOT NULL,
    company_id BIGINT,
    user_id BIGINT,
    operation VARCHAR(64) NOT NULL,
    trigger_type VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    last_progress_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    pages_processed INTEGER NOT NULL DEFAULT 0,
    records_discovered BIGINT NOT NULL DEFAULT 0,
    records_processed BIGINT NOT NULL DEFAULT 0,
    records_imported BIGINT NOT NULL DEFAULT 0,
    records_skipped BIGINT NOT NULL DEFAULT 0,
    records_failed BIGINT NOT NULL DEFAULT 0,
    retry_count INTEGER NOT NULL DEFAULT 0,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    error_code VARCHAR(80),
    error_summary VARCHAR(500),
    initiated_by VARCHAR(100) NOT NULL,
    correlation_id VARCHAR(64) NOT NULL,
    active_key VARCHAR(180),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT,
    CONSTRAINT uk_sync_run_active_key UNIQUE (active_key)
)^^^
CREATE INDEX IF NOT EXISTS idx_sync_run_instance_created ON integration_sync_runs (instance_id, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_sync_run_status_created ON integration_sync_runs (status, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_sync_run_retry ON integration_sync_runs (status, next_retry_at)^^^
CREATE INDEX IF NOT EXISTS idx_sync_run_correlation ON integration_sync_runs (correlation_id)^^^

CREATE TABLE IF NOT EXISTS integration_sync_checkpoints (
    id BIGSERIAL PRIMARY KEY,
    run_id BIGINT NOT NULL REFERENCES integration_sync_runs(id) ON DELETE CASCADE,
    operation VARCHAR(64) NOT NULL,
    sequence_number INTEGER NOT NULL,
    provider_cursor VARCHAR(2000),
    records_processed_before BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sync_checkpoint_run_seq UNIQUE (run_id, sequence_number)
)^^^
CREATE INDEX IF NOT EXISTS idx_sync_checkpoint_run_seq ON integration_sync_checkpoints (run_id, sequence_number)^^^

ALTER TABLE integration_sync_runs ADD COLUMN IF NOT EXISTS records_updated BIGINT NOT NULL DEFAULT 0^^^
ALTER TABLE integration_sync_runs ADD COLUMN IF NOT EXISTS records_duplicates BIGINT NOT NULL DEFAULT 0^^^
ALTER TABLE integration_sync_runs ADD COLUMN IF NOT EXISTS records_conflicts BIGINT NOT NULL DEFAULT 0^^^

-- Module 16B: provider/instance-scoped mappings. A mapping is written only
-- after the internal record transaction has successfully persisted.
CREATE TABLE IF NOT EXISTS integration_external_resource_mappings (
    id BIGSERIAL PRIMARY KEY,
    provider_id VARCHAR(64) NOT NULL,
    instance_id BIGINT NOT NULL REFERENCES integration_instances(id) ON DELETE CASCADE,
    resource_type VARCHAR(30) NOT NULL,
    external_resource_id VARCHAR(200) NOT NULL,
    internal_resource_type VARCHAR(40) NOT NULL,
    internal_resource_id BIGINT NOT NULL,
    company_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    last_imported_at TIMESTAMP WITHOUT TIME ZONE,
    last_external_updated_at TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT,
    CONSTRAINT uk_external_mapping_identity UNIQUE (instance_id, resource_type, external_resource_id)
)^^^
CREATE INDEX IF NOT EXISTS idx_external_mapping_internal ON integration_external_resource_mappings (internal_resource_type, internal_resource_id)^^^

CREATE TABLE IF NOT EXISTS integration_import_items (
    id BIGSERIAL PRIMARY KEY,
    run_id BIGINT NOT NULL REFERENCES integration_sync_runs(id) ON DELETE CASCADE,
    instance_id BIGINT NOT NULL REFERENCES integration_instances(id) ON DELETE CASCADE,
    resource_type VARCHAR(30) NOT NULL,
    external_resource_id VARCHAR(200) NOT NULL,
    status VARCHAR(30) NOT NULL,
    internal_resource_id BIGINT,
    reason_code VARCHAR(80),
    safe_message VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_import_item_run_status ON integration_import_items (run_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_import_item_external ON integration_import_items (instance_id, external_resource_id)^^^

-- ============================================================
-- COMPATIBILITY UPGRADES FOR EXISTING INSTALLATIONS
-- ============================================================
-- Older databases may have been created before follows became polymorphic.
-- CREATE TABLE IF NOT EXISTS does not alter such tables, so upgrade the
-- columns explicitly and backfill legacy rows as USER relationships.
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS follower_type VARCHAR(20) NOT NULL DEFAULT 'USER'^^^
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS target_type VARCHAR(20) NOT NULL DEFAULT 'USER'^^^
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS follower_id BIGINT^^^
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS target_id BIGINT^^^
ALTER TABLE IF EXISTS follows
    ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP^^^

CREATE INDEX IF NOT EXISTS idx_follows_follower ON follows (follower_type, follower_id)^^^
CREATE INDEX IF NOT EXISTS idx_follows_target ON follows (target_type, target_id)^^^
CREATE INDEX IF NOT EXISTS idx_follows_lookup ON follows (follower_type, follower_id, target_type, target_id)^^^
CREATE INDEX IF NOT EXISTS idx_follows_created_at ON follows (created_at DESC)^^^

-- FeatureAuditEvent was introduced after the original feature_audit_logs
-- table. Keep it as a separate append-only event stream used by the entity.
CREATE TABLE IF NOT EXISTS feature_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(36) NOT NULL UNIQUE,
    sequence_number BIGINT NOT NULL UNIQUE,
    event_type VARCHAR(40) NOT NULL,
    action VARCHAR(60) NOT NULL,
    resource_type VARCHAR(40) NOT NULL,
    resource_id BIGINT,
    feature_key VARCHAR(100),
    environment_key VARCHAR(50),
    company_id BIGINT,
    outcome VARCHAR(20) NOT NULL,
    actor_id BIGINT,
    actor_email VARCHAR(120) NOT NULL,
    actor_type VARCHAR(30) NOT NULL,
    ip_address VARCHAR(64),
    correlation_id VARCHAR(64),
    timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    before_state_json TEXT,
    after_state_json TEXT,
    change_summary VARCHAR(1500),
    reason VARCHAR(500),
    failure_category VARCHAR(100),
    previous_hash VARCHAR(64),
    current_hash VARCHAR(64) NOT NULL
)^^^

ALTER TABLE IF EXISTS feature_audit_events
    ALTER COLUMN resource_id TYPE BIGINT
    USING CASE
        WHEN resource_id::TEXT ~ '^[0-9]+$' THEN resource_id::TEXT::BIGINT
        ELSE NULL
    END^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_fa_sequence ON feature_audit_events (sequence_number)^^^
CREATE INDEX IF NOT EXISTS idx_fa_timestamp ON feature_audit_events (timestamp)^^^
CREATE INDEX IF NOT EXISTS idx_fa_feature_key ON feature_audit_events (feature_key)^^^
CREATE INDEX IF NOT EXISTS idx_fa_resource ON feature_audit_events (resource_type, resource_id)^^^
CREATE INDEX IF NOT EXISTS idx_fa_event_type ON feature_audit_events (event_type)^^^
CREATE INDEX IF NOT EXISTS idx_fa_action ON feature_audit_events (action)^^^
CREATE INDEX IF NOT EXISTS idx_fa_actor_email ON feature_audit_events (actor_email)^^^

-- Module 19: owner-scoped webhook endpoint management. Existing webhook
-- configuration rows remain compatible and are treated as legacy admin rows.
CREATE TABLE IF NOT EXISTS webhook_configs (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    owner_user_id BIGINT,
    url VARCHAR(1000) NOT NULL,
    events TEXT NOT NULL,
    secret_token TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    config_version INTEGER NOT NULL DEFAULT 1,
    last_triggered TIMESTAMP WITHOUT TIME ZONE,
    last_status VARCHAR(30),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE IF EXISTS webhook_configs ADD COLUMN IF NOT EXISTS description VARCHAR(1000)^^^
ALTER TABLE IF EXISTS webhook_configs ADD COLUMN IF NOT EXISTS owner_user_id BIGINT^^^
ALTER TABLE IF EXISTS webhook_configs ADD COLUMN IF NOT EXISTS status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE'^^^
ALTER TABLE IF EXISTS webhook_configs ADD COLUMN IF NOT EXISTS config_version INTEGER NOT NULL DEFAULT 1^^^
ALTER TABLE IF EXISTS webhook_configs ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP^^^
ALTER TABLE IF EXISTS webhook_configs ALTER COLUMN secret_token TYPE TEXT^^^
UPDATE webhook_configs SET status = CASE WHEN active THEN 'ACTIVE' ELSE 'DISABLED' END WHERE status IS NULL^^^
UPDATE webhook_configs SET config_version = 1 WHERE config_version IS NULL^^^

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_webhook_configs_owner'
    ) THEN
        ALTER TABLE webhook_configs
            ADD CONSTRAINT fk_webhook_configs_owner
            FOREIGN KEY (owner_user_id) REFERENCES users(id) ON DELETE SET NULL;
    END IF;
END $$^^^

CREATE INDEX IF NOT EXISTS idx_webhook_configs_owner_created ON webhook_configs (owner_user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_webhook_configs_owner_status ON webhook_configs (owner_user_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_fa_company_id ON feature_audit_events (company_id)^^^

CREATE TABLE IF NOT EXISTS webhook_deliveries (
    id BIGSERIAL PRIMARY KEY,
    delivery_id VARCHAR(64) NOT NULL UNIQUE,
    event_id VARCHAR(255) NOT NULL,
    endpoint_id BIGINT NOT NULL REFERENCES webhook_configs(id) ON DELETE CASCADE,
    event_type VARCHAR(80) NOT NULL,
    payload TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 5,
    next_attempt_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    claimed_at TIMESTAMP WITHOUT TIME ZONE,
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    claim_token VARCHAR(64),
    last_http_status INTEGER,
    failure_code VARCHAR(60),
    failure_message VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    last_failure_at TIMESTAMP WITHOUT TIME ZONE,
    replay_count INTEGER NOT NULL DEFAULT 0,
    endpoint_config_version INTEGER NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_webhook_delivery_event_endpoint UNIQUE (event_id, endpoint_id)
)^^^
CREATE INDEX IF NOT EXISTS idx_webhook_delivery_claim ON webhook_deliveries(status, next_attempt_at, claim_until)^^^
CREATE INDEX IF NOT EXISTS idx_webhook_delivery_endpoint_created ON webhook_deliveries(endpoint_id, created_at DESC)^^^
ALTER TABLE IF EXISTS webhook_deliveries ADD COLUMN IF NOT EXISTS last_failure_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE IF EXISTS webhook_deliveries ADD COLUMN IF NOT EXISTS replay_count INTEGER NOT NULL DEFAULT 0^^^

CREATE TABLE IF NOT EXISTS webhook_dead_letters (
    id BIGSERIAL PRIMARY KEY,
    delivery_id VARCHAR(64) NOT NULL UNIQUE REFERENCES webhook_deliveries(delivery_id) ON DELETE CASCADE,
    endpoint_id BIGINT NOT NULL REFERENCES webhook_configs(id) ON DELETE CASCADE,
    owner_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    event_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(80) NOT NULL,
    failure_code VARCHAR(60),
    failure_message VARCHAR(500),
    last_http_status INTEGER,
    attempt_count INTEGER NOT NULL,
    first_failed_at TIMESTAMP WITHOUT TIME ZONE,
    dead_lettered_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_replayed_at TIMESTAMP WITHOUT TIME ZONE,
    replay_count INTEGER NOT NULL DEFAULT 0
)^^^
CREATE INDEX IF NOT EXISTS idx_webhook_dead_letter_owner_created ON webhook_dead_letters(owner_user_id, dead_lettered_at DESC)^^^

CREATE TABLE IF NOT EXISTS webhook_recovery_audits (
    id BIGSERIAL PRIMARY KEY,
    owner_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    delivery_id VARCHAR(64) NOT NULL,
    endpoint_id BIGINT NOT NULL REFERENCES webhook_configs(id) ON DELETE CASCADE,
    action VARCHAR(40) NOT NULL,
    outcome VARCHAR(30) NOT NULL,
    failure_code VARCHAR(60),
    detail VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_webhook_recovery_audit_owner_created ON webhook_recovery_audits(owner_user_id, created_at DESC)^^^

-- ============================================================
-- MODULE 18: WORKFLOW AUTOMATION — automation_rules
-- ============================================================
CREATE TABLE IF NOT EXISTS automation_rules (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    event_type VARCHAR(50) NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    priority INTEGER NOT NULL DEFAULT 10,
    conditions TEXT,
    action_config TEXT,
    module VARCHAR(100),
    rule_type VARCHAR(100),
    priority_str VARCHAR(50),
    trigger_event VARCHAR(100),
    trigger_mode VARCHAR(50),
    scope VARCHAR(100),
    delay_minutes INTEGER,
    condition_strategy VARCHAR(10),
    recipients VARCHAR(255),
    email_template VARCHAR(150),
    calendar_integration VARCHAR(150),
    tags VARCHAR(255),
    applies_to VARCHAR(150),
    created_by VARCHAR(150),
    owner_user_id BIGINT,
    workflow_version INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(50) NOT NULL DEFAULT 'Active',
    executions INTEGER NOT NULL DEFAULT 0,
    last_run TIMESTAMP WITHOUT TIME ZONE,
    success_rate VARCHAR(20) NOT NULL DEFAULT '100%',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_auto_rules_event_enabled ON automation_rules (event_type, enabled)^^^
CREATE INDEX IF NOT EXISTS idx_auto_rules_owner_status ON automation_rules (owner_user_id, status)^^^

-- ============================================================
-- MODULE 18: WORKFLOW AUTOMATION — automation_executions
-- ============================================================
CREATE TABLE IF NOT EXISTS automation_executions (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    rule_id BIGINT NOT NULL,
    workflow_version INTEGER,
    action_type VARCHAR(50) NOT NULL,
    user_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    next_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_auto_exec_event_rule_action UNIQUE (event_id, rule_id, action_type)
)^^^
CREATE INDEX IF NOT EXISTS idx_auto_exec_status_next_attempt ON automation_executions (status, next_attempt_at)^^^
CREATE INDEX IF NOT EXISTS idx_auto_exec_event_id ON automation_executions (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_auto_exec_user_created ON automation_executions (user_id, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_auto_exec_rule_created ON automation_executions (rule_id, created_at DESC)^^^

-- ============================================================
-- MODULE 22: TRANSACTIONAL OUTBOX — outbox_events
-- ============================================================
CREATE TABLE IF NOT EXISTS outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(50) NOT NULL,
    aggregate_type VARCHAR(50) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    user_id BIGINT,
    payload TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    available_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_outbox_event_id UNIQUE (event_id)
)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_status_avail ON outbox_events (status, available_at)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_type_created ON outbox_events (event_type, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_event_id ON outbox_events (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_user_status ON outbox_events (user_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_user_created ON outbox_events (user_id, created_at)^^^

-- ============================================================
-- MODULE 26: INTEGRATION ALERTS AND NOTIFICATIONS
-- ============================================================
CREATE TABLE IF NOT EXISTS integration_alert_rules (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    rule_name VARCHAR(150) NOT NULL,
    condition_type VARCHAR(60) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'WARNING',
    threshold_value DOUBLE PRECISION NOT NULL,
    window_minutes INTEGER NOT NULL DEFAULT 60,
    cooldown_minutes INTEGER NOT NULL DEFAULT 15,
    notification_channel VARCHAR(30) NOT NULL DEFAULT 'IN_APP',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_alert_rules_user ON integration_alert_rules (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_alert_rules_cond_enabled ON integration_alert_rules (condition_type, enabled)^^^

CREATE TABLE IF NOT EXISTS integration_alert_incidents (
    id BIGSERIAL PRIMARY KEY,
    rule_id BIGINT,
    user_id BIGINT,
    fingerprint VARCHAR(255) NOT NULL,
    component_type VARCHAR(50) NOT NULL,
    component_id BIGINT,
    component_name VARCHAR(200),
    condition_type VARCHAR(60) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'WARNING',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    title VARCHAR(255) NOT NULL,
    summary VARCHAR(2000),
    current_value DOUBLE PRECISION,
    threshold_value DOUBLE PRECISION,
    occurrence_count INTEGER NOT NULL DEFAULT 1,
    first_detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acknowledged_at TIMESTAMP WITHOUT TIME ZONE,
    acknowledged_by VARCHAR(150),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by VARCHAR(150),
    resolution_notes VARCHAR(1000),
    last_notified_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_alert_inc_fingerprint_status ON integration_alert_incidents (fingerprint, status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_alert_inc_user_status ON integration_alert_incidents (user_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_alert_inc_severity ON integration_alert_incidents (severity)^^^
CREATE INDEX IF NOT EXISTS idx_integ_alert_inc_last_detected ON integration_alert_incidents (last_detected_at DESC)^^^

CREATE TABLE IF NOT EXISTS integration_alert_notification_logs (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT NOT NULL,
    user_id BIGINT,
    channel VARCHAR(30) NOT NULL,
    recipient VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL,
    subject VARCHAR(255),
    error_message VARCHAR(1000),
    sent_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_alert_notif_incident ON integration_alert_notification_logs (incident_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_alert_notif_user_sent ON integration_alert_notification_logs (user_id, sent_at DESC)^^^

-- ============================================================
-- MODULE 27: INTEGRATION ENVIRONMENT & CONFIGURATION MANAGEMENT
-- ============================================================
CREATE TABLE IF NOT EXISTS integration_environments (
    id BIGSERIAL PRIMARY KEY,
    env_key VARCHAR(50) NOT NULL,
    name VARCHAR(100) NOT NULL,
    environment_type VARCHAR(30) NOT NULL DEFAULT 'DEVELOPMENT',
    description VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    scope VARCHAR(30) NOT NULL DEFAULT 'COMPANY',
    company_id BIGINT,
    user_id BIGINT,
    order_index INTEGER NOT NULL DEFAULT 0,
    is_production BOOLEAN NOT NULL DEFAULT FALSE,
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    archived_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_integ_env_scope_key UNIQUE (scope, company_id, user_id, env_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_env_scope_company ON integration_environments (scope, company_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_env_scope_user ON integration_environments (scope, user_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_env_status ON integration_environments (status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_env_order ON integration_environments (order_index ASC)^^^

CREATE TABLE IF NOT EXISTS integration_environment_configs (
    id BIGSERIAL PRIMARY KEY,
    environment_id BIGINT NOT NULL,
    instance_id BIGINT NOT NULL,
    config_status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    validation_status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    config_version INTEGER NOT NULL DEFAULT 1,
    config_data TEXT,
    credential_reference VARCHAR(150),
    last_validated_at TIMESTAMP WITHOUT TIME ZONE,
    validation_summary VARCHAR(1000),
    is_active BOOLEAN NOT NULL DEFAULT FALSE,
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    activated_by VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_by VARCHAR(100),
    updated_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    parent_config_id BIGINT,
    change_summary VARCHAR(1000),
    change_classification VARCHAR(40),
    risk_level VARCHAR(20),
    approval_status VARCHAR(30) NOT NULL DEFAULT 'NOT_REQUIRED',
    config_checksum VARCHAR(64),
    compatibility_status VARCHAR(30),
    CONSTRAINT fk_integ_env_cfg_env FOREIGN KEY (environment_id) REFERENCES integration_environments (id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_env_cfg_inst FOREIGN KEY (instance_id) REFERENCES integration_instances (id) ON DELETE CASCADE,
    CONSTRAINT uk_integ_env_cfg_version UNIQUE (environment_id, instance_id, config_version)
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_env_cfg_env_inst ON integration_environment_configs (environment_id, instance_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_env_cfg_active ON integration_environment_configs (environment_id, instance_id, is_active)^^^
CREATE INDEX IF NOT EXISTS idx_integ_env_cfg_status ON integration_environment_configs (config_status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_env_cfg_val_status ON integration_environment_configs (validation_status)^^^

CREATE TABLE IF NOT EXISTS integration_config_validations (
    id BIGSERIAL PRIMARY KEY,
    config_id BIGINT NOT NULL,
    environment_id BIGINT NOT NULL,
    instance_id BIGINT NOT NULL,
    result VARCHAR(30) NOT NULL DEFAULT 'VALID',
    findings_json TEXT,
    error_summary VARCHAR(1000),
    validated_by VARCHAR(100) NOT NULL,
    validated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_integ_cfg_val_cfg FOREIGN KEY (config_id) REFERENCES integration_environment_configs (id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_cfg_val_cfg ON integration_config_validations (config_id, validated_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_val_env_inst ON integration_config_validations (environment_id, instance_id, validated_at DESC)^^^

CREATE TABLE IF NOT EXISTS integration_config_promotions (
    id BIGSERIAL PRIMARY KEY,
    source_env_id BIGINT NOT NULL,
    target_env_id BIGINT NOT NULL,
    instance_id BIGINT NOT NULL,
    source_config_id BIGINT,
    target_config_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'REQUESTED',
    validation_result VARCHAR(30),
    change_summary VARCHAR(2000),
    failure_reason VARCHAR(1000),
    promoted_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_integ_cfg_prom_src FOREIGN KEY (source_env_id) REFERENCES integration_environments (id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_cfg_prom_tgt FOREIGN KEY (target_env_id) REFERENCES integration_environments (id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_cfg_prom_inst FOREIGN KEY (instance_id) REFERENCES integration_instances (id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_cfg_prom_envs ON integration_config_promotions (source_env_id, target_env_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_prom_inst ON integration_config_promotions (instance_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_prom_status ON integration_config_promotions (status)^^^

CREATE TABLE IF NOT EXISTS integration_config_audits (
    id BIGSERIAL PRIMARY KEY,
    operation_type VARCHAR(60) NOT NULL,
    environment_id BIGINT,
    instance_id BIGINT,
    config_id BIGINT,
    promotion_id BIGINT,
    performed_by VARCHAR(100) NOT NULL,
    user_role VARCHAR(50),
    tenant_id VARCHAR(100),
    details VARCHAR(2000),
    outcome VARCHAR(30) NOT NULL DEFAULT 'SUCCESS',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_cfg_aud_env ON integration_config_audits (environment_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_aud_inst ON integration_config_audits (instance_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_aud_performer ON integration_config_audits (performed_by, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_aud_type ON integration_config_audits (operation_type)^^^

-- ============================================================
-- MODULE 28: INTEGRATION VERSIONING & CHANGE MANAGEMENT
-- ============================================================
ALTER TABLE IF EXISTS integration_environment_configs
    ADD COLUMN IF NOT EXISTS parent_config_id BIGINT^^^
ALTER TABLE IF EXISTS integration_environment_configs
    ADD COLUMN IF NOT EXISTS change_summary VARCHAR(1000)^^^
ALTER TABLE IF EXISTS integration_environment_configs
    ADD COLUMN IF NOT EXISTS change_classification VARCHAR(40)^^^
ALTER TABLE IF EXISTS integration_environment_configs
    ADD COLUMN IF NOT EXISTS risk_level VARCHAR(20)^^^
ALTER TABLE IF EXISTS integration_environment_configs
    ADD COLUMN IF NOT EXISTS approval_status VARCHAR(30) NOT NULL DEFAULT 'NOT_REQUIRED'^^^
ALTER TABLE IF EXISTS integration_environment_configs
    ADD COLUMN IF NOT EXISTS config_checksum VARCHAR(64)^^^
ALTER TABLE IF EXISTS integration_environment_configs
    ADD COLUMN IF NOT EXISTS compatibility_status VARCHAR(30)^^^

CREATE INDEX IF NOT EXISTS idx_integ_env_cfg_appr_status ON integration_environment_configs (approval_status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_env_cfg_checksum ON integration_environment_configs (config_checksum)^^^

CREATE TABLE IF NOT EXISTS integration_config_approvals (
    id BIGSERIAL PRIMARY KEY,
    config_id BIGINT NOT NULL,
    environment_id BIGINT NOT NULL,
    instance_id BIGINT NOT NULL,
    approval_status VARCHAR(30) NOT NULL DEFAULT 'PENDING_REVIEW',
    requested_by VARCHAR(100) NOT NULL,
    requested_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by VARCHAR(100),
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_comments VARCHAR(1000),
    config_checksum VARCHAR(64) NOT NULL,
    risk_level VARCHAR(20),
    change_classification VARCHAR(40),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_integ_cfg_appr_cfg FOREIGN KEY (config_id) REFERENCES integration_environment_configs (id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_cfg_appr_env FOREIGN KEY (environment_id) REFERENCES integration_environments (id) ON DELETE CASCADE,
    CONSTRAINT fk_integ_cfg_appr_inst FOREIGN KEY (instance_id) REFERENCES integration_instances (id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_cfg_appr_cfg ON integration_config_approvals (config_id)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_appr_env ON integration_config_approvals (environment_id, approval_status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_appr_inst ON integration_config_approvals (instance_id, approval_status)^^^
CREATE INDEX IF NOT EXISTS idx_integ_cfg_appr_status ON integration_config_approvals (approval_status)^^^

-- ============================================================
-- MODULE 29: AUDIT, COMPLIANCE & SECURITY GOVERNANCE
-- ============================================================
CREATE TABLE IF NOT EXISTS integration_governance_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    sequence_number BIGINT NOT NULL,
    previous_hash VARCHAR(64) NOT NULL,
    record_hash VARCHAR(64) NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    actor_user_id BIGINT,
    actor_email VARCHAR(150),
    actor_role VARCHAR(50),
    company_id BIGINT,
    scope VARCHAR(30) NOT NULL DEFAULT 'PLATFORM',
    resource_type VARCHAR(60) NOT NULL,
    resource_id VARCHAR(100),
    correlation_id VARCHAR(100),
    client_ip VARCHAR(50),
    action_summary VARCHAR(1000) NOT NULL,
    details_json TEXT,
    outcome VARCHAR(20) NOT NULL DEFAULT 'SUCCESS',
    justification VARCHAR(1000),
    is_immutable BOOLEAN NOT NULL DEFAULT TRUE,
    legal_hold BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_gov_aud_seq_scope ON integration_governance_audit_logs (sequence_number, scope, company_id)^^^
CREATE INDEX IF NOT EXISTS idx_gov_aud_created ON integration_governance_audit_logs (created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_gov_aud_company_created ON integration_governance_audit_logs (company_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_gov_aud_event_type ON integration_governance_audit_logs (event_type)^^^
CREATE INDEX IF NOT EXISTS idx_gov_aud_hash ON integration_governance_audit_logs (record_hash)^^^
CREATE INDEX IF NOT EXISTS idx_gov_aud_legal_hold ON integration_governance_audit_logs (legal_hold)^^^

CREATE TABLE IF NOT EXISTS integration_compliance_policies (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    scope VARCHAR(30) NOT NULL DEFAULT 'PLATFORM',
    category VARCHAR(50) NOT NULL,
    policy_name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    rules_json TEXT NOT NULL,
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_by VARCHAR(100) NOT NULL,
    activated_by VARCHAR(100),
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_comp_pol_comp_status ON integration_compliance_policies (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_comp_pol_category ON integration_compliance_policies (category)^^^

CREATE TABLE IF NOT EXISTS integration_retention_executions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    policy_category VARCHAR(50) NOT NULL,
    cutoff_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    retention_days INT NOT NULL,
    eligible_record_count BIGINT NOT NULL DEFAULT 0,
    processed_record_count BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL,
    is_dry_run BOOLEAN NOT NULL DEFAULT TRUE,
    executed_by VARCHAR(100) NOT NULL,
    execution_duration_ms BIGINT NOT NULL DEFAULT 0,
    details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_ret_exec_company ON integration_retention_executions (company_id, created_at DESC)^^^

CREATE TABLE IF NOT EXISTS integration_integrity_verification_runs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    scope VARCHAR(30) NOT NULL DEFAULT 'PLATFORM',
    total_records_checked BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(30) NOT NULL,
    last_verified_hash VARCHAR(64),
    tampered_record_id BIGINT,
    tampered_sequence_number BIGINT,
    broken_link_details VARCHAR(1000),
    verified_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_integ_verif_comp ON integration_integrity_verification_runs (company_id, created_at DESC)^^^

-- ============================================================
-- MODULE 02: VERIFICATION WORKFLOW STATE MACHINE & STAGE CONFIGURATION
-- ============================================================

CREATE TABLE IF NOT EXISTS verification_workflow_definitions (
    id BIGSERIAL PRIMARY KEY,
    workflow_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    active_version INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_wf_def_key ON verification_workflow_definitions (workflow_key)^^^
CREATE INDEX IF NOT EXISTS idx_wf_def_status ON verification_workflow_definitions (status)^^^

CREATE TABLE IF NOT EXISTS verification_workflow_versions (
    id BIGSERIAL PRIMARY KEY,
    workflow_definition_id BIGINT NOT NULL,
    version_number INTEGER NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PUBLISHED',
    change_summary TEXT,
    published_by VARCHAR(100),
    published_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_wf_ver_definition FOREIGN KEY (workflow_definition_id) REFERENCES verification_workflow_definitions (id) ON DELETE CASCADE,
    CONSTRAINT uk_wf_ver_def_num UNIQUE (workflow_definition_id, version_number)
)^^^

CREATE INDEX IF NOT EXISTS idx_wf_ver_def_id ON verification_workflow_versions (workflow_definition_id)^^^
CREATE INDEX IF NOT EXISTS idx_wf_ver_status ON verification_workflow_versions (status)^^^

CREATE TABLE IF NOT EXISTS verification_workflow_stage_definitions (
    id BIGSERIAL PRIMARY KEY,
    workflow_version_id BIGINT NOT NULL,
    stage_key VARCHAR(64) NOT NULL,
    stage_name VARCHAR(255) NOT NULL,
    description TEXT,
    display_order INTEGER NOT NULL,
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    applicability_rule VARCHAR(100) NOT NULL DEFAULT 'ALL',
    prerequisites_json TEXT,
    required_fields_json TEXT,
    required_evidence_types_json TEXT,
    auto_review BOOLEAN NOT NULL DEFAULT FALSE,
    help_text TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_wf_stage_version FOREIGN KEY (workflow_version_id) REFERENCES verification_workflow_versions (id) ON DELETE CASCADE,
    CONSTRAINT uk_wf_stage_ver_key UNIQUE (workflow_version_id, stage_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_wf_stage_ver_id ON verification_workflow_stage_definitions (workflow_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_wf_stage_order ON verification_workflow_stage_definitions (workflow_version_id, display_order ASC)^^^

ALTER TABLE IF EXISTS company_verification_cases
    ADD COLUMN IF NOT EXISTS workflow_version_id BIGINT^^^

ALTER TABLE IF EXISTS verification_stages
    ADD COLUMN IF NOT EXISTS stage_key VARCHAR(64)^^^

ALTER TABLE IF EXISTS verification_stages
    ADD COLUMN IF NOT EXISTS stage_name VARCHAR(255)^^^

ALTER TABLE IF EXISTS verification_stages
    ADD COLUMN IF NOT EXISTS is_mandatory BOOLEAN NOT NULL DEFAULT TRUE^^^

ALTER TABLE IF EXISTS verification_stages
    ADD COLUMN IF NOT EXISTS is_applicable BOOLEAN NOT NULL DEFAULT TRUE^^^

ALTER TABLE IF EXISTS verification_stages
    ADD COLUMN IF NOT EXISTS applicability_reason VARCHAR(255)^^^

ALTER TABLE IF EXISTS verification_stages
    ADD COLUMN IF NOT EXISTS stage_data TEXT^^^

CREATE INDEX IF NOT EXISTS idx_verif_stages_key ON verification_stages (verification_case_id, stage_key)^^^

-- ============================================================
-- MODULE 03: COMPANY VERIFICATION DATABASE MODELS & POSTGRESQL MIGRATIONS
-- ============================================================

-- 1. Extend company_verification_cases with decision and reopening metadata
ALTER TABLE IF EXISTS company_verification_cases
    ADD COLUMN IF NOT EXISTS decision_reason TEXT^^^

ALTER TABLE IF EXISTS company_verification_cases
    ADD COLUMN IF NOT EXISTS final_decision_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE IF EXISTS company_verification_cases
    ADD COLUMN IF NOT EXISTS reopened_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE IF EXISTS company_verification_cases
    ADD COLUMN IF NOT EXISTS reopened_by VARCHAR(100)^^^

ALTER TABLE IF EXISTS company_verification_cases
    ADD COLUMN IF NOT EXISTS reopened_reason TEXT^^^

CREATE INDEX IF NOT EXISTS idx_verif_cases_wf_ver ON company_verification_cases (workflow_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_cases_comp_status ON company_verification_cases (company_id, status)^^^

-- 2. Extend verification_audit_events with transition history metadata
ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS verification_stage_id BIGINT^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS actor_id BIGINT^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS actor_type VARCHAR(50)^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS previous_status VARCHAR(50)^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS new_status VARCHAR(50)^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS reason TEXT^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(100)^^^

CREATE INDEX IF NOT EXISTS idx_verif_audit_stage_id ON verification_audit_events (verification_stage_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_audit_created ON verification_audit_events (created_at DESC)^^^

-- 3. Extend verification_reviews with stage linkage and split notes
ALTER TABLE IF EXISTS verification_reviews
    ADD COLUMN IF NOT EXISTS verification_stage_id BIGINT^^^

ALTER TABLE IF EXISTS verification_reviews
    ADD COLUMN IF NOT EXISTS stage_key VARCHAR(64)^^^

ALTER TABLE IF EXISTS verification_reviews
    ADD COLUMN IF NOT EXISTS decision_type VARCHAR(50)^^^

ALTER TABLE IF EXISTS verification_reviews
    ADD COLUMN IF NOT EXISTS internal_notes TEXT^^^

ALTER TABLE IF EXISTS verification_reviews
    ADD COLUMN IF NOT EXISTS applicant_feedback TEXT^^^

ALTER TABLE IF EXISTS verification_reviews
    ADD COLUMN IF NOT EXISTS associated_evidence_ids VARCHAR(255)^^^

CREATE INDEX IF NOT EXISTS idx_verif_reviews_stage_id ON verification_reviews (verification_stage_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_reviews_created ON verification_reviews (created_at DESC)^^^

-- 4. Extend verification_documents with evidence metadata
ALTER TABLE IF EXISTS verification_documents
    ADD COLUMN IF NOT EXISTS evidence_category VARCHAR(60)^^^

ALTER TABLE IF EXISTS verification_documents
    ADD COLUMN IF NOT EXISTS validation_status VARCHAR(50) NOT NULL DEFAULT 'PENDING'^^^

ALTER TABLE IF EXISTS verification_documents
    ADD COLUMN IF NOT EXISTS is_archived BOOLEAN NOT NULL DEFAULT FALSE^^^

ALTER TABLE IF EXISTS verification_documents
    ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_verif_docs_stage_id ON verification_documents (verification_stage_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_docs_type ON verification_documents (verification_case_id, document_type)^^^

-- 5. Drop obsolete check constraints for extensible enums
ALTER TABLE IF EXISTS verification_stages DROP CONSTRAINT IF EXISTS verification_stages_stage_type_check^^^
ALTER TABLE IF EXISTS verification_stages DROP CONSTRAINT IF EXISTS verification_stages_status_check^^^
ALTER TABLE IF EXISTS company_verification_cases DROP CONSTRAINT IF EXISTS company_verification_cases_current_stage_check^^^
ALTER TABLE IF EXISTS company_verification_cases DROP CONSTRAINT IF EXISTS company_verification_cases_status_check^^^
ALTER TABLE IF EXISTS verification_documents DROP CONSTRAINT IF EXISTS verification_documents_document_type_check^^^
ALTER TABLE IF EXISTS verification_documents DROP CONSTRAINT IF EXISTS verification_documents_status_check^^^
ALTER TABLE IF EXISTS verification_reviews DROP CONSTRAINT IF EXISTS verification_reviews_decision_check^^^

-- ============================================================
-- MODULE 18: CORRECTIONS, MISSING INFORMATION & RESUBMISSION WORKFLOW
-- ============================================================
ALTER TABLE IF EXISTS verification_change_requests
    ADD COLUMN IF NOT EXISTS stage_type VARCHAR(50)^^^

ALTER TABLE IF EXISTS verification_change_requests
    ADD COLUMN IF NOT EXISTS document_id BIGINT^^^

ALTER TABLE IF EXISTS verification_change_requests
    ADD COLUMN IF NOT EXISTS required_action TEXT^^^

ALTER TABLE IF EXISTS verification_change_requests
    ADD COLUMN IF NOT EXISTS company_response TEXT^^^

ALTER TABLE IF EXISTS verification_change_requests
    ADD COLUMN IF NOT EXISTS company_response_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE IF EXISTS verification_change_requests
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP^^^

CREATE INDEX IF NOT EXISTS idx_verif_change_req_stage ON verification_change_requests (verification_case_id, stage_type)^^^

-- ============================================================
-- MODULE 19: COMPANY VERIFICATION COMMUNICATION CENTER
-- ============================================================
CREATE TABLE IF NOT EXISTS verification_conversations (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    stage_type VARCHAR(50),
    correction_request_id BIGINT,
    support_ticket_id BIGINT,
    support_ticket_number VARCHAR(100),
    topic VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_by_user_id BIGINT NOT NULL,
    assigned_reviewer_user_id BIGINT,
    last_message_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verif_conv_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_conv_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_conv_creator FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_verif_conv_reviewer FOREIGN KEY (assigned_reviewer_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_verif_conv_correction FOREIGN KEY (correction_request_id) REFERENCES verification_change_requests(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_conv_case_id ON verification_conversations (verification_case_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_conv_company_id ON verification_conversations (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_conv_status ON verification_conversations (status)^^^
CREATE INDEX IF NOT EXISTS idx_verif_conv_last_msg ON verification_conversations (last_message_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_verif_conv_comp_status ON verification_conversations (company_id, status)^^^

CREATE TABLE IF NOT EXISTS verification_messages (
    id BIGSERIAL PRIMARY KEY,
    conversation_id BIGINT NOT NULL,
    sender_user_id BIGINT NOT NULL,
    sender_role VARCHAR(50) NOT NULL,
    sender_display_name VARCHAR(150) NOT NULL,
    message_type VARCHAR(50) NOT NULL DEFAULT 'MESSAGE',
    content TEXT NOT NULL,
    is_internal_only BOOLEAN NOT NULL DEFAULT FALSE,
    attachment_document_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'SENT',
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP WITHOUT TIME ZONE,
    deleted_by_email VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verif_msg_conv FOREIGN KEY (conversation_id) REFERENCES verification_conversations(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_msg_sender FOREIGN KEY (sender_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_verif_msg_attachment FOREIGN KEY (attachment_document_id) REFERENCES verification_documents(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_msg_conv_id ON verification_messages (conversation_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_msg_sender ON verification_messages (sender_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_msg_created ON verification_messages (created_at ASC)^^^
CREATE INDEX IF NOT EXISTS idx_verif_msg_conv_internal ON verification_messages (conversation_id, is_internal_only)^^^

ALTER TABLE verification_messages ADD COLUMN IF NOT EXISTS is_deleted BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE verification_messages ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE verification_messages ADD COLUMN IF NOT EXISTS deleted_by_email VARCHAR(100)^^^

CREATE TABLE IF NOT EXISTS verification_message_read_states (
    id BIGSERIAL PRIMARY KEY,
    conversation_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    last_read_message_id BIGINT,
    last_read_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verif_read_conv FOREIGN KEY (conversation_id) REFERENCES verification_conversations(id) ON DELETE CASCADE,
    CONSTRAINT fk_verif_read_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_verif_read_conv_user UNIQUE (conversation_id, user_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_read_user ON verification_message_read_states (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_read_conv ON verification_message_read_states (conversation_id)^^^

-- ============================================================
-- MODULE 19: VERIFICATION BULK ACTIONS & BATCH PROCESSING
-- ============================================================
CREATE TABLE IF NOT EXISTS verification_bulk_operations (
    id BIGSERIAL PRIMARY KEY,
    operation_id VARCHAR(64) NOT NULL UNIQUE,
    action VARCHAR(50) NOT NULL,
    initiated_by_user_id BIGINT NOT NULL,
    initiated_by_email VARCHAR(150) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSING',
    total_items INT NOT NULL DEFAULT 0,
    processed_items INT NOT NULL DEFAULT 0,
    successful_items INT NOT NULL DEFAULT 0,
    failed_items INT NOT NULL DEFAULT 0,
    skipped_items INT NOT NULL DEFAULT 0,
    action_params_json TEXT,
    idempotency_key VARCHAR(255),
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_verif_bulk_op_user FOREIGN KEY (initiated_by_user_id) REFERENCES users(id) ON DELETE RESTRICT
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_bulk_op_id ON verification_bulk_operations (operation_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_bulk_op_status ON verification_bulk_operations (status)^^^
CREATE INDEX IF NOT EXISTS idx_verif_bulk_op_user ON verification_bulk_operations (initiated_by_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_bulk_op_idemp ON verification_bulk_operations (idempotency_key)^^^
CREATE UNIQUE INDEX IF NOT EXISTS idx_verif_bulk_op_user_idemp_unique ON verification_bulk_operations (initiated_by_user_id, idempotency_key) WHERE idempotency_key IS NOT NULL^^^

CREATE TABLE IF NOT EXISTS verification_bulk_item_results (
    id BIGSERIAL PRIMARY KEY,
    bulk_operation_id BIGINT NOT NULL,
    case_id BIGINT NOT NULL,
    case_number VARCHAR(50),
    company_name VARCHAR(255),
    status VARCHAR(30) NOT NULL,
    message TEXT,
    retry_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_verif_bulk_item_op FOREIGN KEY (bulk_operation_id) REFERENCES verification_bulk_operations(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_bulk_item_op ON verification_bulk_item_results (bulk_operation_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_bulk_item_case ON verification_bulk_item_results (case_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_bulk_item_status ON verification_bulk_item_results (status)^^^

-- ============================================================
-- Module 20: Verification Escalation, SLA & Deadline Management
-- ============================================================
CREATE TABLE IF NOT EXISTS verification_sla_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    target_priority VARCHAR(30) NOT NULL DEFAULT 'DEFAULT',
    target_duration_hours INT NOT NULL DEFAULT 48,
    duration_type VARCHAR(30) NOT NULL DEFAULT 'CALENDAR_HOURS',
    reminder_threshold_hours INT NOT NULL DEFAULT 12,
    escalation_threshold_hours INT NOT NULL DEFAULT 0,
    escalation_action VARCHAR(100) DEFAULT 'NOTIFY_REVIEWER_AND_LEAD',
    business_hours_start INT NOT NULL DEFAULT 9,
    business_hours_end INT NOT NULL DEFAULT 18,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_sla_policy_key ON verification_sla_policies (policy_key)^^^
CREATE INDEX IF NOT EXISTS idx_sla_policy_priority ON verification_sla_policies (target_priority)^^^
CREATE INDEX IF NOT EXISTS idx_sla_policy_active ON verification_sla_policies (is_active)^^^

CREATE TABLE IF NOT EXISTS verification_case_sla_trackers (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL UNIQUE,
    policy_id BIGINT,
    sla_start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    sla_deadline TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ON_TRACK',
    escalation_level VARCHAR(30) NOT NULL DEFAULT 'NONE',
    reminder_sent BOOLEAN NOT NULL DEFAULT FALSE,
    reminder_sent_at TIMESTAMP WITHOUT TIME ZONE,
    is_escalated BOOLEAN NOT NULL DEFAULT FALSE,
    escalated_at TIMESTAMP WITHOUT TIME ZONE,
    is_paused BOOLEAN NOT NULL DEFAULT FALSE,
    paused_at TIMESTAMP WITHOUT TIME ZONE,
    total_paused_duration_minutes BIGINT NOT NULL DEFAULT 0,
    actual_completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_case_sla_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE,
    CONSTRAINT fk_case_sla_policy FOREIGN KEY (policy_id) REFERENCES verification_sla_policies(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_case_sla_case_id ON verification_case_sla_trackers (verification_case_id)^^^
CREATE INDEX IF NOT EXISTS idx_case_sla_status ON verification_case_sla_trackers (status)^^^
CREATE INDEX IF NOT EXISTS idx_case_sla_deadline ON verification_case_sla_trackers (sla_deadline)^^^
CREATE INDEX IF NOT EXISTS idx_case_sla_escalation ON verification_case_sla_trackers (escalation_level)^^^
CREATE INDEX IF NOT EXISTS idx_case_sla_reminder ON verification_case_sla_trackers (reminder_sent)^^^

CREATE TABLE IF NOT EXISTS verification_escalation_history (
    id BIGSERIAL PRIMARY KEY,
    verification_case_id BIGINT NOT NULL,
    escalation_level VARCHAR(30) NOT NULL,
    trigger_type VARCHAR(30) NOT NULL,
    actor_email VARCHAR(120) NOT NULL,
    actor_user_id BIGINT,
    reason TEXT,
    previous_reviewer_email VARCHAR(120),
    new_reviewer_email VARCHAR(120),
    action_taken VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_esc_hist_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_esc_case_id ON verification_escalation_history (verification_case_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_esc_level ON verification_escalation_history (escalation_level)^^^
CREATE INDEX IF NOT EXISTS idx_verif_esc_created ON verification_escalation_history (created_at DESC)^^^

-- ============================================================
-- Module 21: Duplicate Detection, Conflict Resolution & Idempotency
-- ============================================================
CREATE TABLE IF NOT EXISTS api_idempotency_records (
    id BIGSERIAL PRIMARY KEY,
    idempotency_key VARCHAR(255) NOT NULL,
    actor_email VARCHAR(120) NOT NULL,
    tenant_id VARCHAR(100),
    operation_type VARCHAR(64) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    response_status_code INT,
    response_payload TEXT,
    resource_id VARCHAR(100),
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT uk_idemp_key_op_actor UNIQUE (idempotency_key, operation_type, actor_email)
)^^^

CREATE INDEX IF NOT EXISTS idx_idemp_status ON api_idempotency_records (status)^^^
CREATE INDEX IF NOT EXISTS idx_idemp_expires_at ON api_idempotency_records (expires_at)^^^

CREATE TABLE IF NOT EXISTS company_duplicate_investigations (
    id BIGSERIAL PRIMARY KEY,
    investigation_number VARCHAR(64) NOT NULL UNIQUE,
    verification_case_id BIGINT,
    candidate_company_id BIGINT NOT NULL,
    matched_company_id BIGINT NOT NULL,
    matched_case_id BIGINT,
    confidence VARCHAR(40) NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DETECTED',
    match_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    matched_identifiers VARCHAR(500),
    match_reasons TEXT,
    assigned_reviewer_id BIGINT,
    resolution_action VARCHAR(40),
    resolution_notes TEXT,
    resolved_by_id BIGINT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_dup_inv_case FOREIGN KEY (verification_case_id) REFERENCES company_verification_cases(id) ON DELETE SET NULL,
    CONSTRAINT fk_dup_inv_cand FOREIGN KEY (candidate_company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_dup_inv_match FOREIGN KEY (matched_company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_dup_inv_match_case FOREIGN KEY (matched_case_id) REFERENCES company_verification_cases(id) ON DELETE SET NULL,
    CONSTRAINT fk_dup_inv_reviewer FOREIGN KEY (assigned_reviewer_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_dup_inv_resolver FOREIGN KEY (resolved_by_id) REFERENCES users(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_dup_inv_case_id ON company_duplicate_investigations (verification_case_id)^^^
CREATE INDEX IF NOT EXISTS idx_dup_inv_candidate_comp ON company_duplicate_investigations (candidate_company_id)^^^
CREATE INDEX IF NOT EXISTS idx_dup_inv_matched_comp ON company_duplicate_investigations (matched_company_id)^^^
CREATE INDEX IF NOT EXISTS idx_dup_inv_status ON company_duplicate_investigations (status)^^^
CREATE INDEX IF NOT EXISTS idx_dup_inv_confidence ON company_duplicate_investigations (confidence)^^^
ALTER TABLE IF EXISTS company_duplicate_investigations ALTER COLUMN match_score TYPE DOUBLE PRECISION^^^

-- Module 23: Verification Audit Trail & Evidence History Extension
ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS event_category VARCHAR(50) DEFAULT 'GENERAL'^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS field_name VARCHAR(500)^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS previous_value TEXT^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS new_value TEXT^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS outcome VARCHAR(30) DEFAULT 'SUCCESS'^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS document_id BIGINT^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS document_version INT^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS document_checksum VARCHAR(64)^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS evidence_snapshot TEXT^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS is_company_facing BOOLEAN DEFAULT TRUE^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS ip_address VARCHAR(45)^^^

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS user_agent VARCHAR(255)^^^

CREATE INDEX IF NOT EXISTS idx_verif_audit_category ON verification_audit_events (verification_case_id, event_category)^^^
CREATE INDEX IF NOT EXISTS idx_verif_audit_facing ON verification_audit_events (verification_case_id, is_company_facing)^^^
CREATE INDEX IF NOT EXISTS idx_verif_audit_doc_id ON verification_audit_events (document_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_audit_outcome ON verification_audit_events (outcome)^^^

-- Module 26: Company Verification Background Jobs, Event Processing & Retry Management
CREATE TABLE IF NOT EXISTS verification_background_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(64) NOT NULL UNIQUE,
    job_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'QUEUED',
    priority INT NOT NULL DEFAULT 5,
    company_id BIGINT,
    reference_id VARCHAR(100),
    reference_type VARCHAR(64),
    payload_json TEXT,
    idempotency_key VARCHAR(255) UNIQUE,
    correlation_id VARCHAR(64),
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_token VARCHAR(64),
    lease_expires_at TIMESTAMP WITHOUT TIME ZONE,
    claimed_by VARCHAR(100),
    failure_category VARCHAR(50),
    failure_message TEXT,
    stack_trace TEXT,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_job_id ON verification_background_jobs (job_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_job_status_sched ON verification_background_jobs (status, scheduled_at)^^^
CREATE INDEX IF NOT EXISTS idx_verif_job_status_lease ON verification_background_jobs (status, lease_expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_verif_job_company ON verification_background_jobs (company_id, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_verif_job_type_status ON verification_background_jobs (job_type, status)^^^
CREATE INDEX IF NOT EXISTS idx_verif_job_idemp ON verification_background_jobs (idempotency_key)^^^

-- ============================================================
-- Module 27: Verification Reporting, Export & Advanced Analytics
-- ============================================================
CREATE TABLE IF NOT EXISTS verification_report_exports (
    id BIGSERIAL PRIMARY KEY,
    export_id VARCHAR(64) NOT NULL UNIQUE,
    report_type VARCHAR(50) NOT NULL,
    export_format VARCHAR(20) NOT NULL DEFAULT 'CSV',
    status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    requested_by_user_id BIGINT,
    requested_by_email VARCHAR(100) NOT NULL,
    company_id BIGINT,
    filter_params_json TEXT,
    record_count INT NOT NULL DEFAULT 0,
    file_name VARCHAR(255),
    file_content BYTEA,
    failure_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_verif_export_id ON verification_report_exports (export_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_export_user ON verification_report_exports (requested_by_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_export_company ON verification_report_exports (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_verif_export_status ON verification_report_exports (status)^^^
CREATE INDEX IF NOT EXISTS idx_verif_export_created ON verification_report_exports (created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_verif_export_expiry ON verification_report_exports (expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_verif_cases_submitted_at ON company_verification_cases (submitted_at)^^^
CREATE INDEX IF NOT EXISTS idx_verif_cases_reviewer ON company_verification_cases (assigned_reviewer_user_id)^^^

-- Module 28: Verification Security, Privacy, Rate Limiting & Data Retention
CREATE INDEX IF NOT EXISTS idx_verif_job_completed_at ON verification_background_jobs (status, completed_at)^^^
CREATE INDEX IF NOT EXISTS idx_verif_job_dead_letter ON verification_background_jobs (status, updated_at)^^^
CREATE INDEX IF NOT EXISTS idx_verif_sync_status_created ON company_verification_sync_events (sync_status, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_verif_doc_quarantine ON verification_documents (validation_status, uploaded_at)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_calendars_owner_user ON calendars (owner_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_calendars_company ON calendars (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_calendars_scope ON calendars (scope)^^^
CREATE INDEX IF NOT EXISTS idx_calendars_owner_scope ON calendars (owner_user_id, scope)^^^
CREATE INDEX IF NOT EXISTS idx_calendars_company_scope ON calendars (company_id, scope)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_events_calendar_id ON calendar_events (calendar_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_start_end ON calendar_events (start_time, end_time)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_calendar_dates ON calendar_events (calendar_id, start_time, end_time)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_interview_id ON calendar_events (interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_created_by ON calendar_events (created_by_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_status ON calendar_events (status)^^^

ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_pattern VARCHAR(30)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_interval INT DEFAULT 1^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_end_date TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_count INT^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS recurrence_days_of_week VARCHAR(100)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS is_recurring BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS parent_event_id BIGINT^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(500)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS cancelled_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS rescheduled_count INT NOT NULL DEFAULT 0^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS meeting_mode VARCHAR(30)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS meeting_provider VARCHAR(50)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS meeting_status VARCHAR(30)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS conference_id VARCHAR(255)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS dial_in_number VARCHAR(100)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS dial_in_pin VARCHAR(50)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS meeting_instructions VARCHAR(1000)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS provider_error VARCHAR(1000)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_parts_event_id ON calendar_participants (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_parts_user_id ON calendar_participants (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_parts_email ON calendar_participants (email)^^^
CREATE INDEX IF NOT EXISTS idx_cal_parts_status ON calendar_participants (status)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_perms_cal_id ON calendar_permissions (calendar_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_perms_grantee_user ON calendar_permissions (grantee_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_perms_level ON calendar_permissions (permission_level)^^^

-- ============================================================
-- Module 31 / Calendar Module 09: Availability, Working Hours & Exceptions
-- ============================================================

-- 1. USER WORKING HOURS TABLE
CREATE TABLE IF NOT EXISTS user_working_hours (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    day_of_week VARCHAR(20) NOT NULL,
    start_time TIME WITHOUT TIME ZONE NOT NULL,
    end_time TIME WITHOUT TIME ZONE NOT NULL,
    timezone VARCHAR(50) NOT NULL DEFAULT 'UTC',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_overnight BOOLEAN NOT NULL DEFAULT FALSE,
    buffer_before_minutes INT DEFAULT 0,
    buffer_after_minutes INT DEFAULT 0,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_uwh_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

ALTER TABLE user_working_hours ADD COLUMN IF NOT EXISTS is_overnight BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE user_working_hours ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

CREATE INDEX IF NOT EXISTS idx_uwh_user_id ON user_working_hours (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_uwh_user_day ON user_working_hours (user_id, day_of_week)^^^
CREATE INDEX IF NOT EXISTS idx_uwh_active ON user_working_hours (is_active)^^^

-- 2. USER AVAILABILITY EXCEPTIONS TABLE
CREATE TABLE IF NOT EXISTS user_availability_exceptions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    exception_date DATE NOT NULL,
    start_time TIME WITHOUT TIME ZONE,
    end_time TIME WITHOUT TIME ZONE,
    is_available BOOLEAN NOT NULL DEFAULT FALSE,
    is_all_day BOOLEAN NOT NULL DEFAULT TRUE,
    reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_uae_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_uae_user_id ON user_availability_exceptions (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_uae_user_date ON user_availability_exceptions (user_id, exception_date)^^^
CREATE INDEX IF NOT EXISTS idx_uae_date ON user_availability_exceptions (exception_date)^^^

-- 3. AVAILABILITY SLOTS TABLE
CREATE TABLE IF NOT EXISTS availability_slots (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    source VARCHAR(30) NOT NULL DEFAULT 'WORKING_HOURS',
    status VARCHAR(30) NOT NULL DEFAULT 'AVAILABLE',
    start_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    end_time TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    timezone VARCHAR(50) NOT NULL DEFAULT 'UTC',
    is_recurring BOOLEAN NOT NULL DEFAULT FALSE,
    recurrence_rule VARCHAR(255),
    external_event_id VARCHAR(255),
    provider VARCHAR(30),
    notes VARCHAR(1000),
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_avail_slots_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_avail_slot_user_time ON availability_slots (user_id, start_time, end_time)^^^
CREATE INDEX IF NOT EXISTS idx_avail_slot_user_status ON availability_slots (user_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_avail_slot_source ON availability_slots (source)^^^

-- ============================================================
-- Module 32 / Calendar Module 10: Rescheduling, Cancellation & Attendance Management
-- ============================================================

-- 1. CALENDAR EVENTS AUDIT & LIFECYCLE COLUMNS
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS cancelled_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS cancelled_by_user_id BIGINT^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS rescheduled_count INT NOT NULL DEFAULT 0^^^

CREATE INDEX IF NOT EXISTS idx_cal_events_cancelled_by ON calendar_events (cancelled_by_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_cancelled_at ON calendar_events (cancelled_at)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_cerh_event_id ON calendar_event_reschedule_history (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_cerh_interview_id ON calendar_event_reschedule_history (interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_cerh_created_at ON calendar_event_reschedule_history (created_at)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_event_attendances_event_id ON event_attendances (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_event_attendances_participant_id ON event_attendances (participant_id)^^^
CREATE INDEX IF NOT EXISTS idx_event_attendances_status ON event_attendances (status)^^^
CREATE INDEX IF NOT EXISTS idx_event_attendances_user_id ON event_attendances (user_id)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_eah_attendance_id ON event_attendance_history (attendance_id)^^^
CREATE INDEX IF NOT EXISTS idx_eah_event_id ON event_attendance_history (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_eah_changed_at ON event_attendance_history (changed_at)^^^

-- =========================================================================
-- MODULE 11: TIME ZONES, EXTERNAL CALENDAR SYNC & PROVIDER INTEGRATIONS
-- =========================================================================

ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS event_id BIGINT^^^
ALTER TABLE external_calendar_events ALTER COLUMN interview_id DROP NOT NULL^^^
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS etag VARCHAR(255)^^^
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS sync_direction VARCHAR(30) DEFAULT 'OUTBOUND'^^^
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_event_id ON external_calendar_events (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_sync_status ON external_calendar_events (sync_status)^^^

ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_enabled BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS inbound_sync_enabled BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_interval_minutes INT DEFAULT 30^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_error VARCHAR(1000)^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_attempt_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_error_category VARCHAR(100)^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS granted_scopes VARCHAR(500)^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_cursor VARCHAR(500)^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_sync_hist_conn ON calendar_sync_history (connection_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_sync_hist_user ON calendar_sync_history (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_sync_hist_started ON calendar_sync_history (started_at DESC)^^^

-- =========================================================================
-- MODULE 12: NOTIFICATIONS, REMINDERS & BACKGROUND JOB PROCESSING
-- =========================================================================

CREATE TABLE IF NOT EXISTS calendar_reminders (
    id BIGSERIAL PRIMARY KEY,
    event_id BIGINT,
    interview_id BIGINT,
    user_id BIGINT NOT NULL,
    remind_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reminder_minutes_before INT NOT NULL DEFAULT 15,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    channel VARCHAR(32) NOT NULL DEFAULT 'BOTH',
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    last_attempt_at TIMESTAMP WITH TIME ZONE,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    sent_at TIMESTAMP WITH TIME ZONE,
    error_message VARCHAR(2000),
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    schedule_version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_rem_event FOREIGN KEY (event_id) REFERENCES calendar_events(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_rem_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_cal_rem_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_rem_due ON calendar_reminders (status, remind_at, next_retry_at)^^^
CREATE INDEX IF NOT EXISTS idx_cal_rem_event ON calendar_reminders (event_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_cal_rem_interview ON calendar_reminders (interview_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_cal_rem_user ON calendar_reminders (user_id)^^^

ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS calendar_event_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS calendar_reminder_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE notification_preferences ADD COLUMN IF NOT EXISTS calendar_reminder_lead_time_minutes INT NOT NULL DEFAULT 15^^^

-- =========================================================================
-- MODULE 13: VIDEO MEETINGS, LOCATIONS & MEETING LINKS
-- =========================================================================

ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS meeting_mode VARCHAR(32) DEFAULT 'VIDEO'^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS meeting_provider VARCHAR(32) DEFAULT 'MANUAL'^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS meeting_status VARCHAR(32) DEFAULT 'CONFIRMED'^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS conference_id VARCHAR(255)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS dial_in_number VARCHAR(64)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS dial_in_pin VARCHAR(32)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS meeting_instructions TEXT^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS provider_error VARCHAR(1000)^^^

CREATE INDEX IF NOT EXISTS idx_cal_ev_meeting_mode ON calendar_events (meeting_mode)^^^
CREATE INDEX IF NOT EXISTS idx_cal_ev_meeting_prov ON calendar_events (meeting_provider)^^^
CREATE INDEX IF NOT EXISTS idx_cal_ev_meeting_status ON calendar_events (meeting_status)^^^

ALTER TABLE interviews ADD COLUMN IF NOT EXISTS meeting_mode VARCHAR(32) DEFAULT 'VIDEO'^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS meeting_provider VARCHAR(32) DEFAULT 'MANUAL'^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS meeting_status VARCHAR(32) DEFAULT 'CONFIRMED'^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS conference_id VARCHAR(255)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS dial_in_number VARCHAR(64)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS dial_in_pin VARCHAR(32)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS meeting_instructions TEXT^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS provider_error VARCHAR(1000)^^^

CREATE INDEX IF NOT EXISTS idx_interview_meeting_mode ON interviews (meeting_mode)^^^
CREATE INDEX IF NOT EXISTS idx_interview_meeting_prov ON interviews (meeting_provider)^^^
CREATE INDEX IF NOT EXISTS idx_interview_meeting_status ON interviews (meeting_status)^^^
-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 14: ADMINISTRATION, AUDIT LOGS & ANALYTICS
-- =========================================================================

CREATE TABLE IF NOT EXISTS calendar_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    actor_email VARCHAR(150) NOT NULL,
    actor_role VARCHAR(50),
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(50) NOT NULL,
    resource_id VARCHAR(255),
    company_id BIGINT,
    company_name VARCHAR(150),
    outcome VARCHAR(20) NOT NULL DEFAULT 'ALLOWED',
    severity VARCHAR(20) NOT NULL DEFAULT 'LOW',
    message VARCHAR(1000),
    change_summary VARCHAR(2000),
    error_code VARCHAR(100),
    ip_address VARCHAR(50),
    correlation_id VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_audit_timestamp ON calendar_audit_logs (timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_cal_audit_company_ts ON calendar_audit_logs (company_id, timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_cal_audit_action_ts ON calendar_audit_logs (action, timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_cal_audit_actor_ts ON calendar_audit_logs (actor_email, timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_cal_audit_resource ON calendar_audit_logs (resource_type, resource_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_audit_outcome ON calendar_audit_logs (outcome)^^^
CREATE INDEX IF NOT EXISTS idx_cal_audit_severity ON calendar_audit_logs (severity)^^^

-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 15: SECURITY, PERFORMANCE & CONCURRENCY HARDENING
-- =========================================================================

ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(255)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_cal_events_idempotency ON calendar_events (idempotency_key) WHERE idempotency_key IS NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_cal_events_cal_times ON calendar_events (calendar_id, start_time, end_time)^^^
CREATE INDEX IF NOT EXISTS idx_cal_reminders_status_remind ON calendar_reminders (status, remind_at)^^^
CREATE INDEX IF NOT EXISTS idx_cal_participants_event_status ON calendar_participants (event_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_cal_conn_provider_status ON calendar_connections (provider, status)^^^

-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 19: ADVANCED CALENDAR VIEWS & PERSONALIZATION
-- =========================================================================

CREATE TABLE IF NOT EXISTS calendar_user_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    default_view VARCHAR(30) NOT NULL DEFAULT 'MONTH',
    week_start_day VARCHAR(20) NOT NULL DEFAULT 'MONDAY',
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    working_hours_start TIME WITHOUT TIME ZONE NOT NULL DEFAULT '09:00:00',
    working_hours_end TIME WITHOUT TIME ZONE NOT NULL DEFAULT '17:00:00',
    show_weekends BOOLEAN NOT NULL DEFAULT TRUE,
    compact_density BOOLEAN NOT NULL DEFAULT FALSE,
    default_landing_date VARCHAR(30) NOT NULL DEFAULT 'TODAY',
    highlight_conflicts BOOLEAN NOT NULL DEFAULT TRUE,
    show_declined_events BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_user_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_user_pref_user_id ON calendar_user_preferences (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_meeting_mode ON calendar_events (meeting_mode)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_status_start ON calendar_events (status, start_time)^^^

-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 20: ADVANCED RECURRING EVENTS & SCHEDULING RULES
-- =========================================================================

ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS monthly_pattern_type VARCHAR(30) DEFAULT 'DAY_OF_MONTH'^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS monthly_ordinal INT^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS monthly_day_of_week VARCHAR(20)^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS holiday_policy VARCHAR(30) DEFAULT 'SKIP_OCCURRENCE'^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS is_exception BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS original_start_time TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE calendar_events ADD COLUMN IF NOT EXISTS series_id VARCHAR(100)^^^

CREATE INDEX IF NOT EXISTS idx_cal_events_series_id ON calendar_events (series_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_events_is_exception ON calendar_events (is_exception)^^^

CREATE TABLE IF NOT EXISTS company_holidays (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    name VARCHAR(100) NOT NULL,
    holiday_date DATE NOT NULL,
    is_recurring_yearly BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_holidays_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_company_holidays_comp_date ON company_holidays (company_id, holiday_date)^^^

CREATE TABLE IF NOT EXISTS company_scheduling_policies (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE,
    working_days VARCHAR(100) NOT NULL DEFAULT 'MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY',
    daily_start_time TIME WITHOUT TIME ZONE NOT NULL DEFAULT '09:00:00',
    daily_end_time TIME WITHOUT TIME ZONE NOT NULL DEFAULT '17:00:00',
    default_holiday_policy VARCHAR(30) NOT NULL DEFAULT 'SKIP_OCCURRENCE',
    min_notice_hours INT NOT NULL DEFAULT 2,
    max_scheduling_horizon_days INT NOT NULL DEFAULT 90,
    buffer_between_interviews_minutes INT NOT NULL DEFAULT 15,
    allow_holiday_scheduling BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_sched_policy_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_company_sched_policy_comp ON company_scheduling_policies (company_id)^^^

-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 21: CALENDAR SYNCHRONIZATION & CONFLICT RECONCILIATION
-- =========================================================================

ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS external_series_id VARCHAR(100)^^^
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS external_occurrence_id VARCHAR(100)^^^
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS last_external_modified_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS retry_count INT NOT NULL DEFAULT 0^^^
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS next_retry_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE external_calendar_events ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0^^^

CREATE INDEX IF NOT EXISTS idx_ext_cal_retry ON external_calendar_events (sync_status, next_retry_at)^^^
CREATE INDEX IF NOT EXISTS idx_ext_cal_series ON external_calendar_events (external_series_id)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_conflict_user_status ON calendar_sync_conflicts (user_id, resolution_status)^^^
CREATE INDEX IF NOT EXISTS idx_cal_conflict_conn ON calendar_sync_conflicts (connection_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_conflict_event ON calendar_sync_conflicts (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_conflict_interview ON calendar_sync_conflicts (interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_cal_conflict_created ON calendar_sync_conflicts (created_at DESC)^^^

-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 22: CALENDAR AUTOMATION & WORKFLOW ENGINE
-- =========================================================================

ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS company_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_auto_rules_company ON automation_rules (company_id, enabled)^^^
CREATE INDEX IF NOT EXISTS idx_auto_rules_module ON automation_rules (module, enabled)^^^

ALTER TABLE automation_executions ADD COLUMN IF NOT EXISTS company_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_auto_exec_company ON automation_executions (company_id, status)^^^

-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 23: ADVANCED ANALYTICS, REPORTS & BUSINESS INTELLIGENCE
-- =========================================================================

CREATE INDEX IF NOT EXISTS idx_interviews_interviewer_sched ON interviews (interviewer_id, scheduled_at)^^^
CREATE INDEX IF NOT EXISTS idx_cal_reminders_user_status_remind ON calendar_reminders (user_id, status, remind_at)^^^
CREATE INDEX IF NOT EXISTS idx_cal_sync_hist_started_status ON calendar_sync_history (started_at, status)^^^
CREATE INDEX IF NOT EXISTS idx_cal_conflicts_status_created ON calendar_sync_conflicts (resolution_status, created_at)^^^

-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 24: ENTERPRISE SECURITY, PRIVACY & COMPLIANCE
-- =========================================================================

CREATE TABLE IF NOT EXISTS calendar_security_settings (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT UNIQUE,
    data_retention_days INT NOT NULL DEFAULT 365,
    anonymize_candidate_after_days INT NOT NULL DEFAULT 180,
    enforce_private_masking BOOLEAN NOT NULL DEFAULT TRUE,
    restrict_external_sync_providers BOOLEAN NOT NULL DEFAULT FALSE,
    allowed_meeting_providers VARCHAR(255) NOT NULL DEFAULT 'GOOGLE_MEET,MICROSOFT_TEAMS,ZOOM',
    require_webhook_signature_verification BOOLEAN NOT NULL DEFAULT TRUE,
    audit_log_retention_days INT NOT NULL DEFAULT 365,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(150),
    CONSTRAINT fk_cal_sec_settings_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_sec_settings_company ON calendar_security_settings (company_id)^^^

CREATE TABLE IF NOT EXISTS calendar_privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    request_type VARCHAR(50) NOT NULL,
    target_email VARCHAR(255) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'COMPLETED',
    requested_by VARCHAR(255) NOT NULL,
    company_id BIGINT,
    records_affected INT NOT NULL DEFAULT 0,
    notes VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_cal_priv_requests_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_priv_requests_email ON calendar_privacy_requests (target_email)^^^
CREATE INDEX IF NOT EXISTS idx_cal_priv_requests_company ON calendar_privacy_requests (company_id)^^^

-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 25: SCALABILITY, DISASTER RECOVERY & OPERATIONAL EXCELLENCE
-- =========================================================================

CREATE INDEX IF NOT EXISTS idx_cal_events_comp_status_start ON calendar_events (calendar_id, status, start_time)^^^
CREATE INDEX IF NOT EXISTS idx_cal_reminders_status_retry ON calendar_reminders (status, remind_at, retry_count)^^^
CREATE INDEX IF NOT EXISTS idx_cal_parts_event_status_email ON calendar_participants (event_id, status, email)^^^
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_conn_provider_sync ON external_calendar_events (calendar_connection_id, external_event_id, sync_status)^^^

-- =========================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 03: PERSISTENCE, SCHEMA & REPOSITORIES
-- =========================================================================

-- 1. JOB POSTINGS TABLE
CREATE TABLE IF NOT EXISTS job_postings (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    title VARCHAR(255) NOT NULL,
    subtitle VARCHAR(255),
    company VARCHAR(255) NOT NULL,
    company_domain VARCHAR(255),
    location VARCHAR(255),
    employment_type VARCHAR(100),
    department VARCHAR(100),
    experience_level VARCHAR(100),
    application_deadline VARCHAR(100),
    notification_email VARCHAR(255),
    require_resume BOOLEAN DEFAULT TRUE,
    auto_reply BOOLEAN DEFAULT TRUE,
    status VARCHAR(50) DEFAULT 'ACTIVE',
    applications_count INT DEFAULT 0,
    description VARCHAR(2000),
    salary_range VARCHAR(255),
    responsibilities VARCHAR(2000),
    posted_by VARCHAR(255),
    openings_count INT DEFAULT 2,
    contact_email VARCHAR(255),
    skills VARCHAR(1000),
    views_count INT DEFAULT 0,
    saved_count INT DEFAULT 0,
    dynamic_form_id BIGINT,
    form_version INT,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS dynamic_form_id BIGINT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS form_version INT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS external_apply_url VARCHAR(1000)^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_company_id ON job_postings (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_status ON job_postings (status)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_location ON job_postings (location)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_created_at ON job_postings (created_at DESC)^^^

-- 2. USER JOB PREFERENCES ALIGNMENT
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS notice_period VARCHAR(50)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS expected_salary VARCHAR(50)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS start_date VARCHAR(50)^^^
ALTER TABLE user_job_preferences ADD COLUMN IF NOT EXISTS visibility VARCHAR(50) DEFAULT 'everyone'^^^

-- 3. USER SAVED JOBS TABLE
CREATE TABLE IF NOT EXISTS user_saved_jobs (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_saved_jobs_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_saved_jobs_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_saved_jobs UNIQUE (user_id, job_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_saved_jobs_user_created ON user_saved_jobs (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_saved_jobs_job_id ON user_saved_jobs (job_id)^^^

-- 4. RECOMMENDATION FEEDBACK TABLE
CREATE TABLE IF NOT EXISTS recommendation_feedback (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    feedback_type VARCHAR(50) NOT NULL,
    reason VARCHAR(500),
    tracking_id VARCHAR(100),
    company_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_feedback_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_rec_feedback_user_cat_target UNIQUE (user_id, category, target_id)
)^^^

ALTER TABLE recommendation_feedback ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE recommendation_feedback ADD COLUMN IF NOT EXISTS dismissed_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE recommendation_feedback ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_created ON recommendation_feedback (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_rec_feedback_target_cat ON recommendation_feedback (category, target_id, feedback_type)^^^
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_type ON recommendation_feedback (user_id, feedback_type)^^^

-- 5. RECOMMENDATION IMPRESSIONS TABLE
CREATE TABLE IF NOT EXISTS recommendation_impressions (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    tracking_id VARCHAR(100),
    position INT,
    dwell_time_ms BIGINT,
    idempotency_key VARCHAR(150),
    source_placement VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_impressions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

ALTER TABLE recommendation_impressions ADD COLUMN IF NOT EXISTS position INT^^^
ALTER TABLE recommendation_impressions ADD COLUMN IF NOT EXISTS dwell_time_ms BIGINT^^^
ALTER TABLE recommendation_impressions ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(150)^^^
ALTER TABLE recommendation_impressions ADD COLUMN IF NOT EXISTS source_placement VARCHAR(100)^^^

CREATE INDEX IF NOT EXISTS idx_rec_impressions_user_created ON recommendation_impressions (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_rec_impressions_user_cat_target ON recommendation_impressions (user_id, category, target_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_impressions_tracking ON recommendation_impressions (tracking_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_impressions_idempotency ON recommendation_impressions (user_id, idempotency_key)^^^

-- =========================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 04: CONFIGURATION & FEATURE FLAGS
-- =========================================================================

CREATE TABLE IF NOT EXISTS recommendation_configs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT UNIQUE,
    engine_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    jobs_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    similar_jobs_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    companies_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    people_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    candidates_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    skills_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    career_growth_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    hiring_actions_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_prep_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    default_page_size INT NOT NULL DEFAULT 20,
    max_page_size INT NOT NULL DEFAULT 50,
    min_match_score INT NOT NULL DEFAULT 0,
    cache_ttl_minutes INT NOT NULL DEFAULT 60,
    refresh_interval_hours INT NOT NULL DEFAULT 24,
    updated_by VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_configs_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_configs_company ON recommendation_configs (company_id)^^^

-- =========================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 05: PREFERENCES & HISTORY
-- =========================================================================

CREATE TABLE IF NOT EXISTS user_recommendation_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    discovery_pace VARCHAR(20) NOT NULL DEFAULT 'BALANCED',
    include_remote_outside_country BOOLEAN NOT NULL DEFAULT FALSE,
    notify_on_high_confidence_match BOOLEAN NOT NULL DEFAULT TRUE,
    min_match_score_threshold INT NOT NULL DEFAULT 70,
    preferred_job_types VARCHAR(500),
    preferred_locations VARCHAR(500),
    excluded_categories VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_rec_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_user_rec_pref_pace CHECK (discovery_pace IN ('EXPLORATORY', 'BALANCED', 'STRICT')),
    CONSTRAINT chk_user_rec_pref_min_score CHECK (min_match_score_threshold BETWEEN 50 AND 95)
)^^^

CREATE INDEX IF NOT EXISTS idx_user_rec_pref_user ON user_recommendation_preferences (user_id)^^^

CREATE TABLE IF NOT EXISTS recommendation_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    match_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    algorithm_version VARCHAR(50) NOT NULL DEFAULT 'v1.0-hybrid',
    tracking_id VARCHAR(100),
    company_id BIGINT,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_history_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_rec_history_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_hist_user_created ON recommendation_history (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_rec_hist_user_cat ON recommendation_history (user_id, category, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_rec_hist_tracking ON recommendation_history (tracking_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_hist_expires_at ON recommendation_history (expires_at)^^^

-- =========================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 07: USER ACTIVITY & IMPRESSION TRACKING
-- =========================================================================

CREATE TABLE IF NOT EXISTS recommendation_activities (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    activity_type VARCHAR(60) NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    tracking_id VARCHAR(100),
    position INT,
    dwell_time_ms BIGINT,
    source_placement VARCHAR(100),
    metadata VARCHAR(1000),
    idempotency_key VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_activities_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

ALTER TABLE recommendation_activities ADD COLUMN IF NOT EXISTS position INT^^^
ALTER TABLE recommendation_activities ADD COLUMN IF NOT EXISTS dwell_time_ms BIGINT^^^
ALTER TABLE recommendation_activities ADD COLUMN IF NOT EXISTS source_placement VARCHAR(100)^^^
ALTER TABLE recommendation_activities ADD COLUMN IF NOT EXISTS metadata VARCHAR(1000)^^^
ALTER TABLE recommendation_activities ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(150)^^^

CREATE INDEX IF NOT EXISTS idx_rec_act_user_created ON recommendation_activities (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_rec_act_user_cat_type ON recommendation_activities (user_id, category, activity_type)^^^
CREATE INDEX IF NOT EXISTS idx_rec_act_user_target ON recommendation_activities (user_id, category, target_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_act_tracking ON recommendation_activities (tracking_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_act_idempotency ON recommendation_activities (user_id, idempotency_key)^^^

-- =========================================================================
-- HIRRAPP RECOMMENDATION ENGINE — MODULE 08: USER INTEREST PROFILING & BEHAVIORAL INTENT
-- =========================================================================

CREATE TABLE IF NOT EXISTS user_interest_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    primary_intent VARCHAR(50) NOT NULL,
    secondary_intent VARCHAR(50),
    intent_confidence INT NOT NULL DEFAULT 50,
    intent_explanation VARCHAR(500),
    top_skills VARCHAR(1000),
    top_job_titles VARCHAR(1000),
    top_industries VARCHAR(1000),
    top_locations VARCHAR(1000),
    top_categories VARCHAR(1000),
    dimensions_json TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    profile_version BIGINT NOT NULL DEFAULT 1,
    last_calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_int_prof_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_int_prof_user ON user_interest_profiles (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_int_prof_intent ON user_interest_profiles (primary_intent)^^^
CREATE INDEX IF NOT EXISTS idx_user_int_prof_calc ON user_interest_profiles (last_calculated_at DESC)^^^

CREATE TABLE IF NOT EXISTS user_interest_dimensions (
    id BIGSERIAL PRIMARY KEY,
    profile_id BIGINT NOT NULL,
    dimension VARCHAR(50) NOT NULL,
    dimension_key VARCHAR(100) NOT NULL,
    score INT NOT NULL DEFAULT 0,
    evidence_count INT NOT NULL DEFAULT 1,
    last_interaction_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_int_dim_profile FOREIGN KEY (profile_id) REFERENCES user_interest_profiles(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_int_dim_profile_key UNIQUE (profile_id, dimension, dimension_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_user_int_dim_profile ON user_interest_dimensions (profile_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_int_dim_lookup ON user_interest_dimensions (profile_id, dimension)^^^
CREATE INDEX IF NOT EXISTS idx_user_int_dim_score ON user_interest_dimensions (dimension, score DESC)^^^

CREATE TABLE IF NOT EXISTS recommendation_feedback (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    feedback_type VARCHAR(50) NOT NULL,
    reason VARCHAR(500),
    tracking_id VARCHAR(100),
    company_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    dismissed_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_feedback_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_rec_feedback_user_cat_target UNIQUE (user_id, category, target_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_created ON recommendation_feedback (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_rec_feedback_target_cat ON recommendation_feedback (category, target_id, feedback_type)^^^
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_type ON recommendation_feedback (user_id, feedback_type)^^^
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_cat_active ON recommendation_feedback (user_id, category, is_active)^^^
CREATE TABLE IF NOT EXISTS recommendation_background_tasks (
    id BIGSERIAL PRIMARY KEY,
    task_id VARCHAR(64) NOT NULL UNIQUE,
    task_type VARCHAR(64) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'QUEUED',
    priority INT NOT NULL DEFAULT 5,
    user_id BIGINT,
    company_id BIGINT,
    job_id BIGINT,
    reference_id VARCHAR(100),
    payload_json TEXT,
    idempotency_key VARCHAR(255) UNIQUE,
    correlation_id VARCHAR(64),
    source_data_version BIGINT DEFAULT 1,
    attempts INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_token VARCHAR(64),
    lease_expires_at TIMESTAMP WITHOUT TIME ZONE,
    claimed_by VARCHAR(100),
    failure_category VARCHAR(50),
    failure_message TEXT,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_task_id ON recommendation_background_tasks (task_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_task_status_sched ON recommendation_background_tasks (status, scheduled_at)^^^
CREATE INDEX IF NOT EXISTS idx_rec_task_status_lease ON recommendation_background_tasks (status, lease_expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_rec_task_user ON recommendation_background_tasks (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_task_company ON recommendation_background_tasks (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_task_idemp ON recommendation_background_tasks (idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_rec_task_type_status ON recommendation_background_tasks (task_type, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_status_created ON job_postings (status, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_status_loc ON job_postings (status, location)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_status_emp ON job_postings (status, employment_type)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_comp_status ON job_postings (company_id, status)^^^
-- 6. CANDIDATE JOB MATCHES TABLE (Module 16)
CREATE TABLE IF NOT EXISTS candidate_job_matches (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    compatibility_score NUMERIC(5, 2) NOT NULL,
    compatibility_level VARCHAR(50) NOT NULL,
    required_skills_coverage NUMERIC(5, 2),
    preferred_skills_coverage NUMERIC(5, 2),
    matched_skills_count INT NOT NULL DEFAULT 0,
    missing_skills_count INT NOT NULL DEFAULT 0,
    explanation TEXT,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cjm_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cjm_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT uk_cjm_candidate_job UNIQUE (candidate_id, job_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_cjm_job_score ON candidate_job_matches (job_id, compatibility_score DESC)^^^
CREATE INDEX IF NOT EXISTS idx_cjm_cand_score ON candidate_job_matches (candidate_id, compatibility_score DESC)^^^
CREATE INDEX IF NOT EXISTS idx_cjm_updated_at ON candidate_job_matches (updated_at DESC)^^^

-- 7. USER LEARNING OBJECTIVES TABLE (Module 12)
CREATE TABLE IF NOT EXISTS user_learning_objectives (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    skill_id BIGINT,
    skill_name VARCHAR(100) NOT NULL,
    target_role VARCHAR(150),
    status VARCHAR(30) NOT NULL DEFAULT 'PLANNED',
    priority VARCHAR(20) NOT NULL DEFAULT 'HIGH',
    notes VARCHAR(2000),
    target_completion_date TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_learning_obj_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_learning_obj_user_skill_role UNIQUE (user_id, skill_name, target_role)
)^^^

CREATE INDEX IF NOT EXISTS idx_user_learning_obj_user_status ON user_learning_objectives (user_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_user_learning_obj_skill ON user_learning_objectives (skill_name)^^^

-- 8. RECRUITER TASKS TABLE (Module 19)
CREATE TABLE IF NOT EXISTS recruiter_tasks (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    recruiter_id BIGINT NOT NULL,
    job_id BIGINT,
    application_id BIGINT,
    candidate_name VARCHAR(150),
    title VARCHAR(255) NOT NULL,
    priority VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(30) NOT NULL DEFAULT 'RECOMMENDED',
    category VARCHAR(50) NOT NULL DEFAULT 'GENERAL_HIRING_TASK',
    due_date DATE,
    notes VARCHAR(2000),
    action_url VARCHAR(500),
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_recruiter_tasks_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_recruiter_tasks_recruiter FOREIGN KEY (recruiter_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_recruiter_tasks_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_company_status ON recruiter_tasks (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_recruiter_status ON recruiter_tasks (recruiter_id, status, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_job_id ON recruiter_tasks (job_id)^^^
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_app_id ON recruiter_tasks (application_id)^^^
CREATE INDEX IF NOT EXISTS idx_recruiter_tasks_due_date ON recruiter_tasks (due_date)^^^

-- 9. INTERVIEW PREP CHECKLISTS TABLE (Module 20)
CREATE TABLE IF NOT EXISTS interview_prep_checklists (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    interviewer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    reviewed_candidate_profile BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_job_requirements BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_questions BOOLEAN NOT NULL DEFAULT FALSE,
    reviewed_rubric BOOLEAN NOT NULL DEFAULT FALSE,
    notes TEXT,
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_prep_checklist_interview_interviewer UNIQUE (interview_id, interviewer_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_interview_prep_interview_id ON interview_prep_checklists (interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_interview_prep_interviewer_completed ON interview_prep_checklists (interviewer_id, completed)^^^

-- 10. RECOMMENDATION METRIC SNAPSHOTS TABLE (Module 24)
CREATE TABLE IF NOT EXISTS recommendation_metric_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_date DATE NOT NULL,
    category VARCHAR(50) NOT NULL,
    company_id BIGINT,
    ranking_version VARCHAR(50),
    total_impressions BIGINT DEFAULT 0,
    unique_users_exposed BIGINT DEFAULT 0,
    attributed_clicks BIGINT DEFAULT 0,
    attributed_saves BIGINT DEFAULT 0,
    attributed_dismissals BIGINT DEFAULT 0,
    attributed_applications BIGINT DEFAULT 0,
    attributed_interviews BIGINT DEFAULT 0,
    ctr DOUBLE PRECISION DEFAULT 0.0,
    save_rate DOUBLE PRECISION DEFAULT 0.0,
    dismissal_rate DOUBLE PRECISION DEFAULT 0.0,
    application_rate DOUBLE PRECISION DEFAULT 0.0,
    precision_at_k DOUBLE PRECISION DEFAULT 0.0,
    mrr DOUBLE PRECISION DEFAULT 0.0,
    ndcg_at_k DOUBLE PRECISION DEFAULT 0.0,
    catalog_coverage DOUBLE PRECISION DEFAULT 0.0,
    intra_list_diversity DOUBLE PRECISION DEFAULT 0.0,
    freshness_rate_7d DOUBLE PRECISION DEFAULT 0.0,
    avg_latency_ms DOUBLE PRECISION DEFAULT 0.0,
    cache_hit_rate DOUBLE PRECISION DEFAULT 0.0,
    sample_status VARCHAR(30) NOT NULL DEFAULT 'SUFFICIENT',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_snap_date_cat ON recommendation_metric_snapshots (snapshot_date, category)^^^
CREATE INDEX IF NOT EXISTS idx_rec_snap_company_date ON recommendation_metric_snapshots (company_id, snapshot_date)^^^
CREATE INDEX IF NOT EXISTS idx_rec_snap_ranking_version ON recommendation_metric_snapshots (ranking_version, snapshot_date)^^^

-- 11. RECOMMENDATION EXPERIMENTS & A/B TESTING TABLES (Module 25)
CREATE TABLE IF NOT EXISTS recommendation_experiments (
    id BIGSERIAL PRIMARY KEY,
    experiment_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    hypothesis TEXT,
    category VARCHAR(50),
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    unit_type VARCHAR(30) NOT NULL DEFAULT 'USER',
    primary_metric VARCHAR(50) NOT NULL DEFAULT 'CLICK_THROUGH_RATE',
    secondary_metrics VARCHAR(255),
    company_id BIGINT,
    target_audience VARCHAR(100) DEFAULT 'ALL',
    min_sample_size INT NOT NULL DEFAULT 100,
    confidence_threshold DOUBLE PRECISION NOT NULL DEFAULT 0.95,
    p95_latency_threshold_ms DOUBLE PRECISION NOT NULL DEFAULT 150.0,
    max_error_rate_threshold DOUBLE PRECISION NOT NULL DEFAULT 0.05,
    max_dismissal_rate_threshold DOUBLE PRECISION NOT NULL DEFAULT 0.20,
    configuration_version INT NOT NULL DEFAULT 1,
    start_date TIMESTAMP WITHOUT TIME ZONE,
    end_date TIMESTAMP WITHOUT TIME ZONE,
    created_by BIGINT,
    approved_by BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_exp_status_cat ON recommendation_experiments (status, category)^^^
CREATE INDEX IF NOT EXISTS idx_rec_exp_company ON recommendation_experiments (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_exp_created ON recommendation_experiments (created_at)^^^

CREATE TABLE IF NOT EXISTS recommendation_experiment_variants (
    id BIGSERIAL PRIMARY KEY,
    experiment_id BIGINT NOT NULL REFERENCES recommendation_experiments(id) ON DELETE CASCADE,
    variant_key VARCHAR(50) NOT NULL,
    name VARCHAR(150) NOT NULL,
    is_control BOOLEAN NOT NULL DEFAULT FALSE,
    traffic_allocation DOUBLE PRECISION NOT NULL DEFAULT 50.0,
    ranking_strategy VARCHAR(100) DEFAULT 'BALANCED',
    freshness_weight DOUBLE PRECISION,
    preference_weight DOUBLE PRECISION,
    min_score_threshold DOUBLE PRECISION,
    custom_weights_json TEXT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_rec_exp_variant UNIQUE (experiment_id, variant_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_var_exp_active ON recommendation_experiment_variants (experiment_id, active)^^^

CREATE TABLE IF NOT EXISTS recommendation_experiment_assignments (
    id BIGSERIAL PRIMARY KEY,
    experiment_id BIGINT NOT NULL REFERENCES recommendation_experiments(id) ON DELETE CASCADE,
    unit_type VARCHAR(30) NOT NULL,
    unit_id VARCHAR(100) NOT NULL,
    variant_id BIGINT NOT NULL REFERENCES recommendation_experiment_variants(id) ON DELETE CASCADE,
    variant_key VARCHAR(50) NOT NULL,
    assigned_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_rec_assignment UNIQUE (experiment_id, unit_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_asgn_exp_var ON recommendation_experiment_assignments (experiment_id, variant_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_asgn_unit ON recommendation_experiment_assignments (unit_id)^^^

CREATE TABLE IF NOT EXISTS recommendation_experiment_exposures (
    id BIGSERIAL PRIMARY KEY,
    experiment_id BIGINT NOT NULL REFERENCES recommendation_experiments(id) ON DELETE CASCADE,
    variant_id BIGINT NOT NULL REFERENCES recommendation_experiment_variants(id) ON DELETE CASCADE,
    unit_id VARCHAR(100) NOT NULL,
    tracking_id VARCHAR(100),
    category VARCHAR(50) NOT NULL,
    target_id BIGINT NOT NULL,
    position INT,
    ranking_version VARCHAR(50),
    exposed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_exp_exposures_exp_var ON recommendation_experiment_exposures (experiment_id, variant_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_exp_exposures_unit ON recommendation_experiment_exposures (unit_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_exp_exposures_tracking ON recommendation_experiment_exposures (tracking_id)^^^
CREATE INDEX IF NOT EXISTS idx_rec_exp_exposures_created ON recommendation_experiment_exposures (exposed_at)^^^

CREATE TABLE IF NOT EXISTS recommendation_experiment_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    experiment_id BIGINT NOT NULL REFERENCES recommendation_experiments(id) ON DELETE CASCADE,
    performed_by BIGINT,
    action VARCHAR(50) NOT NULL,
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    reason TEXT,
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_exp_audit_exp ON recommendation_experiment_audit_logs (experiment_id, created_at)^^^

-- MODULE 38: RECOMMENDATION ENGINE PERFORMANCE, SCALABILITY & RESILIENCE INDEXES
CREATE INDEX IF NOT EXISTS idx_job_postings_status_deadline ON job_postings (status, application_deadline)^^^
CREATE INDEX IF NOT EXISTS idx_cjm_cand_job_score ON candidate_job_matches (candidate_id, job_id, compatibility_score DESC)^^^
CREATE INDEX IF NOT EXISTS idx_user_skills_user_skill_level ON user_skills (user_id, skill_id, proficiency_level)^^^
CREATE INDEX IF NOT EXISTS idx_rec_task_polling ON recommendation_background_tasks (status, scheduled_at, priority)^^^
CREATE INDEX IF NOT EXISTS idx_rec_feedback_user_target_cat ON recommendation_feedback (user_id, target_id, category)^^^
CREATE INDEX IF NOT EXISTS idx_interviews_status_scheduled ON interviews (status, scheduled_at)^^^

-- ============================================================
-- 63. MODULE 23: INVOICE PDF, DOWNLOAD & DOCUMENT DELIVERY ENGINE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_invoice_documents (
    id BIGSERIAL PRIMARY KEY,
    invoice_id BIGINT NOT NULL REFERENCES billing_invoices(id) ON DELETE CASCADE,
    document_type VARCHAR(50) NOT NULL DEFAULT 'INVOICE_PDF',
    document_version INT NOT NULL DEFAULT 1,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING_GENERATION',
    storage_provider VARCHAR(50) NOT NULL DEFAULT 'LOCAL_FILESYSTEM',
    storage_reference VARCHAR(500),
    mime_type VARCHAR(100) NOT NULL DEFAULT 'application/pdf',
    file_size BIGINT,
    checksum_sha256 VARCHAR(64),
    generated_at TIMESTAMP WITHOUT TIME ZONE,
    generated_by VARCHAR(150),
    template_version VARCHAR(50) DEFAULT 'v1.4',
    error_message VARCHAR(1000),
    error_category VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_inv_doc_version UNIQUE (invoice_id, document_version)
)^^^

CREATE INDEX IF NOT EXISTS idx_inv_doc_invoice ON billing_invoice_documents (invoice_id, document_version)^^^
CREATE INDEX IF NOT EXISTS idx_inv_doc_status ON billing_invoice_documents (status)^^^
CREATE INDEX IF NOT EXISTS idx_inv_doc_checksum ON billing_invoice_documents (checksum_sha256)^^^

CREATE TABLE IF NOT EXISTS billing_invoice_deliveries (
    id BIGSERIAL PRIMARY KEY,
    invoice_id BIGINT NOT NULL REFERENCES billing_invoices(id) ON DELETE CASCADE,
    document_id BIGINT REFERENCES billing_invoice_documents(id) ON DELETE SET NULL,
    recipient_email VARCHAR(150) NOT NULL,
    recipient_name VARCHAR(150),
    delivery_channel VARCHAR(50) NOT NULL DEFAULT 'EMAIL_LINK',
    delivery_status VARCHAR(50) NOT NULL DEFAULT 'QUEUED',
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 3,
    next_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    sent_at TIMESTAMP WITHOUT TIME ZONE,
    delivered_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    failure_classification VARCHAR(100),
    provider_message_id VARCHAR(150),
    idempotency_key VARCHAR(150) UNIQUE,
    trigger_type VARCHAR(50) NOT NULL DEFAULT 'AUTOMATIC',
    triggered_by VARCHAR(150) DEFAULT 'SYSTEM',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_inv_deliv_invoice ON billing_invoice_deliveries (invoice_id)^^^
CREATE INDEX IF NOT EXISTS idx_inv_deliv_status ON billing_invoice_deliveries (delivery_status, next_attempt_at)^^^
CREATE INDEX IF NOT EXISTS idx_inv_deliv_idempotency ON billing_invoice_deliveries (idempotency_key)^^^

CREATE TABLE IF NOT EXISTS billing_invoice_delivery_attempts (
    id BIGSERIAL PRIMARY KEY,
    delivery_id BIGINT NOT NULL REFERENCES billing_invoice_deliveries(id) ON DELETE CASCADE,
    attempt_number INT NOT NULL,
    attempted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(50) NOT NULL,
    error_message VARCHAR(1000),
    failure_classification VARCHAR(100),
    provider_response_code VARCHAR(50),
    provider_message_id VARCHAR(150),
    latency_ms BIGINT
)^^^

CREATE INDEX IF NOT EXISTS idx_inv_deliv_att_delivery ON billing_invoice_delivery_attempts (delivery_id)^^^

-- ============================================================
-- 64. MODULE 24: TAX CALCULATION & JURISDICTION-AWARE BILLING ENGINE
-- ============================================================

CREATE TABLE IF NOT EXISTS billing_tax_jurisdictions (
    id BIGSERIAL PRIMARY KEY,
    jurisdiction_code VARCHAR(50) NOT NULL UNIQUE,
    country_code VARCHAR(2) NOT NULL,
    state_region_code VARCHAR(20),
    name VARCHAR(150) NOT NULL,
    jurisdiction_type VARCHAR(50) NOT NULL DEFAULT 'PROVINCIAL',
    sourcing_rule VARCHAR(50) NOT NULL DEFAULT 'DESTINATION',
    default_currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    reverse_charge_supported BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_tax_jurisdiction_country ON billing_tax_jurisdictions (country_code, state_region_code)^^^
CREATE INDEX IF NOT EXISTS idx_tax_jurisdiction_status ON billing_tax_jurisdictions (status)^^^

CREATE TABLE IF NOT EXISTS billing_tax_categories (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    is_taxable BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE TABLE IF NOT EXISTS billing_tax_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_identifier VARCHAR(100) NOT NULL UNIQUE,
    jurisdiction_code VARCHAR(50) NOT NULL REFERENCES billing_tax_jurisdictions(jurisdiction_code) ON DELETE CASCADE,
    category_code VARCHAR(50) NOT NULL REFERENCES billing_tax_categories(code) ON DELETE CASCADE,
    version INT NOT NULL DEFAULT 1,
    pricing_mode VARCHAR(30) NOT NULL DEFAULT 'TAX_EXCLUSIVE',
    total_tax_rate NUMERIC(7, 4) NOT NULL,
    rounding_mode VARCHAR(30) NOT NULL DEFAULT 'HALF_UP',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'PUBLISHED',
    exemption_eligible BOOLEAN NOT NULL DEFAULT TRUE,
    reverse_charge_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    priority INT NOT NULL DEFAULT 100,
    created_by VARCHAR(150) DEFAULT 'SYSTEM',
    published_by VARCHAR(150) DEFAULT 'SYSTEM',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_tax_rules_lookup ON billing_tax_rules (jurisdiction_code, category_code, status, effective_from)^^^
CREATE INDEX IF NOT EXISTS idx_tax_rules_priority ON billing_tax_rules (priority DESC)^^^

CREATE TABLE IF NOT EXISTS billing_tax_rule_components (
    id BIGSERIAL PRIMARY KEY,
    rule_id BIGINT NOT NULL REFERENCES billing_tax_rules(id) ON DELETE CASCADE,
    component_name VARCHAR(100) NOT NULL,
    rate NUMERIC(7, 4) NOT NULL,
    is_compound BOOLEAN NOT NULL DEFAULT FALSE,
    calculation_order INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_tax_components_rule ON billing_tax_rule_components (rule_id, calculation_order)^^^

CREATE TABLE IF NOT EXISTS billing_tax_profiles (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL UNIQUE REFERENCES billing_accounts(id) ON DELETE CASCADE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    legal_name VARCHAR(200) NOT NULL,
    country_code VARCHAR(2) NOT NULL DEFAULT 'IN',
    state_region_code VARCHAR(20),
    city VARCHAR(100),
    postal_code VARCHAR(30),
    address_line1 VARCHAR(300),
    address_line2 VARCHAR(300),
    tax_id VARCHAR(100),
    tax_id_type VARCHAR(50) DEFAULT 'STANDARD',
    tax_registration_status VARCHAR(50) NOT NULL DEFAULT 'UNVERIFIED',
    customer_classification VARCHAR(50) NOT NULL DEFAULT 'INDIVIDUAL_B2C',
    exemption_certificate_number VARCHAR(100),
    exemption_reason VARCHAR(300),
    exemption_expires_at TIMESTAMP WITHOUT TIME ZONE,
    verification_notes VARCHAR(500),
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_tax_profiles_account ON billing_tax_profiles (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_tax_profiles_company ON billing_tax_profiles (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_tax_profiles_user ON billing_tax_profiles (user_id)^^^

CREATE TABLE IF NOT EXISTS billing_tax_calculation_records (
    id BIGSERIAL PRIMARY KEY,
    calculation_reference VARCHAR(100) NOT NULL UNIQUE,
    context_type VARCHAR(50) NOT NULL,
    context_reference_id VARCHAR(150),
    billing_account_id BIGINT,
    jurisdiction_code VARCHAR(50) NOT NULL,
    category_code VARCHAR(50) NOT NULL,
    rule_identifier VARCHAR(100),
    rule_version INT,
    pricing_mode VARCHAR(30) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    gross_amount NUMERIC(15, 2) NOT NULL,
    discount_amount NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    taxable_amount NUMERIC(15, 2) NOT NULL,
    effective_tax_rate NUMERIC(7, 4) NOT NULL,
    total_tax_amount NUMERIC(15, 2) NOT NULL,
    final_total_amount NUMERIC(15, 2) NOT NULL,
    is_reverse_charge BOOLEAN NOT NULL DEFAULT FALSE,
    is_exempt BOOLEAN NOT NULL DEFAULT FALSE,
    components_breakdown_json TEXT,
    calculation_provenance_notes VARCHAR(1000),
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_tax_calc_ref ON billing_tax_calculation_records (calculation_reference)^^^
CREATE INDEX IF NOT EXISTS idx_tax_calc_ctx ON billing_tax_calculation_records (context_type, context_reference_id)^^^
CREATE INDEX IF NOT EXISTS idx_tax_calc_account ON billing_tax_calculation_records (billing_account_id, calculated_at DESC)^^^

-- Initial Seed Data for Supported Jurisdictions
INSERT INTO billing_tax_jurisdictions (jurisdiction_code, country_code, state_region_code, name, jurisdiction_type, sourcing_rule, default_currency, reverse_charge_supported, status)
VALUES
('IN-TG', 'IN', 'TG', 'India - Telangana (Intra-State)', 'STATE', 'DESTINATION', 'INR', TRUE, 'ACTIVE'),
('IN-INTER', 'IN', NULL, 'India - Inter-State (Integrated GST)', 'NATIONAL', 'DESTINATION', 'INR', TRUE, 'ACTIVE'),
('US-CA', 'US', 'CA', 'United States - California', 'STATE', 'DESTINATION', 'USD', FALSE, 'ACTIVE'),
('US-NY', 'US', 'NY', 'United States - New York', 'STATE', 'DESTINATION', 'USD', FALSE, 'ACTIVE'),
('GB', 'GB', NULL, 'United Kingdom - VAT', 'NATIONAL', 'DESTINATION', 'GBP', TRUE, 'ACTIVE'),
('EU-DE', 'DE', NULL, 'Germany - VAT', 'NATIONAL', 'DESTINATION', 'EUR', TRUE, 'ACTIVE'),
('GLOBAL_DEFAULT', 'XX', NULL, 'Global Export (Zero-Rated)', 'SPECIAL_ZONE', 'ORIGIN', 'USD', TRUE, 'ACTIVE')
ON CONFLICT (jurisdiction_code) DO NOTHING^^^

-- Initial Seed Data for Tax Categories
INSERT INTO billing_tax_categories (code, name, description, is_taxable)
VALUES
('STANDARD_SERVICES', 'Standard SaaS Subscription Services', 'Cloud software subscriptions and job placement platform licenses', TRUE),
('DIGITAL_PRODUCTS', 'Digital Resume and Course Content', 'Downloadable and digital training assets', TRUE),
('CONSULTING_SERVICES', 'Professional Talent Acquisition Consulting', 'Advisory, executive search, and custom consulting', TRUE),
('EXEMPT_SUPPLIES', 'Statutory Exempt Supplies', 'Governmental or statutory exempt training services', FALSE),
('ZERO_RATED', 'Zero-Rated Supplies', 'Exported services with zero-rated tax treatment', FALSE)
ON CONFLICT (code) DO NOTHING^^^

-- Initial Seed Rules: India Telangana Intra-State (18% = CGST 9% + SGST 9%)
INSERT INTO billing_tax_rules (rule_identifier, jurisdiction_code, category_code, version, pricing_mode, total_tax_rate, rounding_mode, effective_from, status, exemption_eligible, reverse_charge_eligible, priority)
VALUES
('RULE-IN-TG-STD-V1', 'IN-TG', 'STANDARD_SERVICES', 1, 'TAX_EXCLUSIVE', 18.0000, 'HALF_UP', '2026-01-01 00:00:00', 'PUBLISHED', TRUE, TRUE, 100),
('RULE-IN-INTER-STD-V1', 'IN-INTER', 'STANDARD_SERVICES', 1, 'TAX_EXCLUSIVE', 18.0000, 'HALF_UP', '2026-01-01 00:00:00', 'PUBLISHED', TRUE, TRUE, 90),
('RULE-US-CA-STD-V1', 'US-CA', 'STANDARD_SERVICES', 1, 'TAX_EXCLUSIVE', 8.2500, 'HALF_UP', '2026-01-01 00:00:00', 'PUBLISHED', TRUE, FALSE, 100),
('RULE-GB-STD-V1', 'GB', 'STANDARD_SERVICES', 1, 'TAX_INCLUSIVE', 20.0000, 'HALF_UP', '2026-01-01 00:00:00', 'PUBLISHED', TRUE, TRUE, 100),
('RULE-EU-DE-STD-V1', 'EU-DE', 'STANDARD_SERVICES', 1, 'TAX_EXCLUSIVE', 19.0000, 'HALF_UP', '2026-01-01 00:00:00', 'PUBLISHED', TRUE, TRUE, 100),
('RULE-GLOBAL-ZERO-V1', 'GLOBAL_DEFAULT', 'STANDARD_SERVICES', 1, 'TAX_EXCLUSIVE', 0.0000, 'HALF_UP', '2026-01-01 00:00:00', 'PUBLISHED', TRUE, TRUE, 10)
ON CONFLICT (rule_identifier) DO NOTHING^^^

-- Initial Seed Components for Multi-Component Jurisdictions
INSERT INTO billing_tax_rule_components (rule_id, component_name, rate, is_compound, calculation_order)
SELECT r.id, 'CGST', 9.0000, FALSE, 1 FROM billing_tax_rules r WHERE r.rule_identifier = 'RULE-IN-TG-STD-V1'
AND NOT EXISTS (SELECT 1 FROM billing_tax_rule_components c WHERE c.rule_id = r.id AND c.component_name = 'CGST')^^^

INSERT INTO billing_tax_rule_components (rule_id, component_name, rate, is_compound, calculation_order)
SELECT r.id, 'SGST', 9.0000, FALSE, 2 FROM billing_tax_rules r WHERE r.rule_identifier = 'RULE-IN-TG-STD-V1'
AND NOT EXISTS (SELECT 1 FROM billing_tax_rule_components c WHERE c.rule_id = r.id AND c.component_name = 'SGST')^^^

INSERT INTO billing_tax_rule_components (rule_id, component_name, rate, is_compound, calculation_order)
SELECT r.id, 'IGST', 18.0000, FALSE, 1 FROM billing_tax_rules r WHERE r.rule_identifier = 'RULE-IN-INTER-STD-V1'
AND NOT EXISTS (SELECT 1 FROM billing_tax_rule_components c WHERE c.rule_id = r.id AND c.component_name = 'IGST')^^^

INSERT INTO billing_tax_rule_components (rule_id, component_name, rate, is_compound, calculation_order)
SELECT r.id, 'State Tax', 6.0000, FALSE, 1 FROM billing_tax_rules r WHERE r.rule_identifier = 'RULE-US-CA-STD-V1'
AND NOT EXISTS (SELECT 1 FROM billing_tax_rule_components c WHERE c.rule_id = r.id AND c.component_name = 'State Tax')^^^

INSERT INTO billing_tax_rule_components (rule_id, component_name, rate, is_compound, calculation_order)
SELECT r.id, 'Local Tax', 2.2500, FALSE, 2 FROM billing_tax_rules r WHERE r.rule_identifier = 'RULE-US-CA-STD-V1'
AND NOT EXISTS (SELECT 1 FROM billing_tax_rule_components c WHERE c.rule_id = r.id AND c.component_name = 'Local Tax')^^^

-- ============================================================
-- 65. MODULE 25: CREDIT LEDGER, ADJUSTMENTS & FINANCIAL RECONCILIATION ENGINE
-- ============================================================

CREATE TABLE IF NOT EXISTS billing_financial_ledger_entries (
    id BIGSERIAL PRIMARY KEY,
    entry_reference VARCHAR(100) NOT NULL UNIQUE,
    posting_group_id VARCHAR(100),
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    account_category VARCHAR(50) NOT NULL DEFAULT 'CUSTOMER_CREDIT',
    entry_type VARCHAR(50) NOT NULL,
    direction VARCHAR(10) NOT NULL,
    amount NUMERIC(15, 2) NOT NULL,
    signed_amount NUMERIC(15, 2) NOT NULL,
    balance_after NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    idempotency_key VARCHAR(150) UNIQUE,
    source_transaction_type VARCHAR(50),
    source_transaction_id VARCHAR(150),
    business_reason VARCHAR(500),
    reversal_of_entry_id BIGINT REFERENCES billing_financial_ledger_entries(id),
    created_by VARCHAR(150) NOT NULL DEFAULT 'SYSTEM',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_fin_ledger_account ON billing_financial_ledger_entries (billing_account_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_fin_ledger_entry_ref ON billing_financial_ledger_entries (entry_reference)^^^
CREATE INDEX IF NOT EXISTS idx_fin_ledger_idemp ON billing_financial_ledger_entries (idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_fin_ledger_src ON billing_financial_ledger_entries (source_transaction_type, source_transaction_id)^^^
CREATE INDEX IF NOT EXISTS idx_fin_ledger_cat ON billing_financial_ledger_entries (account_category, entry_type)^^^

CREATE TABLE IF NOT EXISTS billing_account_credit_balances (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    available_balance NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    pending_balance NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    lifetime_granted NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    lifetime_consumed NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    lifetime_refunded NUMERIC(15, 2) NOT NULL DEFAULT 0.00,
    last_entry_reference VARCHAR(100),
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_acct_credit_bal_curr UNIQUE (billing_account_id, currency)
)^^^

CREATE INDEX IF NOT EXISTS idx_credit_bal_account ON billing_account_credit_balances (billing_account_id)^^^

CREATE TABLE IF NOT EXISTS billing_financial_adjustments (
    id BIGSERIAL PRIMARY KEY,
    adjustment_reference VARCHAR(100) NOT NULL UNIQUE,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    adjustment_type VARCHAR(50) NOT NULL,
    amount NUMERIC(15, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING_APPROVAL',
    reason VARCHAR(500) NOT NULL,
    requested_by VARCHAR(150) NOT NULL,
    approved_by VARCHAR(150),
    approval_notes VARCHAR(500),
    ledger_entry_id BIGINT REFERENCES billing_financial_ledger_entries(id),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    posted_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_fin_adj_account ON billing_financial_adjustments (billing_account_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_fin_adj_status ON billing_financial_adjustments (status)^^^
CREATE INDEX IF NOT EXISTS idx_fin_adj_ref ON billing_financial_adjustments (adjustment_reference)^^^

-- ============================================================
-- 66. MODULE 26: CENTRALIZED SUBSCRIPTION ENTITLEMENT ENGINE
-- ============================================================

CREATE TABLE IF NOT EXISTS billing_entitlement_definitions (
    id BIGSERIAL PRIMARY KEY,
    feature_code VARCHAR(100) NOT NULL UNIQUE,
    feature_name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    category VARCHAR(50) NOT NULL,
    value_type VARCHAR(30) NOT NULL,
    default_boolean BOOLEAN,
    default_numeric BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_ent_def_code ON billing_entitlement_definitions (feature_code)^^^
CREATE INDEX IF NOT EXISTS idx_ent_def_cat_active ON billing_entitlement_definitions (category, is_active)^^^

CREATE TABLE IF NOT EXISTS billing_entitlement_evaluations (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    subscription_id BIGINT,
    feature_code VARCHAR(100) NOT NULL,
    actor_id BIGINT,
    decision VARCHAR(20) NOT NULL,
    reason_code VARCHAR(50) NOT NULL,
    effective_value VARCHAR(100),
    current_usage BIGINT,
    evaluated_limit BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_ent_eval_account_feature ON billing_entitlement_evaluations (billing_account_id, feature_code, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_ent_eval_created_at ON billing_entitlement_evaluations (created_at DESC)^^^

-- Seed Standard Entitlement Definitions
INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'JOB_POSTINGS', 'Active Job Postings', 'Maximum concurrent active job postings published by company', 'CORE_RECRUITMENT', 'NUMERIC', TRUE, 5, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'JOB_POSTINGS')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'RECRUITER_SEATS', 'Recruiter Seats', 'Number of team member recruiter seats allocated to company', 'SEATS_COLLABORATION', 'NUMERIC', TRUE, 1, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'RECRUITER_SEATS')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'RESUME_EXPORTS', 'Resume Exports', 'Monthly candidate resume export and download allowance', 'CANDIDATE_SOURCING', 'NUMERIC', TRUE, 2, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'RESUME_EXPORTS')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'CANDIDATE_SEARCH', 'Candidate Database Search', 'Access to search candidate pool across experience and skills', 'CANDIDATE_SOURCING', 'BOOLEAN', FALSE, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'CANDIDATE_SEARCH')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'AI_MATCHING', 'AI Candidate Match Scoring', 'Automated AI match scoring between candidates and job requisitions', 'AI_AUTOMATION', 'BOOLEAN', FALSE, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'AI_MATCHING')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'ADVANCED_ANALYTICS', 'Advanced Recruitment Analytics', 'Cohort analytics, funnel conversion metrics and custom reports', 'ANALYTICS_REPORTING', 'BOOLEAN', FALSE, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'ADVANCED_ANALYTICS')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'CUSTOM_BRANDING', 'Custom Employer Branding', 'White-labeled career portal, branded emails and custom domain', 'CORE_RECRUITMENT', 'BOOLEAN', FALSE, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'CUSTOM_BRANDING')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'API_ACCESS', 'REST API & Webhooks Access', 'Programmatic access to HirrApp APIs and real-time webhook events', 'PLATFORM_INTEGRATION', 'BOOLEAN', FALSE, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'API_ACCESS')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'DEDICATED_SUPPORT', 'Dedicated Account Manager & SLA', 'Dedicated customer success manager and 1-hour priority support SLA', 'CORE_RECRUITMENT', 'BOOLEAN', FALSE, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'DEDICATED_SUPPORT')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'AUTOMATION_WORKFLOWS', 'Workflow Automation Rules', 'Custom candidate status progression triggers and email alerts', 'AI_AUTOMATION', 'BOOLEAN', FALSE, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'AUTOMATION_WORKFLOWS')^^^

INSERT INTO billing_entitlement_definitions (feature_code, feature_name, description, category, value_type, default_boolean, default_numeric, is_active)
SELECT 'RESUME_PARSING', 'Automated Resume Parsing', 'NLP parsing of candidate resumes into structured profile records', 'CANDIDATE_SOURCING', 'BOOLEAN', FALSE, NULL, TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_entitlement_definitions WHERE feature_code = 'RESUME_PARSING')^^^

-- ============================================================
-- 67. MODULE 27: FEATURE FLAGS & PLAN CAPABILITY REGISTRY
-- ============================================================

CREATE TABLE IF NOT EXISTS billing_plan_capabilities (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES billing_subscription_plans(id) ON DELETE CASCADE,
    plan_version_id BIGINT REFERENCES billing_plan_versions(id) ON DELETE CASCADE,
    feature_code VARCHAR(100) NOT NULL,
    feature_name VARCHAR(150),
    value_type VARCHAR(30) NOT NULL DEFAULT 'BOOLEAN',
    boolean_value BOOLEAN,
    numeric_limit BIGINT,
    is_included BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_plan_cap_version_feature UNIQUE (plan_version_id, feature_code)
)^^^

CREATE INDEX IF NOT EXISTS idx_plan_cap_plan_version ON billing_plan_capabilities (plan_version_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_plan_cap_plan ON billing_plan_capabilities (plan_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_plan_cap_feature_code ON billing_plan_capabilities (feature_code)^^^

CREATE TABLE IF NOT EXISTS billing_feature_dependencies (
    id BIGSERIAL PRIMARY KEY,
    feature_code VARCHAR(100) NOT NULL,
    depends_on_feature_code VARCHAR(100) NOT NULL,
    dependency_type VARCHAR(50) NOT NULL DEFAULT 'REQUIRED',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_feature_dep UNIQUE (feature_code, depends_on_feature_code)
)^^^

CREATE INDEX IF NOT EXISTS idx_feat_dep_source ON billing_feature_dependencies (feature_code, is_active)^^^
CREATE INDEX IF NOT EXISTS idx_feat_dep_target ON billing_feature_dependencies (depends_on_feature_code, is_active)^^^

CREATE TABLE IF NOT EXISTS billing_feature_audit_events (
    id BIGSERIAL PRIMARY KEY,
    feature_key VARCHAR(100) NOT NULL,
    action VARCHAR(50) NOT NULL,
    target_type VARCHAR(50) NOT NULL,
    target_id VARCHAR(100),
    actor_email VARCHAR(150) NOT NULL,
    reason VARCHAR(500),
    previous_state_json TEXT,
    new_state_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_feat_audit_key ON billing_feature_audit_events (feature_key, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_feat_audit_created_at ON billing_feature_audit_events (created_at DESC)^^^

-- Seed Standard Feature Dependencies
INSERT INTO billing_feature_dependencies (feature_code, depends_on_feature_code, dependency_type, is_active)
SELECT 'ADVANCED_ANALYTICS', 'JOB_POSTINGS', 'REQUIRED', TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_feature_dependencies WHERE feature_code = 'ADVANCED_ANALYTICS' AND depends_on_feature_code = 'JOB_POSTINGS')^^^

INSERT INTO billing_feature_dependencies (feature_code, depends_on_feature_code, dependency_type, is_active)
SELECT 'AUTOMATION_WORKFLOWS', 'JOB_POSTINGS', 'REQUIRED', TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_feature_dependencies WHERE feature_code = 'AUTOMATION_WORKFLOWS' AND depends_on_feature_code = 'JOB_POSTINGS')^^^

INSERT INTO billing_feature_dependencies (feature_code, depends_on_feature_code, dependency_type, is_active)
SELECT 'AI_MATCHING', 'CANDIDATE_SEARCH', 'REQUIRED', TRUE
WHERE NOT EXISTS (SELECT 1 FROM billing_feature_dependencies WHERE feature_code = 'AI_MATCHING' AND depends_on_feature_code = 'CANDIDATE_SEARCH')^^^

-- ============================================================
-- 68. MODULE 28: USAGE METERING & CONSUMPTION RECORDING ENGINE
-- ============================================================

CREATE TABLE IF NOT EXISTS billing_usage_metrics (
    id BIGSERIAL PRIMARY KEY,
    metric_key VARCHAR(100) NOT NULL UNIQUE,
    display_name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    measurement_unit VARCHAR(50) NOT NULL,
    metric_type VARCHAR(50) NOT NULL DEFAULT 'EVENT_COUNT',
    aggregation_method VARCHAR(50) NOT NULL DEFAULT 'SUM',
    is_billable BOOLEAN NOT NULL DEFAULT TRUE,
    is_quota_limited BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_usage_metric_key ON billing_usage_metrics (metric_key)^^^;

CREATE TABLE IF NOT EXISTS billing_usage_records (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    company_id BIGINT,
    user_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    quantity NUMERIC(18, 4) NOT NULL,
    measurement_unit VARCHAR(50),
    event_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    source_type VARCHAR(50) NOT NULL DEFAULT 'API',
    source_event_id VARCHAR(150),
    idempotency_key VARCHAR(200) NOT NULL,
    resource_id VARCHAR(100),
    billing_period_start TIMESTAMP WITHOUT TIME ZONE,
    billing_period_end TIMESTAMP WITHOUT TIME ZONE,
    subscription_id BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'RECORDED',
    reversal_of_record_id BIGINT,
    metadata_json TEXT,
    CONSTRAINT uq_usage_record_idempotency UNIQUE (billing_account_id, metric_key, idempotency_key)
);^^^

CREATE INDEX IF NOT EXISTS idx_usage_rec_acc_metric_time ON billing_usage_records (billing_account_id, metric_key, event_timestamp DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_usage_rec_acc_time ON billing_usage_records (billing_account_id, event_timestamp DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_usage_rec_metric ON billing_usage_records (metric_key, event_timestamp DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_usage_rec_idempotency ON billing_usage_records (idempotency_key)^^^;
CREATE INDEX IF NOT EXISTS idx_usage_rec_resource ON billing_usage_records (resource_id)^^^;

CREATE TABLE IF NOT EXISTS billing_usage_adjustments (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    original_record_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    adjustment_quantity NUMERIC(18, 4) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    adjusted_by_email VARCHAR(150) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(30) NOT NULL DEFAULT 'APPLIED'
);^^^

CREATE INDEX IF NOT EXISTS idx_usage_adj_account ON billing_usage_adjustments (billing_account_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_usage_adj_record ON billing_usage_adjustments (original_record_id)^^^;

-- Seed Standard Metric Definitions
INSERT INTO billing_usage_metrics (metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status)
SELECT 'job_postings', 'Active Job Postings', 'Authoritative count of active job listings hosted on the platform', 'postings', 'GAUGE', 'MAX', TRUE, TRUE, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_usage_metrics WHERE metric_key = 'job_postings')^^^;

INSERT INTO billing_usage_metrics (metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status)
SELECT 'resume_parses', 'Resume Parses Completed', 'Completed automated extraction and parsing of candidate resumes', 'parses', 'EVENT_COUNT', 'SUM', TRUE, TRUE, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_usage_metrics WHERE metric_key = 'resume_parses')^^^;

INSERT INTO billing_usage_metrics (metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status)
SELECT 'resume_exports', 'Resume Downloads & Exports', 'Direct downloads and bulk exports of formatted candidate resumes', 'exports', 'EVENT_COUNT', 'SUM', TRUE, TRUE, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_usage_metrics WHERE metric_key = 'resume_exports')^^^;

INSERT INTO billing_usage_metrics (metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status)
SELECT 'ai_requests', 'AI Match & Screening Operations', 'AI-assisted applicant match scoring and automated candidate evaluations', 'requests', 'EVENT_COUNT', 'SUM', TRUE, TRUE, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_usage_metrics WHERE metric_key = 'ai_requests')^^^;

INSERT INTO billing_usage_metrics (metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status)
SELECT 'automation_runs', 'Workflow Automation Executions', 'Executed recruitment pipeline and candidate messaging workflow automation actions', 'runs', 'EVENT_COUNT', 'SUM', TRUE, TRUE, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_usage_metrics WHERE metric_key = 'automation_runs')^^^;

INSERT INTO billing_usage_metrics (metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status)
SELECT 'api_requests', 'External API Invocations', 'Authenticated REST API and Webhook calls processed through the platform', 'requests', 'EVENT_COUNT', 'SUM', TRUE, TRUE, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_usage_metrics WHERE metric_key = 'api_requests')^^^;

INSERT INTO billing_usage_metrics (metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status)
SELECT 'recruiter_seats', 'Active Recruiter Seats', 'Current number of active member seats allocated to the recruitment organization', 'seats', 'GAUGE', 'MAX', TRUE, TRUE, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_usage_metrics WHERE metric_key = 'recruiter_seats')^^^;

INSERT INTO billing_usage_metrics (metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status)
SELECT 'candidate_searches', 'Candidate Database Queries', 'Authoritative candidate searches executed against talent database', 'searches', 'EVENT_COUNT', 'SUM', TRUE, TRUE, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_usage_metrics WHERE metric_key = 'candidate_searches')^^^;

-- ============================================================
-- SECTION 69: MODULE 29 — QUOTA ENFORCEMENT & USAGE LIMIT EVALUATION ENGINE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_quota_policies (
    id BIGSERIAL PRIMARY KEY,
    metric_key VARCHAR(100) NOT NULL,
    feature_key VARCHAR(100),
    plan_id BIGINT,
    plan_code VARCHAR(100),
    billing_account_id BIGINT,
    limit_type VARCHAR(50) NOT NULL DEFAULT 'COUNT',
    limit_quantity NUMERIC(18, 4) NOT NULL DEFAULT -1.0000,
    measurement_unit VARCHAR(50) NOT NULL,
    billing_period VARCHAR(50) NOT NULL DEFAULT 'MONTHLY',
    enforcement_mode VARCHAR(50) NOT NULL DEFAULT 'HARD_BLOCK',
    warning_threshold_percent NUMERIC(5, 2) NOT NULL DEFAULT 80.00,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    effective_start TIMESTAMP WITHOUT TIME ZONE,
    effective_end TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_quota_policy_metric ON billing_quota_policies (metric_key, status)^^^;
CREATE INDEX IF NOT EXISTS idx_quota_policy_plan ON billing_quota_policies (plan_id, status)^^^;
CREATE INDEX IF NOT EXISTS idx_quota_policy_account ON billing_quota_policies (billing_account_id, metric_key, status)^^^;

CREATE TABLE IF NOT EXISTS billing_quota_reservations (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    company_id BIGINT,
    user_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    reservation_key VARCHAR(200) NOT NULL,
    reserved_quantity NUMERIC(18, 4) NOT NULL DEFAULT 1.0000,
    status VARCHAR(30) NOT NULL DEFAULT 'RESERVED',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    committed_at TIMESTAMP WITHOUT TIME ZONE,
    released_at TIMESTAMP WITHOUT TIME ZONE,
    release_reason VARCHAR(500),
    metadata_json TEXT,
    CONSTRAINT uq_quota_reservation_key UNIQUE (billing_account_id, metric_key, reservation_key)
);^^^

CREATE INDEX IF NOT EXISTS idx_quota_res_acc_metric_status ON billing_quota_reservations (billing_account_id, metric_key, status, expires_at)^^^;
CREATE INDEX IF NOT EXISTS idx_quota_res_expires ON billing_quota_reservations (expires_at, status)^^^;
CREATE INDEX IF NOT EXISTS idx_quota_res_key ON billing_quota_reservations (reservation_key)^^^;

-- Seed Default Baseline Quota Policies
INSERT INTO billing_quota_policies (metric_key, feature_key, limit_type, limit_quantity, measurement_unit, billing_period, enforcement_mode, warning_threshold_percent, status)
SELECT 'job_postings', 'FEATURE_JOB_POSTING', 'ACTIVE_RESOURCE', 10.0000, 'postings', 'MONTHLY', 'HARD_BLOCK', 80.00, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_quota_policies WHERE metric_key = 'job_postings' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_quota_policies (metric_key, feature_key, limit_type, limit_quantity, measurement_unit, billing_period, enforcement_mode, warning_threshold_percent, status)
SELECT 'resume_parses', 'FEATURE_RESUME_PARSING', 'COUNT', 50.0000, 'parses', 'MONTHLY', 'RESERVATION', 80.00, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_quota_policies WHERE metric_key = 'resume_parses' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_quota_policies (metric_key, feature_key, limit_type, limit_quantity, measurement_unit, billing_period, enforcement_mode, warning_threshold_percent, status)
SELECT 'resume_exports', 'FEATURE_RESUME_EXPORT', 'COUNT', 100.0000, 'exports', 'MONTHLY', 'HARD_BLOCK', 85.00, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_quota_policies WHERE metric_key = 'resume_exports' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_quota_policies (metric_key, feature_key, limit_type, limit_quantity, measurement_unit, billing_period, enforcement_mode, warning_threshold_percent, status)
SELECT 'ai_requests', 'FEATURE_AI_SCREENING', 'COUNT', 25.0000, 'requests', 'MONTHLY', 'RESERVATION', 80.00, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_quota_policies WHERE metric_key = 'ai_requests' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_quota_policies (metric_key, feature_key, limit_type, limit_quantity, measurement_unit, billing_period, enforcement_mode, warning_threshold_percent, status)
SELECT 'automation_runs', 'FEATURE_WORKFLOW_AUTOMATION', 'COUNT', 200.0000, 'runs', 'MONTHLY', 'HARD_BLOCK', 90.00, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_quota_policies WHERE metric_key = 'automation_runs' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_quota_policies (metric_key, feature_key, limit_type, limit_quantity, measurement_unit, billing_period, enforcement_mode, warning_threshold_percent, status)
SELECT 'api_requests', 'FEATURE_EXTERNAL_API', 'COUNT', 1000.0000, 'requests', 'MONTHLY', 'HARD_BLOCK', 80.00, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_quota_policies WHERE metric_key = 'api_requests' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_quota_policies (metric_key, feature_key, limit_type, limit_quantity, measurement_unit, billing_period, enforcement_mode, warning_threshold_percent, status)
SELECT 'recruiter_seats', 'FEATURE_TEAM_SEATS', 'SEAT', 5.0000, 'seats', 'MONTHLY', 'HARD_BLOCK', 100.00, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_quota_policies WHERE metric_key = 'recruiter_seats' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_quota_policies (metric_key, feature_key, limit_type, limit_quantity, measurement_unit, billing_period, enforcement_mode, warning_threshold_percent, status)
SELECT 'candidate_searches', 'FEATURE_CANDIDATE_SEARCH', 'COUNT', 500.0000, 'searches', 'MONTHLY', 'SOFT_WARNING', 80.00, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_quota_policies WHERE metric_key = 'candidate_searches' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

-- ============================================================
-- 70. MODULE 30: USAGE AGGREGATION, RESET & OVERAGE POLICY ENGINE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_usage_period_summaries (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    subscription_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'OPEN',
    raw_usage_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    adjustments_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    net_usage_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    included_allowance NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    rollover_applied NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    total_effective_allowance NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    unused_allowance NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    overage_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    is_overage_billed BOOLEAN NOT NULL DEFAULT FALSE,
    recalculation_count INTEGER NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(200),
    closed_at TIMESTAMP WITHOUT TIME ZONE,
    closed_by VARCHAR(100),
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_period_summary_acc_metric_period UNIQUE (billing_account_id, metric_key, period_start, period_end)
);^^^

CREATE INDEX IF NOT EXISTS idx_period_summary_acc_status ON billing_usage_period_summaries (billing_account_id, status)^^^;
CREATE INDEX IF NOT EXISTS idx_period_summary_period ON billing_usage_period_summaries (period_start, period_end)^^^;
CREATE INDEX IF NOT EXISTS idx_period_summary_metric ON billing_usage_period_summaries (metric_key)^^^;

CREATE TABLE IF NOT EXISTS billing_usage_rollovers (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    metric_key VARCHAR(100) NOT NULL,
    source_period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    source_period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    target_period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    target_period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    rollover_quantity_granted NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    rollover_quantity_consumed NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    rollover_quantity_expired NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_usage_rollover_source UNIQUE (billing_account_id, metric_key, source_period_start, source_period_end)
);^^^

CREATE INDEX IF NOT EXISTS idx_usage_rollover_lookup ON billing_usage_rollovers (billing_account_id, metric_key, status, expires_at)^^^;

CREATE TABLE IF NOT EXISTS billing_overage_policies (
    id BIGSERIAL PRIMARY KEY,
    metric_key VARCHAR(100) NOT NULL,
    plan_id BIGINT,
    plan_code VARCHAR(100),
    billing_account_id BIGINT,
    is_overage_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    unit_price NUMERIC(12, 4) NOT NULL DEFAULT 0.0000,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    pricing_unit VARCHAR(50) NOT NULL DEFAULT 'unit',
    rounding_mode VARCHAR(30) NOT NULL DEFAULT 'HALF_UP',
    min_billable_quantity NUMERIC(18, 4) NOT NULL DEFAULT 1.0000,
    max_charge_cap NUMERIC(12, 2),
    requires_admin_approval BOOLEAN NOT NULL DEFAULT FALSE,
    requires_customer_authorization BOOLEAN NOT NULL DEFAULT FALSE,
    rollover_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    max_rollover_quantity NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    rollover_expiry_periods INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_overage_policy_metric ON billing_overage_policies (metric_key, status)^^^;
CREATE INDEX IF NOT EXISTS idx_overage_policy_plan ON billing_overage_policies (plan_id, metric_key)^^^;
CREATE INDEX IF NOT EXISTS idx_overage_policy_acc ON billing_overage_policies (billing_account_id, metric_key)^^^;

CREATE TABLE IF NOT EXISTS billing_usage_overages (
    id BIGSERIAL PRIMARY KEY,
    period_summary_id BIGINT REFERENCES billing_usage_period_summaries(id),
    billing_account_id BIGINT NOT NULL,
    subscription_id BIGINT,
    metric_key VARCHAR(100) NOT NULL,
    overage_quantity NUMERIC(18, 4) NOT NULL,
    billable_quantity NUMERIC(18, 4) NOT NULL,
    unit_price NUMERIC(12, 4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    total_charge NUMERIC(12, 2) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'CALCULATED',
    approved_by VARCHAR(100),
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    invoice_id BIGINT,
    invoice_line_id BIGINT,
    notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_usage_overage_summary UNIQUE (period_summary_id)
);^^^

CREATE INDEX IF NOT EXISTS idx_usage_overage_acc_status ON billing_usage_overages (billing_account_id, status)^^^;

CREATE TABLE IF NOT EXISTS billing_usage_reconciliation_logs (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL,
    metric_key VARCHAR(100) NOT NULL,
    period_summary_id BIGINT,
    discrepancy_type VARCHAR(50) NOT NULL,
    expected_quantity NUMERIC(18, 4),
    actual_quantity NUMERIC(18, 4),
    status VARCHAR(30) NOT NULL DEFAULT 'DETECTED',
    action_taken VARCHAR(500),
    resolved_by VARCHAR(100),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_usage_reconciliation_acc ON billing_usage_reconciliation_logs (billing_account_id, status)^^^;

-- Seed Baseline Overage & Rollover Policies
INSERT INTO billing_overage_policies (metric_key, is_overage_enabled, unit_price, currency, pricing_unit, rounding_mode, min_billable_quantity, max_charge_cap, requires_admin_approval, rollover_enabled, max_rollover_quantity, rollover_expiry_periods, status)
SELECT 'resume_parses', TRUE, 2.5000, 'INR', 'parse', 'HALF_UP', 1.0000, 5000.00, FALSE, TRUE, 25.0000, 2, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_overage_policies WHERE metric_key = 'resume_parses' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_overage_policies (metric_key, is_overage_enabled, unit_price, currency, pricing_unit, rounding_mode, min_billable_quantity, max_charge_cap, requires_admin_approval, rollover_enabled, max_rollover_quantity, rollover_expiry_periods, status)
SELECT 'ai_requests', TRUE, 5.0000, 'INR', 'request', 'HALF_UP', 1.0000, 10000.00, TRUE, FALSE, 0.0000, 0, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_overage_policies WHERE metric_key = 'ai_requests' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_overage_policies (metric_key, is_overage_enabled, unit_price, currency, pricing_unit, rounding_mode, min_billable_quantity, max_charge_cap, requires_admin_approval, rollover_enabled, max_rollover_quantity, rollover_expiry_periods, status)
SELECT 'job_postings', FALSE, 0.0000, 'INR', 'posting', 'HALF_UP', 1.0000, NULL, TRUE, FALSE, 0.0000, 0, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_overage_policies WHERE metric_key = 'job_postings' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

INSERT INTO billing_overage_policies (metric_key, is_overage_enabled, unit_price, currency, pricing_unit, rounding_mode, min_billable_quantity, max_charge_cap, requires_admin_approval, rollover_enabled, max_rollover_quantity, rollover_expiry_periods, status)
SELECT 'api_requests', TRUE, 0.0500, 'INR', 'request', 'HALF_UP', 10.0000, 2000.00, FALSE, TRUE, 500.0000, 1, 'ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM billing_overage_policies WHERE metric_key = 'api_requests' AND plan_id IS NULL AND billing_account_id IS NULL)^^^;

-- ============================================================
-- MODULE 31: ORGANIZATION BILLING & TENANT ISOLATION ENGINE
-- ============================================================

CREATE TABLE IF NOT EXISTS billing_organization_profiles (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE REFERENCES companies(id) ON DELETE CASCADE,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    legal_company_name VARCHAR(200) NOT NULL,
    tax_id VARCHAR(50),
    tax_id_type VARCHAR(50) DEFAULT 'GSTIN',
    billing_contact_name VARCHAR(150) NOT NULL,
    billing_contact_email VARCHAR(150) NOT NULL,
    billing_contact_phone VARCHAR(30),
    billing_address_line1 VARCHAR(255) NOT NULL,
    billing_address_line2 VARCHAR(255),
    city VARCHAR(100) NOT NULL,
    state_or_province VARCHAR(100),
    postal_code VARCHAR(20) NOT NULL,
    country_code VARCHAR(10) NOT NULL DEFAULT 'IN',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    notes VARCHAR(1000),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_org_profile_company ON billing_organization_profiles (company_id)^^^;
CREATE INDEX IF NOT EXISTS idx_org_profile_account ON billing_organization_profiles (billing_account_id)^^^;
CREATE INDEX IF NOT EXISTS idx_org_profile_status ON billing_organization_profiles (status)^^^;

CREATE TABLE IF NOT EXISTS billing_ownership_transfers (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    transfer_token VARCHAR(64) NOT NULL UNIQUE,
    current_owner_user_id BIGINT NOT NULL REFERENCES users(id),
    target_owner_user_id BIGINT NOT NULL REFERENCES users(id),
    target_owner_email VARCHAR(150) NOT NULL,
    reason VARCHAR(500),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_ownership_transfer_company ON billing_ownership_transfers (company_id)^^^;
CREATE INDEX IF NOT EXISTS idx_ownership_transfer_token ON billing_ownership_transfers (transfer_token)^^^;
CREATE INDEX IF NOT EXISTS idx_ownership_transfer_status ON billing_ownership_transfers (status)^^^;
CREATE INDEX IF NOT EXISTS idx_ownership_transfer_target_user ON billing_ownership_transfers (target_owner_user_id)^^^;

CREATE TABLE IF NOT EXISTS billing_tenant_diagnostics_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    billing_account_id BIGINT,
    issue_category VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL DEFAULT 'WARNING',
    description VARCHAR(1000) NOT NULL,
    remediation_suggestion VARCHAR(1000),
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by VARCHAR(100)
);^^^

CREATE INDEX IF NOT EXISTS idx_tenant_diag_company ON billing_tenant_diagnostics_logs (company_id)^^^;
CREATE INDEX IF NOT EXISTS idx_tenant_diag_account ON billing_tenant_diagnostics_logs (billing_account_id)^^^;
CREATE INDEX IF NOT EXISTS idx_tenant_diag_status ON billing_tenant_diagnostics_logs (status)^^^;
CREATE INDEX IF NOT EXISTS idx_tenant_diag_severity ON billing_tenant_diagnostics_logs (severity)^^^;

-- ============================================================
-- MODULE 32: COMPANY SEATS, MEMBERS & SUBSCRIPTION ALLOCATION ENGINE
-- ============================================================

CREATE TABLE IF NOT EXISTS company_seat_policies (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL UNIQUE REFERENCES companies(id) ON DELETE CASCADE,
    reserve_invitation_seats BOOLEAN NOT NULL DEFAULT TRUE,
    custom_seat_limit INTEGER,
    allow_over_allocation BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_seat_policy_company ON company_seat_policies (company_id)^^^;

CREATE TABLE IF NOT EXISTS company_seat_allocations (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    billing_account_id BIGINT REFERENCES billing_accounts(id) ON DELETE SET NULL,
    subscription_id BIGINT REFERENCES billing_subscriptions(id) ON DELETE SET NULL,
    company_member_id BIGINT NOT NULL REFERENCES company_members(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    seat_type VARCHAR(50) NOT NULL DEFAULT 'RECRUITER_SEAT',
    status VARCHAR(30) NOT NULL DEFAULT 'ALLOCATED',
    allocated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    allocated_by_user_id BIGINT REFERENCES users(id),
    allocated_by_email VARCHAR(150),
    released_at TIMESTAMP WITHOUT TIME ZONE,
    released_by_user_id BIGINT REFERENCES users(id),
    release_reason VARCHAR(500),
    notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_seat_alloc_company_status ON company_seat_allocations (company_id, status)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_alloc_member ON company_seat_allocations (company_member_id)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_alloc_user ON company_seat_allocations (user_id)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_alloc_billing_acc ON company_seat_allocations (billing_account_id)^^^;

CREATE TABLE IF NOT EXISTS company_seat_allocation_history (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    allocation_id BIGINT REFERENCES company_seat_allocations(id) ON DELETE SET NULL,
    company_member_id BIGINT REFERENCES company_members(id) ON DELETE SET NULL,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    actor_id BIGINT REFERENCES users(id),
    actor_email VARCHAR(150),
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    reason VARCHAR(500),
    details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_seat_hist_company ON company_seat_allocation_history (company_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_hist_user ON company_seat_allocation_history (user_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_seat_hist_alloc ON company_seat_allocation_history (allocation_id)^^^;

-- ============================================================
-- MODULE 33: ROLE-BASED BILLING PERMISSIONS & DELEGATED ADMINISTRATION
-- ============================================================

CREATE TABLE IF NOT EXISTS billing_permission_assignments (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    company_member_id BIGINT NOT NULL REFERENCES company_members(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    permission VARCHAR(60) NOT NULL,
    granted_by_user_id BIGINT REFERENCES users(id),
    granted_by_email VARCHAR(150),
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    reason VARCHAR(500),
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_by_user_id BIGINT REFERENCES users(id),
    revocation_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_billing_perm_assign_company_user ON billing_permission_assignments (company_id, user_id, status)^^^;
CREATE INDEX IF NOT EXISTS idx_billing_perm_assign_company_perm ON billing_permission_assignments (company_id, permission, status)^^^;
CREATE INDEX IF NOT EXISTS idx_billing_perm_assign_member ON billing_permission_assignments (company_member_id)^^^;
CREATE INDEX IF NOT EXISTS idx_billing_perm_assign_expires ON billing_permission_assignments (expires_at)^^^;

CREATE TABLE IF NOT EXISTS billing_permission_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    company_member_id BIGINT REFERENCES company_members(id) ON DELETE SET NULL,
    action VARCHAR(50) NOT NULL,
    permission VARCHAR(60),
    actor_id BIGINT REFERENCES users(id),
    actor_email VARCHAR(150),
    actor_ip VARCHAR(50),
    details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_billing_perm_audit_company ON billing_permission_audit_logs (company_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_billing_perm_audit_user ON billing_permission_audit_logs (user_id, created_at DESC)^^^;

-- ============================================================
-- MODULE 34: ENTERPRISE CONTRACTS, CUSTOM PLANS & CONTRACT PRICING ENGINE
-- ============================================================

CREATE TABLE IF NOT EXISTS enterprise_contracts (
    id BIGSERIAL PRIMARY KEY,
    contract_number VARCHAR(100) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    billing_account_id BIGINT REFERENCES billing_accounts(id) ON DELETE SET NULL,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    contract_type VARCHAR(30) NOT NULL DEFAULT 'NEW',
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    start_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    end_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    renewal_date TIMESTAMP WITHOUT TIME ZONE,
    renewal_policy VARCHAR(30) NOT NULL DEFAULT 'MANUAL_RENEW',
    payment_terms VARCHAR(30) NOT NULL DEFAULT 'NET_30',
    billing_interval VARCHAR(30) NOT NULL DEFAULT 'ANNUAL',
    plan_id BIGINT NOT NULL REFERENCES billing_subscription_plans(id) ON DELETE RESTRICT,
    plan_version_id BIGINT,
    custom_plan_name VARCHAR(150),
    committed_seats INTEGER NOT NULL DEFAULT 1,
    additional_seat_price NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    negotiated_price NUMERIC(12, 2) NOT NULL,
    discount_type VARCHAR(30) NOT NULL DEFAULT 'NONE',
    discount_value NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    minimum_financial_commitment NUMERIC(12, 2),
    overage_terms_json TEXT,
    tax_config_json TEXT,
    contract_owner_email VARCHAR(150),
    sales_rep_email VARCHAR(150),
    finance_reviewer_email VARCHAR(150),
    internal_notes TEXT,
    current_version_number INTEGER NOT NULL DEFAULT 1,
    active_version_id BIGINT,
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    approved_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    approved_by_email VARCHAR(150),
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    suspended_at TIMESTAMP WITHOUT TIME ZONE,
    terminated_at TIMESTAMP WITHOUT TIME ZONE,
    termination_reason VARCHAR(1000),
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_by_email VARCHAR(150),
    updated_by_email VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_contract_num ON enterprise_contracts (contract_number)^^^;
CREATE INDEX IF NOT EXISTS idx_contract_company ON enterprise_contracts (company_id)^^^;
CREATE INDEX IF NOT EXISTS idx_contract_billing_account ON enterprise_contracts (billing_account_id)^^^;
CREATE INDEX IF NOT EXISTS idx_contract_status ON enterprise_contracts (status)^^^;
CREATE INDEX IF NOT EXISTS idx_contract_dates ON enterprise_contracts (start_date, end_date)^^^;

CREATE TABLE IF NOT EXISTS enterprise_contract_versions (
    id BIGSERIAL PRIMARY KEY,
    contract_id BIGINT NOT NULL REFERENCES enterprise_contracts(id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    plan_id BIGINT NOT NULL REFERENCES billing_subscription_plans(id) ON DELETE RESTRICT,
    plan_version_id BIGINT,
    custom_plan_name VARCHAR(150),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    billing_interval VARCHAR(30) NOT NULL DEFAULT 'ANNUAL',
    negotiated_price NUMERIC(12, 2) NOT NULL,
    committed_seats INTEGER NOT NULL DEFAULT 1,
    additional_seat_price NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    discount_type VARCHAR(30) NOT NULL DEFAULT 'NONE',
    discount_value NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    effective_start_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_end_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    change_reason VARCHAR(500),
    previous_version_id BIGINT,
    approved_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    approved_by_email VARCHAR(150),
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_by_email VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_contract_version UNIQUE (contract_id, version_number)
);^^^

CREATE INDEX IF NOT EXISTS idx_contract_version_contract_id ON enterprise_contract_versions (contract_id)^^^;
CREATE INDEX IF NOT EXISTS idx_contract_version_status ON enterprise_contract_versions (status)^^^;
CREATE INDEX IF NOT EXISTS idx_contract_version_dates ON enterprise_contract_versions (effective_start_date, effective_end_date)^^^;

CREATE TABLE IF NOT EXISTS enterprise_contract_approval_records (
    id BIGSERIAL PRIMARY KEY,
    contract_id BIGINT NOT NULL REFERENCES enterprise_contracts(id) ON DELETE CASCADE,
    version_id BIGINT,
    action VARCHAR(50) NOT NULL,
    actor_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_email VARCHAR(150),
    decision VARCHAR(50) NOT NULL,
    comments VARCHAR(2000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_contract_approval_contract ON enterprise_contract_approval_records (contract_id)^^^;
CREATE INDEX IF NOT EXISTS idx_contract_approval_actor ON enterprise_contract_approval_records (actor_id)^^^;

CREATE TABLE IF NOT EXISTS enterprise_contract_history (
    id BIGSERIAL PRIMARY KEY,
    contract_id BIGINT NOT NULL REFERENCES enterprise_contracts(id) ON DELETE CASCADE,
    version_id BIGINT,
    action VARCHAR(50) NOT NULL,
    actor_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_email VARCHAR(150),
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    reason VARCHAR(500),
    details VARCHAR(2000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_contract_hist_contract ON enterprise_contract_history (contract_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_contract_hist_action ON enterprise_contract_history (action)^^^;

CREATE TABLE IF NOT EXISTS enterprise_contract_documents (
    id BIGSERIAL PRIMARY KEY,
    contract_id BIGINT NOT NULL REFERENCES enterprise_contracts(id) ON DELETE CASCADE,
    document_name VARCHAR(200) NOT NULL,
    document_type VARCHAR(50) NOT NULL DEFAULT 'AGREEMENT',
    file_url VARCHAR(1000) NOT NULL,
    file_size_bytes BIGINT,
    uploaded_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    uploaded_by_email VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_contract_doc_contract ON enterprise_contract_documents (contract_id)^^^;

-- =========================================================================
-- SECTION 75: MODULE 35 - SUBSCRIPTION OVERRIDES, EXCEPTIONS & APPROVAL ENGINE
-- =========================================================================

CREATE TABLE IF NOT EXISTS subscription_exceptions (
    id BIGSERIAL PRIMARY KEY,
    exception_number VARCHAR(100) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    billing_account_id BIGINT REFERENCES billing_accounts(id) ON DELETE SET NULL,
    subscription_id BIGINT REFERENCES billing_subscriptions(id) ON DELETE SET NULL,
    contract_id BIGINT REFERENCES enterprise_contracts(id) ON DELETE SET NULL,
    category VARCHAR(30) NOT NULL,
    exception_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    risk_level VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    title VARCHAR(200) NOT NULL,
    justification VARCHAR(2000) NOT NULL,
    internal_notes TEXT,
    target_feature_code VARCHAR(100),
    target_metric_key VARCHAR(100),
    original_seat_limit INTEGER,
    requested_seat_limit INTEGER,
    original_quota_limit NUMERIC(18, 4),
    requested_quota_limit NUMERIC(18, 4),
    original_date_value TIMESTAMP WITHOUT TIME ZONE,
    requested_date_value TIMESTAMP WITHOUT TIME ZONE,
    custom_value_json TEXT,
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    requester_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    requester_email VARCHAR(150),
    assigned_reviewer_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    assigned_reviewer_email VARCHAR(150),
    approved_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    approved_by_email VARCHAR(150),
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    expired_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    revoked_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    revoked_by_email VARCHAR(150),
    revocation_reason VARCHAR(1000),
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);^^^

CREATE INDEX IF NOT EXISTS idx_sub_exception_num ON subscription_exceptions (exception_number)^^^;
CREATE INDEX IF NOT EXISTS idx_sub_exception_company ON subscription_exceptions (company_id)^^^;
CREATE INDEX IF NOT EXISTS idx_sub_exception_sub ON subscription_exceptions (subscription_id)^^^;
CREATE INDEX IF NOT EXISTS idx_sub_exception_status ON subscription_exceptions (status)^^^;
CREATE INDEX IF NOT EXISTS idx_sub_exception_type ON subscription_exceptions (exception_type)^^^;
CREATE INDEX IF NOT EXISTS idx_sub_exception_dates ON subscription_exceptions (effective_from, effective_to)^^^;

CREATE TABLE IF NOT EXISTS subscription_exception_approvals (
    id BIGSERIAL PRIMARY KEY,
    exception_id BIGINT NOT NULL REFERENCES subscription_exceptions(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    actor_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_email VARCHAR(150),
    decision VARCHAR(50) NOT NULL,
    comments VARCHAR(2000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_sub_exception_appr_exc ON subscription_exception_approvals (exception_id)^^^;
CREATE INDEX IF NOT EXISTS idx_sub_exception_appr_actor ON subscription_exception_approvals (actor_id)^^^;

CREATE TABLE IF NOT EXISTS subscription_exception_history (
    id BIGSERIAL PRIMARY KEY,
    exception_id BIGINT NOT NULL REFERENCES subscription_exceptions(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    actor_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_email VARCHAR(150),
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    reason VARCHAR(500),
    details VARCHAR(2000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_sub_exception_hist_exc ON subscription_exception_history (exception_id, created_at DESC)^^^;
CREATE INDEX IF NOT EXISTS idx_sub_exception_hist_action ON subscription_exception_history (action)^^^;

CREATE TABLE IF NOT EXISTS subscription_exception_applications (
    id BIGSERIAL PRIMARY KEY,
    exception_id BIGINT NOT NULL REFERENCES subscription_exceptions(id) ON DELETE CASCADE,
    target_system VARCHAR(50) NOT NULL,
    application_status VARCHAR(30) NOT NULL,
    applied_at TIMESTAMP WITHOUT TIME ZONE,
    reverted_at TIMESTAMP WITHOUT TIME ZONE,
    details VARCHAR(2000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);^^^

CREATE INDEX IF NOT EXISTS idx_sub_exception_app_exc ON subscription_exception_applications (exception_id)^^^;
CREATE INDEX IF NOT EXISTS idx_sub_exception_app_target ON subscription_exception_applications (target_system)^^^;

-- ============================================================
-- 76. SUBSCRIPTION DATABASE INTEGRITY & CONCURRENCY ENGINE (MODULE 36)
-- ============================================================

-- 76.1 Ensure Version Column Exists for Optimistic Locking
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0^^^

-- 76.2 Integrity Check Constraints on Monetary and Financial Fields
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_sub_price') THEN
        ALTER TABLE billing_subscriptions ADD CONSTRAINT chk_sub_price CHECK (current_price >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_tx_amount') THEN
        ALTER TABLE billing_payment_transactions ADD CONSTRAINT chk_tx_amount CHECK (amount >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_invoice_total') THEN
        ALTER TABLE billing_invoices ADD CONSTRAINT chk_invoice_total CHECK (total_amount >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_invoice_subtotal') THEN
        ALTER TABLE billing_invoices ADD CONSTRAINT chk_invoice_subtotal CHECK (subtotal >= 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_refund_amount') THEN
        ALTER TABLE billing_refunds ADD CONSTRAINT chk_refund_amount CHECK (amount > 0);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_sub_dates') THEN
        ALTER TABLE billing_subscriptions ADD CONSTRAINT chk_sub_dates CHECK (current_period_end IS NULL OR current_period_start IS NULL OR current_period_end >= current_period_start);
    END IF;
END $$^^^

-- 76.3 Concurrency & Lock Contention Indexes
CREATE INDEX IF NOT EXISTS idx_sub_period_renew ON billing_subscriptions (status, current_period_end)^^^
CREATE INDEX IF NOT EXISTS idx_tx_provider_status ON billing_payment_transactions (provider, status, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_refund_tx_status ON billing_refunds (transaction_id, status)^^^

-- ============================================================
-- 77. DISTRIBUTED IDEMPOTENCY & OPERATION COORDINATION ENGINE (MODULE 37)
-- ============================================================

-- 77.1 Distributed Operation Coordination Columns on billing_idempotency_records
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS owner_worker_id VARCHAR(128)^^^
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS fencing_token BIGINT NOT NULL DEFAULT 1^^^
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS last_heartbeat_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS provider_operation_ref VARCHAR(150)^^^
ALTER TABLE billing_idempotency_records ADD COLUMN IF NOT EXISTS reconciliation_notes TEXT^^^

-- 77.2 Distributed Coordination & Recovery Indexes
CREATE INDEX IF NOT EXISTS idx_idem_recovery_scan ON billing_idempotency_records (status, expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_idem_provider_ref ON billing_idempotency_records (provider_operation_ref)^^^
CREATE INDEX IF NOT EXISTS idx_idem_owner_fencing ON billing_idempotency_records (owner_worker_id, fencing_token)^^^
CREATE INDEX IF NOT EXISTS idx_idem_op_type_status ON billing_idempotency_records (operation_type, status)^^^

-- ============================================================
-- 78. TRANSACTIONAL OUTBOX & RELIABLE DOMAIN EVENT PUBLISHING ENGINE (MODULE 38)
-- ============================================================

-- 78.1 Outbox Event Envelope Columns on outbox_events
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS causation_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS event_version INT NOT NULL DEFAULT 1^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS aggregate_version BIGINT^^^

-- 78.2 Outbox Consumer Deduplication Registry (Inbox Table)
CREATE TABLE IF NOT EXISTS outbox_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_consumer_inbox_event_consumer UNIQUE (event_id, consumer_name)
)^^^
ALTER TABLE outbox_consumer_inbox ALTER COLUMN processed_at DROP NOT NULL^^^

-- 78.3 Outbox Performance, Tenant Scoping & Operational Indexes
CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_status ON outbox_events (tenant_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_agg_ver ON outbox_events (aggregate_type, aggregate_id, aggregate_version)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_claim_lease ON outbox_events (status, claim_until, available_at)^^^
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_event ON outbox_consumer_inbox (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_consumer_time ON outbox_consumer_inbox (consumer_name, processed_at)^^^
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_tenant ON outbox_consumer_inbox (tenant_id, processed_at)^^^

-- 78.4 Consumer Inbox Reliability Enhancements (Module 21)
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS event_type VARCHAR(100)^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS event_version INT DEFAULT 1^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS topic VARCHAR(200)^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS partition_id INT^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS kafka_offset BIGINT^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS message_key VARCHAR(255)^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS aggregate_id VARCHAR(255)^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS aggregate_version BIGINT^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS attempt_count INT DEFAULT 1^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS processing_started_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS lease_until TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE outbox_consumer_inbox ADD COLUMN IF NOT EXISTS last_error TEXT^^^

CREATE INDEX IF NOT EXISTS idx_consumer_inbox_status_lease ON outbox_consumer_inbox (status, lease_until)^^^
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_agg_seq ON outbox_consumer_inbox (consumer_name, aggregate_id, aggregate_version)^^^

-- ============================================================
-- 79. BACKGROUND JOB SCHEDULING & RETRY ORCHESTRATION ENGINE (MODULE 39)
-- ============================================================

-- 79.1 Durable Background Jobs Table
CREATE TABLE IF NOT EXISTS background_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(128) NOT NULL,
    job_type VARCHAR(100) NOT NULL,
    job_name VARCHAR(200),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    priority INT NOT NULL DEFAULT 5,
    aggregate_type VARCHAR(100),
    aggregate_id BIGINT,
    tenant_id VARCHAR(128),
    payload TEXT,
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    next_attempt_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    attempt_count INT NOT NULL DEFAULT 0,
    max_attempts INT NOT NULL DEFAULT 5,
    initial_delay_seconds INT NOT NULL DEFAULT 5,
    max_delay_seconds INT NOT NULL DEFAULT 3600,
    backoff_multiplier DOUBLE PRECISION NOT NULL DEFAULT 2.0,
    retry_jitter_seconds INT NOT NULL DEFAULT 3,
    claim_token VARCHAR(128),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    owner_worker_id VARCHAR(128),
    execution_version BIGINT NOT NULL DEFAULT 1,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    last_heartbeat_at TIMESTAMP WITHOUT TIME ZONE,
    error_category VARCHAR(100),
    failure_reason VARCHAR(1000),
    idempotency_key VARCHAR(150),
    correlation_id VARCHAR(128),
    cron_expression VARCHAR(100),
    recurring BOOLEAN NOT NULL DEFAULT FALSE,
    paused BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_background_jobs_job_id UNIQUE (job_id)
)^^^

-- 79.2 Background Job Execution History Table
CREATE TABLE IF NOT EXISTS background_job_executions (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(128) NOT NULL,
    attempt_number INT NOT NULL,
    worker_id VARCHAR(128),
    fencing_token BIGINT,
    status VARCHAR(30) NOT NULL,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    duration_ms BIGINT,
    error_category VARCHAR(100),
    error_details VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 79.3 Background Job Definitions (Recurring Schedule Metadata) Table
CREATE TABLE IF NOT EXISTS background_job_definitions (
    id BIGSERIAL PRIMARY KEY,
    job_type VARCHAR(100) NOT NULL,
    job_name VARCHAR(200) NOT NULL,
    description VARCHAR(500),
    cron_expression VARCHAR(100),
    fixed_delay_seconds BIGINT,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    max_attempts INT NOT NULL DEFAULT 5,
    timeout_seconds INT NOT NULL DEFAULT 300,
    last_run_at TIMESTAMP WITHOUT TIME ZONE,
    next_run_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_bg_job_definitions_type UNIQUE (job_type)
)^^^

-- 79.4 Performance, Lease Claiming, and Operational Indexes
CREATE INDEX IF NOT EXISTS idx_bg_jobs_status_next_attempt ON background_jobs (status, next_attempt_at)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_type_status ON background_jobs (job_type, status)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_tenant_status ON background_jobs (tenant_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_claim_lease ON background_jobs (status, claim_until)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_idempotency ON background_jobs (idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_bg_jobs_agg ON background_jobs (aggregate_type, aggregate_id)^^^
CREATE INDEX IF NOT EXISTS idx_bg_exec_job_attempt ON background_job_executions (job_id, attempt_number)^^^
CREATE INDEX IF NOT EXISTS idx_bg_exec_created ON background_job_executions (created_at DESC)^^^

-- =========================================================================
-- HIRRAPP BILLING — MODULE 40: REDIS CACHE, INVALIDATION & SUBSCRIPTION CONSISTENCY
-- =========================================================================

-- 80.1 Billing Cache Generation Tokens (Authoritative Multi-Instance Generation Tracking)
CREATE TABLE IF NOT EXISTS billing_cache_generations (
    id BIGSERIAL PRIMARY KEY,
    cache_category VARCHAR(64) NOT NULL UNIQUE,
    current_generation BIGINT NOT NULL DEFAULT 1,
    last_invalidated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    invalidated_by VARCHAR(128),
    invalidation_reason VARCHAR(255),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 80.2 Billing Cache Invalidation Events (Audit Trail & Outbox Cross-Instance Delivery)
CREATE TABLE IF NOT EXISTS billing_cache_invalidation_events (
    id BIGSERIAL PRIMARY KEY,
    invalidation_id VARCHAR(128) NOT NULL UNIQUE,
    cache_category VARCHAR(64) NOT NULL,
    cache_key_pattern VARCHAR(255) NOT NULL,
    generation_token BIGINT,
    reason VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    error_message VARCHAR(1000),
    triggered_by VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 80.3 Indexes for Cache Invalidation & Operational Diagnostics
CREATE INDEX IF NOT EXISTS idx_cache_gen_category ON billing_cache_generations (cache_category)^^^
CREATE INDEX IF NOT EXISTS idx_cache_inval_status_created ON billing_cache_invalidation_events (status, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_cache_inval_cat ON billing_cache_invalidation_events (cache_category)^^^
CREATE INDEX IF NOT EXISTS idx_cache_inval_id ON billing_cache_invalidation_events (invalidation_id)^^^

-- =========================================================================
-- HIRRAPP BILLING — MODULE 41: SUBSCRIPTION API AUTHORIZATION & OWNERSHIP ENFORCEMENT
-- =========================================================================

-- 81.1 Billing Security Authorization Audit Trail (Cross-Tenant / IDOR Incident Logging)
CREATE TABLE IF NOT EXISTS billing_security_authorization_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(128) NOT NULL UNIQUE,
    actor_user_id BIGINT,
    actor_email VARCHAR(150) NOT NULL,
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id VARCHAR(128),
    tenant_id VARCHAR(100),
    outcome VARCHAR(40) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    denial_reason VARCHAR(500),
    ip_address VARCHAR(45),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 81.2 Indexes for Security Audits & Diagnostics
CREATE INDEX IF NOT EXISTS idx_sec_auth_audit_actor ON billing_security_authorization_audits (actor_user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sec_auth_audit_outcome ON billing_security_authorization_audits (outcome, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sec_auth_audit_res ON billing_security_authorization_audits (resource_type, resource_id)^^^
CREATE INDEX IF NOT EXISTS idx_sec_auth_audit_tenant ON billing_security_authorization_audits (tenant_id, created_at DESC)^^^

-- =========================================================================
-- HIRRAPP BILLING — MODULE 42: PAYMENT FRAUD SIGNALS & RISK EVALUATION ENGINE
-- =========================================================================

-- 82.1 Configurable Risk Evaluation Policies
CREATE TABLE IF NOT EXISTS billing_risk_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(128) NOT NULL UNIQUE,
    policy_name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'PUBLISHED',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    applicable_operations VARCHAR(255) NOT NULL DEFAULT 'ALL',
    low_threshold INT NOT NULL DEFAULT 25,
    medium_threshold INT NOT NULL DEFAULT 50,
    high_threshold INT NOT NULL DEFAULT 75,
    rules_config_json TEXT,
    created_by VARCHAR(150),
    published_by VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.2 Individual Risk Assessments
CREATE TABLE IF NOT EXISTS billing_risk_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id VARCHAR(128) NOT NULL UNIQUE,
    assessment_type VARCHAR(50) NOT NULL,
    subject_type VARCHAR(50) NOT NULL,
    subject_id VARCHAR(128) NOT NULL,
    payment_order_id VARCHAR(128),
    payment_transaction_id BIGINT,
    billing_account_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    risk_score INT NOT NULL,
    risk_category VARCHAR(30) NOT NULL,
    recommended_decision VARCHAR(50) NOT NULL,
    applied_decision VARCHAR(50) NOT NULL,
    assessment_status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    policy_id VARCHAR(128),
    policy_version INT,
    processing_duration_ms BIGINT,
    correlation_id VARCHAR(128),
    client_ip VARCHAR(45),
    safe_summary VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.3 Fine-Grained Risk Signals Contributing to Assessments
CREATE TABLE IF NOT EXISTS billing_risk_signals (
    id BIGSERIAL PRIMARY KEY,
    signal_id VARCHAR(128) NOT NULL UNIQUE,
    assessment_id VARCHAR(128) NOT NULL REFERENCES billing_risk_assessments(assessment_id) ON DELETE CASCADE,
    signal_type VARCHAR(50) NOT NULL,
    signal_code VARCHAR(100) NOT NULL,
    severity VARCHAR(30) NOT NULL,
    score_contribution INT NOT NULL,
    safe_explanation VARCHAR(500) NOT NULL,
    evidence_reference VARCHAR(255),
    detection_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.4 Risk Review Cases for Human Investigation
CREATE TABLE IF NOT EXISTS billing_risk_cases (
    id BIGSERIAL PRIMARY KEY,
    case_id VARCHAR(128) NOT NULL UNIQUE,
    assessment_id VARCHAR(128) NOT NULL REFERENCES billing_risk_assessments(assessment_id),
    subject_type VARCHAR(50) NOT NULL,
    subject_id VARCHAR(128) NOT NULL,
    billing_account_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    severity VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    assigned_reviewer VARCHAR(150),
    review_reason VARCHAR(500),
    reviewer_notes TEXT,
    resolution VARCHAR(50),
    resolution_reason VARCHAR(500),
    resolved_by VARCHAR(150),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.5 Risk Case Decision History & Audit Trail
CREATE TABLE IF NOT EXISTS billing_risk_case_events (
    id BIGSERIAL PRIMARY KEY,
    case_id VARCHAR(128) NOT NULL REFERENCES billing_risk_cases(case_id) ON DELETE CASCADE,
    event_type VARCHAR(50) NOT NULL,
    actor_email VARCHAR(150) NOT NULL,
    actor_role VARCHAR(50),
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    notes VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.6 Indexes for Fast Risk Lookups, Time Windows, and Review Queues
CREATE INDEX IF NOT EXISTS idx_risk_policy_status ON billing_risk_policies (status, enabled)^^^
CREATE INDEX IF NOT EXISTS idx_risk_assess_subject ON billing_risk_assessments (subject_type, subject_id)^^^
CREATE INDEX IF NOT EXISTS idx_risk_assess_acc ON billing_risk_assessments (billing_account_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_risk_assess_category ON billing_risk_assessments (risk_category, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_risk_assess_status ON billing_risk_assessments (assessment_status)^^^
CREATE INDEX IF NOT EXISTS idx_risk_assess_created ON billing_risk_assessments (created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_risk_sig_assess ON billing_risk_signals (assessment_id)^^^
CREATE INDEX IF NOT EXISTS idx_risk_sig_code ON billing_risk_signals (signal_code)^^^
CREATE INDEX IF NOT EXISTS idx_risk_case_status ON billing_risk_cases (status, severity, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_risk_case_acc ON billing_risk_cases (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_risk_case_reviewer ON billing_risk_cases (assigned_reviewer, status)^^^
CREATE INDEX IF NOT EXISTS idx_risk_case_evt_case ON billing_risk_case_events (case_id, created_at DESC)^^^

-- =========================================================================
-- SECTION 83: BILLING AUDIT TRAIL & ADMINISTRATIVE ACCOUNTABILITY ENGINE (MODULE 43)
-- =========================================================================

-- 83.1 Ensure Enterprise Audit Log Columns on billing_audit_logs
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS actor_type VARCHAR(50) DEFAULT 'USER'^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS tenant_id BIGINT^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS billing_account_id BIGINT^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS organization_id BIGINT^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS event_category VARCHAR(50) DEFAULT 'BILLING'^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS causation_id VARCHAR(100)^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS idempotency_key VARCHAR(128)^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS diff_json TEXT^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS outcome VARCHAR(30) DEFAULT 'SUCCESS'^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS severity VARCHAR(30) DEFAULT 'INFO'^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(100)^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS metadata_json TEXT^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS integrity_hash VARCHAR(64)^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS previous_record_hash VARCHAR(64)^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS chain_partition_key VARCHAR(64) DEFAULT 'GLOBAL'^^^
ALTER TABLE billing_audit_logs ADD COLUMN IF NOT EXISTS chain_sequence BIGINT DEFAULT 1^^^

-- 83.2 Audit Integrity Verification Runs Table
CREATE TABLE IF NOT EXISTS billing_audit_integrity_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(128) NOT NULL UNIQUE,
    partition_key VARCHAR(64) NOT NULL,
    start_sequence BIGINT NOT NULL,
    end_sequence BIGINT NOT NULL,
    records_checked BIGINT NOT NULL,
    status VARCHAR(30) NOT NULL,
    mismatched_event_id VARCHAR(100),
    mismatch_details VARCHAR(500),
    verified_by VARCHAR(150) NOT NULL,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 83.3 Performance & Filtering Indexes
CREATE INDEX IF NOT EXISTS idx_billing_audit_account ON billing_audit_logs (billing_account_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_billing_audit_category ON billing_audit_logs (event_category, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_billing_audit_target ON billing_audit_logs (target_entity, target_entity_id)^^^
CREATE INDEX IF NOT EXISTS idx_billing_audit_correlation ON billing_audit_logs (correlation_id)^^^
CREATE INDEX IF NOT EXISTS idx_billing_audit_chain ON billing_audit_logs (chain_partition_key, chain_sequence)^^^
CREATE INDEX IF NOT EXISTS idx_billing_audit_actor ON billing_audit_logs (actor_email, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_audit_integrity_partition ON billing_audit_integrity_runs (partition_key, started_at DESC)^^^

-- =========================================================================
-- SECTION 84: SECRETS MANAGEMENT, DATA PROTECTION & SENSITIVE-FIELD REDACTION (MODULE 44)
-- =========================================================================

-- 84.1 Extend billing_settings with Encryption Envelope Metadata
ALTER TABLE billing_settings ADD COLUMN IF NOT EXISTS is_encrypted BOOLEAN DEFAULT FALSE^^^
ALTER TABLE billing_settings ADD COLUMN IF NOT EXISTS key_version VARCHAR(20) DEFAULT 'v1'^^^

-- 84.2 Secret Rotation History Table
CREATE TABLE IF NOT EXISTS secret_rotation_history (
    id BIGSERIAL PRIMARY KEY,
    secret_key VARCHAR(100) NOT NULL,
    category VARCHAR(50) NOT NULL,
    key_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    rotated_by VARCHAR(150) NOT NULL,
    rotation_status VARCHAR(30) NOT NULL,
    reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 84.3 Performance & Audit Indexes
CREATE INDEX IF NOT EXISTS idx_secret_rotation_key ON secret_rotation_history (secret_key, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_secret_rotation_status ON secret_rotation_history (rotation_status)^^^

-- =========================================================================
-- SECTION 85: REVENUE METRICS & ANALYTICS SNAPSHOTS (MODULE 53)
-- =========================================================================
CREATE TABLE IF NOT EXISTS billing_revenue_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_date DATE NOT NULL,
    period_type VARCHAR(30) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    arr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    new_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    expansion_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    contraction_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    churned_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    net_new_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    active_subscriptions_count BIGINT NOT NULL DEFAULT 0,
    active_accounts_count BIGINT NOT NULL DEFAULT 0,
    arpa NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    data_completeness VARCHAR(20) NOT NULL DEFAULT 'COMPLETE',
    calculation_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_billing_rev_snapshot UNIQUE (snapshot_date, period_type, currency)
)^^^

CREATE INDEX IF NOT EXISTS idx_billing_rev_snapshot_date ON billing_revenue_snapshots (snapshot_date, period_type)^^^
CREATE INDEX IF NOT EXISTS idx_billing_rev_snapshot_curr ON billing_revenue_snapshots (currency)^^^

-- =========================================================================
-- SECTION 86: RETENTION, CHURN & COHORT ANALYTICS SNAPSHOTS (MODULE 54)
-- =========================================================================
CREATE TABLE IF NOT EXISTS billing_retention_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_date DATE NOT NULL,
    period_type VARCHAR(30) NOT NULL,
    cohort_type VARCHAR(30) NOT NULL,
    customer_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    subscription_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    customer_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    subscription_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    gross_revenue_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    net_revenue_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 100.0000,
    renewal_success_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    trial_conversion_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    reactivation_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    churned_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    total_starting_customers BIGINT NOT NULL DEFAULT 0,
    total_lost_customers BIGINT NOT NULL DEFAULT 0,
    total_renewals_due BIGINT NOT NULL DEFAULT 0,
    total_renewals_succeeded BIGINT NOT NULL DEFAULT 0,
    total_renewals_failed BIGINT NOT NULL DEFAULT 0,
    data_completeness VARCHAR(20) NOT NULL DEFAULT 'COMPLETE',
    calculation_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_billing_retention_snapshot UNIQUE (snapshot_date, period_type, cohort_type)
)^^^

CREATE INDEX IF NOT EXISTS idx_billing_ret_snapshot_date ON billing_retention_snapshots (snapshot_date, period_type)^^^
CREATE INDEX IF NOT EXISTS idx_billing_ret_snapshot_cohort ON billing_retention_snapshots (cohort_type)^^^

-- =========================================================================
-- SECTION 87: PROFILES PLATFORM MODULE 02 - CANONICAL DATA ARCHITECTURE
-- =========================================================================

-- 87.1 Canonical Company Profile Fields
ALTER TABLE companies ADD COLUMN IF NOT EXISTS tagline VARCHAR(255)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS logo_url VARCHAR(255)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS banner_url VARCHAR(255)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_instagram VARCHAR(255)^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_youtube VARCHAR(255)^^^

-- 87.2 Scoped Company Member Work Profile Fields
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS department VARCHAR(100)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS department_id BIGINT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS title VARCHAR(100)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS work_email VARCHAR(150)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS employment_type VARCHAR(50)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS reports_to_member_id BIGINT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS phone VARCHAR(30)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS location VARCHAR(100)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS time_zone VARCHAR(50)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS about TEXT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS access_type VARCHAR(30) DEFAULT 'FULL'^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS permissions TEXT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS linkedin_url VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS twitter_url VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS github_url VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS website_url VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS experience VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS skills TEXT^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_name VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_phone VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS emergency_contact_relation VARCHAR(255)^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS last_active TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS removed_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_members ADD COLUMN IF NOT EXISTS removed_by_user_id BIGINT^^^

-- 87.3 Canonical Personal User Profile Fields
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS additional_name VARCHAR(50)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS pronouns VARCHAR(50)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS industry VARCHAR(100)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS current_position VARCHAR(100)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS about_summary TEXT^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS custom_url VARCHAR(100)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS public_visibility BOOLEAN DEFAULT TRUE^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS share_updates BOOLEAN DEFAULT TRUE^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS recruiter_signal BOOLEAN DEFAULT TRUE^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS website_url VARCHAR(255)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS website_type VARCHAR(50)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS instant_messaging VARCHAR(100)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS birthday_month VARCHAR(20)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS birthday_day VARCHAR(10)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS phone_type VARCHAR(20)^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS cover_photo_url TEXT^^^
ALTER TABLE user_profiles ADD COLUMN IF NOT EXISTS address VARCHAR(255)^^^

-- 87.4 Performance & Query Optimization Indexes
CREATE UNIQUE INDEX IF NOT EXISTS idx_company_members_user_company ON company_members (user_id, company_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_user_status ON company_members (user_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_dept ON company_members (company_id, department)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_dept_id ON company_members (department_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_reports_to ON company_members (reports_to_member_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_profiles_custom_url ON user_profiles (custom_url)^^^

-- 87.5 User Preferences Active Company Context (Module 14)
ALTER TABLE user_preferences ADD COLUMN IF NOT EXISTS active_company_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_user_pref_active_company_id ON user_preferences (active_company_id)^^^

-- =========================================================================
-- SECTION 88: PROFILES PLATFORM MODULE 04 - CANDIDATE SECTIONS, PREFERENCES AND DATA INTEGRITY SCHEMA
-- =========================================================================

-- 88.1 Missing Parity Columns on USERS Table
ALTER TABLE users ADD COLUMN IF NOT EXISTS phone VARCHAR(30)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS bio VARCHAR(1000)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS title VARCHAR(100)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS department VARCHAR(100)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS work_location VARCHAR(100)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS timezone VARCHAR(50)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS employee_id VARCHAR(50)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS two_factor_enabled BOOLEAN DEFAULT FALSE^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS status VARCHAR(30)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS company_name VARCHAR(100)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS assigned_manager VARCHAR(100)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS account_expiry_date DATE^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS notes VARCHAR(1000)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted BOOLEAN DEFAULT FALSE^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE^^^

-- 88.2 Missing Parity Columns on COMPANIES Table
ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted BOOLEAN DEFAULT FALSE^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS deleted_at TIMESTAMP WITHOUT TIME ZONE^^^

-- 88.3 Candidate Career History & Portfolio Section Tables (13 Tables)

-- 88.3.1 User Experiences Table
CREATE TABLE IF NOT EXISTS user_experiences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    employment_type VARCHAR(50),
    company_name VARCHAR(150) NOT NULL,
    location VARCHAR(100),
    location_type VARCHAR(50),
    currently_working BOOLEAN DEFAULT FALSE,
    start_month VARCHAR(20),
    start_year INTEGER,
    end_month VARCHAR(20),
    end_year INTEGER,
    description TEXT,
    skills TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_experiences_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_experiences_user_id ON user_experiences (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_experiences_company ON user_experiences (company_name)^^^

-- 88.3.2 User Educations Table
CREATE TABLE IF NOT EXISTS user_educations (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    school VARCHAR(150) NOT NULL,
    degree VARCHAR(100),
    field_of_study VARCHAR(100),
    start_year INTEGER,
    end_year INTEGER,
    grade VARCHAR(50),
    activities TEXT,
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_educations_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_educations_user_id ON user_educations (user_id)^^^

-- 88.3.3 User Certifications Table
CREATE TABLE IF NOT EXISTS user_certifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    issuing_organization VARCHAR(150) NOT NULL,
    issue_month VARCHAR(20),
    issue_year INTEGER,
    expiration_month VARCHAR(20),
    expiration_year INTEGER,
    credential_id VARCHAR(100),
    credential_url VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_certifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_certifications_user_id ON user_certifications (user_id)^^^

-- 88.3.4 User Projects Table
CREATE TABLE IF NOT EXISTS user_projects (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    currently_working BOOLEAN DEFAULT FALSE,
    start_month VARCHAR(20),
    start_year INTEGER,
    end_month VARCHAR(20),
    end_year INTEGER,
    associated_with VARCHAR(150),
    project_url VARCHAR(255),
    description TEXT,
    skills TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_projects_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_projects_user_id ON user_projects (user_id)^^^

-- 88.3.5 User Volunteers Table
CREATE TABLE IF NOT EXISTS user_volunteers (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    organization VARCHAR(150) NOT NULL,
    role VARCHAR(150) NOT NULL,
    cause VARCHAR(100),
    currently_volunteering BOOLEAN DEFAULT FALSE,
    start_month VARCHAR(20),
    start_year INTEGER,
    end_month VARCHAR(20),
    end_year INTEGER,
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_volunteers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_volunteers_user_id ON user_volunteers (user_id)^^^

-- 88.3.6 User Honors Table
CREATE TABLE IF NOT EXISTS user_honors (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    issuer VARCHAR(150) NOT NULL,
    issue_date VARCHAR(50),
    associated_with VARCHAR(150),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_honors_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_honors_user_id ON user_honors (user_id)^^^

-- 88.3.7 User Publications Table
CREATE TABLE IF NOT EXISTS user_publications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    publisher VARCHAR(150) NOT NULL,
    publication_date VARCHAR(50),
    authors VARCHAR(255),
    publication_url VARCHAR(255),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_publications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_publications_user_id ON user_publications (user_id)^^^

-- 88.3.8 User Patents Table
CREATE TABLE IF NOT EXISTS user_patents (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    patent_office VARCHAR(150),
    patent_number VARCHAR(100),
    issue_date VARCHAR(50),
    patent_url VARCHAR(255),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_patents_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_patents_user_id ON user_patents (user_id)^^^

-- 88.3.9 User Test Scores Table
CREATE TABLE IF NOT EXISTS user_test_scores (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    score VARCHAR(50) NOT NULL,
    test_date VARCHAR(50),
    associated_with VARCHAR(150),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_test_scores_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_test_scores_user_id ON user_test_scores (user_id)^^^

-- 88.3.10 User Courses Table
CREATE TABLE IF NOT EXISTS user_courses (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    course_name VARCHAR(150) NOT NULL,
    course_number VARCHAR(100),
    associated_with VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_courses_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_courses_user_id ON user_courses (user_id)^^^

-- 88.3.11 User Organizations Table
CREATE TABLE IF NOT EXISTS user_organizations (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    organization_name VARCHAR(150) NOT NULL,
    position_held VARCHAR(100),
    currently_member BOOLEAN DEFAULT FALSE,
    start_date VARCHAR(50),
    end_date VARCHAR(50),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_organizations_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_organizations_user_id ON user_organizations (user_id)^^^

-- 88.3.12 User Causes Table
CREATE TABLE IF NOT EXISTS user_causes (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    cause_name VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_causes_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_causes_user_id ON user_causes (user_id)^^^

-- 88.3.13 User Career Breaks Table
CREATE TABLE IF NOT EXISTS user_career_breaks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    break_type VARCHAR(100) NOT NULL,
    location VARCHAR(100),
    start_date VARCHAR(50),
    end_date VARCHAR(50),
    description TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_career_breaks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_career_breaks_user_id ON user_career_breaks (user_id)^^^

-- 88.4 Candidate Preferences, Onboarding & Alerts Tables

-- 88.4.1 User Job Preferences Table
CREATE TABLE IF NOT EXISTS user_job_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    job_category VARCHAR(100) NOT NULL,
    salary_min NUMERIC(15, 2),
    salary_max NUMERIC(15, 2),
    salary_currency VARCHAR(10),
    prefer_not_to_specify_salary BOOLEAN NOT NULL DEFAULT FALSE,
    notice_period VARCHAR(50),
    expected_salary VARCHAR(50),
    start_date VARCHAR(50),
    visibility VARCHAR(50) DEFAULT 'everyone',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_job_preferences_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_job_preferences_user_id ON user_job_preferences (user_id)^^^

-- Element Collections for User Job Preferences
CREATE TABLE IF NOT EXISTS user_preferred_job_titles (
    job_preference_id BIGINT NOT NULL,
    job_title VARCHAR(100) NOT NULL,
    CONSTRAINT fk_pref_titles_job_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_pref_titles_pref_id ON user_preferred_job_titles (job_preference_id)^^^

CREATE TABLE IF NOT EXISTS user_preferred_work_modes (
    job_preference_id BIGINT NOT NULL,
    work_mode VARCHAR(50) NOT NULL,
    CONSTRAINT fk_pref_modes_job_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_pref_modes_pref_id ON user_preferred_work_modes (job_preference_id)^^^

CREATE TABLE IF NOT EXISTS user_preferred_locations (
    job_preference_id BIGINT NOT NULL,
    location VARCHAR(100) NOT NULL,
    CONSTRAINT fk_pref_locs_job_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_pref_locs_pref_id ON user_preferred_locations (job_preference_id)^^^

CREATE TABLE IF NOT EXISTS user_preferred_employment_types (
    job_preference_id BIGINT NOT NULL,
    employment_type VARCHAR(50) NOT NULL,
    CONSTRAINT fk_pref_emp_types_job_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_pref_emp_types_pref_id ON user_preferred_employment_types (job_preference_id)^^^

-- 88.4.2 User Career Goals Table
CREATE TABLE IF NOT EXISTS user_career_goals (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    goal VARCHAR(150) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_career_goals_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_career_goals_user_goal UNIQUE (user_id, goal)
)^^^
CREATE INDEX IF NOT EXISTS idx_user_career_goals_user_id ON user_career_goals (user_id)^^^

-- 88.4.3 User Onboarding Progress Table
CREATE TABLE IF NOT EXISTS user_onboarding_progress (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'NOT_STARTED',
    current_step INTEGER NOT NULL DEFAULT 1,
    completed_steps VARCHAR(255) NOT NULL DEFAULT '',
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_onboarding_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_onboarding_user_id ON user_onboarding_progress (user_id)^^^

-- 88.4.4 Job Alerts Table
CREATE TABLE IF NOT EXISTS job_alerts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    location VARCHAR(200),
    frequency VARCHAR(50) NOT NULL DEFAULT 'daily',
    notification_type VARCHAR(50) NOT NULL DEFAULT 'email_and_notification',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_alerts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_job_alerts_user_id ON job_alerts (user_id)^^^

-- 88.4.5 User Documents (Module 08: Resumes, CVs, and Professional Profile Documents)
CREATE TABLE IF NOT EXISTS user_documents (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_reference VARCHAR(500) NOT NULL,
    category VARCHAR(50) NOT NULL DEFAULT 'RESUME',
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    file_checksum VARCHAR(64),
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    description VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_documents_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_user_documents_user_id ON user_documents (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_documents_user_category ON user_documents (user_id, category)^^^
CREATE INDEX IF NOT EXISTS idx_user_documents_user_primary ON user_documents (user_id, is_primary)^^^

-- Module 20 Candidate Profile & Resume Management
ALTER TABLE user_documents ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 1^^^
ALTER TABLE user_documents ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE user_documents ADD COLUMN IF NOT EXISTS scan_status VARCHAR(50) NOT NULL DEFAULT 'UNSCANNED'^^^
ALTER TABLE user_documents ADD COLUMN IF NOT EXISTS parent_document_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_user_documents_parent ON user_documents (parent_document_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_documents_active ON user_documents (user_id, is_active)^^^
CREATE INDEX IF NOT EXISTS idx_user_documents_candidate_primary ON user_documents (user_id, is_primary, is_active)^^^

ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS resume_document_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_resume_doc ON job_applications (resume_document_id)^^^

-- 88.4.6 Company Branding & Media Gallery (Module 11)
ALTER TABLE companies ADD COLUMN IF NOT EXISTS primary_brand_color VARCHAR(20) DEFAULT '#2563EB'^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS secondary_brand_color VARCHAR(20) DEFAULT '#0F172A'^^^
ALTER TABLE companies ADD COLUMN IF NOT EXISTS social_facebook VARCHAR(255)^^^

CREATE TABLE IF NOT EXISTS company_media (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    caption VARCHAR(500),
    media_type VARCHAR(50) NOT NULL DEFAULT 'IMAGE',
    storage_reference VARCHAR(500) NOT NULL,
    url VARCHAR(1000) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    display_order INTEGER NOT NULL DEFAULT 0,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_media_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_company_media_company_id ON company_media (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_media_published ON company_media (company_id, is_published, display_order)^^^

-- 88.5 Personal Profile Visibility, Section-Level Privacy & Contact Privacy (Module 15)
CREATE TABLE IF NOT EXISTS user_profile_privacies (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    visibility_mode VARCHAR(30) NOT NULL DEFAULT 'PUBLIC',
    show_contact_info BOOLEAN NOT NULL DEFAULT FALSE,
    show_email BOOLEAN NOT NULL DEFAULT FALSE,
    show_phone BOOLEAN NOT NULL DEFAULT FALSE,
    show_address BOOLEAN NOT NULL DEFAULT FALSE,
    show_birthday BOOLEAN NOT NULL DEFAULT FALSE,
    show_instant_messaging BOOLEAN NOT NULL DEFAULT FALSE,
    show_headline BOOLEAN NOT NULL DEFAULT TRUE,
    show_summary BOOLEAN NOT NULL DEFAULT TRUE,
    show_experience BOOLEAN NOT NULL DEFAULT TRUE,
    show_education BOOLEAN NOT NULL DEFAULT TRUE,
    show_skills BOOLEAN NOT NULL DEFAULT TRUE,
    show_projects BOOLEAN NOT NULL DEFAULT TRUE,
    show_certifications BOOLEAN NOT NULL DEFAULT TRUE,
    show_honors BOOLEAN NOT NULL DEFAULT TRUE,
    show_publications BOOLEAN NOT NULL DEFAULT TRUE,
    show_patents BOOLEAN NOT NULL DEFAULT TRUE,
    show_courses BOOLEAN NOT NULL DEFAULT TRUE,
    show_volunteer BOOLEAN NOT NULL DEFAULT TRUE,
    show_test_scores BOOLEAN NOT NULL DEFAULT TRUE,
    show_organizations BOOLEAN NOT NULL DEFAULT TRUE,
    show_causes BOOLEAN NOT NULL DEFAULT TRUE,
    show_career_breaks BOOLEAN NOT NULL DEFAULT TRUE,
    show_job_preferences BOOLEAN NOT NULL DEFAULT FALSE,
    show_resumes BOOLEAN NOT NULL DEFAULT FALSE,
    show_network BOOLEAN NOT NULL DEFAULT TRUE,
    recruiter_signal BOOLEAN NOT NULL DEFAULT TRUE,
    share_updates BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_profile_privacies_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_profile_privacies_user_id ON user_profile_privacies (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_profile_privacies_mode ON user_profile_privacies (visibility_mode)^^^

-- 88.6 Consent Management, Data Export, Account Deletion & Retention (Module 16)
CREATE TABLE IF NOT EXISTS user_consents (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    consent_type VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'GRANTED',
    policy_version VARCHAR(32) NOT NULL DEFAULT '1.0',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_consents_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_consents_user_type UNIQUE (user_id, consent_type)
)^^^

CREATE INDEX IF NOT EXISTS idx_user_consents_user_id ON user_consents(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_consents_type ON user_consents(consent_type)^^^

CREATE TABLE IF NOT EXISTS user_consent_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    consent_type VARCHAR(64) NOT NULL,
    action VARCHAR(32) NOT NULL,
    policy_version VARCHAR(32) NOT NULL DEFAULT '1.0',
    source VARCHAR(64) DEFAULT 'WEB_SETTINGS',
    ip_address VARCHAR(64),
    user_agent VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_consent_history_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_consent_history_user_id ON user_consent_history(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_consent_history_created_at ON user_consent_history(created_at)^^^

CREATE TABLE IF NOT EXISTS user_data_export_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    export_format VARCHAR(16) NOT NULL DEFAULT 'JSON',
    download_token VARCHAR(128) UNIQUE,
    file_path VARCHAR(500),
    file_size_bytes BIGINT,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_user_data_export_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_data_export_user_id ON user_data_export_requests(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_data_export_token ON user_data_export_requests(download_token)^^^
CREATE INDEX IF NOT EXISTS idx_user_data_export_status ON user_data_export_requests(status)^^^

CREATE TABLE IF NOT EXISTS user_deletion_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'SCHEDULED',
    reason VARCHAR(500),
    blocker_reason VARCHAR(500),
    grace_period_ends_at TIMESTAMP WITHOUT TIME ZONE,
    confirmed_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_deletion_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_deletion_user_id ON user_deletion_requests(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_deletion_status ON user_deletion_requests(status)^^^

CREATE TABLE IF NOT EXISTS user_correction_requests (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    field_name VARCHAR(100) NOT NULL,
    current_value TEXT,
    requested_value TEXT NOT NULL,
    reason VARCHAR(500),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    review_notes VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT fk_user_correction_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_user_correction_user_id ON user_correction_requests(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_correction_status ON user_correction_requests(status)^^^

-- ============================================================
-- MODULE 33: PREMIUM PROFILE INSIGHTS & OPTIMIZATION TABLES
-- ============================================================

CREATE TABLE IF NOT EXISTS user_profile_views (
    id BIGSERIAL PRIMARY KEY,
    viewed_user_id BIGINT NOT NULL,
    viewer_user_id BIGINT,
    viewer_role VARCHAR(50),
    company_id BIGINT,
    company_name VARCHAR(150),
    view_source VARCHAR(50) DEFAULT 'DIRECT_PROFILE',
    viewed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_profile_views_viewed_user FOREIGN KEY (viewed_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_profile_views_viewer_user FOREIGN KEY (viewer_user_id) REFERENCES users(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_profile_views_viewed_user ON user_profile_views (viewed_user_id, viewed_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_profile_views_viewer ON user_profile_views (viewer_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_profile_views_company ON user_profile_views (company_id)^^^

CREATE TABLE IF NOT EXISTS user_profile_recommendation_states (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    recommendation_code VARCHAR(100) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    dismissed BOOLEAN NOT NULL DEFAULT FALSE,
    addressed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prof_rec_state_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_prof_rec_state_user_code UNIQUE (user_id, recommendation_code)
)^^^

CREATE INDEX IF NOT EXISTS idx_prof_rec_state_user ON user_profile_recommendation_states (user_id)^^^

CREATE TABLE IF NOT EXISTS user_profile_metric_snapshots (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    snapshot_date DATE NOT NULL,
    completion_percentage INT NOT NULL DEFAULT 0,
    health_score INT NOT NULL DEFAULT 0,
    view_count_7d INT NOT NULL DEFAULT 0,
    view_count_30d INT NOT NULL DEFAULT 0,
    search_appearance_count_30d INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_prof_metric_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_prof_metric_user_date UNIQUE (user_id, snapshot_date)
)^^^

CREATE INDEX IF NOT EXISTS idx_prof_metric_user_date ON user_profile_metric_snapshots (user_id, snapshot_date DESC)^^^




-- ============================================================
-- MODULE 37: ENTERPRISE PERFORMANCE, SCALABILITY & RESILIENCE INDEXES
-- ============================================================

-- Subscription Lookup Composite Indexes for high-throughput entitlement evaluation
CREATE INDEX IF NOT EXISTS idx_sub_company_status ON billing_subscriptions (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_sub_user_status ON billing_subscriptions (user_id, status)^^^

-- Entitlement Evaluation Composite Index for instant feature lookup
CREATE INDEX IF NOT EXISTS idx_sub_ent_acc_feature_status ON billing_subscription_entitlements (billing_account_id, feature_code, status)^^^

-- Workspace Quota & Active Resource Composite Indexes
CREATE INDEX IF NOT EXISTS idx_job_postings_company_status ON job_postings (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_seat_alloc_company_status ON company_seat_allocations (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_seat_alloc_billing_acc ON company_seat_allocations (billing_account_id)^^^

-- Audit & Telemetry High-Speed Lookup Indexes
CREATE INDEX IF NOT EXISTS idx_billing_audit_actor ON billing_audit_logs (actor_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_billing_audit_target ON billing_audit_logs (target_entity, target_entity_id)^^^

-- ============================================================
-- MODULE 38: SUBSCRIPTION INTEGRITY, USAGE RECONCILIATION & COMMERCIAL GOVERNANCE INDEXES
-- ============================================================

-- Usage Reconciliation Logs Composite Indexes for rapid discrepancy filtering
CREATE INDEX IF NOT EXISTS idx_usage_rec_log_status_created ON billing_usage_reconciliation_logs (status, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_usage_rec_log_account_metric ON billing_usage_reconciliation_logs (billing_account_id, metric_key)^^^

-- Reconciliation Discrepancies Performance & Rule Search Indexes
CREATE INDEX IF NOT EXISTS idx_rec_disc_rule_status ON billing_reconciliation_discrepancies (detection_rule, status)^^^
CREATE INDEX IF NOT EXISTS idx_rec_disc_category_severity ON billing_reconciliation_discrepancies (category, severity)^^^

-- Subscription Lifecycle Events Composite Index for Fast Audit Lookup
CREATE INDEX IF NOT EXISTS idx_lifecycle_event_acc_type ON billing_subscription_lifecycle_events (billing_account_id, event_type, created_at DESC)^^^

-- Billing Idempotency Records Composite Cleanup & Validation Index
CREATE INDEX IF NOT EXISTS idx_idem_scope_status ON billing_idempotency_records (scope, status, expires_at)^^^


-- 78. Ensure Subscription Status Check Constraint Supports IN_GRACE_PERIOD & CANCEL_SCHEDULED
ALTER TABLE billing_subscriptions DROP CONSTRAINT IF EXISTS billing_subscriptions_status_check^^^
ALTER TABLE billing_subscriptions ADD CONSTRAINT billing_subscriptions_status_check 
    CHECK (((status)::text = ANY (ARRAY[('TRIALING'::character varying)::text, ('ACTIVE'::character varying)::text, ('PAST_DUE'::character varying)::text, ('IN_GRACE_PERIOD'::character varying)::text, ('CANCEL_SCHEDULED'::character varying)::text, ('CANCELED'::character varying)::text, ('EXPIRED'::character varying)::text, ('INCOMPLETE'::character varying)::text, ('SUSPENDED'::character varying)::text])))^^^


-- ============================================================
-- MODULE 10: CENTRALIZED IDENTITY & ACCESS MANAGEMENT - REFRESH TOKENS
-- ============================================================

CREATE TABLE IF NOT EXISTS auth_refresh_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    session_id VARCHAR(36) NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    revoked BOOLEAN NOT NULL DEFAULT FALSE,
    revoked_at TIMESTAMP WITH TIME ZONE,
    revoked_reason VARCHAR(100),
    replaced_by_hash VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by_ip VARCHAR(45),
    user_agent VARCHAR(500),
    CONSTRAINT fk_auth_refresh_tokens_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_refresh_token_hash ON auth_refresh_tokens (token_hash)^^^
CREATE INDEX IF NOT EXISTS idx_refresh_token_user_id ON auth_refresh_tokens (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_auth_refresh_tokens_user_session ON auth_refresh_tokens (user_id, session_id)^^^

-- ============================================================
-- MODULE 17: DISTRIBUTED TRANSACTIONS & SAGA ORCHESTRATION
-- ============================================================

CREATE TABLE IF NOT EXISTS saga_instances (
    id BIGSERIAL PRIMARY KEY,
    saga_id VARCHAR(100) NOT NULL,
    saga_type VARCHAR(100) NOT NULL,
    saga_version INT NOT NULL DEFAULT 1,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    current_step_index INT NOT NULL DEFAULT 0,
    tenant_id VARCHAR(128),
    correlation_id VARCHAR(128),
    causation_id VARCHAR(128),
    initiator VARCHAR(150),
    payload TEXT NOT NULL,
    current_failure_reason VARCHAR(1000),
    attempt_count INT NOT NULL DEFAULT 0,
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_saga_instance_id UNIQUE (saga_id)
)^^^

CREATE TABLE IF NOT EXISTS saga_step_executions (
    id BIGSERIAL PRIMARY KEY,
    saga_id VARCHAR(100) NOT NULL,
    step_name VARCHAR(100) NOT NULL,
    step_sequence INT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(150) NOT NULL,
    step_result TEXT,
    failure_reason VARCHAR(1000),
    compensation_attempt_count INT NOT NULL DEFAULT 0,
    compensation_result TEXT,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_saga_step_seq UNIQUE (saga_id, step_sequence),
    CONSTRAINT uk_saga_step_idempotency UNIQUE (idempotency_key)
)^^^

CREATE TABLE IF NOT EXISTS saga_execution_events (
    id BIGSERIAL PRIMARY KEY,
    saga_id VARCHAR(100) NOT NULL,
    event_type VARCHAR(60) NOT NULL,
    step_name VARCHAR(100),
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_saga_status_claim ON saga_instances (status, claim_until)^^^
CREATE INDEX IF NOT EXISTS idx_saga_type_created ON saga_instances (saga_type, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_saga_tenant_status ON saga_instances (tenant_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_saga_correlation ON saga_instances (correlation_id)^^^
CREATE INDEX IF NOT EXISTS idx_saga_step_status ON saga_step_executions (status)^^^
CREATE INDEX IF NOT EXISTS idx_saga_event_saga_time ON saga_execution_events (saga_id, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_saga_event_type ON saga_execution_events (event_type)^^^

-- ============================================================
-- MODULE 18: COMPANY AND TENANT MANAGEMENT FOUNDATION
-- ============================================================
CREATE INDEX IF NOT EXISTS idx_companies_status_verification ON companies (status, verification_status)^^^
CREATE INDEX IF NOT EXISTS idx_companies_deleted_status ON companies (deleted, status)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_owner_guard ON company_members (company_id, role, status)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_company_members_active_user_company ON company_members (company_id, user_id) WHERE status = 'ACTIVE'^^^

-- ============================================================
-- MODULE 19: JOB MANAGEMENT AND DYNAMIC JOB FORM ENGINE
-- ============================================================
CREATE TABLE IF NOT EXISTS job_forms (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    job_id BIGINT,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    is_template BOOLEAN NOT NULL DEFAULT FALSE,
    template_category VARCHAR(50),
    current_draft_version INT NOT NULL DEFAULT 1,
    published_version INT,
    created_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE TABLE IF NOT EXISTS job_form_versions (
    id BIGSERIAL PRIMARY KEY,
    form_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    schema_json TEXT,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    published_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_job_forms_company_id ON job_forms (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_forms_job_id ON job_forms (job_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_forms_is_template ON job_forms (is_template)^^^
CREATE UNIQUE INDEX IF NOT EXISTS idx_job_form_versions_form_ver ON job_form_versions (form_id, version_number)^^^
CREATE INDEX IF NOT EXISTS idx_job_form_versions_status ON job_form_versions (form_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_company_status ON job_postings (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_status_created ON job_postings (status, created_at)^^^

-- Module 21: Job Application Lifecycle Enhancements
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS job_id BIGINT^^^
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS company_id BIGINT^^^
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS form_version_id BIGINT^^^
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS form_answers_json TEXT^^^
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS withdrawn_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS rejection_reason VARCHAR(500)^^^
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1^^^

CREATE INDEX IF NOT EXISTS idx_job_applications_job_id ON job_applications (job_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_company_id ON job_applications (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_company_status ON job_applications (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_job_status ON job_applications (job_id, status)^^^

ALTER TABLE application_status_history ADD COLUMN IF NOT EXISTS reason VARCHAR(500)^^^
ALTER TABLE application_status_history ADD COLUMN IF NOT EXISTS actor_role VARCHAR(50)^^^
CREATE INDEX IF NOT EXISTS idx_status_history_changed_by ON application_status_history (changed_by_user_id)^^^

-- Module 22: Recruitment Pipeline and Candidate Workflow
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS assigned_recruiter_id BIGINT^^^
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS assigned_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS assigned_by_user_id BIGINT^^^
CREATE INDEX IF NOT EXISTS idx_job_applications_assigned_recruiter ON job_applications (assigned_recruiter_id)^^^

CREATE TABLE IF NOT EXISTS recruitment_stages (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    job_id BIGINT,
    stage_code VARCHAR(50) NOT NULL,
    stage_name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    display_order INT NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_terminal BOOLEAN NOT NULL DEFAULT FALSE,
    color_code VARCHAR(20) DEFAULT '#4F46E5',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_recruitment_stages_company ON recruitment_stages (company_id, is_active)^^^
CREATE INDEX IF NOT EXISTS idx_recruitment_stages_job ON recruitment_stages (job_id, is_active)^^^
CREATE INDEX IF NOT EXISTS idx_recruitment_stages_code ON recruitment_stages (stage_code)^^^

CREATE TABLE IF NOT EXISTS candidate_evaluations (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    reviewer_id BIGINT NOT NULL,
    reviewer_name VARCHAR(150),
    reviewer_email VARCHAR(150),
    stage VARCHAR(50) NOT NULL,
    rating INT,
    recommendation VARCHAR(50),
    summary_notes TEXT,
    technical_score INT,
    cultural_score INT,
    strengths TEXT,
    weaknesses TEXT,
    is_confidential BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_candidate_evaluations_app ON candidate_evaluations (application_id)^^^
CREATE INDEX IF NOT EXISTS idx_candidate_evaluations_reviewer ON candidate_evaluations (reviewer_id)^^^

CREATE TABLE IF NOT EXISTS application_assignment_history (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    assigned_recruiter_id BIGINT,
    previous_recruiter_id BIGINT,
    assigned_by_user_id BIGINT NOT NULL,
    assigned_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes VARCHAR(1000)
)^^^

CREATE INDEX IF NOT EXISTS idx_app_assignment_hist_app ON application_assignment_history (application_id)^^^
CREATE INDEX IF NOT EXISTS idx_app_assignment_hist_recruiter ON application_assignment_history (assigned_recruiter_id)^^^

-- WS1.5: Durable cumulative job application submission history.
CREATE TABLE IF NOT EXISTS job_application_submission_ledger (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    application_id BIGINT,
    applicant_user_id BIGINT,
    idempotency_key_hash VARCHAR(64),
    request_hash VARCHAR(64),
    record_type VARCHAR(20) NOT NULL DEFAULT 'SUBMISSION',
    submission_count BIGINT NOT NULL DEFAULT 1,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_job_application_submission_ledger_count CHECK (submission_count >= 0),
    CONSTRAINT chk_job_application_submission_ledger_type CHECK (record_type IN ('BASELINE', 'SUBMISSION'))
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS uk_job_app_submission_idempotency
    ON job_application_submission_ledger (job_id, applicant_user_id, idempotency_key_hash)
    WHERE idempotency_key_hash IS NOT NULL^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_job_app_submission_application
    ON job_application_submission_ledger (application_id)
    WHERE application_id IS NOT NULL^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_job_app_submission_baseline
    ON job_application_submission_ledger (job_id)
    WHERE record_type = 'BASELINE'^^^
CREATE INDEX IF NOT EXISTS idx_job_app_submission_ledger_job
    ON job_application_submission_ledger (job_id, submitted_at)^^^

DO $$
DECLARE
    baseline RECORD;
BEGIN
    FOR baseline IN
        SELECT j.id AS job_id,
               GREATEST(COALESCE(j.applications_count, 0)::BIGINT, COUNT(a.id)) AS count_value
        FROM job_postings j
        LEFT JOIN job_applications a ON a.job_id = j.id
        GROUP BY j.id, j.applications_count
    LOOP
        IF NOT EXISTS (
            SELECT 1 FROM job_application_submission_ledger l WHERE l.job_id = baseline.job_id
        ) THEN
            IF baseline.count_value > 2147483647 THEN
                RAISE EXCEPTION 'Job % has % historical submissions, exceeding applications_count INT capacity',
                    baseline.job_id, baseline.count_value;
            END IF;

            UPDATE job_postings
            SET applications_count = baseline.count_value::INTEGER
            WHERE id = baseline.job_id
              AND (applications_count IS NULL OR applications_count::BIGINT < baseline.count_value);

            INSERT INTO job_application_submission_ledger
                (job_id, record_type, submission_count, submitted_at)
            VALUES (baseline.job_id, 'BASELINE', baseline.count_value, CURRENT_TIMESTAMP);
        END IF;
    END LOOP;
END $$^^^




-- Module 32: External Integrations and Webhook Management (Inbound Webhook Ledger & Idempotency)
CREATE TABLE IF NOT EXISTS inbound_webhook_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(128) NOT NULL,
    provider VARCHAR(64) NOT NULL,
    tenant_id VARCHAR(64),
    instance_id BIGINT,
    event_type VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'RECEIVED',
    signature_verified BOOLEAN NOT NULL DEFAULT FALSE,
    payload_summary VARCHAR(2000),
    error_message VARCHAR(500),
    received_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_inbound_webhook_provider_event 
    ON inbound_webhook_events (provider, event_id)^^^

CREATE INDEX IF NOT EXISTS idx_inbound_webhook_tenant 
    ON inbound_webhook_events (tenant_id)^^^

CREATE INDEX IF NOT EXISTS idx_inbound_webhook_status 
    ON inbound_webhook_events (status)^^^

CREATE INDEX IF NOT EXISTS idx_inbound_webhook_received_at 
    ON inbound_webhook_events (received_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_inbound_webhook_provider 
    ON inbound_webhook_events (provider)^^^
^^^^^^

-- ==============================================================================
-- MISSING ENTITY TABLES — Added to keep schema.sql in sync with JPA entities
-- All statements use CREATE TABLE IF NOT EXISTS / CREATE INDEX IF NOT EXISTS
-- so they are fully idempotent on every application startup.
-- ==============================================================================

-- 1. platform_operations (PlatformOperation entity — Module 30)
CREATE TABLE IF NOT EXISTS platform_operations (
    id                BIGSERIAL PRIMARY KEY,
    operation_ref     VARCHAR(64)  NOT NULL UNIQUE,
    operation_name    VARCHAR(100) NOT NULL,
    category          VARCHAR(50)  NOT NULL,
    status            VARCHAR(32)  NOT NULL,
    triggered_by      VARCHAR(100) NOT NULL,
    started_at        TIMESTAMP WITH TIME ZONE,
    completed_at      TIMESTAMP WITH TIME ZONE,
    details           VARCHAR(1000),
    error_message     VARCHAR(1000),
    created_at        TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
)^^^

CREATE INDEX IF NOT EXISTS idx_platform_op_status     ON platform_operations(status)^^^
CREATE INDEX IF NOT EXISTS idx_platform_op_started_at ON platform_operations(started_at)^^^

-- 2. platform_assets (PlatformAsset entity — Module 30)
CREATE TABLE IF NOT EXISTS platform_assets (
    id              BIGSERIAL PRIMARY KEY,
    asset_key       VARCHAR(64)  NOT NULL UNIQUE,
    asset_name      VARCHAR(128) NOT NULL,
    content_type    VARCHAR(64)  NOT NULL,
    file_size_bytes BIGINT,
    storage_path    VARCHAR(512),
    public_url      VARCHAR(512),
    updated_by      VARCHAR(100),
    updated_at      TIMESTAMP WITH TIME ZONE DEFAULT NOW()
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_platform_asset_key ON platform_assets(asset_key)^^^

-- 3. platform_reset_requests (PlatformResetRequest entity — Module 30)
CREATE TABLE IF NOT EXISTS platform_reset_requests (
    id              BIGSERIAL PRIMARY KEY,
    request_ref     VARCHAR(64)  NOT NULL UNIQUE,
    target_scope    VARCHAR(64)  NOT NULL,
    reason          VARCHAR(500) NOT NULL,
    requested_by    VARCHAR(100) NOT NULL,
    status          VARCHAR(32)  NOT NULL,
    approval_notes  VARCHAR(500),
    created_at      TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    executed_at     TIMESTAMP WITH TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_reset_request_ref    ON platform_reset_requests(request_ref)^^^
CREATE INDEX IF NOT EXISTS idx_reset_request_status ON platform_reset_requests(status)^^^

-- 4. platform_settings (PlatformSetting entity — SuperAdmin module)
CREATE TABLE IF NOT EXISTS platform_settings (
    id            BIGSERIAL PRIMARY KEY,
    setting_key   VARCHAR(255) NOT NULL UNIQUE,
    setting_value VARCHAR(2000),
    updated_at    TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 5. api_integration_configs (ApiIntegrationConfig entity — SuperAdmin module)
CREATE TABLE IF NOT EXISTS api_integration_configs (
    id                    BIGSERIAL PRIMARY KEY,
    integration_key       VARCHAR(255) NOT NULL UNIQUE,
    name                  VARCHAR(255) NOT NULL,
    subtitle              VARCHAR(255),
    description           VARCHAR(1000),
    status                VARCHAR(255) NOT NULL,
    status_color          VARCHAR(255),
    client_id             VARCHAR(255),
    client_secret         VARCHAR(255),
    redirect_uri          VARCHAR(255),
    db_host               VARCHAR(255),
    db_port               INTEGER,
    db_name               VARCHAR(255),
    db_username           VARCHAR(255),
    db_password           VARCHAR(255),
    connection_url        VARCHAR(1000),
    connection_speed      VARCHAR(255),
    smtp_host             VARCHAR(255),
    smtp_port             INTEGER,
    smtp_username         VARCHAR(255),
    smtp_password         VARCHAR(255),
    smtp_encryption       VARCHAR(255),
    base_url              VARCHAR(255),
    api_key               VARCHAR(255),
    rate_limit            VARCHAR(255),
    last_verified         VARCHAR(255),
    last_verified_message VARCHAR(255),
    updated_at            TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 6. email_templates (EmailTemplate entity — SuperAdmin module)
CREATE TABLE IF NOT EXISTS email_templates (
    id                   BIGSERIAL PRIMARY KEY,
    template_key         VARCHAR(100) NOT NULL UNIQUE,
    name                 VARCHAR(150) NOT NULL,
    description          VARCHAR(300),
    category             VARCHAR(100) NOT NULL,
    subject              VARCHAR(300) NOT NULL,
    html_content         TEXT         NOT NULL,
    available_variables  VARCHAR(500),
    active               BOOLEAN      NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at           TIMESTAMP WITHOUT TIME ZONE NOT NULL
)^^^

-- 7. generated_reports (GeneratedReport entity — SuperAdmin module)
CREATE TABLE IF NOT EXISTS generated_reports (
    id              BIGSERIAL PRIMARY KEY,
    name            VARCHAR(150) NOT NULL,
    type            VARCHAR(100),
    category        VARCHAR(50)  NOT NULL,
    format          VARCHAR(20)  NOT NULL,
    generated_by    VARCHAR(100) NOT NULL,
    generated_at    TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    start_date      DATE,
    end_date        DATE,
    file_size_kb    BIGINT,
    status          VARCHAR(30)  NOT NULL,
    integrity_hash  VARCHAR(100),
    content_data    BYTEA
)^^^

CREATE INDEX IF NOT EXISTS idx_report_category     ON generated_reports(category)^^^
CREATE INDEX IF NOT EXISTS idx_report_generated_at ON generated_reports(generated_at)^^^

-- 8. integration_logs (IntegrationLog entity — SuperAdmin module)
CREATE TABLE IF NOT EXISTS integration_logs (
    id              BIGSERIAL PRIMARY KEY,
    integration_key VARCHAR(255),
    event_title     VARCHAR(255) NOT NULL,
    detail          VARCHAR(255),
    status          VARCHAR(255) NOT NULL,
    dot_color       VARCHAR(255) NOT NULL,
    timestamp_str   VARCHAR(255),
    created_at      TIMESTAMP WITHOUT TIME ZONE NOT NULL
)^^^

-- 9. moderation_reports (ModerationReport entity — SuperAdmin module)
CREATE TABLE IF NOT EXISTS moderation_reports (
    id           BIGSERIAL PRIMARY KEY,
    report_code  VARCHAR(255) NOT NULL UNIQUE,
    target_type  VARCHAR(255) NOT NULL,
    target_title VARCHAR(255) NOT NULL,
    target_email VARCHAR(255),
    target_id    BIGINT,
    reporter     VARCHAR(255) NOT NULL,
    reason       VARCHAR(1000),
    details      VARCHAR(2000),
    evidence     VARCHAR(2000),
    status       VARCHAR(255) NOT NULL DEFAULT 'PENDING',
    assigned_to  VARCHAR(255),
    ip_address   VARCHAR(255),
    user_agent   VARCHAR(255),
    created_at   TIMESTAMP WITHOUT TIME ZONE,
    updated_at   TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 10. moderation_settings (ModerationSettings entity — SuperAdmin module)
CREATE TABLE IF NOT EXISTS moderation_settings (
    id                      BIGSERIAL PRIMARY KEY,
    auto_flag_spam          BOOLEAN,
    toxicity_ai_scan        BOOLEAN,
    auto_suspend_threshold  INTEGER,
    flag_threshold          INTEGER,
    notify_admin_email      VARCHAR(255),
    updated_at              TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 11. communication_messages (CommunicationMessage entity — Communications module)
CREATE TABLE IF NOT EXISTS communication_messages (
    id               BIGSERIAL PRIMARY KEY,
    sender           VARCHAR(255),
    avatar           VARCHAR(255),
    avatar_bg        VARCHAR(255),
    title            VARCHAR(255),
    snippet          VARCHAR(255),
    body_html        TEXT,
    type             VARCHAR(255),
    type_label       VARCHAR(255),
    type_class       VARCHAR(255),
    priority         VARCHAR(255),
    attachment_name  VARCHAR(255),
    time             VARCHAR(255),
    date_meta        VARCHAR(255),
    sender_meta      VARCHAR(255),
    status           VARCHAR(255) DEFAULT 'Unread',
    unread           BOOLEAN      DEFAULT TRUE,
    email            VARCHAR(255),
    created_at       TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 12. notification_settings (NotificationSettings entity — Communications module)
CREATE TABLE IF NOT EXISTS notification_settings (
    id                          BIGSERIAL PRIMARY KEY,
    new_application_alerts      BOOLEAN,
    interview_schedule_alerts   BOOLEAN,
    scorecard_reminders         BOOLEAN,
    security_anomaly_alerts     BOOLEAN,
    digest_frequency            VARCHAR(255),
    sender_address              VARCHAR(255),
    updated_at                  TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 13. system_announcements (SystemAnnouncement entity — Communications module)
CREATE TABLE IF NOT EXISTS system_announcements (
    id              BIGSERIAL PRIMARY KEY,
    audience        VARCHAR(255),
    type            VARCHAR(255),
    title           VARCHAR(255),
    body            TEXT,
    banner_channel  BOOLEAN DEFAULT TRUE,
    email_channel   BOOLEAN DEFAULT TRUE,
    push_channel    BOOLEAN DEFAULT FALSE,
    created_at      TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 14. company_activity_logs (CompanyActivityLog entity — Company module)
CREATE TABLE IF NOT EXISTS company_activity_logs (
    id           BIGSERIAL PRIMARY KEY,
    company_id   BIGINT       NOT NULL REFERENCES companies(id),
    actor_id     BIGINT       REFERENCES users(id),
    actor_name   VARCHAR(100),
    action_type  VARCHAR(50)  NOT NULL,
    description  VARCHAR(255) NOT NULL,
    details      TEXT,
    target_email VARCHAR(100),
    target_role  VARCHAR(50),
    category     VARCHAR(50),
    status       VARCHAR(30),
    ip_address   VARCHAR(50),
    user_agent   VARCHAR(255),
    created_at   TIMESTAMP WITHOUT TIME ZONE NOT NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_company_activity_company ON company_activity_logs(company_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_activity_created ON company_activity_logs(created_at)^^^

-- 15. company_change_requests (CompanyChangeRequest entity — Company module)
CREATE TABLE IF NOT EXISTS company_change_requests (
    id               BIGSERIAL PRIMARY KEY,
    company_id       BIGINT        NOT NULL,
    ticket_number    VARCHAR(255)  NOT NULL,
    section          VARCHAR(255)  NOT NULL,
    target_field     VARCHAR(255)  NOT NULL,
    current_value    VARCHAR(500),
    requested_value  VARCHAR(500)  NOT NULL,
    reason           VARCHAR(1000) NOT NULL,
    proof_file_name  VARCHAR(255),
    proof_file_data  BYTEA,
    status           VARCHAR(255)  NOT NULL DEFAULT 'PENDING_REVIEW',
    submitted_at     TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    reviewed_at      TIMESTAMP WITHOUT TIME ZONE,
    admin_notes      VARCHAR(255)
)^^^

-- 16. company_documents (CompanyDocument entity — Company module)
CREATE TABLE IF NOT EXISTS company_documents (
    id          BIGSERIAL PRIMARY KEY,
    company_id  BIGINT       NOT NULL REFERENCES companies(id),
    file_name   VARCHAR(255) NOT NULL,
    doc_type    VARCHAR(100) NOT NULL,
    file_size   VARCHAR(50)  NOT NULL,
    file_data   BYTEA,
    status      VARCHAR(50)  NOT NULL DEFAULT 'VERIFIED',
    uploaded_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_company_docs_company_id ON company_documents(company_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_docs_status     ON company_documents(status)^^^

-- 17. company_role_permissions (CompanyRolePermission entity — Company module)
CREATE TABLE IF NOT EXISTS company_role_permissions (
    id                       BIGSERIAL PRIMARY KEY,
    company_id               BIGINT       NOT NULL REFERENCES companies(id),
    role                     VARCHAR(50)  NOT NULL,
    access_scope_description VARCHAR(255),
    permissions              TEXT,
    active                   BOOLEAN      NOT NULL DEFAULT TRUE,
    updated_at               TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT uk_company_role UNIQUE (company_id, role)
)^^^

-- 18. external_identities (ExternalIdentity entity — Auth module)
CREATE TABLE IF NOT EXISTS external_identities (
    id               BIGSERIAL PRIMARY KEY,
    user_id          BIGINT       NOT NULL REFERENCES users(id),
    provider         VARCHAR(30)  NOT NULL,
    provider_subject VARCHAR(150) NOT NULL,
    issuer           VARCHAR(500),
    provider_email   VARCHAR(100),
    created_at       TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at       TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    CONSTRAINT uk_external_identity_provider_subject UNIQUE (provider, provider_subject)
)^^^

CREATE INDEX IF NOT EXISTS idx_external_identity_user_id          ON external_identities(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_external_identity_provider_subject ON external_identities(provider, provider_subject)^^^
ALTER TABLE IF EXISTS external_identities ADD COLUMN IF NOT EXISTS issuer VARCHAR(500)^^^
CREATE INDEX IF NOT EXISTS idx_external_identity_issuer_subject ON external_identities(issuer, provider_subject)^^^

-- 19. user_search_histories (UserSearchHistory entity — Search module)
CREATE TABLE IF NOT EXISTS user_search_histories (
    id         BIGSERIAL PRIMARY KEY,
    user_id    BIGINT       NOT NULL REFERENCES users(id),
    query      VARCHAR(255) NOT NULL,
    category   VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_user_search_hist_user ON user_search_histories(user_id)^^^

-- ============================================================
-- 20. BACKWARD-COMPATIBLE SCHEMA EXTENSIONS & SYNCHRONIZATION
-- ============================================================

-- calendar_connections extensions
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_enabled BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS inbound_sync_enabled BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_interval_minutes INT DEFAULT 30^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_error VARCHAR(1000)^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_attempt_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS last_sync_error_category VARCHAR(100)^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS granted_scopes VARCHAR(500)^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS sync_cursor VARCHAR(500)^^^
ALTER TABLE calendar_connections ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

-- user_working_hours extensions
ALTER TABLE user_working_hours ADD COLUMN IF NOT EXISTS is_overnight BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE user_working_hours ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^

-- billing_subscriptions extensions
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS grace_period_end_date TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS retry_count INT DEFAULT 0^^^

-- company_invitations extensions
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS full_name VARCHAR(100)^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS department VARCHAR(100)^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS access_type VARCHAR(30) DEFAULT 'FULL'^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS permissions TEXT^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS personal_message TEXT^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS reminder_sent_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS expiring_soon_sent_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE company_invitations ADD COLUMN IF NOT EXISTS last_email_sent_at TIMESTAMP WITHOUT TIME ZONE^^^

-- integration_credentials extensions
ALTER TABLE integration_credentials ADD COLUMN IF NOT EXISTS provider_id VARCHAR(64) DEFAULT 'UNKNOWN'^^^
ALTER TABLE integration_credentials ADD COLUMN IF NOT EXISTS last_validated_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE integration_credentials ADD COLUMN IF NOT EXISTS created_by VARCHAR(100) DEFAULT 'SYSTEM'^^^
ALTER TABLE integration_credentials ADD COLUMN IF NOT EXISTS updated_by VARCHAR(100)^^^

-- interview_evaluations extensions
ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS system_design_score INT^^^

-- interviews extensions
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS interview_title VARCHAR(200)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS stage VARCHAR(100)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS meeting_platform VARCHAR(100)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS description VARCHAR(2000)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS key_focus_areas VARCHAR(2000)^^^
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS additional_interviewers_json VARCHAR(2000)^^^

-- job_postings extensions
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 0^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS dynamic_form_id BIGINT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS form_version INT^^^

-- role_activation_profiles extensions
ALTER TABLE role_activation_profiles ADD COLUMN IF NOT EXISTS resume_email_sent_at TIMESTAMP WITHOUT TIME ZONE^^^

-- ============================================================
-- MODULE 48: MIGRATION LEDGER RECORDS
-- ============================================================
CREATE TABLE IF NOT EXISTS migration_ledger_records (
    id BIGSERIAL PRIMARY KEY,
    migration_id VARCHAR(128) NOT NULL,
    migration_version VARCHAR(32) NOT NULL,
    source_domain VARCHAR(64) NOT NULL,
    target_domain VARCHAR(64) NOT NULL,
    table_name VARCHAR(128) NOT NULL,
    phase VARCHAR(32) NOT NULL DEFAULT 'EXPAND',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    last_processed_id BIGINT,
    checkpoint_cursor VARCHAR(1000),
    total_expected_records BIGINT NOT NULL DEFAULT 0,
    records_processed BIGINT NOT NULL DEFAULT 0,
    records_rejected BIGINT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    failure_category VARCHAR(64) NOT NULL DEFAULT 'NONE',
    error_message VARCHAR(1000),
    recovery_instructions VARCHAR(2000),
    reconciliation_status VARCHAR(32),
    correlation_id VARCHAR(128),
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    last_checkpoint_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_migration_ledger_id UNIQUE (migration_id)
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_migration_ledger_id ON migration_ledger_records (migration_id)^^^
CREATE INDEX IF NOT EXISTS idx_migration_ledger_status ON migration_ledger_records (status)^^^
CREATE INDEX IF NOT EXISTS idx_migration_ledger_source_target ON migration_ledger_records (source_domain, target_domain)^^^
CREATE INDEX IF NOT EXISTS idx_migration_ledger_table ON migration_ledger_records (table_name)^^^

-- ============================================================
-- MODULE 03: CANONICAL JOBS DOMAIN ENRICHMENT & INTEGRITY
-- ============================================================
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS user_id BIGINT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS published_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE job_postings ALTER COLUMN company DROP NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_user_id ON job_postings (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_published_at ON job_postings (published_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_expires_at ON job_postings (expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_status_published ON job_postings (status, published_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_user_status ON job_postings (user_id, status)^^^

CREATE TABLE IF NOT EXISTS job_stars (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_stars_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_stars_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT uq_job_stars_user_job UNIQUE (user_id, job_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_job_stars_user_created ON job_stars (user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_job_stars_job_id ON job_stars (job_id)^^^

CREATE TABLE IF NOT EXISTS job_posting_quotas (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    company_id BIGINT,
    account_type VARCHAR(30) NOT NULL DEFAULT 'INDIVIDUAL',
    plan_tier VARCHAR(50) NOT NULL DEFAULT 'FREE',
    billing_period_start TIMESTAMP WITHOUT TIME ZONE,
    billing_period_end TIMESTAMP WITHOUT TIME ZONE,
    total_posts_allocated INT NOT NULL DEFAULT 1,
    posts_consumed INT NOT NULL DEFAULT 0,
    max_active_jobs INT NOT NULL DEFAULT 1,
    active_jobs_count INT NOT NULL DEFAULT 0,
    listing_duration_days INT NOT NULL DEFAULT 30,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_job_posting_quotas_user_period UNIQUE (user_id, billing_period_start),
    CONSTRAINT fk_job_posting_quotas_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_posting_quotas_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_job_posting_quotas_user ON job_posting_quotas (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_posting_quotas_company ON job_posting_quotas (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_posting_quotas_period ON job_posting_quotas (billing_period_start, billing_period_end)^^^

-- ============================================================
-- MODULE 07: JOB LIFECYCLE, SCHEDULING, APPROVAL & EXPIRATION
-- ============================================================
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS scheduled_publish_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS close_reason VARCHAR(255)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS paused_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS approval_status VARCHAR(50) DEFAULT 'APPROVED'^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS approval_notes VARCHAR(1000)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS approved_by VARCHAR(255)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_scheduled ON job_postings (status, scheduled_publish_at)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_approval_status ON job_postings (approval_status)^^^

-- ============================================================
-- MODULE 13: HIRING MANAGER REQUISITIONS & APPROVAL WORKFLOW
-- ============================================================
CREATE TABLE IF NOT EXISTS job_requisitions (
    id BIGSERIAL PRIMARY KEY,
    requisition_number VARCHAR(50) NOT NULL,
    company_id BIGINT NOT NULL,
    company_name VARCHAR(255),
    department VARCHAR(100),
    hiring_manager_id BIGINT NOT NULL,
    hiring_manager_name VARCHAR(100),
    hiring_manager_email VARCHAR(100),
    title VARCHAR(255) NOT NULL,
    justification TEXT,
    employment_type VARCHAR(50),
    work_arrangement VARCHAR(50),
    location VARCHAR(255),
    openings_count INT NOT NULL DEFAULT 1,
    experience_level VARCHAR(50),
    salary_range VARCHAR(100),
    required_skills TEXT,
    preferred_qualifications TEXT,
    target_hiring_date DATE,
    priority VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    approval_policy VARCHAR(50) DEFAULT 'STANDARD',
    job_posting_id BIGINT,
    assigned_recruiter_id BIGINT,
    assigned_recruiter_name VARCHAR(255),
    reviewer_id BIGINT,
    reviewer_name VARCHAR(255),
    reviewer_notes TEXT,
    changes_feedback TEXT,
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    decision_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_job_requisition_number UNIQUE (requisition_number),
    CONSTRAINT fk_job_requisitions_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_requisitions_hm FOREIGN KEY (hiring_manager_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_job_requisitions_company ON job_requisitions (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_requisitions_hm ON job_requisitions (hiring_manager_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_requisitions_status ON job_requisitions (status)^^^
CREATE INDEX IF NOT EXISTS idx_job_requisitions_company_status ON job_requisitions (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_requisitions_job_posting ON job_requisitions (job_posting_id)^^^

CREATE TABLE IF NOT EXISTS job_requisition_audits (
    id BIGSERIAL PRIMARY KEY,
    requisition_id BIGINT NOT NULL,
    requisition_number VARCHAR(50),
    company_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    previous_status VARCHAR(50),
    new_status VARCHAR(50),
    actor_id BIGINT,
    actor_name VARCHAR(100),
    actor_email VARCHAR(100),
    actor_role VARCHAR(50),
    notes TEXT,
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_requisition_audits_req FOREIGN KEY (requisition_id) REFERENCES job_requisitions(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_requisition_audits_req ON job_requisition_audits (requisition_id)^^^
CREATE INDEX IF NOT EXISTS idx_requisition_audits_company ON job_requisition_audits (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_requisition_audits_timestamp ON job_requisition_audits (requisition_id, timestamp DESC)^^^

-- -----------------------------------------------------------------------------
-- MODULE 14: INTERVIEWER JOB ACCESS & HIRING COLLABORATION
-- -----------------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS interview_evaluation_drafts (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    interviewer_id BIGINT NOT NULL,
    draft_data_json TEXT NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_interview_eval_draft_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_interview_eval_draft_interviewer FOREIGN KEY (interviewer_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_interview_eval_draft UNIQUE (interview_id, interviewer_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_interview_eval_draft_interview ON interview_evaluation_drafts (interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_interview_eval_draft_interviewer ON interview_evaluation_drafts (interviewer_id)^^^

CREATE TABLE IF NOT EXISTS interview_notes (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    author_id BIGINT NOT NULL,
    author_name VARCHAR(150),
    note_text VARCHAR(2000) NOT NULL,
    is_private BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_interview_notes_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_interview_notes_author FOREIGN KEY (author_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_interview_notes_interview ON interview_notes (interview_id)^^^
CREATE INDEX IF NOT EXISTS idx_interview_notes_author ON interview_notes (author_id)^^^

-- -----------------------------------------------------------------------------
-- MODULE 17: SUBSCRIPTION ENTITLEMENTS, POSTING QUOTAS & USAGE METERING
-- -----------------------------------------------------------------------------
CREATE UNIQUE INDEX IF NOT EXISTS uq_job_posting_quotas_company_period
    ON job_posting_quotas (company_id, billing_period_start)
    WHERE company_id IS NOT NULL^^^

CREATE TABLE IF NOT EXISTS job_quota_usage_ledger (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    company_id BIGINT,
    job_id BIGINT,
    account_type VARCHAR(30) NOT NULL DEFAULT 'INDIVIDUAL',
    plan_tier VARCHAR(50) NOT NULL DEFAULT 'FREE',
    operation_type VARCHAR(50) NOT NULL,
    credit_delta INT NOT NULL DEFAULT 0,
    posts_consumed_after INT NOT NULL DEFAULT 0,
    active_jobs_after INT NOT NULL DEFAULT 0,
    billing_period_start TIMESTAMP WITHOUT TIME ZONE,
    billing_period_end TIMESTAMP WITHOUT TIME ZONE,
    idempotency_key VARCHAR(128),
    actor_username VARCHAR(150),
    workflow VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_quota_usage_ledger_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_quota_usage_ledger_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_user_period ON job_quota_usage_ledger (user_id, billing_period_start)^^^
CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_company_period ON job_quota_usage_ledger (company_id, billing_period_start)^^^
CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_job_id ON job_quota_usage_ledger (job_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_idempotency ON job_quota_usage_ledger (idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_created ON job_quota_usage_ledger (created_at DESC)^^^

-- -----------------------------------------------------------------------------
-- MODULE 18: PREMIUM/PRO JOB FEATURES, FEATURED LISTINGS & PROMOTION CONTROLS
-- -----------------------------------------------------------------------------
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS is_featured BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS promotion_tier VARCHAR(50)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS promotion_expires_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_featured_discovery
    ON job_postings (is_featured, status, approval_status)
    WHERE is_featured = TRUE^^^

CREATE TABLE IF NOT EXISTS job_promotions (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    account_type VARCHAR(30) NOT NULL DEFAULT 'INDIVIDUAL',
    user_id BIGINT,
    company_id BIGINT,
    promotion_tier VARCHAR(50) NOT NULL DEFAULT 'FEATURED',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    scheduled_start_at TIMESTAMP WITHOUT TIME ZONE,
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    cancelled_at TIMESTAMP WITHOUT TIME ZONE,
    cancelled_by VARCHAR(150),
    cancel_reason VARCHAR(500),
    impressions_count INT NOT NULL DEFAULT 0,
    clicks_count INT NOT NULL DEFAULT 0,
    applications_count INT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(128),
    created_by VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_job_promotions_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_promotions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_promotions_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_job_promotions_job_status ON job_promotions (job_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_promotions_user_status ON job_promotions (user_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_promotions_company_status ON job_promotions (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_job_promotions_active_expires ON job_promotions (status, expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_job_promotions_scheduled_start ON job_promotions (status, scheduled_start_at)^^^
CREATE INDEX IF NOT EXISTS idx_job_promotions_idempotency ON job_promotions (idempotency_key)^^^

-- -----------------------------------------------------------------------------
-- MODULE 23: STARRED JOBS, JOB COLLECTIONS, FEEDBACK & JOB ALERTS
-- -----------------------------------------------------------------------------

-- 1. Job Collections & Collection Items
CREATE TABLE IF NOT EXISTS job_collections (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    color VARCHAR(30) DEFAULT '#2563eb',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_collections_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_job_collections_user_name UNIQUE (user_id, name)
)^^^

CREATE INDEX IF NOT EXISTS idx_job_collections_user ON job_collections (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_collections_created ON job_collections (created_at DESC)^^^

CREATE TABLE IF NOT EXISTS job_collection_items (
    id BIGSERIAL PRIMARY KEY,
    collection_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    added_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_collection_items_collection FOREIGN KEY (collection_id) REFERENCES job_collections(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_collection_items_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT uq_job_collection_items_collection_job UNIQUE (collection_id, job_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_job_collection_items_collection ON job_collection_items (collection_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_collection_items_job ON job_collection_items (job_id)^^^

-- 2. Structured Job Feedback & Reporting
CREATE TABLE IF NOT EXISTS job_feedbacks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    category VARCHAR(100) NOT NULL,
    message VARCHAR(2000),
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_feedbacks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_feedbacks_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_job_feedbacks_user ON job_feedbacks (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_feedbacks_job ON job_feedbacks (job_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_feedbacks_status ON job_feedbacks (status)^^^
CREATE INDEX IF NOT EXISTS idx_job_feedbacks_category ON job_feedbacks (category)^^^

-- 3. Job Alert Criteria Alterations & Delivery Deduplication
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS query VARCHAR(255)^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS department VARCHAR(100)^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS workplace VARCHAR(50)^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS employment_type VARCHAR(50)^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS experience_level VARCHAR(50)^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS salary_min INT^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS salary_max INT^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'INR'^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS skills VARCHAR(500)^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS last_evaluated_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE job_alerts ADD COLUMN IF NOT EXISTS last_notified_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE TABLE IF NOT EXISTS job_alert_deliveries (
    id BIGSERIAL PRIMARY KEY,
    alert_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    delivered_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_alert_deliveries_alert FOREIGN KEY (alert_id) REFERENCES job_alerts(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_alert_deliveries_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_alert_deliveries_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_alert ON job_alert_deliveries (alert_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_job ON job_alert_deliveries (job_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_user ON job_alert_deliveries (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_idempotency ON job_alert_deliveries (idempotency_key)^^^

-- ==============================================================================
-- MODULE 09: INDIVIDUAL JOB POSTER VERIFICATION & ELIGIBILITY LIFECYCLE
-- ==============================================================================
CREATE TABLE IF NOT EXISTS individual_poster_verifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'NOT_REQUESTED',
    professional_title VARCHAR(150),
    organization_or_business_name VARCHAR(150),
    website_url VARCHAR(255),
    linkedin_url VARCHAR(255),
    verification_method VARCHAR(50),
    work_email VARCHAR(150),
    work_email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    identity_proof_reference VARCHAR(255),
    submission_notes VARCHAR(2000),
    rejection_reason VARCHAR(2000),
    admin_notes VARCHAR(2000),
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    reviewed_by_user_id BIGINT,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_individual_poster_verifications_user UNIQUE (user_id),
    CONSTRAINT fk_individual_poster_verifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_individual_poster_verifications_status ON individual_poster_verifications(status)^^^
CREATE INDEX IF NOT EXISTS idx_individual_poster_verifications_user_id ON individual_poster_verifications(user_id)^^^

-- ==============================================================================
-- MODULE 11: COMPANY OWNER JOB WORKSPACE ASSIGNMENTS
-- ==============================================================================
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_recruiter_id BIGINT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_recruiter_name VARCHAR(255)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_hiring_manager_id BIGINT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS assigned_hiring_manager_name VARCHAR(255)^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_assigned_recruiter ON job_postings (assigned_recruiter_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_assigned_hm ON job_postings (assigned_hiring_manager_id)^^^

-- ==============================================================================
-- MODULE 19: STRUCTURED JOB CONTENT, COMPENSATION & SCREENING QUESTIONS
-- ==============================================================================
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS salary_min NUMERIC(15, 2)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS salary_max NUMERIC(15, 2)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'INR'^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS pay_period VARCHAR(30) DEFAULT 'ANNUAL'^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS compensation_type VARCHAR(30) DEFAULT 'RANGE'^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS is_salary_negotiable BOOLEAN DEFAULT FALSE^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS is_salary_disclosed BOOLEAN DEFAULT TRUE^^^

ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS required_skills VARCHAR(2000)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS preferred_skills VARCHAR(2000)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS required_qualifications VARCHAR(3000)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS preferred_qualifications VARCHAR(3000)^^^

ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS min_experience_years INT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS max_experience_years INT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS education_requirement VARCHAR(150)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS certifications_requirement VARCHAR(500)^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS work_mode VARCHAR(50) DEFAULT 'On-site'^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS has_screening_questions BOOLEAN DEFAULT FALSE^^^

UPDATE job_postings 
SET work_mode = CASE 
    WHEN LOWER(COALESCE(employment_type, '')) LIKE '%remote%' OR LOWER(COALESCE(location, '')) LIKE '%remote%' THEN 'Remote'
    ELSE 'On-site'
END
WHERE work_mode IS NULL OR work_mode = ''^^^

UPDATE job_postings 
SET is_salary_disclosed = TRUE 
WHERE is_salary_disclosed IS NULL^^^

UPDATE job_postings 
SET currency = 'INR' 
WHERE currency IS NULL OR currency = ''^^^

UPDATE job_postings 
SET pay_period = 'ANNUAL' 
WHERE pay_period IS NULL OR pay_period = ''^^^

UPDATE job_postings 
SET compensation_type = 'RANGE' 
WHERE compensation_type IS NULL OR compensation_type = ''^^^

UPDATE job_postings 
SET has_screening_questions = (dynamic_form_id IS NOT NULL)
WHERE has_screening_questions IS NULL^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_salary_structured 
    ON job_postings (salary_min, salary_max, currency)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_work_mode 
    ON job_postings (work_mode)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_experience_range 
    ON job_postings (min_experience_years, max_experience_years)^^^

-- ==============================================================================
-- MODULE 20: JOB CATEGORIES, SKILLS TAXONOMY, LOCATION & EMPLOYMENT CLASSIFICATION
-- ==============================================================================
CREATE TABLE IF NOT EXISTS job_categories (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    slug VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    parent_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_categories_slug UNIQUE (slug),
    CONSTRAINT fk_job_categories_parent FOREIGN KEY (parent_id) REFERENCES job_categories(id) ON DELETE RESTRICT
)^^^

CREATE INDEX IF NOT EXISTS idx_job_categories_parent_id ON job_categories(parent_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_categories_slug ON job_categories(slug)^^^
CREATE INDEX IF NOT EXISTS idx_job_categories_active_order ON job_categories(is_active, display_order)^^^

ALTER TABLE skills ADD COLUMN IF NOT EXISTS search_key VARCHAR(150)^^^
ALTER TABLE skills ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE^^^
ALTER TABLE skills ADD COLUMN IF NOT EXISTS description VARCHAR(500)^^^
ALTER TABLE skills ADD COLUMN IF NOT EXISTS category_id BIGINT^^^

CREATE INDEX IF NOT EXISTS idx_skills_search_key ON skills(search_key)^^^
CREATE INDEX IF NOT EXISTS idx_skills_is_active ON skills(is_active)^^^
CREATE INDEX IF NOT EXISTS idx_skills_category_id ON skills(category_id)^^^

UPDATE skills 
SET search_key = LOWER(REGEXP_REPLACE(TRIM(name), '\s+', ' ', 'g')) 
WHERE search_key IS NULL^^^

CREATE TABLE IF NOT EXISTS skill_aliases (
    id BIGSERIAL PRIMARY KEY,
    skill_id BIGINT NOT NULL,
    alias VARCHAR(100) NOT NULL,
    normalized_alias VARCHAR(150) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_skill_aliases_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uk_skill_aliases_normalized UNIQUE (normalized_alias)
)^^^

CREATE INDEX IF NOT EXISTS idx_skill_aliases_skill_id ON skill_aliases(skill_id)^^^
CREATE INDEX IF NOT EXISTS idx_skill_aliases_norm ON skill_aliases(normalized_alias)^^^

CREATE TABLE IF NOT EXISTS location_references (
    id BIGSERIAL PRIMARY KEY,
    type VARCHAR(30) NOT NULL,
    code VARCHAR(50),
    name VARCHAR(150) NOT NULL,
    normalized_name VARCHAR(150) NOT NULL,
    country_code VARCHAR(10),
    parent_id BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_order INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_location_parent FOREIGN KEY (parent_id) REFERENCES location_references(id) ON DELETE RESTRICT,
    CONSTRAINT uk_location_references_type_code UNIQUE (type, code)
)^^^

CREATE INDEX IF NOT EXISTS idx_location_references_norm ON location_references(normalized_name)^^^
CREATE INDEX IF NOT EXISTS idx_location_references_parent ON location_references(parent_id)^^^
CREATE INDEX IF NOT EXISTS idx_location_references_country ON location_references(country_code)^^^
CREATE INDEX IF NOT EXISTS idx_location_references_active_type ON location_references(is_active, type)^^^

ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS category_id BIGINT^^^
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS location_id BIGINT^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_category_id ON job_postings(category_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_postings_location_id ON job_postings(location_id)^^^

-- Top-level and Child Categories Seed Data
INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
VALUES 
    ('Technology & IT', 'technology', 'Software engineering, cloud infrastructure, AI, and IT operations', NULL, TRUE, 1),
    ('Product & Design', 'product-design', 'Product management, user experience design, and research', NULL, TRUE, 2),
    ('Sales & Marketing', 'sales-marketing', 'Enterprise sales, growth marketing, branding, and customer acquisition', NULL, TRUE, 3),
    ('Operations & Finance', 'operations-finance', 'Corporate finance, human resources, accounting, and legal operations', NULL, TRUE, 4),
    ('Healthcare & Life Sciences', 'healthcare-lifesciences', 'Clinical healthcare, biotechnology, medical research, and pharmaceuticals', NULL, TRUE, 5)
ON CONFLICT (slug) DO UPDATE 
SET name = EXCLUDED.name, description = EXCLUDED.description, is_active = EXCLUDED.is_active, display_order = EXCLUDED.display_order^^^

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Software Development', 'software-development', 'Frontend, backend, mobile, and full-stack software development', id, TRUE, 1
FROM job_categories WHERE slug = 'technology'
ON CONFLICT (slug) DO NOTHING^^^

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Cloud & DevOps', 'cloud-devops', 'Site reliability engineering, Kubernetes, CI/CD, and multi-cloud operations', id, TRUE, 2
FROM job_categories WHERE slug = 'technology'
ON CONFLICT (slug) DO NOTHING^^^

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Data Science & AI', 'data-ai', 'Machine learning, generative AI, data engineering, and business analytics', id, TRUE, 3
FROM job_categories WHERE slug = 'technology'
ON CONFLICT (slug) DO NOTHING^^^

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Product Management', 'product-management', 'Product strategy, technical product management, roadmap leadership', id, TRUE, 1
FROM job_categories WHERE slug = 'product-design'
ON CONFLICT (slug) DO NOTHING^^^

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'UI/UX Design', 'ui-ux-design', 'Design systems, user interface prototyping, usability research', id, TRUE, 2
FROM job_categories WHERE slug = 'product-design'
ON CONFLICT (slug) DO NOTHING^^^

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Sales & Business Development', 'sales-business-dev', 'Enterprise account executives, SDRs, and strategic partnerships', id, TRUE, 1
FROM job_categories WHERE slug = 'sales-marketing'
ON CONFLICT (slug) DO NOTHING^^^

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Finance & Accounting', 'finance-accounting', 'Corporate FP&A, accounting, auditing, and financial strategy', id, TRUE, 1
FROM job_categories WHERE slug = 'operations-finance'
ON CONFLICT (slug) DO NOTHING^^^

INSERT INTO job_categories (name, slug, description, parent_id, is_active, display_order)
SELECT 'Human Resources & Talent', 'human-resources', 'Talent acquisition, total rewards, people operations, HRBP', id, TRUE, 2
FROM job_categories WHERE slug = 'operations-finance'
ON CONFLICT (slug) DO NOTHING^^^

UPDATE skills s
SET category_id = (SELECT id FROM job_categories WHERE slug = 'software-development')
WHERE LOWER(s.name) IN ('java', 'spring boot', 'javascript', 'typescript', 'c++', 'c#', '.net', 'react', 'angular', 'vue.js', 'next.js', 'go', 'rest apis', 'microservices')
  AND s.category_id IS NULL^^^

UPDATE skills s
SET category_id = (SELECT id FROM job_categories WHERE slug = 'cloud-devops')
WHERE LOWER(s.name) IN ('aws', 'docker', 'kubernetes', 'linux', 'terraform', 'ci/cd', 'git')
  AND s.category_id IS NULL^^^

UPDATE skills s
SET category_id = (SELECT id FROM job_categories WHERE slug = 'data-ai')
WHERE LOWER(s.name) IN ('python', 'data analysis', 'machine learning', 'sql', 'postgresql', 'mysql', 'redis', 'mongodb')
  AND s.category_id IS NULL^^^

UPDATE skills s
SET category_id = (SELECT id FROM job_categories WHERE slug = 'ui-ux-design')
WHERE LOWER(s.name) IN ('figma', 'tailwind css')
  AND s.category_id IS NULL^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'k8s', 'k8s' FROM skills s WHERE LOWER(s.name) = 'kubernetes'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'postgres', 'postgres' FROM skills s WHERE LOWER(s.name) = 'postgresql'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'pgsql', 'pgsql' FROM skills s WHERE LOWER(s.name) = 'postgresql'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'js', 'js' FROM skills s WHERE LOWER(s.name) = 'javascript'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'ts', 'ts' FROM skills s WHERE LOWER(s.name) = 'typescript'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'reactjs', 'reactjs' FROM skills s WHERE LOWER(s.name) = 'react'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'nodejs', 'nodejs' FROM skills s WHERE LOWER(s.name) = 'node.js'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'springboot', 'springboot' FROM skills s WHERE LOWER(s.name) = 'spring boot'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'py', 'py' FROM skills s WHERE LOWER(s.name) = 'python'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'golang', 'golang' FROM skills s WHERE LOWER(s.name) IN ('go', 'golang') LIMIT 1
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias)
SELECT s.id, 'amazon web services', 'amazon web services' FROM skills s WHERE LOWER(s.name) = 'aws'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
VALUES 
    ('GLOBAL', 'REMOTE', 'Remote / Anywhere', 'remote / anywhere', 'REMOTE', NULL, TRUE, 0),
    ('COUNTRY', 'IN', 'India', 'india', 'IN', NULL, TRUE, 1),
    ('COUNTRY', 'US', 'United States', 'united states', 'US', NULL, TRUE, 2),
    ('COUNTRY', 'GB', 'United Kingdom', 'united kingdom', 'GB', NULL, TRUE, 3),
    ('COUNTRY', 'SG', 'Singapore', 'singapore', 'SG', NULL, TRUE, 4),
    ('COUNTRY', 'AE', 'United Arab Emirates', 'united arab emirates', 'AE', NULL, TRUE, 5)
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'KA', 'Karnataka', 'karnataka', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'MH', 'Maharashtra', 'maharashtra', 'IN', id, TRUE, 2
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'TS', 'Telangana', 'telangana', 'IN', id, TRUE, 3
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'DL', 'Delhi NCR', 'delhi ncr', 'IN', id, TRUE, 4
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'TN', 'Tamil Nadu', 'tamil nadu', 'IN', id, TRUE, 5
FROM location_references WHERE code = 'IN' AND type = 'COUNTRY'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'BLR', 'Bengaluru', 'bengaluru', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'KA' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'BOM', 'Mumbai', 'mumbai', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'MH' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'PNQ', 'Pune', 'pune', 'IN', id, TRUE, 2
FROM location_references WHERE code = 'MH' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'HYD', 'Hyderabad', 'hyderabad', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'TS' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'DEL', 'New Delhi', 'new delhi', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'DL' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'MAA', 'Chennai', 'chennai', 'IN', id, TRUE, 1
FROM location_references WHERE code = 'TN' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'CA', 'California', 'california', 'US', id, TRUE, 1
FROM location_references WHERE code = 'US' AND type = 'COUNTRY'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'NY', 'New York', 'new york', 'US', id, TRUE, 2
FROM location_references WHERE code = 'US' AND type = 'COUNTRY'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'STATE', 'WA', 'Washington', 'washington', 'US', id, TRUE, 3
FROM location_references WHERE code = 'US' AND type = 'COUNTRY'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'SFO', 'San Francisco', 'san francisco', 'US', id, TRUE, 1
FROM location_references WHERE code = 'CA' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'NYC', 'New York City', 'new york city', 'US', id, TRUE, 1
FROM location_references WHERE code = 'NY' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

INSERT INTO location_references (type, code, name, normalized_name, country_code, parent_id, is_active, display_order)
SELECT 'CITY', 'SEA', 'Seattle', 'seattle', 'US', id, TRUE, 1
FROM location_references WHERE code = 'WA' AND type = 'STATE'
ON CONFLICT (type, code) DO NOTHING^^^

UPDATE job_postings j
SET category_id = c.id
FROM job_categories c
WHERE j.category_id IS NULL
  AND c.parent_id IS NULL
  AND LOWER(j.department) = LOWER(c.name)^^^

UPDATE job_postings j
SET location_id = l.id
FROM location_references l
WHERE j.location_id IS NULL
  AND l.type = 'CITY'
  AND LOWER(j.location) LIKE '%' || LOWER(l.name) || '%'^^^

-- ==============================================================================
-- MODULE 29: JOB AUTHENTICITY, RISK ASSESSMENT, FRAUD REPORTING & COMPLIANCE
-- ==============================================================================

CREATE TABLE IF NOT EXISTS job_risk_assessments (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    rule_set_version VARCHAR(50) NOT NULL DEFAULT 'v1.0',
    assessment_timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    trigger_reason VARCHAR(255),
    risk_level VARCHAR(50) NOT NULL,
    risk_score INT NOT NULL DEFAULT 0,
    requires_review BOOLEAN NOT NULL DEFAULT FALSE,
    triggered_rules_json TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'EVALUATED',
    is_overridden BOOLEAN NOT NULL DEFAULT FALSE,
    overridden_by VARCHAR(255),
    override_reason VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_job_id ON job_risk_assessments(job_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_risk_level ON job_risk_assessments(risk_level)^^^
CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_requires_review ON job_risk_assessments(requires_review)^^^
CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_status ON job_risk_assessments(status)^^^
CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_timestamp ON job_risk_assessments(assessment_timestamp DESC)^^^

CREATE TABLE IF NOT EXISTS job_fraud_reports (
    id BIGSERIAL PRIMARY KEY,
    report_code VARCHAR(64) NOT NULL UNIQUE,
    job_id BIGINT NOT NULL,
    reporter_user_id BIGINT,
    reporter_email VARCHAR(255),
    category VARCHAR(100) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    evidence_url VARCHAR(1000),
    status VARCHAR(50) NOT NULL DEFAULT 'SUBMITTED',
    assigned_to VARCHAR(255),
    resolution_category VARCHAR(100),
    reviewer_notes VARCHAR(2000),
    resolved_by VARCHAR(255),
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_job_id ON job_fraud_reports(job_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_reporter_user_id ON job_fraud_reports(reporter_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_status ON job_fraud_reports(status)^^^
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_category ON job_fraud_reports(category)^^^
CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_created_at ON job_fraud_reports(created_at DESC)^^^

CREATE TABLE IF NOT EXISTS employer_verification_requests (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    user_id BIGINT,
    company_name VARCHAR(255),
    business_registration_number VARCHAR(100),
    official_website VARCHAR(500),
    official_email VARCHAR(255),
    contact_phone VARCHAR(50),
    document_url VARCHAR(1000),
    document_type VARCHAR(100),
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW',
    reviewed_by VARCHAR(255),
    review_notes VARCHAR(2000),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS company_id BIGINT^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS user_id BIGINT^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS company_name VARCHAR(255)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS business_registration_number VARCHAR(100)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS official_website VARCHAR(500)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS official_email VARCHAR(255)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS contact_phone VARCHAR(50)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS document_url VARCHAR(1000)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS document_type VARCHAR(100)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS status VARCHAR(50) DEFAULT 'PENDING_REVIEW'^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS reviewed_by VARCHAR(255)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS review_notes VARCHAR(2000)^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMP WITH TIME ZONE^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP^^^
ALTER TABLE employer_verification_requests ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP^^^

CREATE INDEX IF NOT EXISTS idx_emp_verif_req_company_id ON employer_verification_requests(company_id)^^^
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_user_id ON employer_verification_requests(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_status ON employer_verification_requests(status)^^^
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_created_at ON employer_verification_requests(created_at DESC)^^^

-- ====================================================================
-- Additional Module Migrations (V85_1 to V141_1)
-- Auto-merged for complete JPA Entity coverage and schema validation
-- ====================================================================

-- --------------------------------------------------------------------
-- Migration: V85_1__bulk_job_import_export_and_batch_tracking.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS bulk_job_batches (
    id BIGSERIAL PRIMARY KEY,
    batch_reference VARCHAR(64) NOT NULL UNIQUE,
    operation_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    import_mode VARCHAR(50) NOT NULL DEFAULT 'VALIDATE_ONLY',
    company_id BIGINT,
    user_id BIGINT,
    actor_email VARCHAR(255),
    original_file_name VARCHAR(255),
    file_size_bytes BIGINT DEFAULT 0,
    total_rows INT NOT NULL DEFAULT 0,
    valid_rows INT NOT NULL DEFAULT 0,
    invalid_rows INT NOT NULL DEFAULT 0,
    duplicate_rows INT NOT NULL DEFAULT 0,
    processed_rows INT NOT NULL DEFAULT 0,
    success_rows INT NOT NULL DEFAULT 0,
    failed_rows INT NOT NULL DEFAULT 0,
    skipped_rows INT NOT NULL DEFAULT 0,
    summary_json TEXT,
    error_message TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_ref ON bulk_job_batches(batch_reference)^^^

CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_company ON bulk_job_batches(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_user ON bulk_job_batches(user_id)^^^

CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_status ON bulk_job_batches(status)^^^

CREATE INDEX IF NOT EXISTS idx_bulk_job_batches_created_at ON bulk_job_batches(created_at DESC)^^^

CREATE TABLE IF NOT EXISTS bulk_job_row_results (
    id BIGSERIAL PRIMARY KEY,
    batch_id BIGINT NOT NULL,
    row_number INT NOT NULL,
    job_title VARCHAR(255),
    status VARCHAR(50) NOT NULL,
    duplicate_match_level VARCHAR(50) NOT NULL DEFAULT 'NONE',
    duplicate_reason VARCHAR(1000),
    created_job_id BIGINT,
    validation_errors_json TEXT,
    warnings_json TEXT,
    raw_data_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_bulk_job_rows_batch_id ON bulk_job_row_results(batch_id)^^^

CREATE INDEX IF NOT EXISTS idx_bulk_job_rows_status ON bulk_job_row_results(status)^^^

CREATE INDEX IF NOT EXISTS idx_bulk_job_rows_created_job ON bulk_job_row_results(created_job_id)^^^

-- --------------------------------------------------------------------
-- Migration: V86_1__job_sharing_seo_and_syndication.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS job_syndication_publications (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    company_id BIGINT,
    provider VARCHAR(64) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    external_job_id VARCHAR(255),
    external_url VARCHAR(1000),
    feed_export_count INT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 5,
    last_synced_at TIMESTAMP WITH TIME ZONE,
    last_attempt_at TIMESTAMP WITH TIME ZONE,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    error_message TEXT,
    payload_snapshot_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_job_syndication_provider UNIQUE (job_id, provider)
)^^^

CREATE INDEX IF NOT EXISTS idx_job_syndication_job_id ON job_syndication_publications(job_id)^^^

CREATE INDEX IF NOT EXISTS idx_job_syndication_company_id ON job_syndication_publications(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_job_syndication_provider_status ON job_syndication_publications(provider, status)^^^

CREATE INDEX IF NOT EXISTS idx_job_syndication_created_at ON job_syndication_publications(created_at DESC)^^^

-- --------------------------------------------------------------------
-- Migration: V87_1__jobs_audit_history_and_observability.sql
-- --------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_audit_target_id ON super_admin_audit_logs(target_id)^^^

CREATE INDEX IF NOT EXISTS idx_audit_target_tenant ON super_admin_audit_logs(target_id, tenant_id)^^^

-- --------------------------------------------------------------------
-- Migration: V88_1__advanced_recruitment_workflows_screening_and_hiring_collaboration.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS job_screening_criteria (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    version INT NOT NULL DEFAULT 1,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    minimum_passing_score NUMERIC(5, 2) DEFAULT 70.0,
    is_weighted BOOLEAN DEFAULT TRUE,
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_job_screening_criteria_job_version UNIQUE (job_id, version)
)^^^

CREATE INDEX IF NOT EXISTS idx_jsc_job_id ON job_screening_criteria(job_id)^^^

CREATE INDEX IF NOT EXISTS idx_jsc_company_id ON job_screening_criteria(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_jsc_job_active ON job_screening_criteria(job_id, is_active)^^^

CREATE TABLE IF NOT EXISTS job_screening_criterion_items (
    id BIGSERIAL PRIMARY KEY,
    criteria_id BIGINT NOT NULL REFERENCES job_screening_criteria(id) ON DELETE CASCADE,
    name VARCHAR(200) NOT NULL,
    category VARCHAR(50) NOT NULL,
    description VARCHAR(1000),
    evaluation_instructions VARCHAR(2000),
    is_required BOOLEAN DEFAULT FALSE,
    weight INT DEFAULT 20,
    min_score INT DEFAULT 1,
    max_score INT DEFAULT 5,
    rule_type VARCHAR(50) DEFAULT 'RATING_SCALE',
    display_order INT DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_jsci_criteria_id ON job_screening_criterion_items(criteria_id)^^^

CREATE TABLE IF NOT EXISTS application_screening_assessments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    reviewer_id BIGINT NOT NULL REFERENCES users(id),
    reviewer_name VARCHAR(150),
    reviewer_email VARCHAR(150),
    criteria_version INT NOT NULL DEFAULT 1,
    status VARCHAR(50) NOT NULL DEFAULT 'NOT_STARTED',
    total_score NUMERIC(5, 2),
    passed_criteria_count INT DEFAULT 0,
    failed_criteria_count INT DEFAULT 0,
    is_qualified BOOLEAN DEFAULT FALSE,
    recommendation VARCHAR(50),
    summary_notes TEXT,
    is_second_review_requested BOOLEAN DEFAULT FALSE,
    second_reviewer_id BIGINT REFERENCES users(id),
    submitted_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_asa_app_id ON application_screening_assessments(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_asa_job_id ON application_screening_assessments(job_id)^^^

CREATE INDEX IF NOT EXISTS idx_asa_company_id ON application_screening_assessments(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_asa_reviewer_id ON application_screening_assessments(reviewer_id)^^^

CREATE INDEX IF NOT EXISTS idx_asa_status ON application_screening_assessments(status)^^^

CREATE TABLE IF NOT EXISTS application_screening_item_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id BIGINT NOT NULL REFERENCES application_screening_assessments(id) ON DELETE CASCADE,
    criterion_item_id BIGINT REFERENCES job_screening_criterion_items(id) ON DELETE SET NULL,
    criterion_name VARCHAR(200) NOT NULL,
    category VARCHAR(50),
    score INT,
    passed BOOLEAN DEFAULT TRUE,
    notes VARCHAR(2000)
)^^^

CREATE INDEX IF NOT EXISTS idx_asia_assessment_id ON application_screening_item_assessments(assessment_id)^^^

CREATE TABLE IF NOT EXISTS hiring_decisions (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    decision_maker_id BIGINT NOT NULL REFERENCES users(id),
    decision_maker_name VARCHAR(150),
    decision VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW',
    recommendation VARCHAR(50),
    rationale VARCHAR(2000),
    notes TEXT,
    requires_approval BOOLEAN DEFAULT FALSE,
    approval_status VARCHAR(50) DEFAULT 'NOT_REQUIRED',
    approver_id BIGINT REFERENCES users(id),
    approver_name VARCHAR(150),
    approval_notes VARCHAR(1000),
    approved_at TIMESTAMP,
    is_override BOOLEAN DEFAULT FALSE,
    override_reason VARCHAR(1000),
    original_decision VARCHAR(50),
    override_actor_id BIGINT REFERENCES users(id),
    decided_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_hd_app_id ON hiring_decisions(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_hd_job_id ON hiring_decisions(job_id)^^^

CREATE INDEX IF NOT EXISTS idx_hd_company_id ON hiring_decisions(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_hd_decision ON hiring_decisions(decision)^^^

CREATE INDEX IF NOT EXISTS idx_hd_approval_status ON hiring_decisions(approval_status)^^^

CREATE TABLE IF NOT EXISTS recruitment_task_assignments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    assignee_id BIGINT NOT NULL REFERENCES users(id),
    assignee_name VARCHAR(150),
    assignee_role VARCHAR(50) NOT NULL,
    task_type VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    due_at TIMESTAMP,
    completed_at TIMESTAMP,
    assigned_by_user_id BIGINT REFERENCES users(id),
    notes VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rta_app_id ON recruitment_task_assignments(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_rta_assignee_id ON recruitment_task_assignments(assignee_id)^^^

CREATE INDEX IF NOT EXISTS idx_rta_company_id ON recruitment_task_assignments(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_rta_status ON recruitment_task_assignments(status)^^^

CREATE INDEX IF NOT EXISTS idx_rta_due_at ON recruitment_task_assignments(due_at)^^^

-- --------------------------------------------------------------------
-- Migration: V89_1__job_benefits_and_custom_fields.sql
-- --------------------------------------------------------------------
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS benefits VARCHAR(2000)^^^

ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS custom_fields TEXT^^^

-- --------------------------------------------------------------------
-- Migration: V90_1__job_database_integrity_and_tenant_security.sql
-- --------------------------------------------------------------------
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_postings_category'
    ) THEN
        ALTER TABLE job_postings 
            ADD CONSTRAINT fk_job_postings_category 
            FOREIGN KEY (category_id) REFERENCES job_categories(id) ON DELETE SET NULL;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_postings_location'
    ) THEN
        ALTER TABLE job_postings 
            ADD CONSTRAINT fk_job_postings_location 
            FOREIGN KEY (location_id) REFERENCES location_references(id) ON DELETE SET NULL;
    END IF;
END $$^^^

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_job_postings_counts_non_negative'
    ) THEN
        ALTER TABLE job_postings
            ADD CONSTRAINT chk_job_postings_counts_non_negative
            CHECK (
                COALESCE(applications_count, 0) >= 0 AND
                COALESCE(views_count, 0) >= 0 AND
                COALESCE(saved_count, 0) >= 0
            );
    END IF;
END $$^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_comp_id_status ON job_postings (company_id, id, status)^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_user_id_status ON job_postings (user_id, id, status)^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_tenant_recruiter ON job_postings (company_id, assigned_recruiter_id, status)^^^

-- --------------------------------------------------------------------
-- Migration: V91_1__recruitment_domain_foundation_and_integrity.sql
-- --------------------------------------------------------------------
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS company_id BIGINT^^^

ALTER TABLE interviews ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1^^^

DO $$
BEGIN
    UPDATE interviews i
    SET company_id = ja.company_id
    FROM job_applications ja
    WHERE i.application_id = ja.id
      AND i.company_id IS NULL
      AND ja.company_id IS NOT NULL;
END $$^^^

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_interviews_company'
    ) THEN
        ALTER TABLE interviews
            ADD CONSTRAINT fk_interviews_company
            FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE;
    END IF;
END $$^^^

CREATE INDEX IF NOT EXISTS idx_interviews_company_id ON interviews(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_interviews_comp_status ON interviews(company_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_interviews_comp_scheduled ON interviews(company_id, scheduled_at)^^^

CREATE INDEX IF NOT EXISTS idx_interviews_comp_app_id ON interviews(company_id, application_id)^^^

CREATE TABLE IF NOT EXISTS job_offers (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    base_salary NUMERIC(15, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    variable_compensation NUMERIC(15, 2) DEFAULT 0.00,
    equity_grant_details VARCHAR(1000),
    sign_on_bonus NUMERIC(15, 2) DEFAULT 0.00,
    benefits_summary TEXT,
    special_conditions TEXT,
    offer_letter_document_id BIGINT,
    extended_at TIMESTAMP WITHOUT TIME ZONE,
    expiration_date TIMESTAMP WITHOUT TIME ZONE,
    decision_date TIMESTAMP WITHOUT TIME ZONE,
    created_by_user_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_offers_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_creator FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_job_offers_base_salary_non_negative CHECK (base_salary >= 0),
    CONSTRAINT chk_job_offers_var_comp_non_negative CHECK (variable_compensation IS NULL OR variable_compensation >= 0),
    CONSTRAINT chk_job_offers_sign_on_non_negative CHECK (sign_on_bonus IS NULL OR sign_on_bonus >= 0)
)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_app_id ON job_offers(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_job_id ON job_offers(job_id)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_company_id ON job_offers(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_candidate_id ON job_offers(candidate_id)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_comp_status ON job_offers(company_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_comp_exp ON job_offers(company_id, expiration_date)^^^

CREATE TABLE IF NOT EXISTS offer_terms (
    id BIGSERIAL PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    term_category VARCHAR(50) NOT NULL,
    term_key VARCHAR(100) NOT NULL,
    term_value TEXT NOT NULL,
    is_taxable BOOLEAN DEFAULT TRUE,
    display_order INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_offer_terms_offer FOREIGN KEY (offer_id) REFERENCES job_offers(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_offer_terms_offer_id ON offer_terms(offer_id)^^^

CREATE TABLE IF NOT EXISTS offer_negotiations (
    id BIGSERIAL PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    round_number INT NOT NULL DEFAULT 1,
    counter_base_salary NUMERIC(15, 2),
    counter_currency VARCHAR(10),
    candidate_notes TEXT,
    employer_response TEXT,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING_REVIEW',
    submitted_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_offer_neg_offer FOREIGN KEY (offer_id) REFERENCES job_offers(id) ON DELETE CASCADE,
    CONSTRAINT fk_offer_neg_user FOREIGN KEY (submitted_by_user_id) REFERENCES users(id) ON DELETE RESTRICT
)^^^

CREATE INDEX IF NOT EXISTS idx_offer_neg_offer_id ON offer_negotiations(offer_id)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1^^^

CREATE UNIQUE INDEX IF NOT EXISTS uk_active_job_application 
    ON job_applications (job_id, user_id) 
    WHERE status NOT IN ('REJECTED', 'WITHDRAWN', 'HIRED', 'ARCHIVED') 
      AND job_id IS NOT NULL 
      AND user_id IS NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_job_applications_cooldown_check 
    ON job_applications (job_id, user_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_job_applications_comp_user 
    ON job_applications (company_id, user_id)^^^

-- --------------------------------------------------------------------
-- Migration: V92_1__recruitment_application_submission_and_cooldown.sql
-- --------------------------------------------------------------------
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_name_snapshot VARCHAR(200)^^^

ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_email_snapshot VARCHAR(255)^^^

ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS candidate_phone_snapshot VARCHAR(50)^^^

ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS rejected_at TIMESTAMP WITHOUT TIME ZONE^^^

DO $$
BEGIN
    UPDATE job_applications ja
    SET rejected_at = COALESCE(ja.updated_at, ja.created_at, CURRENT_TIMESTAMP)
    WHERE ja.status = 'REJECTED'
      AND ja.rejected_at IS NULL;
END $$^^^

DO $$
BEGIN
    UPDATE job_applications ja
    SET candidate_name_snapshot = COALESCE(u.name, TRIM(CONCAT(COALESCE(u.first_name, ''), ' ', COALESCE(u.last_name, '')))),
        candidate_email_snapshot = u.email,
        candidate_phone_snapshot = u.phone
    FROM users u
    WHERE ja.user_id = u.id
      AND ja.candidate_email_snapshot IS NULL;
END $$^^^

CREATE INDEX IF NOT EXISTS idx_job_applications_cooldown_rejected 
    ON job_applications (job_id, user_id, rejected_at DESC) 
    WHERE status = 'REJECTED'^^^

-- --------------------------------------------------------------------
-- Migration: V93_1__recruitment_document_and_evidence_management.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS application_documents (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_document_id BIGINT REFERENCES user_documents(id) ON DELETE SET NULL,
    document_category VARCHAR(50) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_reference VARCHAR(500) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    file_checksum VARCHAR(64),
    verification_status VARCHAR(50) NOT NULL DEFAULT 'UNVERIFIED',
    verified_by_user_id BIGINT REFERENCES users(id),
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    verification_notes VARCHAR(1000),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_app_docs_app_id ON application_documents(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_app_docs_company_id ON application_documents(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_app_docs_candidate_id ON application_documents(candidate_id)^^^

CREATE INDEX IF NOT EXISTS idx_app_docs_category ON application_documents(document_category)^^^

CREATE INDEX IF NOT EXISTS idx_app_docs_verif_status ON application_documents(verification_status)^^^

-- --------------------------------------------------------------------
-- Migration: V94_1__interview_planning_and_interviewer_assignment.sql
-- --------------------------------------------------------------------
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS plan_id BIGINT^^^

ALTER TABLE interviews ADD COLUMN IF NOT EXISTS plan_round_id BIGINT^^^

CREATE TABLE IF NOT EXISTS interview_plans (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_interview_plans_company_id ON interview_plans(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_interview_plans_job_id ON interview_plans(job_id)^^^

CREATE INDEX IF NOT EXISTS idx_interview_plans_status ON interview_plans(status)^^^

CREATE TABLE IF NOT EXISTS interview_plan_rounds (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES interview_plans(id) ON DELETE CASCADE,
    round_name VARCHAR(100) NOT NULL,
    round_type VARCHAR(30) NOT NULL,
    sequence_order INTEGER NOT NULL,
    expected_duration_minutes INTEGER NOT NULL DEFAULT 60,
    is_required BOOLEAN NOT NULL DEFAULT TRUE,
    objective VARCHAR(1000),
    evaluation_template_key VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_plan_rounds_plan_id ON interview_plan_rounds(plan_id)^^^

CREATE INDEX IF NOT EXISTS idx_plan_rounds_order ON interview_plan_rounds(plan_id, sequence_order)^^^

CREATE TABLE IF NOT EXISTS interview_assignments (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    interviewer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    role VARCHAR(30) NOT NULL DEFAULT 'PANEL_MEMBER',
    status VARCHAR(30) NOT NULL DEFAULT 'ASSIGNED',
    assigned_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    notes VARCHAR(1000),
    reassignment_reason VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_interview_assignment UNIQUE (interview_id, interviewer_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_interview_assign_interview_id ON interview_assignments(interview_id)^^^

CREATE INDEX IF NOT EXISTS idx_interview_assign_interviewer_id ON interview_assignments(interviewer_id)^^^

CREATE INDEX IF NOT EXISTS idx_interview_assign_company_id ON interview_assignments(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_interviews_plan_id ON interviews(plan_id)^^^

CREATE INDEX IF NOT EXISTS idx_interviews_plan_round_id ON interviews(plan_round_id)^^^

-- --------------------------------------------------------------------
-- Migration: V95_1__interview_scheduling_availability_and_conflict_detection.sql
-- --------------------------------------------------------------------
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS timezone VARCHAR(50) DEFAULT 'UTC'^^^

ALTER TABLE interviews ADD COLUMN IF NOT EXISTS cancellation_reason VARCHAR(1000)^^^

ALTER TABLE interview_status_history ADD COLUMN IF NOT EXISTS reason VARCHAR(1000)^^^

CREATE INDEX IF NOT EXISTS idx_interviews_scheduled_tz ON interviews(scheduled_at, timezone)^^^

-- --------------------------------------------------------------------
-- Migration: V96_1__calendar_integration_and_webhook_reliability.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS calendar_webhook_deliveries (
    id BIGSERIAL PRIMARY KEY,
    provider VARCHAR(30) NOT NULL,
    delivery_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(100),
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    signature_verified BOOLEAN NOT NULL DEFAULT FALSE,
    payload_summary VARCHAR(1000),
    error_message VARCHAR(1000),
    received_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cal_webhook_provider_delivery UNIQUE (provider, delivery_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_cal_webhook_status ON calendar_webhook_deliveries(status)^^^

CREATE INDEX IF NOT EXISTS idx_cal_webhook_received_at ON calendar_webhook_deliveries(received_at)^^^

-- --------------------------------------------------------------------
-- Migration: V97_1__interview_evaluation_scorecards_and_feedback.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS scorecards (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    round_type VARCHAR(50) NOT NULL,
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_scorecard_company_title_version UNIQUE (company_id, title, version)
)^^^

CREATE INDEX IF NOT EXISTS idx_scorecards_company_id ON scorecards(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_scorecards_round_type ON scorecards(round_type)^^^

CREATE INDEX IF NOT EXISTS idx_scorecards_status ON scorecards(status)^^^

CREATE TABLE IF NOT EXISTS scorecard_criteria (
    id BIGSERIAL PRIMARY KEY,
    scorecard_id BIGINT NOT NULL REFERENCES scorecards(id) ON DELETE CASCADE,
    category VARCHAR(50) NOT NULL,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(2000),
    rating_scale_min INT NOT NULL DEFAULT 1,
    rating_scale_max INT NOT NULL DEFAULT 5,
    evaluation_guidance TEXT,
    is_required BOOLEAN NOT NULL DEFAULT TRUE,
    requires_written_evidence BOOLEAN NOT NULL DEFAULT FALSE,
    min_evidence_length INT NOT NULL DEFAULT 0,
    sequence_order INT NOT NULL DEFAULT 0,
    weight NUMERIC(3, 2) NOT NULL DEFAULT 1.00,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_scorecard_criteria_scorecard_id ON scorecard_criteria(scorecard_id)^^^

CREATE INDEX IF NOT EXISTS idx_scorecard_criteria_order ON scorecard_criteria(scorecard_id, sequence_order)^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS scorecard_id BIGINT^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS scorecard_version INT DEFAULT 1^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS status VARCHAR(30) DEFAULT 'SUBMITTED'^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS is_locked BOOLEAN DEFAULT TRUE^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS strengths VARCHAR(2000)^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS weaknesses_or_concerns VARCHAR(2000)^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS criterion_responses_json TEXT^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS reopened_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS reopened_by_user_id BIGINT^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS reopen_reason VARCHAR(1000)^^^

ALTER TABLE interview_evaluations ADD COLUMN IF NOT EXISTS version BIGINT DEFAULT 1^^^

CREATE INDEX IF NOT EXISTS idx_interview_evaluations_status ON interview_evaluations(status)^^^

CREATE TABLE IF NOT EXISTS interview_evaluation_history (
    id BIGSERIAL PRIMARY KEY,
    evaluation_id BIGINT NOT NULL REFERENCES interview_evaluations(id) ON DELETE CASCADE,
    interview_id BIGINT NOT NULL REFERENCES interviews(id) ON DELETE CASCADE,
    interviewer_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    version INT NOT NULL,
    technical_score INT,
    communication_score INT,
    problem_solving_score INT,
    system_design_score INT,
    overall_score NUMERIC(3, 1),
    recommendation VARCHAR(30),
    feedback VARCHAR(2000),
    criterion_responses_json TEXT,
    strengths VARCHAR(2000),
    weaknesses_or_concerns VARCHAR(2000),
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    superseded_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    superseded_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reopen_reason VARCHAR(1000)
)^^^

CREATE INDEX IF NOT EXISTS idx_eval_history_eval_id ON interview_evaluation_history(evaluation_id)^^^

CREATE INDEX IF NOT EXISTS idx_eval_history_interview_id ON interview_evaluation_history(interview_id)^^^

-- --------------------------------------------------------------------
-- Migration: V98_1__hiring_decisions_and_approval_workflow.sql
-- --------------------------------------------------------------------
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS workflow_status VARCHAR(50) DEFAULT 'PENDING_APPROVAL'^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS decision_type VARCHAR(50)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS submitted_by_user_id BIGINT REFERENCES users(id)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS is_superseded BOOLEAN NOT NULL DEFAULT FALSE^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS superseded_by_id BIGINT REFERENCES hiring_decisions(id)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS superseded_decision_id BIGINT REFERENCES hiring_decisions(id)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_salary NUMERIC(15,2)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_currency VARCHAR(10)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS recommended_title VARCHAR(150)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS evidence_summary TEXT^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS aggregate_evaluation_score NUMERIC(4,2)^^^

ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS consensus_recommendation VARCHAR(50)^^^

CREATE INDEX IF NOT EXISTS idx_hd_workflow_status ON hiring_decisions(workflow_status)^^^

CREATE INDEX IF NOT EXISTS idx_hd_is_superseded ON hiring_decisions(is_superseded)^^^

CREATE TABLE IF NOT EXISTS hiring_decision_actions (
    id BIGSERIAL PRIMARY KEY,
    decision_id BIGINT NOT NULL REFERENCES hiring_decisions(id) ON DELETE CASCADE,
    action_type VARCHAR(50) NOT NULL,
    actor_id BIGINT NOT NULL REFERENCES users(id),
    actor_name VARCHAR(150),
    actor_email VARCHAR(255),
    actor_role VARCHAR(50),
    previous_status VARCHAR(50),
    new_status VARCHAR(50),
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_hda_decision_id ON hiring_decision_actions(decision_id)^^^

CREATE INDEX IF NOT EXISTS idx_hda_actor_id ON hiring_decision_actions(actor_id)^^^

CREATE INDEX IF NOT EXISTS idx_hda_created_at ON hiring_decision_actions(created_at)^^^

-- --------------------------------------------------------------------
-- Migration: V99_1__job_offers_compensation_and_approvals.sql
-- --------------------------------------------------------------------
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS decision_id BIGINT REFERENCES hiring_decisions(id)^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS pay_period VARCHAR(30) DEFAULT 'ANNUAL'^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS proposed_start_date TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS employment_type VARCHAR(50) DEFAULT 'FULL_TIME'^^^

DO $$
BEGIN
    IF EXISTS (
        SELECT 1 FROM information_schema.columns 
        WHERE table_name = 'job_offers' 
          AND column_name = 'proposed_start_date' 
          AND data_type = 'date'
    ) THEN
        ALTER TABLE job_offers ALTER COLUMN proposed_start_date TYPE TIMESTAMP WITHOUT TIME ZONE USING proposed_start_date::timestamp;
    END IF;
END $$^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS requires_approval BOOLEAN DEFAULT TRUE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS approver_id BIGINT REFERENCES users(id)^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS approver_name VARCHAR(150)^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS approval_notes TEXT^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS requires_compensation_exception BOOLEAN DEFAULT FALSE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS compensation_exception_reason TEXT^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS is_compensation_exception_approved BOOLEAN DEFAULT FALSE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS is_superseded BOOLEAN NOT NULL DEFAULT FALSE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS superseded_by_id BIGINT REFERENCES job_offers(id)^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS superseded_offer_id BIGINT REFERENCES job_offers(id)^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS submitted_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS submitted_by_user_id BIGINT REFERENCES users(id)^^^

CREATE INDEX IF NOT EXISTS idx_jo_decision_id ON job_offers(decision_id)^^^

CREATE INDEX IF NOT EXISTS idx_jo_is_superseded ON job_offers(is_superseded)^^^

CREATE INDEX IF NOT EXISTS idx_jo_status_superseded ON job_offers(status, is_superseded)^^^

CREATE TABLE IF NOT EXISTS job_offer_actions (
    id BIGSERIAL PRIMARY KEY,
    offer_id BIGINT NOT NULL REFERENCES job_offers(id) ON DELETE CASCADE,
    action_type VARCHAR(50) NOT NULL,
    actor_id BIGINT NOT NULL REFERENCES users(id),
    actor_name VARCHAR(150),
    actor_email VARCHAR(255),
    actor_role VARCHAR(50),
    previous_status VARCHAR(50),
    new_status VARCHAR(50),
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_joa_offer_id ON job_offer_actions(offer_id)^^^

CREATE INDEX IF NOT EXISTS idx_joa_actor_id ON job_offer_actions(actor_id)^^^

CREATE INDEX IF NOT EXISTS idx_joa_created_at ON job_offer_actions(created_at)^^^

-- --------------------------------------------------------------------
-- Migration: V100_1__offer_delivery_negotiation_and_acceptance.sql
-- --------------------------------------------------------------------
ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS candidate_viewed_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS candidate_view_count INT DEFAULT 0^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS accepted_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS decline_reason TEXT^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS withdrawn_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS withdrawn_by_user_id BIGINT REFERENCES users(id)^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS withdrawn_reason TEXT^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS extension_reason TEXT^^^

ALTER TABLE job_offers ADD COLUMN IF NOT EXISTS extended_by_user_id BIGINT REFERENCES users(id)^^^

CREATE INDEX IF NOT EXISTS idx_jo_candidate_viewed ON job_offers(candidate_viewed_at)^^^

CREATE INDEX IF NOT EXISTS idx_jo_accepted_at ON job_offers(accepted_at)^^^

CREATE INDEX IF NOT EXISTS idx_jo_withdrawn_at ON job_offers(withdrawn_at)^^^

ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS counter_pay_period VARCHAR(30)^^^

ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS counter_variable_compensation NUMERIC(15,2)^^^

ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS counter_sign_on_bonus NUMERIC(15,2)^^^

ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS counter_proposed_start_date TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS reviewed_by_user_id BIGINT REFERENCES users(id)^^^

ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMP WITHOUT TIME ZONE^^^

ALTER TABLE offer_negotiations ADD COLUMN IF NOT EXISTS superseded_offer_id BIGINT REFERENCES job_offers(id)^^^

CREATE INDEX IF NOT EXISTS idx_offer_neg_status ON offer_negotiations(status)^^^

CREATE INDEX IF NOT EXISTS idx_offer_neg_reviewed_by ON offer_negotiations(reviewed_by_user_id)^^^

CREATE TABLE IF NOT EXISTS offer_delivery_attempts (
    id BIGSERIAL PRIMARY KEY,
    offer_id BIGINT NOT NULL REFERENCES job_offers(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    delivery_channel VARCHAR(50) NOT NULL DEFAULT 'EMAIL',
    recipient_email VARCHAR(150) NOT NULL,
    idempotency_key VARCHAR(120) NOT NULL UNIQUE,
    status VARCHAR(40) NOT NULL DEFAULT 'REQUESTED',
    provider_message_id VARCHAR(100),
    is_resend BOOLEAN NOT NULL DEFAULT FALSE,
    attempt_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivered_timestamp TIMESTAMP WITHOUT TIME ZONE,
    error_message TEXT,
    initiated_by_user_id BIGINT NOT NULL REFERENCES users(id)
)^^^

CREATE INDEX IF NOT EXISTS idx_oda_offer_id ON offer_delivery_attempts(offer_id)^^^

CREATE INDEX IF NOT EXISTS idx_oda_company_id ON offer_delivery_attempts(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_oda_candidate_id ON offer_delivery_attempts(candidate_id)^^^

CREATE INDEX IF NOT EXISTS idx_oda_status ON offer_delivery_attempts(status)^^^

CREATE INDEX IF NOT EXISTS idx_oda_attempt_timestamp ON offer_delivery_attempts(attempt_timestamp)^^^

-- --------------------------------------------------------------------
-- Migration: V101_1__pre_hire_verification_and_hiring_confirmation.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS pre_hire_requirement_templates (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    requirement_key VARCHAR(100) NOT NULL,
    requirement_name VARCHAR(200) NOT NULL,
    category VARCHAR(60) NOT NULL,
    description TEXT,
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    evidence_required BOOLEAN NOT NULL DEFAULT TRUE,
    acceptable_document_types VARCHAR(150) DEFAULT 'PDF,PNG,JPEG',
    display_order INT DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_phrt_company_id ON pre_hire_requirement_templates(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_phrt_category ON pre_hire_requirement_templates(category)^^^

CREATE INDEX IF NOT EXISTS idx_phrt_req_key ON pre_hire_requirement_templates(requirement_key)^^^

CREATE INDEX IF NOT EXISTS idx_phrt_active ON pre_hire_requirement_templates(is_active)^^^

CREATE TABLE IF NOT EXISTS pre_hire_workflows (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL REFERENCES job_applications(id),
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    offer_id BIGINT NOT NULL REFERENCES job_offers(id),
    offer_version INT NOT NULL DEFAULT 1,
    status VARCHAR(40) NOT NULL DEFAULT 'INITIATED',
    readiness_status VARCHAR(50) NOT NULL DEFAULT 'AWAITING_CANDIDATE_SUBMISSION',
    total_cases INT DEFAULT 0,
    verified_cases INT DEFAULT 0,
    waived_cases INT DEFAULT 0,
    failed_cases INT DEFAULT 0,
    pending_cases INT DEFAULT 0,
    target_start_date DATE,
    notes TEXT,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    confirmed_at TIMESTAMP WITHOUT TIME ZONE,
    confirmed_by_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_phw_app_id ON pre_hire_workflows(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_phw_candidate_id ON pre_hire_workflows(candidate_id)^^^

CREATE INDEX IF NOT EXISTS idx_phw_company_id ON pre_hire_workflows(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_phw_offer_id ON pre_hire_workflows(offer_id)^^^

CREATE INDEX IF NOT EXISTS idx_phw_status ON pre_hire_workflows(status)^^^

CREATE INDEX IF NOT EXISTS idx_phw_readiness ON pre_hire_workflows(readiness_status)^^^

CREATE TABLE IF NOT EXISTS pre_hire_verification_cases (
    id BIGSERIAL PRIMARY KEY,
    workflow_id BIGINT NOT NULL REFERENCES pre_hire_workflows(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    template_id BIGINT REFERENCES pre_hire_requirement_templates(id),
    requirement_key VARCHAR(100) NOT NULL,
    requirement_name VARCHAR(200) NOT NULL,
    category VARCHAR(60) NOT NULL,
    description TEXT,
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    evidence_required BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(40) NOT NULL DEFAULT 'AWAITING_CANDIDATE_INFO',
    reviewer_user_id BIGINT REFERENCES users(id),
    reviewer_name VARCHAR(150),
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    review_notes TEXT,
    failure_reason TEXT,
    is_waived BOOLEAN NOT NULL DEFAULT FALSE,
    waiver_reason TEXT,
    waived_by_user_id BIGINT REFERENCES users(id),
    waived_by_name VARCHAR(150),
    waived_at TIMESTAMP WITHOUT TIME ZONE,
    candidate_notes TEXT,
    due_date DATE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_phvc_workflow_id ON pre_hire_verification_cases(workflow_id)^^^

CREATE INDEX IF NOT EXISTS idx_phvc_company_id ON pre_hire_verification_cases(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_phvc_status ON pre_hire_verification_cases(status)^^^

CREATE INDEX IF NOT EXISTS idx_phvc_category ON pre_hire_verification_cases(category)^^^

CREATE INDEX IF NOT EXISTS idx_phvc_mandatory ON pre_hire_verification_cases(is_mandatory)^^^

CREATE TABLE IF NOT EXISTS pre_hire_evidence_submissions (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES pre_hire_verification_cases(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    document_id BIGINT REFERENCES application_documents(id),
    document_name VARCHAR(255),
    document_type VARCHAR(100),
    submission_notes TEXT,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'SUBMITTED',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_phes_case_id ON pre_hire_evidence_submissions(case_id)^^^

CREATE INDEX IF NOT EXISTS idx_phes_candidate_id ON pre_hire_evidence_submissions(candidate_id)^^^

CREATE INDEX IF NOT EXISTS idx_phes_company_id ON pre_hire_evidence_submissions(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_phes_doc_id ON pre_hire_evidence_submissions(document_id)^^^

CREATE TABLE IF NOT EXISTS final_hiring_confirmations (
    id BIGSERIAL PRIMARY KEY,
    workflow_id BIGINT NOT NULL REFERENCES pre_hire_workflows(id),
    application_id BIGINT NOT NULL REFERENCES job_applications(id),
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    company_id BIGINT NOT NULL,
    offer_id BIGINT NOT NULL REFERENCES job_offers(id),
    offer_version INT NOT NULL DEFAULT 1,
    confirmed_by_user_id BIGINT NOT NULL REFERENCES users(id),
    confirmed_by_name VARCHAR(150),
    confirmed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    confirmation_notes TEXT,
    idempotency_key VARCHAR(100) UNIQUE,
    downstream_handoff_status VARCHAR(50) DEFAULT 'COMPLETED',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_fhc_workflow_id ON final_hiring_confirmations(workflow_id)^^^

CREATE INDEX IF NOT EXISTS idx_fhc_app_id ON final_hiring_confirmations(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_fhc_candidate_id ON final_hiring_confirmations(candidate_id)^^^

CREATE INDEX IF NOT EXISTS idx_fhc_company_id ON final_hiring_confirmations(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_fhc_idempotency_key ON final_hiring_confirmations(idempotency_key)^^^

-- --------------------------------------------------------------------
-- Migration: V102_1__recruitment_communication_management.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS recruitment_communication_templates (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    template_key VARCHAR(100) NOT NULL,
    template_name VARCHAR(200) NOT NULL,
    category VARCHAR(60) NOT NULL,
    channel VARCHAR(30) NOT NULL DEFAULT 'BOTH',
    subject_template VARCHAR(255) NOT NULL,
    body_template TEXT NOT NULL,
    supported_variables VARCHAR(500),
    version INT NOT NULL DEFAULT 1,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    is_system_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_rct_company_id ON recruitment_communication_templates(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_rct_category ON recruitment_communication_templates(category)^^^

CREATE INDEX IF NOT EXISTS idx_rct_template_key ON recruitment_communication_templates(template_key)^^^

CREATE INDEX IF NOT EXISTS idx_rct_active ON recruitment_communication_templates(is_active)^^^

CREATE TABLE IF NOT EXISTS recruitment_communications (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    application_id BIGINT REFERENCES job_applications(id),
    candidate_id BIGINT NOT NULL REFERENCES users(id),
    sender_user_id BIGINT REFERENCES users(id),
    sender_type VARCHAR(40) NOT NULL DEFAULT 'SYSTEM',
    sender_name VARCHAR(150),
    recipient_user_id BIGINT NOT NULL REFERENCES users(id),
    recipient_email VARCHAR(150) NOT NULL,
    recipient_name VARCHAR(150),
    channel VARCHAR(30) NOT NULL DEFAULT 'BOTH',
    category VARCHAR(60) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    template_key VARCHAR(100),
    delivery_status VARCHAR(40) NOT NULL DEFAULT 'SENT',
    related_interview_id BIGINT REFERENCES interviews(id),
    related_offer_id BIGINT REFERENCES job_offers(id),
    related_pre_hire_case_id BIGINT,
    is_candidate_facing BOOLEAN NOT NULL DEFAULT TRUE,
    is_confidential BOOLEAN NOT NULL DEFAULT FALSE,
    read_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    idempotency_key VARCHAR(255) UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_rc_company_id ON recruitment_communications(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_rc_application_id ON recruitment_communications(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_rc_candidate_id ON recruitment_communications(candidate_id)^^^

CREATE INDEX IF NOT EXISTS idx_rc_recipient_user_id ON recruitment_communications(recipient_user_id)^^^

CREATE INDEX IF NOT EXISTS idx_rc_category ON recruitment_communications(category)^^^

CREATE INDEX IF NOT EXISTS idx_rc_status ON recruitment_communications(delivery_status)^^^

CREATE INDEX IF NOT EXISTS idx_rc_interview_id ON recruitment_communications(related_interview_id)^^^

CREATE INDEX IF NOT EXISTS idx_rc_offer_id ON recruitment_communications(related_offer_id)^^^

CREATE INDEX IF NOT EXISTS idx_rc_idempotency_key ON recruitment_communications(idempotency_key)^^^

CREATE TABLE IF NOT EXISTS recruitment_communication_delivery_attempts (
    id BIGSERIAL PRIMARY KEY,
    communication_id BIGINT NOT NULL REFERENCES recruitment_communications(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    attempt_number INT NOT NULL DEFAULT 1,
    channel VARCHAR(30) NOT NULL,
    attempted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    delivery_status VARCHAR(40) NOT NULL,
    provider_message_id VARCHAR(255),
    provider_response VARCHAR(1000),
    error_message TEXT,
    is_resend BOOLEAN NOT NULL DEFAULT FALSE,
    actor_user_id BIGINT REFERENCES users(id),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rcda_comm_id ON recruitment_communication_delivery_attempts(communication_id)^^^

CREATE INDEX IF NOT EXISTS idx_rcda_company_id ON recruitment_communication_delivery_attempts(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_rcda_status ON recruitment_communication_delivery_attempts(delivery_status)^^^

-- --------------------------------------------------------------------
-- Migration: V103_1__recruitment_transactional_outbox.sql
-- --------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_outbox_events_recruitment_claim
    ON outbox_events (status, available_at, claim_until)
    WHERE status IN ('PENDING', 'FAILED')^^^

CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_agg
    ON outbox_events (tenant_id, aggregate_type, aggregate_id)^^^

-- --------------------------------------------------------------------
-- Migration: V104_1__recruitment_consumer_inbox_and_idempotency.sql
-- --------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_tenant_status
    ON outbox_consumer_inbox (tenant_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_consumer_inbox_status_started
    ON outbox_consumer_inbox (status, processing_started_at)^^^

CREATE INDEX IF NOT EXISTS idx_consumer_inbox_retry_lease
    ON outbox_consumer_inbox (status, lease_until, attempt_count)
    WHERE status IN ('PROCESSING', 'RETRY_PENDING', 'QUARANTINED', 'DEAD_LETTER')^^^

-- --------------------------------------------------------------------
-- Migration: V105_1__recruitment_distributed_consistency_and_recovery.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS recruitment_reconciliation_logs (
    id BIGSERIAL PRIMARY KEY,
    reconciliation_type VARCHAR(100) NOT NULL,
    entity_type VARCHAR(100) NOT NULL,
    entity_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL,
    discrepancy_details TEXT,
    action_taken VARCHAR(100),
    operator VARCHAR(150),
    reconciled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rrl_company_type
    ON recruitment_reconciliation_logs (company_id, reconciliation_type)^^^

CREATE INDEX IF NOT EXISTS idx_rrl_status_time
    ON recruitment_reconciliation_logs (status, reconciled_at)^^^

CREATE INDEX IF NOT EXISTS idx_rrl_entity
    ON recruitment_reconciliation_logs (entity_type, entity_id)^^^

-- --------------------------------------------------------------------
-- Migration: V106_1__recruitment_audit_privacy_retention_and_governance.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS recruitment_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    event_ref VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    actor_type VARCHAR(32) NOT NULL,
    actor_id BIGINT,
    actor_email VARCHAR(120) NOT NULL,
    service_identity VARCHAR(64),
    tenant_id BIGINT NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id BIGINT NOT NULL,
    action VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    data_classification VARCHAR(32) NOT NULL DEFAULT 'INTERNAL',
    details VARCHAR(1000),
    sanitized_metadata TEXT,
    ip_address VARCHAR(45),
    correlation_id VARCHAR(64),
    trace_id VARCHAR(64),
    integrity_hash VARCHAR(64),
    previous_hash VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_audit_tenant_time
    ON recruitment_audit_logs (tenant_id, timestamp)^^^

CREATE INDEX IF NOT EXISTS idx_rec_audit_resource
    ON recruitment_audit_logs (resource_type, resource_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_audit_event_type
    ON recruitment_audit_logs (event_type, timestamp)^^^

CREATE INDEX IF NOT EXISTS idx_rec_audit_correlation
    ON recruitment_audit_logs (correlation_id)^^^

CREATE TABLE IF NOT EXISTS recruitment_privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    request_ref VARCHAR(64) NOT NULL UNIQUE,
    candidate_id BIGINT NOT NULL,
    candidate_email VARCHAR(120) NOT NULL,
    tenant_id BIGINT,
    request_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    rejection_reason VARCHAR(500),
    legal_hold_blocked BOOLEAN NOT NULL DEFAULT FALSE,
    export_file_url VARCHAR(255),
    export_expires_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_privacy_candidate
    ON recruitment_privacy_requests (candidate_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_rec_privacy_status_time
    ON recruitment_privacy_requests (status, created_at)^^^

CREATE TABLE IF NOT EXISTS recruitment_retention_policies (
    id BIGSERIAL PRIMARY KEY,
    data_category VARCHAR(64) NOT NULL UNIQUE,
    retention_duration_days INTEGER NOT NULL,
    action VARCHAR(32) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
)^^^

INSERT INTO recruitment_retention_policies (data_category, retention_duration_days, action, is_active)
VALUES 
    ('RECRUITMENT_AUDIT_LOGS', 1095, 'ARCHIVE', TRUE),
    ('UNSUCCESSFUL_APPLICATIONS', 730, 'ANONYMIZE', TRUE),
    ('TEMPORARY_EXPORTS', 7, 'HARD_DELETE_TEMPORARY', TRUE),
    ('CANDIDATE_COMMUNICATIONS', 365, 'ANONYMIZE', TRUE)
ON CONFLICT (data_category) DO NOTHING^^^

CREATE TABLE IF NOT EXISTS recruitment_legal_holds (
    id BIGSERIAL PRIMARY KEY,
    hold_ref VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    reason_code VARCHAR(64) NOT NULL,
    scope_type VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    placed_by_email VARCHAR(120) NOT NULL,
    released_by_email VARCHAR(120),
    placed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    released_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_legal_hold_target
    ON recruitment_legal_holds (scope_type, target_id, status)^^^

-- --------------------------------------------------------------------
-- Migration: V107_1__recruitment_notifications_background_jobs_and_retries.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS recruitment_notification_deliveries (
    id BIGSERIAL PRIMARY KEY,
    delivery_ref VARCHAR(64) NOT NULL UNIQUE,
    notification_id BIGINT,
    recipient_user_id BIGINT NOT NULL,
    recipient_email VARCHAR(120) NOT NULL,
    tenant_id BIGINT NOT NULL,
    notification_type VARCHAR(64) NOT NULL,
    channel VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    attempt_count INTEGER NOT NULL DEFAULT 0,
    max_attempts INTEGER NOT NULL DEFAULT 5,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    provider_message_id VARCHAR(128),
    error_category VARCHAR(64),
    failure_reason VARCHAR(1000),
    idempotency_key VARCHAR(150) UNIQUE,
    correlation_id VARCHAR(64),
    is_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    payload TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    delivered_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_notif_deliv_tenant_status
    ON recruitment_notification_deliveries (tenant_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_rec_notif_deliv_recipient
    ON recruitment_notification_deliveries (recipient_user_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_rec_notif_deliv_retry
    ON recruitment_notification_deliveries (status, next_retry_at)^^^

CREATE INDEX IF NOT EXISTS idx_rec_notif_deliv_correlation
    ON recruitment_notification_deliveries (correlation_id)^^^

CREATE INDEX IF NOT EXISTS idx_bg_jobs_tenant_status_sched
    ON background_jobs (tenant_id, status, scheduled_at)^^^

-- --------------------------------------------------------------------
-- Migration: V108_1__recruitment_analytics_reporting_and_read_models.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS recruitment_analytics_daily_metrics (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    metric_date DATE NOT NULL,
    applications_received INT NOT NULL DEFAULT 0,
    screenings_completed INT NOT NULL DEFAULT 0,
    interviews_scheduled INT NOT NULL DEFAULT 0,
    interviews_completed INT NOT NULL DEFAULT 0,
    interviews_cancelled INT NOT NULL DEFAULT 0,
    offers_generated INT NOT NULL DEFAULT 0,
    offers_delivered INT NOT NULL DEFAULT 0,
    offers_accepted INT NOT NULL DEFAULT 0,
    offers_rejected INT NOT NULL DEFAULT 0,
    offers_expired INT NOT NULL DEFAULT 0,
    hires_confirmed INT NOT NULL DEFAULT 0,
    rejections_issued INT NOT NULL DEFAULT 0,
    withdrawals_recorded INT NOT NULL DEFAULT 0,
    avg_time_to_interview_hours NUMERIC(10,2) DEFAULT 0.00,
    avg_time_to_offer_hours NUMERIC(10,2) DEFAULT 0.00,
    avg_time_to_hire_hours NUMERIC(10,2) DEFAULT 0.00,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_recruitment_daily_company_date UNIQUE (company_id, metric_date)
)^^^

CREATE INDEX IF NOT EXISTS idx_recruitment_daily_company_date 
    ON recruitment_analytics_daily_metrics(company_id, metric_date)^^^

CREATE INDEX IF NOT EXISTS idx_recruitment_daily_date 
    ON recruitment_analytics_daily_metrics(metric_date)^^^

-- --------------------------------------------------------------------
-- Migration: V109_1__recruitment_caching_and_performance_optimization.sql
-- --------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_job_applications_comp_created
    ON job_applications (company_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_interviews_comp_sched
    ON interviews (company_id, scheduled_at ASC)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_comp_status
    ON job_offers (company_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_comp_created
    ON job_offers (company_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_interview_evaluations_submitted
    ON interview_evaluations (interview_id, submitted_at DESC)^^^

-- --------------------------------------------------------------------
-- Migration: V110_1__verified_employer_and_job_authenticity_trust_network.sql
-- --------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_pending_queue 
    ON employer_verification_requests (created_at ASC) 
    WHERE status = 'PENDING_REVIEW'^^^

CREATE INDEX IF NOT EXISTS idx_job_fraud_reports_triage_queue 
    ON job_fraud_reports (created_at ASC) 
    WHERE status IN ('SUBMITTED', 'UNDER_INVESTIGATION', 'ACTION_REQUIRED')^^^

CREATE INDEX IF NOT EXISTS idx_job_risk_assessments_review_queue 
    ON job_risk_assessments (assessment_timestamp DESC) 
    WHERE requires_review = TRUE^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_approval_status 
    ON job_postings (approval_status)^^^

CREATE INDEX IF NOT EXISTS idx_job_postings_company_approval 
    ON job_postings (company_id, approval_status, status)^^^

COMMENT ON TABLE employer_verification_requests IS 'Audit-grade employer identity and credentials verification queue with separation of duties enforcement'^^^

COMMENT ON TABLE job_fraud_reports IS 'Candidate-submitted job fraud reports with confidential reporter protections and triage workflows'^^^

COMMENT ON TABLE job_risk_assessments IS 'Rule-based explainable job risk evaluations and human moderation overrides'^^^

-- --------------------------------------------------------------------
-- Migration: V111_1__salary_transparency_and_offer_comparison_workspace.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS candidate_saved_comparisons (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    notes VARCHAR(2000),
    items_json TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_cand_saved_comp_candidate_id 
    ON candidate_saved_comparisons(candidate_id)^^^

CREATE INDEX IF NOT EXISTS idx_cand_saved_comp_cand_created 
    ON candidate_saved_comparisons(candidate_id, created_at DESC)^^^

COMMENT ON TABLE candidate_saved_comparisons IS 'Persistent candidate offer and advertised compensation comparison workspaces'^^^

COMMENT ON COLUMN candidate_saved_comparisons.candidate_id IS 'Candidate user ID who owns this comparison workspace'^^^

COMMENT ON COLUMN candidate_saved_comparisons.items_json IS 'JSON array of canonical references ({sourceType: JOB|OFFER, sourceId: number})'^^^

-- --------------------------------------------------------------------
-- Migration: V112_1__candidate_application_transparency_and_response_commitments.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS application_response_commitments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    created_by_user_id BIGINT,
    commitment_type VARCHAR(50) NOT NULL,
    expected_response_date TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'UPCOMING',
    candidate_explanation TEXT NOT NULL,
    revision_reason TEXT,
    previous_expected_date TIMESTAMP WITH TIME ZONE,
    revision_count INT NOT NULL DEFAULT 0,
    met_at TIMESTAMP WITH TIME ZONE,
    cancelled_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_resp_commitments_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_app_resp_commitments_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_app_resp_commit_app_id
    ON application_response_commitments(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_app_resp_commit_comp_status
    ON application_response_commitments(company_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_app_resp_commit_expected_date
    ON application_response_commitments(expected_response_date)^^^

CREATE INDEX IF NOT EXISTS idx_app_resp_commit_app_created
    ON application_response_commitments(application_id, created_at DESC)^^^

COMMENT ON TABLE application_response_commitments IS 'Structured employer response commitments for candidate application transparency'^^^

COMMENT ON COLUMN application_response_commitments.application_id IS 'Target job application reference'^^^

COMMENT ON COLUMN application_response_commitments.company_id IS 'Hiring organization owner for multi-tenant isolation'^^^

COMMENT ON COLUMN application_response_commitments.commitment_type IS 'Category of commitment: APPLICATION_SCREENING, INTERVIEW_FEEDBACK, FINAL_DECISION, OFFER_DELIVERY, GENERAL_UPDATE'^^^

COMMENT ON COLUMN application_response_commitments.expected_response_date IS 'Guaranteed or expected response deadline'^^^

COMMENT ON COLUMN application_response_commitments.status IS 'Lifecycle state: UPCOMING, MET, OVERDUE, REVISED, CANCELLED'^^^

COMMENT ON COLUMN application_response_commitments.candidate_explanation IS 'Candidate-visible neutral explanation of commitment'^^^

COMMENT ON COLUMN application_response_commitments.revision_reason IS 'Auditable justification if commitment deadline was revised'^^^

-- --------------------------------------------------------------------
-- Migration: V113_1__fair_hiring_blind_screening_and_bias_guardrails.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS fair_hiring_configurations (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT,
    company_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    masked_stages VARCHAR(255) NOT NULL DEFAULT 'APPLIED,SCREENING,SHORTLISTED',
    masked_fields VARCHAR(255) NOT NULL DEFAULT 'NAME,PHOTO,EMAIL,PHONE,LOCATION,RESUME_DIRECT_DOWNLOAD',
    unmasked_roles VARCHAR(255) NOT NULL DEFAULT 'ROLE_COMPANY_ADMIN,ROLE_SUPER_ADMIN',
    evaluation_required_before_reveal BOOLEAN NOT NULL DEFAULT TRUE,
    reveal_permitted_stages VARCHAR(255) NOT NULL DEFAULT 'INTERVIEW,OFFER,HIRED',
    require_structured_criteria BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fair_hiring_config_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_fair_hiring_config_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_fair_hiring_config_job
    ON fair_hiring_configurations(job_id) WHERE job_id IS NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_fair_hiring_config_comp
    ON fair_hiring_configurations(company_id)^^^

CREATE TABLE IF NOT EXISTS fair_hiring_reveal_events (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    revealed_by_user_id BIGINT,
    revealed_by_email VARCHAR(150),
    revealed_at_stage VARCHAR(50) NOT NULL,
    reason TEXT NOT NULL,
    revealed_fields VARCHAR(255) NOT NULL DEFAULT 'ALL',
    revealed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fair_hiring_reveal_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_fair_hiring_reveal_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_fair_hiring_reveal_app
    ON fair_hiring_reveal_events(application_id, revealed_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_fair_hiring_reveal_comp
    ON fair_hiring_reveal_events(company_id)^^^

CREATE TABLE IF NOT EXISTS fair_hiring_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    job_id BIGINT,
    application_id BIGINT,
    actor_user_id BIGINT,
    actor_email VARCHAR(150),
    action_type VARCHAR(50) NOT NULL,
    details TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fair_hiring_audit_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_fair_hiring_audit_comp
    ON fair_hiring_audit_logs(company_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_fair_hiring_audit_job
    ON fair_hiring_audit_logs(job_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_fair_hiring_audit_app
    ON fair_hiring_audit_logs(application_id, created_at DESC)^^^

COMMENT ON TABLE fair_hiring_configurations IS 'Fair hiring and blind screening policies per job or company tenant'^^^

COMMENT ON TABLE fair_hiring_reveal_events IS 'Immutable audit records of authorized candidate reveal actions'^^^

COMMENT ON TABLE fair_hiring_audit_logs IS 'Operational audit logs for Fair Hiring configuration changes, views, and security checks'^^^

-- --------------------------------------------------------------------
-- Migration: V114_1__candidate_career_passport_and_reusable_application_kit.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS candidate_cover_letters (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    content TEXT NOT NULL,
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_candidate_cover_letters_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_candidate_cover_letters_user
    ON candidate_cover_letters(user_id, created_at DESC)^^^

CREATE TABLE IF NOT EXISTS candidate_reusable_answers (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    question_key VARCHAR(100) NOT NULL,
    question_label VARCHAR(255) NOT NULL,
    answer_text TEXT NOT NULL,
    category VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_candidate_reusable_answers_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_candidate_reusable_answer_user_key UNIQUE (user_id, question_key)
)^^^

CREATE INDEX IF NOT EXISTS idx_candidate_reusable_answers_user
    ON candidate_reusable_answers(user_id)^^^

ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS cover_letter_content TEXT^^^

COMMENT ON TABLE candidate_cover_letters IS 'Candidate-controlled reusable cover letter drafts and templates'^^^

COMMENT ON TABLE candidate_reusable_answers IS 'Candidate reusable answers for common recruitment application questions'^^^

COMMENT ON COLUMN job_applications.cover_letter_content IS 'Snapshot of candidate cover letter content submitted with application'^^^

-- --------------------------------------------------------------------
-- Migration: V115_1__candidate_application_priority_follow_up_and_deadline_planner.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS candidate_application_priorities (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL,
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cand_app_priority_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cand_app_priority_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT uq_cand_app_priority_user_app UNIQUE (user_id, application_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_cand_app_priority_user_prio
    ON candidate_application_priorities(user_id, priority)^^^

CREATE INDEX IF NOT EXISTS idx_cand_app_priority_app_id
    ON candidate_application_priorities(application_id)^^^

CREATE TABLE IF NOT EXISTS candidate_planner_tasks (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    application_id BIGINT,
    interview_id BIGINT,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL DEFAULT 'FOLLOW_UP',
    priority VARCHAR(20) NOT NULL DEFAULT 'NORMAL',
    due_date TIMESTAMP WITH TIME ZONE,
    is_completed BOOLEAN NOT NULL DEFAULT FALSE,
    completed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cand_planner_task_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cand_planner_task_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE SET NULL,
    CONSTRAINT fk_cand_planner_task_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_cand_planner_task_user_status_due
    ON candidate_planner_tasks(user_id, is_completed, due_date)^^^

CREATE INDEX IF NOT EXISTS idx_cand_planner_task_app_id
    ON candidate_planner_tasks(application_id)^^^

CREATE INDEX IF NOT EXISTS idx_cand_planner_task_interview_id
    ON candidate_planner_tasks(interview_id)^^^

CREATE TABLE IF NOT EXISTS candidate_planner_reminders (
    id BIGSERIAL PRIMARY KEY,
    task_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    remind_at TIMESTAMP WITH TIME ZONE NOT NULL,
    reminder_type VARCHAR(30) NOT NULL DEFAULT 'AT_DUE_TIME',
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    sent_at TIMESTAMP WITH TIME ZONE,
    idempotency_key VARCHAR(255) UNIQUE,
    error_message VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cand_planner_reminder_task FOREIGN KEY (task_id) REFERENCES candidate_planner_tasks(id) ON DELETE CASCADE,
    CONSTRAINT fk_cand_planner_reminder_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cand_planner_reminder_status_remind
    ON candidate_planner_reminders(status, remind_at)^^^

CREATE INDEX IF NOT EXISTS idx_cand_planner_reminder_task_id
    ON candidate_planner_reminders(task_id)^^^

CREATE INDEX IF NOT EXISTS idx_cand_planner_reminder_user_id
    ON candidate_planner_reminders(user_id)^^^

COMMENT ON TABLE candidate_application_priorities IS 'Candidate-assigned personal priorities and private notes for job applications'^^^

COMMENT ON TABLE candidate_planner_tasks IS 'Candidate-owned personal follow-up tasks, deadlines, and preparation activities'^^^

COMMENT ON TABLE candidate_planner_reminders IS 'Scheduled reminder metadata for candidate personal planner tasks'^^^

-- --------------------------------------------------------------------
-- Migration: V116_1__candidate_interview_prep_resource_library_and_practice_tracker.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS candidate_interview_prep_plans (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    job_application_id BIGINT,
    interview_id BIGINT,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    priority VARCHAR(32) NOT NULL DEFAULT 'NORMAL',
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    target_completion_date TIMESTAMPTZ,
    completed_at TIMESTAMPTZ,
    template_applied VARCHAR(128),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipp_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cipp_application FOREIGN KEY (job_application_id) REFERENCES job_applications(id) ON DELETE SET NULL,
    CONSTRAINT fk_cipp_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_cipp_candidate_status ON candidate_interview_prep_plans(candidate_user_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_cipp_interview ON candidate_interview_prep_plans(interview_id)^^^

CREATE INDEX IF NOT EXISTS idx_cipp_application ON candidate_interview_prep_plans(job_application_id)^^^

COMMENT ON TABLE candidate_interview_prep_plans IS 'Module 52: Candidate-controlled interview preparation plans and milestones'^^^

CREATE TABLE IF NOT EXISTS candidate_interview_prep_checklist_items (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    candidate_user_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    completed BOOLEAN NOT NULL DEFAULT FALSE,
    due_date TIMESTAMPTZ,
    display_order INT NOT NULL DEFAULT 0,
    completed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipc_plan FOREIGN KEY (plan_id) REFERENCES candidate_interview_prep_plans(id) ON DELETE CASCADE,
    CONSTRAINT fk_cipc_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cipc_plan_order ON candidate_interview_prep_checklist_items(plan_id, display_order)^^^

CREATE INDEX IF NOT EXISTS idx_cipc_candidate_completed ON candidate_interview_prep_checklist_items(candidate_user_id, completed)^^^

COMMENT ON TABLE candidate_interview_prep_checklist_items IS 'Module 52: Actionable checklist items for interview preparation'^^^

CREATE TABLE IF NOT EXISTS interview_prep_resources (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    resource_type VARCHAR(64) NOT NULL DEFAULT 'ARTICLE',
    content_or_url TEXT NOT NULL,
    estimated_read_time_minutes INT DEFAULT 10,
    is_published BOOLEAN NOT NULL DEFAULT TRUE,
    is_featured BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_ipr_category_published ON interview_prep_resources(category, is_published)^^^

CREATE INDEX IF NOT EXISTS idx_ipr_featured ON interview_prep_resources(is_featured)^^^

COMMENT ON TABLE interview_prep_resources IS 'Module 52: Curated articles, guides, and templates for interview preparation'^^^

CREATE TABLE IF NOT EXISTS candidate_prep_resource_bookmarks (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    resource_id BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_cprb_user_resource UNIQUE (candidate_user_id, resource_id),
    CONSTRAINT fk_cprb_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cprb_resource FOREIGN KEY (resource_id) REFERENCES interview_prep_resources(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cprb_user ON candidate_prep_resource_bookmarks(candidate_user_id)^^^

COMMENT ON TABLE candidate_prep_resource_bookmarks IS 'Module 52: Candidate-bookmarked interview preparation resources'^^^

CREATE TABLE IF NOT EXISTS candidate_interview_private_notes (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    plan_id BIGINT,
    interview_id BIGINT,
    job_application_id BIGINT,
    title VARCHAR(255) NOT NULL,
    content TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipn_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cipn_plan FOREIGN KEY (plan_id) REFERENCES candidate_interview_prep_plans(id) ON DELETE CASCADE,
    CONSTRAINT fk_cipn_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL,
    CONSTRAINT fk_cipn_application FOREIGN KEY (job_application_id) REFERENCES job_applications(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_cipn_candidate ON candidate_interview_private_notes(candidate_user_id)^^^

CREATE INDEX IF NOT EXISTS idx_cipn_plan ON candidate_interview_private_notes(plan_id)^^^

CREATE INDEX IF NOT EXISTS idx_cipn_interview ON candidate_interview_private_notes(interview_id)^^^

COMMENT ON TABLE candidate_interview_private_notes IS 'Module 52: Confidential candidate preparation notes, questions, and research'^^^

CREATE TABLE IF NOT EXISTS candidate_interview_practice_sessions (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL,
    plan_id BIGINT,
    interview_id BIGINT,
    title VARCHAR(255) NOT NULL,
    practice_category VARCHAR(64) NOT NULL DEFAULT 'GENERAL_REVISION',
    session_date TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    duration_minutes INT NOT NULL DEFAULT 30,
    topics_practiced TEXT,
    personal_reflection TEXT,
    self_reported_confidence VARCHAR(32) DEFAULT 'MEDIUM',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cips_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_cips_plan FOREIGN KEY (plan_id) REFERENCES candidate_interview_prep_plans(id) ON DELETE SET NULL,
    CONSTRAINT fk_cips_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_cips_candidate_date ON candidate_interview_practice_sessions(candidate_user_id, session_date DESC)^^^

CREATE INDEX IF NOT EXISTS idx_cips_plan ON candidate_interview_practice_sessions(plan_id)^^^

COMMENT ON TABLE candidate_interview_practice_sessions IS 'Module 52: Candidate-logged mock interviews, coding sessions, and behavioral rehearsals'^^^

CREATE TABLE IF NOT EXISTS candidate_interview_prep_templates (
    id BIGSERIAL PRIMARY KEY,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL DEFAULT 'GENERAL',
    is_system_template BOOLEAN NOT NULL DEFAULT TRUE,
    created_by_user_id BIGINT,
    template_items_json TEXT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cipt_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_cipt_visibility ON candidate_interview_prep_templates(is_system_template, created_by_user_id)^^^

COMMENT ON TABLE candidate_interview_prep_templates IS 'Module 52: Curated system and custom candidate interview preparation templates'^^^

INSERT INTO candidate_interview_prep_templates (title, description, category, is_system_template, template_items_json)
VALUES 
(
    'Technical Software Engineer Interview Prep',
    'Comprehensive checklist for technical problem solving, coding drills, and system design rounds.',
    'TECHNICAL',
    TRUE,
    '[{"title":"Review Core Data Structures (Trees, Graphs, Hash Tables)","category":"TECHNICAL","description":"Focus on time/space trade-offs"},{"title":"Practice 3 LeetCode Medium/Hard algorithmic questions","category":"TECHNICAL","description":"Timebox each question to 25 minutes"},{"title":"Review Concurrency, Thread Safety, and Locking Models","category":"TECHNICAL","description":"Java Virtual Threads, ReentrantLock, synchronization"},{"title":"Prepare 2 Architecture Case Studies from Past Experience","category":"TECHNICAL","description":"Bottlenecks solved, trade-offs made"},{"title":"Formulate 3 Technical Questions for the Interviewer","category":"QUESTIONS_FOR_INTERVIEWER","description":"Engineering culture, technical debt strategy"}]'
),
(
    'Behavioral & STAR Method Interview Prep',
    'Structure answers for leadership, conflict resolution, project delivery, and cross-functional teamwork.',
    'BEHAVIORAL',
    TRUE,
    '[{"title":"Draft 5 STAR Stories (Situation, Task, Action, Result)","category":"BEHAVIORAL","description":"Include clear metrics and ownership"},{"title":"Prepare explanation for a significant failure and recovery","category":"BEHAVIORAL","description":"Highlight root cause analysis and takeaways"},{"title":"Research company culture principles and mission statement","category":"COMPANY_RESEARCH","description":"Align personal examples with organization values"},{"title":"Practice answering \"Tell me about yourself\" under 2 minutes","category":"BEHAVIORAL","description":"Concise professional narrative"},{"title":"Draft questions about team dynamics and growth trajectory","category":"QUESTIONS_FOR_INTERVIEWER","description":"Inquire about onboarding and team structure"}]'
),
(
    'System Design & Distributed Systems Prep',
    'Framework for high-level architecture, scalability, caching, reliability, and database partitioning.',
    'TECHNICAL',
    TRUE,
    '[{"title":"Review 4-Step System Design Blueprint","category":"TECHNICAL","description":"Requirements -> High Level Design -> Deep Dive -> Scale & Bottlenecks"},{"title":"Prepare Back-of-the-Envelope calculations framework","category":"TECHNICAL","description":"QPS, throughput, bandwidth, storage estimates"},{"title":"Deep dive on Caching Patterns and Invalidation (Redis/Memcached)","category":"TECHNICAL","description":"Cache-aside, write-through, write-behind"},{"title":"Review Database Sharding, Replication, and CAP theorem trade-offs","category":"TECHNICAL","description":"Relational vs NoSQL trade-offs"},{"title":"Review Message Brokers and Event-Driven Architectures (Kafka/RabbitMQ)","category":"TECHNICAL","description":"Ordering, delivery guarantees, consumer lag"}]'
),
(
    'Pre-Interview Logistics & Equipment Checklist',
    'Ensure seamless audio, video, workspace setup, and required documentation before interview day.',
    'LOGISTICS_EQUIPMENT',
    TRUE,
    '[{"title":"Test microphone, camera, and internet connection stability","category":"LOGISTICS_EQUIPMENT","description":"Confirm Zoom/Meet video and audio quality"},{"title":"Verify meeting link, dial-in credentials, and calendar time","category":"LOGISTICS_EQUIPMENT","description":"Check timezone alignment"},{"title":"Have a copy of resume and job description ready","category":"LOGISTICS_EQUIPMENT","description":"Printed or on second monitor"},{"title":"Silence phone and notification sounds","category":"LOGISTICS_EQUIPMENT","description":"Do Not Disturb mode"},{"title":"Prepare pen and paper for sketching diagrams and notes","category":"LOGISTICS_EQUIPMENT","description":"Keep within arm reach"}]'
)^^^

INSERT INTO interview_prep_resources (title, description, category, resource_type, content_or_url, estimated_read_time_minutes, is_published, is_featured)
VALUES 
(
    'The Systematic STAR Method Guide for Behavioral Rounds',
    'Master the Situation, Task, Action, Result technique to deliver structured, high-impact answers in behavioral evaluations.',
    'BEHAVIORAL_PREPARATION',
    'ARTICLE',
    'https://hyrrapp.internal/resources/prep/star-method-guide',
    8,
    TRUE,
    TRUE
),
(
    'Designing Distributed Systems: The 4-Step Technical Architecture Framework',
    'A step-by-step structural blueprint for tackling enterprise system design interviews with confidence and clarity.',
    'TECHNICAL_PREPARATION',
    'ARTICLE',
    'https://hyrrapp.internal/resources/prep/system-design-blueprint',
    15,
    TRUE,
    TRUE
),
(
    'Deep Company Research: Beyond the About Us Page',
    'How to analyze 10-K filings, tech blogs, and product releases to formulate thoughtful questions that set you apart.',
    'COMPANY_RESEARCH',
    'ARTICLE',
    'https://hyrrapp.internal/resources/prep/deep-company-research',
    10,
    TRUE,
    FALSE
),
(
    'Top 25 Questions Candidates Should Ask Prospective Employers',
    'Strategic, intelligent questions to uncover team velocity, engineering autonomy, technical debt, and managerial support.',
    'QUESTIONS_FOR_INTERVIEWER',
    'DOCUMENT_GUIDE',
    'https://hyrrapp.internal/resources/prep/strategic-candidate-questions',
    12,
    TRUE,
    TRUE
),
(
    'Virtual Interview Etiquette & Professional Setup Best Practices',
    'Lighting, camera framing, audio clarity, screen-sharing etiquette, and handling connectivity dropouts smoothly.',
    'INTERVIEW_ETIQUETTE',
    'DOCUMENT_GUIDE',
    'https://hyrrapp.internal/resources/prep/virtual-interview-etiquette',
    6,
    TRUE,
    FALSE
),
(
    'Navigating Technical Deep Dives and Whiteboard Communication',
    'How to talk out loud, explain trade-offs clearly, accept hints constructively, and avoid getting stuck.',
    'COMMUNICATION_AND_PRESENTATION',
    'ARTICLE',
    'https://hyrrapp.internal/resources/prep/technical-deep-dives',
    10,
    TRUE,
    FALSE
)^^^

-- --------------------------------------------------------------------
-- Migration: V117_1__candidate_application_outcome_and_career_analytics.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS candidate_analytics_preferences (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    default_period VARCHAR(30) NOT NULL DEFAULT 'LAST_90_DAYS',
    target_applications_monthly INTEGER NOT NULL DEFAULT 10,
    target_interviews_monthly INTEGER NOT NULL DEFAULT 3,
    benchmark_visibility BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_cap_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT chk_cap_default_period CHECK (default_period IN ('LAST_30_DAYS', 'LAST_90_DAYS', 'LAST_6_MONTHS', 'LAST_YEAR', 'ALL_TIME')),
    CONSTRAINT chk_cap_targets CHECK (target_applications_monthly >= 0 AND target_interviews_monthly >= 0)
)^^^

CREATE INDEX IF NOT EXISTS idx_cap_user_id ON candidate_analytics_preferences(user_id)^^^

CREATE INDEX IF NOT EXISTS idx_job_app_user_created_status 
    ON job_applications(user_id, created_at DESC, status)^^^

CREATE INDEX IF NOT EXISTS idx_status_history_app_newstatus 
    ON application_status_history(application_id, new_status, changed_at)^^^

-- --------------------------------------------------------------------
-- Migration: V118_1__recruiter_talent_pools_candidate_rediscovery_and_saved_cohorts.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS talent_pools (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    name VARCHAR(150) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    sharing_scope VARCHAR(30) NOT NULL DEFAULT 'TEAM',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_talent_pools_company_name 
    ON talent_pools (company_id, LOWER(name)) 
    WHERE status = 'ACTIVE'^^^

CREATE INDEX IF NOT EXISTS idx_talent_pools_company_status 
    ON talent_pools (company_id, status)^^^

CREATE TABLE IF NOT EXISTS talent_pool_members (
    id BIGSERIAL PRIMARY KEY,
    pool_id BIGINT NOT NULL REFERENCES talent_pools(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    inclusion_reason VARCHAR(500),
    source VARCHAR(50) DEFAULT 'MANUAL',
    added_by_user_id BIGINT NOT NULL REFERENCES users(id),
    added_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    removed_at TIMESTAMP WITH TIME ZONE,
    removed_by_user_id BIGINT REFERENCES users(id)
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_talent_pool_active_member 
    ON talent_pool_members (pool_id, candidate_user_id) 
    WHERE status = 'ACTIVE'^^^

CREATE INDEX IF NOT EXISTS idx_talent_pool_members_pool_status 
    ON talent_pool_members (pool_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_talent_pool_members_candidate 
    ON talent_pool_members (candidate_user_id)^^^

CREATE INDEX IF NOT EXISTS idx_talent_pool_members_company 
    ON talent_pool_members (company_id)^^^

CREATE TABLE IF NOT EXISTS talent_pool_member_tags (
    id BIGSERIAL PRIMARY KEY,
    pool_member_id BIGINT NOT NULL REFERENCES talent_pool_members(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    tag_name VARCHAR(60) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_pool_member_tag 
    ON talent_pool_member_tags (pool_member_id, LOWER(tag_name))^^^

CREATE INDEX IF NOT EXISTS idx_pool_member_tags_member 
    ON talent_pool_member_tags (pool_member_id)^^^

CREATE INDEX IF NOT EXISTS idx_pool_member_tags_company_tag 
    ON talent_pool_member_tags (company_id, tag_name)^^^

CREATE TABLE IF NOT EXISTS recruiter_candidate_notes (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    pool_id BIGINT REFERENCES talent_pools(id) ON DELETE SET NULL,
    author_user_id BIGINT NOT NULL REFERENCES users(id),
    note_content TEXT NOT NULL,
    visibility VARCHAR(30) NOT NULL DEFAULT 'TEAM',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_recruiter_notes_candidate_company 
    ON recruiter_candidate_notes (candidate_user_id, company_id)^^^

CREATE INDEX IF NOT EXISTS idx_recruiter_notes_pool 
    ON recruiter_candidate_notes (pool_id)^^^

CREATE TABLE IF NOT EXISTS saved_candidate_cohorts (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    cohort_name VARCHAR(150) NOT NULL,
    description TEXT,
    cohort_type VARCHAR(30) NOT NULL DEFAULT 'DYNAMIC',
    search_criteria_json TEXT NOT NULL DEFAULT '{}',
    pool_id BIGINT REFERENCES talent_pools(id) ON DELETE SET NULL,
    sharing_scope VARCHAR(30) NOT NULL DEFAULT 'TEAM',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_saved_cohorts_company_status 
    ON saved_candidate_cohorts (company_id, status)^^^

CREATE TABLE IF NOT EXISTS talent_pool_activity_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    pool_id BIGINT NOT NULL REFERENCES talent_pools(id) ON DELETE CASCADE,
    actor_user_id BIGINT NOT NULL REFERENCES users(id),
    activity_type VARCHAR(50) NOT NULL,
    details VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_talent_pool_logs_pool 
    ON talent_pool_activity_logs (pool_id, created_at DESC)^^^

-- --------------------------------------------------------------------
-- Migration: V119_1__collaborative_hiring_calibration_and_decision_consensus.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS hiring_calibration_workspaces (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL,
    consensus_status VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEWS',
    consensus_outcome VARCHAR(50),
    consensus_rationale TEXT,
    consensus_recorded_by_user_id BIGINT REFERENCES users(id),
    consensus_recorded_at TIMESTAMP WITH TIME ZONE,
    decision_readiness_status VARCHAR(50) NOT NULL DEFAULT 'NOT_READY',
    decision_blockers_json TEXT,
    hiring_decision_id BIGINT REFERENCES hiring_decisions(id) ON DELETE SET NULL,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_calibration_workspace_app 
    ON hiring_calibration_workspaces (company_id, application_id)^^^

CREATE INDEX IF NOT EXISTS idx_calibration_workspace_company_job 
    ON hiring_calibration_workspaces (company_id, job_id)^^^

CREATE INDEX IF NOT EXISTS idx_calibration_workspace_status 
    ON hiring_calibration_workspaces (company_id, consensus_status)^^^

CREATE TABLE IF NOT EXISTS calibration_discussion_topics (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL REFERENCES hiring_calibration_workspaces(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    criterion_id BIGINT,
    criterion_name VARCHAR(200),
    topic_type VARCHAR(50) NOT NULL DEFAULT 'GENERAL',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'OPEN',
    resolution_rationale TEXT,
    resolved_by_user_id BIGINT REFERENCES users(id),
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_calibration_topics_workspace 
    ON calibration_discussion_topics (workspace_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_calibration_topics_company 
    ON calibration_discussion_topics (company_id)^^^

CREATE TABLE IF NOT EXISTS calibration_discussion_comments (
    id BIGSERIAL PRIMARY KEY,
    topic_id BIGINT NOT NULL REFERENCES calibration_discussion_topics(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    author_user_id BIGINT NOT NULL REFERENCES users(id),
    comment_text TEXT NOT NULL,
    agreement_flag VARCHAR(30) DEFAULT 'NONE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_calibration_comments_topic 
    ON calibration_discussion_comments (topic_id, created_at ASC)^^^

CREATE TABLE IF NOT EXISTS calibration_action_items (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL REFERENCES hiring_calibration_workspaces(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    topic_id BIGINT REFERENCES calibration_discussion_topics(id) ON DELETE SET NULL,
    title VARCHAR(255) NOT NULL,
    assigned_to_user_id BIGINT NOT NULL REFERENCES users(id),
    due_date TIMESTAMP WITH TIME ZONE,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    resolution_notes TEXT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT NOT NULL REFERENCES users(id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_calibration_actions_workspace 
    ON calibration_action_items (workspace_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_calibration_actions_assignee 
    ON calibration_action_items (company_id, assigned_to_user_id, status)^^^

CREATE TABLE IF NOT EXISTS calibration_consensus_history (
    id BIGSERIAL PRIMARY KEY,
    workspace_id BIGINT NOT NULL REFERENCES hiring_calibration_workspaces(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    actor_user_id BIGINT NOT NULL REFERENCES users(id),
    previous_status VARCHAR(50),
    new_status VARCHAR(50) NOT NULL,
    consensus_outcome VARCHAR(50),
    rationale TEXT NOT NULL,
    participating_reviewers_json TEXT,
    outstanding_reviewers_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_calibration_history_workspace 
    ON calibration_consensus_history (workspace_id, created_at DESC)^^^

-- --------------------------------------------------------------------
-- Migration: V120_1__centralized_subscription_feature_catalog_and_entitlement_registry.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS billing_feature_catalog (
    id BIGSERIAL PRIMARY KEY,
    feature_key VARCHAR(120) NOT NULL UNIQUE,
    display_name VARCHAR(200) NOT NULL,
    description VARCHAR(1000),
    category VARCHAR(60) NOT NULL,
    classification VARCHAR(60) NOT NULL,
    entitlement_type VARCHAR(40) NOT NULL,
    audience VARCHAR(40) NOT NULL,
    config_schema_json TEXT,
    default_config_json TEXT,
    supported_plans_json TEXT,
    dependencies_json TEXT,
    incompatibilities_json TEXT,
    usage_metric_key VARCHAR(100),
    is_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    schema_version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE billing_feature_catalog ADD COLUMN IF NOT EXISTS incompatibilities_json TEXT^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_bfc_feature_key ON billing_feature_catalog(feature_key)^^^

CREATE INDEX IF NOT EXISTS idx_bfc_category ON billing_feature_catalog(category)^^^

CREATE INDEX IF NOT EXISTS idx_bfc_classification ON billing_feature_catalog(classification)^^^

CREATE INDEX IF NOT EXISTS idx_bfc_audience ON billing_feature_catalog(audience)^^^

CREATE INDEX IF NOT EXISTS idx_bfc_status ON billing_feature_catalog(status)^^^

INSERT INTO billing_usage_metrics (
    metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status, created_at, updated_at, version
) VALUES
    ('candidate.applications.total_submitted', 'Total Submitted Candidate Applications', 'Cumulative applications submitted by a candidate across all jobs', 'applications', 'EVENT_COUNT', 'SUM', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    ('candidate.applications.active_concurrent', 'Active Concurrent Candidate Applications', 'Currently active non-terminal job applications (APPLIED, SCREENING, SHORTLISTED, INTERVIEW, OFFER)', 'applications', 'GAUGE', 'LAST', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    ('recruiter.applications.managed_total', 'Total Managed Candidate Applications', 'Total job applications managed within company recruitment pipeline', 'applications', 'EVENT_COUNT', 'SUM', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    ('company.jobs.posted_total', 'Total Created Job Postings', 'Cumulative number of job postings created by company', 'postings', 'EVENT_COUNT', 'SUM', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    ('company.jobs.active_concurrent', 'Active Hosted Job Postings', 'Currently published and open job postings hosted concurrently', 'postings', 'GAUGE', 'LAST', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    ('candidate.resumes.saved_versions', 'Saved Resume Variants', 'Number of custom resumes and CV variants stored by candidate', 'resumes', 'GAUGE', 'LAST', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    ('recruiter.talent_pools.saved_count', 'Saved Recruiter Talent Pools', 'Custom talent pools and rediscovery cohorts created by recruiter', 'pools', 'GAUGE', 'LAST', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    ('recruiter.talent_pools.members_count', 'Total Talent Pool Members', 'Candidate profiles saved into recruiter talent pools', 'candidates', 'GAUGE', 'LAST', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
    ('recruiter.seats.active_count', 'Active Recruiter Team Seats', 'Concurrent recruiter and hiring manager seats provisioned', 'seats', 'GAUGE', 'LAST', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    metric_type = EXCLUDED.metric_type,
    updated_at = CURRENT_TIMESTAMP^^^

INSERT INTO billing_feature_catalog (
    feature_key, display_name, description, category, classification, entitlement_type, audience,
    config_schema_json, default_config_json, supported_plans_json, dependencies_json, usage_metric_key, is_mandatory, schema_version, status
) VALUES
(
    'platform.auth.basic',
    'Standard Authentication & User Profiles',
    'Core identity, JWT login, registration, and user profile management',
    'CORE_PLATFORM',
    'MANDATORY_PLATFORM',
    'BOOLEAN',
    'ALL',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '[]',
    NULL,
    TRUE,
    1,
    'ACTIVE'
),
(
    'platform.auth.mfa',
    'Multi-Factor Authentication (MFA/2FA)',
    'Mandatory or optional TOTP multi-factor authentication security protection',
    'CORE_PLATFORM',
    'SECURITY_CRITICAL',
    'BOOLEAN',
    'ALL',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '["platform.auth.basic"]',
    NULL,
    TRUE,
    1,
    'ACTIVE'
),
(
    'platform.company.profiles',
    'Verified Employer Profile & Branding',
    'Company profile, verification badge, and custom branding assets',
    'CORE_PLATFORM',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '["platform.auth.basic"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'platform.audit.compliance_logs',
    'Enterprise Audit Logging & Retention',
    'Immutable tenant security and privacy audit log retention and export',
    'CORE_PLATFORM',
    'COMPLIANCE_CRITICAL',
    'STRUCTURED_CONFIG',
    'ALL',
    '{"type":"object","properties":{"retentionDays":{"type":"integer","minimum":30,"maximum":3650},"exportFormat":{"type":"string","enum":["JSON","CSV","PDF"]}}}',
    '{"retentionDays":90,"exportFormat":"CSV"}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '[]',
    NULL,
    TRUE,
    1,
    'ACTIVE'
),
(
    'admin.superadmin.management',
    'Super Admin Governance Workspace',
    'Global governance, subscription catalog configuration, moderation, and diagnostics',
    'CORE_PLATFORM',
    'INTERNAL_ADMINISTRATIVE',
    'BOOLEAN',
    'ALL',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["ENTERPRISE"]',
    '["platform.auth.basic"]',
    NULL,
    TRUE,
    1,
    'ACTIVE'
),
(
    'candidate.applications.submission',
    'Candidate Job Application Submissions',
    'Cumulative limit on job applications a candidate can submit per billing cycle',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'NUMERIC_LIMIT',
    'INDIVIDUAL_USER',
    '{"type":"integer","minimum":1,"maximum":10000,"allowUnlimited":true,"unit":"applications"}',
    '{"limit":25,"isUnlimited":false}',
    '["FREE","PRO","PREMIUM"]',
    '["platform.auth.basic"]',
    'candidate.applications.total_submitted',
    FALSE,
    1,
    'ACTIVE'
),
(
    'candidate.applications.active_concurrency',
    'Active Concurrent Applications Concurrency Limit',
    'Maximum non-terminal active applications allowed simultaneously',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'NUMERIC_LIMIT',
    'INDIVIDUAL_USER',
    '{"type":"integer","minimum":1,"maximum":500,"allowUnlimited":true,"unit":"applications"}',
    '{"limit":10,"isUnlimited":false}',
    '["FREE","PRO","PREMIUM"]',
    '["candidate.applications.submission"]',
    'candidate.applications.active_concurrent',
    FALSE,
    1,
    'ACTIVE'
),
(
    'candidate.resume.variants',
    'Custom Resume Variants Storage',
    'Capacity of distinct saved resume versions and tailored CV exports',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'NUMERIC_LIMIT',
    'INDIVIDUAL_USER',
    '{"type":"integer","minimum":1,"maximum":50,"allowUnlimited":true,"unit":"resumes"}',
    '{"limit":3,"isUnlimited":false}',
    '["FREE","PRO","PREMIUM"]',
    '["platform.auth.basic"]',
    'candidate.resumes.saved_versions',
    FALSE,
    1,
    'ACTIVE'
),
(
    'candidate.salary.transparency',
    'Salary Transparency & Offer Comparison',
    'View verified salary distributions, market bands, and multi-offer comparison calculator',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'INDIVIDUAL_USER',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM"]',
    '["platform.auth.basic"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'candidate.response.commitments',
    'Employer Response Commitments SLA Tracking',
    'Track employer response deadlines, automated SLA breach alerts, and company response scores',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'INDIVIDUAL_USER',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM"]',
    '["candidate.applications.submission"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'candidate.career.passport',
    'Candidate Career Passport & Application Kit',
    'Candidate-controlled portable credentials, shareable verification links, and instant pre-filled kits',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'INDIVIDUAL_USER',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM"]',
    '["platform.auth.basic"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'candidate.application.planner',
    'Application Priority & Deadline Planner',
    'Application target tiers, automated milestone schedules, follow-up reminders, and priority sorting',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'INDIVIDUAL_USER',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["FREE","PRO","PREMIUM"]',
    '["candidate.applications.submission"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'candidate.interview.practice',
    'Interview Prep Library & Practice Tracker',
    'Curated question banks, STAR response builder, private practice logs, and readiness self-evaluation',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'INDIVIDUAL_USER',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["FREE","PRO","PREMIUM"]',
    '["platform.auth.basic"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'candidate.career.analytics',
    'Career Progress & Outcome Analytics',
    'Funnel stage conversion analytics, milestone duration metrics, and timeline insights',
    'CANDIDATE_SERVICES',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'INDIVIDUAL_USER',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM"]',
    '["candidate.applications.submission"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'recruiter.jobs.active_concurrency',
    'Active Hosted Job Postings Quota',
    'Maximum number of concurrently open and published job listings',
    'RECRUITER_WORKSPACE',
    'SUBSCRIPTION_CONTROLLED',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":1,"maximum":1000,"allowUnlimited":true,"unit":"postings"}',
    '{"limit":5,"isUnlimited":false}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '["platform.company.profiles"]',
    'company.jobs.active_concurrent',
    FALSE,
    1,
    'ACTIVE'
),
(
    'recruiter.jobs.posting_total',
    'Total Job Postings Created Per Cycle',
    'Cumulative job listings published per billing cycle',
    'RECRUITER_WORKSPACE',
    'SUBSCRIPTION_CONTROLLED',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":1,"maximum":5000,"allowUnlimited":true,"unit":"postings"}',
    '{"limit":10,"isUnlimited":false}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.jobs.active_concurrency"]',
    'company.jobs.posted_total',
    FALSE,
    1,
    'ACTIVE'
),
(
    'recruiter.seats.team_capacity',
    'Recruiter & Hiring Team Seats Quota',
    'Number of active recruiter and hiring manager seats allocated to company',
    'RECRUITER_WORKSPACE',
    'SUBSCRIPTION_CONTROLLED',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":1,"maximum":500,"allowUnlimited":true,"unit":"seats"}',
    '{"limit":3,"isUnlimited":false}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '["platform.company.profiles"]',
    'recruiter.seats.active_count',
    FALSE,
    1,
    'ACTIVE'
),
(
    'recruiter.applications.pipeline_management',
    'Candidate Pipeline & Applicant Management',
    'Applicant tracking stage workflows, resume viewing, and status transitions',
    'RECRUITER_WORKSPACE',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.jobs.active_concurrency"]',
    'recruiter.applications.managed_total',
    FALSE,
    1,
    'ACTIVE'
),
(
    'recruiter.fair_hiring.blind_screening',
    'Fair Hiring Blind Screening & Bias Guardrails',
    'Anonymization of candidate demographic identifiers during screening stages',
    'RECRUITER_WORKSPACE',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.applications.pipeline_management"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'recruiter.talent_pools.basic',
    'Recruiter Talent Pools & Cohort Management',
    'Curated talent pools, custom tags, candidate notes, and status management',
    'TALENT_SOURCING',
    'SUBSCRIPTION_CONTROLLED',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":1,"maximum":200,"allowUnlimited":true,"unit":"pools"}',
    '{"limit":5,"isUnlimited":false}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.applications.pipeline_management"]',
    'recruiter.talent_pools.saved_count',
    FALSE,
    1,
    'ACTIVE'
),
(
    'recruiter.talent_pools.rediscovery',
    'Advanced Candidate Rediscovery Filters',
    'Cross-job candidate rediscovery, historical evaluation queries, and cohort export',
    'TALENT_SOURCING',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.talent_pools.basic"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'interview.evaluation.structured_scorecards',
    'Structured Rubrics & Scorecard Evaluations',
    'Standardized objective rubric evaluation forms, rating scales, and private notes',
    'INTERVIEW_CALIBRATION',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.applications.pipeline_management"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'interview.evaluation.calibration_workspace',
    'Collaborative Hiring Calibration & Consensus Workspace',
    'Blind score reveal, criterion variance analysis, discussion topics, and consensus decision recording',
    'INTERVIEW_CALIBRATION',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["interview.evaluation.structured_scorecards"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'interview.scheduling.automated_coordination',
    'Calendar Synchronization & Multi-Interviewer Scheduling',
    'Automated interviewer availability resolution, calendar event sync, and meeting links',
    'INTERVIEW_CALIBRATION',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.applications.pipeline_management"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'analytics.reporting.standard',
    'Standard Recruitment Pipeline Analytics',
    'Funnel pass-through rates, time-to-hire, source breakdown, and recruiter activity reports',
    'ANALYTICS_REPORTING',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["FREE","PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.applications.pipeline_management"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'analytics.reporting.advanced_cohort',
    'Advanced Cohort Retention & SLA Analytics',
    'Longitudinal cohort tracking, interviewer calibration divergence metrics, and SLA compliance analytics',
    'ANALYTICS_REPORTING',
    'SUBSCRIPTION_CONTROLLED',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PREMIUM","ENTERPRISE"]',
    '["analytics.reporting.standard"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'integration.webhooks.realtime',
    'Real-time Outbound Webhook Subscriptions',
    'Configurable HTTP webhooks for hiring events, application status changes, and interview updates',
    'INTEGRATIONS_API',
    'SUBSCRIPTION_CONTROLLED',
    'STRUCTURED_CONFIG',
    'COMPANY',
    '{"type":"object","properties":{"maxEndpoints":{"type":"integer","minimum":1,"maximum":50},"retryPolicy":{"type":"string","enum":["EXPONENTIAL","LINEAR"]}}}',
    '{"maxEndpoints":5,"retryPolicy":"EXPONENTIAL"}',
    '["PREMIUM","ENTERPRISE"]',
    '["platform.company.profiles"]',
    NULL,
    FALSE,
    1,
    'ACTIVE'
),
(
    'integration.api.rest_access',
    'Public REST API Keys & Integration Access',
    'Programmatic API key provisioning and rate-limited REST API access for external ATS/HRIS sync',
    'INTEGRATIONS_API',
    'SUBSCRIPTION_CONTROLLED',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":100,"maximum":1000000,"allowUnlimited":true,"unit":"requests"}',
    '{"limit":10000,"isUnlimited":false}',
    '["ENTERPRISE"]',
    '["platform.company.profiles"]',
    'api_requests',
    FALSE,
    1,
    'ACTIVE'
)
ON CONFLICT (feature_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    classification = EXCLUDED.classification,
    entitlement_type = EXCLUDED.entitlement_type,
    audience = EXCLUDED.audience,
    config_schema_json = EXCLUDED.config_schema_json,
    default_config_json = EXCLUDED.default_config_json,
    supported_plans_json = EXCLUDED.supported_plans_json,
    dependencies_json = EXCLUDED.dependencies_json,
    usage_metric_key = EXCLUDED.usage_metric_key,
    is_mandatory = EXCLUDED.is_mandatory,
    schema_version = EXCLUDED.schema_version,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP^^^

-- --------------------------------------------------------------------
-- Migration: V121_1__super_admin_dynamic_subscription_plan_builder.sql
-- --------------------------------------------------------------------
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'billing_subscription_plans' AND column_name = 'version'
    ) THEN
        ALTER TABLE billing_subscription_plans ADD COLUMN version BIGINT NOT NULL DEFAULT 0;
    END IF;
END $$^^^

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'billing_plan_capabilities' AND column_name = 'config_json'
    ) THEN
        ALTER TABLE billing_plan_capabilities ADD COLUMN config_json TEXT;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'billing_plan_capabilities' AND column_name = 'is_unlimited'
    ) THEN
        ALTER TABLE billing_plan_capabilities ADD COLUMN is_unlimited BOOLEAN NOT NULL DEFAULT FALSE;
    END IF;
END $$^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_plan_cap_plan_feature_direct
    ON billing_plan_capabilities (plan_id, feature_code)
    WHERE plan_version_id IS NULL^^^

DO $$
BEGIN
    UPDATE billing_subscription_plans SET code = code || '-legacy-' || id WHERE code IN ('basic-500', 'preimium-company-658', 'pro-company-800', 'preimium-658') AND id NOT IN (7, 8, 9, 10);
    -- Purge sample/demo plans 7, 8, 9, 10 previously seeded by initial migration
    DELETE FROM billing_plan_capabilities WHERE plan_id IN (7, 8, 9, 10);
    DELETE FROM billing_subscription_plans WHERE id IN (7, 8, 9, 10) AND code IN ('basic-500', 'preimium-company-658', 'pro-company-800', 'preimium-658');
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_class WHERE relkind = 'S' AND relname = 'billing_subscription_plans_id_seq') THEN
        PERFORM setval('billing_subscription_plans_id_seq', GREATEST((SELECT COALESCE(MAX(id), 1) FROM billing_subscription_plans), 10));
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 7) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (7, NULL, 'platform.auth.basic', 'Standard Authentication & User Profiles', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'platform.auth.mfa', 'Multi-Factor Authentication (MFA/2FA)', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.applications.submission', 'Candidate Job Application Submissions', 'NUMERIC_LIMIT', NULL, 1, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.applications.active_concurrency', 'Active Concurrent Applications Concurrency Limit', 'NUMERIC_LIMIT', NULL, 1, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.resume.variants', 'Custom Resume Variants Storage', 'NUMERIC_LIMIT', NULL, 1, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.application.planner', 'Application Priority & Deadline Planner', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (7, NULL, 'candidate.interview.practice', 'Interview Prep Library & Practice Tracker', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 10) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (10, NULL, 'platform.auth.basic', 'Standard Authentication & User Profiles', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'platform.auth.mfa', 'Multi-Factor Authentication (MFA/2FA)', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.applications.submission', 'Candidate Job Application Submissions', 'NUMERIC_LIMIT', NULL, 50, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.applications.active_concurrency', 'Active Concurrent Applications Concurrency Limit', 'NUMERIC_LIMIT', NULL, 20, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.resume.variants', 'Custom Resume Variants Storage', 'NUMERIC_LIMIT', NULL, 5, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.salary.transparency', 'Salary Transparency & Offer Comparison', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.response.commitments', 'Employer Response Commitments SLA Tracking', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.career.passport', 'Candidate Career Passport & Application Kit', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.application.planner', 'Application Priority & Deadline Planner', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.interview.practice', 'Interview Prep Library & Practice Tracker', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (10, NULL, 'candidate.career.analytics', 'Career Progress & Outcome Analytics', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 8) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (8, NULL, 'platform.auth.basic', 'Standard Authentication & User Profiles', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'platform.auth.mfa', 'Multi-Factor Authentication (MFA/2FA)', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'platform.company.profiles', 'Verified Employer Profile & Branding', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.jobs.active_concurrency', 'Active Hosted Job Postings Quota', 'NUMERIC_LIMIT', NULL, 5, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.jobs.posting_total', 'Total Job Postings Created Per Cycle', 'NUMERIC_LIMIT', NULL, 15, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.seats.team_capacity', 'Recruiter & Hiring Team Seats Quota', 'NUMERIC_LIMIT', NULL, 5, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.applications.pipeline_management', 'Candidate Pipeline & Applicant Management', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'interview.evaluation.structured_scorecards', 'Structured Rubrics & Scorecard Evaluations', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'interview.scheduling.automated_coordination', 'Calendar Synchronization & Multi-Interviewer Scheduling', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'analytics.reporting.standard', 'Standard Recruitment Pipeline Analytics', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 9) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (9, NULL, 'platform.auth.basic', 'Standard Authentication & User Profiles', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'platform.auth.mfa', 'Multi-Factor Authentication (MFA/2FA)', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'platform.company.profiles', 'Verified Employer Profile & Branding', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.jobs.active_concurrency', 'Active Hosted Job Postings Quota', 'NUMERIC_LIMIT', NULL, 25, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.jobs.posting_total', 'Total Job Postings Created Per Cycle', 'NUMERIC_LIMIT', NULL, 100, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.seats.team_capacity', 'Recruiter & Hiring Team Seats Quota', 'NUMERIC_LIMIT', NULL, 20, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.applications.pipeline_management', 'Candidate Pipeline & Applicant Management', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.fair_hiring.blind_screening', 'Fair Hiring Blind Screening & Bias Guardrails', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.talent_pools.basic', 'Recruiter Talent Pools & Cohort Management', 'NUMERIC_LIMIT', NULL, 20, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.talent_pools.rediscovery', 'Advanced Candidate Rediscovery Filters', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'interview.evaluation.structured_scorecards', 'Structured Rubrics & Scorecard Evaluations', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'interview.evaluation.calibration_workspace', 'Collaborative Hiring Calibration & Consensus Workspace', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'interview.scheduling.automated_coordination', 'Calendar Synchronization & Multi-Interviewer Scheduling', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'analytics.reporting.standard', 'Standard Recruitment Pipeline Analytics', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'analytics.reporting.advanced_cohort', 'Advanced Cohort Retention & SLA Analytics', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'integration.webhooks.realtime', 'Real-time Outbound Webhook Subscriptions', 'STRUCTURED_CONFIG', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

-- --------------------------------------------------------------------
-- Migration: V122_1__advanced_hiring_requisitions_approval_workflow_subscription.sql
-- --------------------------------------------------------------------
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'headcount_approved'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN headcount_approved INTEGER DEFAULT 1;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'headcount_filled'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN headcount_filled INTEGER NOT NULL DEFAULT 0;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'allocated_budget'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN allocated_budget NUMERIC(15, 2);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'currency'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN currency VARCHAR(10) DEFAULT 'USD';
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'min_salary'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN min_salary NUMERIC(15, 2);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'max_salary'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN max_salary NUMERIC(15, 2);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'min_experience_years'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN min_experience_years INTEGER;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'max_experience_years'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN max_experience_years INTEGER;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'education_requirements'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN education_requirements TEXT;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'team'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN team VARCHAR(100);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'current_approval_stage'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN current_approval_stage INTEGER DEFAULT 0;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_requisitions' AND column_name = 'total_approval_stages'
    ) THEN
        ALTER TABLE job_requisitions ADD COLUMN total_approval_stages INTEGER DEFAULT 0;
    END IF;
END $$^^^

UPDATE job_requisitions SET headcount_approved = openings_count WHERE headcount_approved IS NULL^^^

CREATE TABLE IF NOT EXISTS requisition_approval_stages (
    id BIGSERIAL PRIMARY KEY,
    requisition_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    stage_order INTEGER NOT NULL,
    stage_name VARCHAR(100) NOT NULL,
    approver_role VARCHAR(50),
    approver_user_id BIGINT,
    approver_email VARCHAR(120),
    approver_name VARCHAR(120),
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    decision_notes TEXT,
    deadline TIMESTAMP WITHOUT TIME ZONE,
    decided_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_ras_requisition FOREIGN KEY (requisition_id) REFERENCES job_requisitions(id) ON DELETE CASCADE,
    CONSTRAINT uq_ras_req_stage UNIQUE (requisition_id, stage_order)
)^^^

CREATE INDEX IF NOT EXISTS idx_ras_requisition_id ON requisition_approval_stages (requisition_id)^^^

CREATE INDEX IF NOT EXISTS idx_ras_company_status ON requisition_approval_stages (company_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_ras_approver_status ON requisition_approval_stages (approver_user_id, status)^^^

CREATE TABLE IF NOT EXISTS company_requisition_workflow_templates (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    name VARCHAR(150) NOT NULL,
    department VARCHAR(100),
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    stages_json TEXT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_crwt_company_dept ON company_requisition_workflow_templates (company_id, department)^^^

INSERT INTO billing_usage_metrics (
    metric_key, display_name, description, measurement_unit, metric_type, aggregation_method, is_billable, is_quota_limited, status, created_at, updated_at, version
) VALUES
    ('company.requisitions.active_concurrent', 'Active Concurrent Job Requisitions', 'Currently active non-terminal job requisitions (DRAFT, SUBMITTED, UNDER_REVIEW, CHANGES_REQUESTED, APPROVED)', 'requisitions', 'GAUGE', 'LAST', true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    metric_type = EXCLUDED.metric_type,
    updated_at = CURRENT_TIMESTAMP^^^

INSERT INTO billing_feature_catalog (
    feature_key, display_name, description, category, classification, entitlement_type, audience,
    config_schema_json, default_config_json, supported_plans_json, dependencies_json, usage_metric_key, is_mandatory, schema_version, status
) VALUES
(
    'recruiter.requisitions.access',
    'Job Requisitions Management',
    'Core job requisition drafting, submission, tracking and requisition lifecycle management',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '[]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.requisitions.active_concurrency',
    'Active Concurrent Job Requisitions Quota',
    'Maximum concurrent active job requisitions permissible across the company',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":1,"maximum":1000}',
    '{"defaultLimit":5}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.requisitions.access"]',
    'company.requisitions.active_concurrent',
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.requisitions.approval_workflow',
    'Job Requisition Formal Approval Workflow',
    'Single-stage formal approval governance and review lifecycle for requisitions',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.requisitions.access"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.requisitions.multistage_approval',
    'Multi-Stage Requisition Approval Chains',
    'Sequential multi-stage approval workflows, custom approval roles, deadlines and stage feedback',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.requisitions.access","recruiter.requisitions.approval_workflow"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.requisitions.budget_tracking',
    'Requisition Headcount & Budget Allocation Tracking',
    'Authoritative vacancy headcount tracking, allocated budget, salary limits and financial reconciliation',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.requisitions.access"]',
    NULL,
    false,
    1,
    'ACTIVE'
)
ON CONFLICT (feature_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    classification = EXCLUDED.classification,
    entitlement_type = EXCLUDED.entitlement_type,
    audience = EXCLUDED.audience,
    supported_plans_json = EXCLUDED.supported_plans_json,
    dependencies_json = EXCLUDED.dependencies_json,
    usage_metric_key = EXCLUDED.usage_metric_key,
    updated_at = CURRENT_TIMESTAMP^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 8) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (8, NULL, 'recruiter.requisitions.access', 'Job Requisitions Management', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.requisitions.active_concurrency', 'Active Concurrent Job Requisitions Quota', 'NUMERIC_LIMIT', NULL, 5, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.requisitions.approval_workflow', 'Job Requisition Formal Approval Workflow', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.requisitions.multistage_approval', 'Multi-Stage Requisition Approval Chains', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (8, NULL, 'recruiter.requisitions.budget_tracking', 'Requisition Headcount & Budget Allocation Tracking', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 9) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, plan_version_id, feature_code, feature_name, value_type, boolean_value, numeric_limit, is_unlimited, is_included, status, created_at, updated_at, version
        ) VALUES
            (9, NULL, 'recruiter.requisitions.access', 'Job Requisitions Management', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.requisitions.active_concurrency', 'Active Concurrent Job Requisitions Quota', 'NUMERIC_LIMIT', NULL, 50, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.requisitions.approval_workflow', 'Job Requisition Formal Approval Workflow', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.requisitions.multistage_approval', 'Multi-Stage Requisition Approval Chains', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
            (9, NULL, 'recruiter.requisitions.budget_tracking', 'Requisition Headcount & Budget Allocation Tracking', 'BOOLEAN', true, NULL, false, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_unlimited = EXCLUDED.is_unlimited,
            is_included = EXCLUDED.is_included,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

-- --------------------------------------------------------------------
-- Migration: V123_1__collaborative_hiring_pipeline_and_candidate_workflow.sql
-- --------------------------------------------------------------------
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'assigned_hiring_manager_id'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN assigned_hiring_manager_id BIGINT;
        CREATE INDEX IF NOT EXISTS idx_job_applications_hiring_mgr ON job_applications(assigned_hiring_manager_id);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'hiring_manager_assigned_at'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN hiring_manager_assigned_at TIMESTAMP;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'hiring_manager_assigned_by_id'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN hiring_manager_assigned_by_id BIGINT;
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'candidate_tags'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN candidate_tags VARCHAR(500);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'next_action'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN next_action VARCHAR(255);
    END IF;
    IF NOT EXISTS (
        SELECT 1 FROM information_schema.columns
        WHERE table_name = 'job_applications' AND column_name = 'next_action_due_at'
    ) THEN
        ALTER TABLE job_applications ADD COLUMN next_action_due_at TIMESTAMP;
        CREATE INDEX IF NOT EXISTS idx_job_applications_next_due ON job_applications(next_action_due_at);
    END IF;
END $$^^^

CREATE TABLE IF NOT EXISTS application_collaboration_comments (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    author_user_id BIGINT NOT NULL,
    author_name VARCHAR(150) NOT NULL,
    author_role VARCHAR(50) NOT NULL,
    comment_text TEXT NOT NULL,
    visibility VARCHAR(30) DEFAULT 'TEAM' NOT NULL,
    is_edited BOOLEAN DEFAULT FALSE NOT NULL,
    edited_at TIMESTAMP,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_app_collab_comments_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_app_collab_comments_app_created ON application_collaboration_comments(application_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_app_collab_comments_company ON application_collaboration_comments(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_app_collab_comments_author ON application_collaboration_comments(author_user_id)^^^

CREATE TABLE IF NOT EXISTS application_followup_tasks (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    assigned_user_id BIGINT NOT NULL,
    assigned_user_name VARCHAR(150),
    assigned_user_role VARCHAR(50),
    priority VARCHAR(20) DEFAULT 'MEDIUM' NOT NULL,
    status VARCHAR(30) DEFAULT 'PENDING' NOT NULL,
    due_at TIMESTAMP,
    completed_at TIMESTAMP,
    completed_by_user_id BIGINT,
    created_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    CONSTRAINT fk_app_followup_tasks_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_app_followup_tasks_app_status ON application_followup_tasks(application_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_app_followup_tasks_company_assignee ON application_followup_tasks(company_id, assigned_user_id)^^^

CREATE INDEX IF NOT EXISTS idx_app_followup_tasks_due_status ON application_followup_tasks(due_at, status)^^^

INSERT INTO billing_usage_metrics (
    metric_key, display_name, description, measurement_unit, metric_type, aggregation_method,
    is_billable, is_quota_limited, status, created_at, updated_at
) VALUES (
    'company.pipeline.bulk_operations_executed',
    'Bulk Candidate Operations Executed',
    'Total count of safe bulk status moves, assignments, or task generations executed in recruitment pipeline',
    'OPERATIONS',
    'EVENT_COUNT',
    'SUM',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
) ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    aggregation_method = EXCLUDED.aggregation_method,
    updated_at = CURRENT_TIMESTAMP^^^

INSERT INTO billing_feature_catalog (
    feature_key, display_name, description, category, classification, entitlement_type, audience,
    config_schema_json, default_config_json, supported_plans_json, dependencies_json, usage_metric_key, is_mandatory, schema_version, status
) VALUES
(
    'recruiter.pipeline.collaborative_workspace',
    'Collaborative Hiring Pipeline Workspace',
    'Core collaborative pipeline board & list views, dual recruiter & hiring-manager assignments, and candidate ownership tracking',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":true}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '[]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.advanced_filters',
    'Advanced Candidate Pipeline Filtering & Saved Views',
    'Multi-attribute filtering by hiring manager, review status, deadline proximity, candidate tags, and last activity',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.internal_comments',
    'Internal Collaborative Candidate Comments & Threads',
    'Protected internal discussion threads, comments, and review notes excluded from candidate visibility',
    'RECRUITER_WORKSPACE',
    'RECRUITER_PRODUCTIVITY',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.followup_tasks',
    'Candidate Follow-up Tasks & Deadline Management',
    'Actionable follow-up tasks, priority levels, due date tracking, and overdue deadline indicators',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.bulk_operations',
    'Safe Bulk Candidate Pipeline Operations',
    'Batch stage moves, bulk recruiter/hiring manager assignments, bulk tag management, and batch task creation',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'BOOLEAN',
    'COMPANY',
    '{"type":"boolean"}',
    '{"enabled":false}',
    '["PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    NULL,
    false,
    1,
    'ACTIVE'
),
(
    'recruiter.pipeline.bulk_batch_limit',
    'Bulk Operation Maximum Batch Size Limit',
    'Maximum number of candidate applications allowed to be processed in a single bulk action',
    'RECRUITER_WORKSPACE',
    'ENTERPRISE_GOVERNANCE',
    'NUMERIC_LIMIT',
    'COMPANY',
    '{"type":"integer","minimum":1,"maximum":500}',
    '{"defaultLimit":10}',
    '["PRO","PREMIUM","ENTERPRISE"]',
    '["recruiter.pipeline.collaborative_workspace"]',
    'company.pipeline.bulk_operations_executed',
    false,
    1,
    'ACTIVE'
)
ON CONFLICT (feature_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    classification = EXCLUDED.classification,
    entitlement_type = EXCLUDED.entitlement_type,
    audience = EXCLUDED.audience,
    supported_plans_json = EXCLUDED.supported_plans_json,
    dependencies_json = EXCLUDED.dependencies_json,
    usage_metric_key = EXCLUDED.usage_metric_key,
    updated_at = CURRENT_TIMESTAMP^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 8) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
        ) VALUES
        (8, 'recruiter.pipeline.collaborative_workspace', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (8, 'recruiter.pipeline.advanced_filters', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (8, 'recruiter.pipeline.internal_comments', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (8, 'recruiter.pipeline.followup_tasks', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (8, 'recruiter.pipeline.bulk_operations', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (8, 'recruiter.pipeline.bulk_batch_limit', 'NUMERIC_LIMIT', true, 10, true, '{"defaultLimit":10}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            value_type = EXCLUDED.value_type,
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_included = EXCLUDED.is_included,
            config_json = EXCLUDED.config_json,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 9) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
        ) VALUES
        (9, 'recruiter.pipeline.collaborative_workspace', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (9, 'recruiter.pipeline.advanced_filters', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (9, 'recruiter.pipeline.internal_comments', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (9, 'recruiter.pipeline.followup_tasks', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (9, 'recruiter.pipeline.bulk_operations', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
        (9, 'recruiter.pipeline.bulk_batch_limit', 'NUMERIC_LIMIT', true, 100, true, '{"defaultLimit":100}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            value_type = EXCLUDED.value_type,
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_included = EXCLUDED.is_included,
            config_json = EXCLUDED.config_json,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

-- --------------------------------------------------------------------
-- Migration: V124_1__advanced_interview_evaluation_scorecards_and_hiring_decisions.sql
-- --------------------------------------------------------------------
ALTER TABLE scorecards
    ADD COLUMN IF NOT EXISTS job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS is_custom BOOLEAN DEFAULT FALSE NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_scorecards_job_id ON scorecards(job_id)^^^

ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS evaluation_deadline_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS reminder_sent_count INTEGER DEFAULT 0 NOT NULL,
    ADD COLUMN IF NOT EXISTS last_reminded_at TIMESTAMP WITH TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_interviews_eval_deadline ON interviews(company_id, status, evaluation_deadline_at)^^^

ALTER TABLE interview_evaluations
    ADD COLUMN IF NOT EXISTS company_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    ADD COLUMN IF NOT EXISTS is_confidential BOOLEAN DEFAULT FALSE NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_interview_eval_company_id ON interview_evaluations(company_id)^^^

UPDATE interview_evaluations ie
SET company_id = i.company_id
FROM interviews i
WHERE ie.interview_id = i.id AND ie.company_id IS NULL^^^

INSERT INTO billing_usage_metrics (
    metric_key,
    display_name,
    description,
    measurement_unit,
    metric_type,
    aggregation_method,
    is_billable,
    is_quota_limited,
    status,
    created_at,
    updated_at
)
VALUES (
    'company.evaluations.submitted',
    'Interview Evaluations Submitted',
    'Count of completed candidate interview evaluation scorecards submitted by company interviewers',
    'evaluations',
    'EVENT_COUNT',
    'COUNT',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    metric_type = EXCLUDED.metric_type,
    aggregation_method = EXCLUDED.aggregation_method,
    is_billable = EXCLUDED.is_billable,
    is_quota_limited = EXCLUDED.is_quota_limited,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP^^^

INSERT INTO billing_feature_catalog (
    feature_key,
    display_name,
    description,
    category,
    classification,
    entitlement_type,
    audience,
    status,
    is_mandatory,
    schema_version,
    created_at,
    updated_at
)
VALUES
(
    'interview.evaluation.structured_scorecards',
    'Structured Rubrics & Scorecard Evaluations',
    'Core structured evaluation rubrics and scorecard submissions across interview rounds',
    'INTERVIEW_CALIBRATION',
    'CORE',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.evaluation.custom_templates',
    'Custom Evaluation Templates & Rubrics',
    'Create and manage job-specific interview scorecards, customized competency criteria, and rating scales',
    'INTERVIEW_CALIBRATION',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.evaluation.completion_tracking',
    'Evaluation SLA Tracking & Automated Reminders',
    'Track pending and overdue interviewer feedback with deadline SLAs and reminder notifications',
    'INTERVIEW_CALIBRATION',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.evaluation.consolidated_workspace',
    'Consolidated Evaluation & Consensus Scoring Workspace',
    'Consolidate multi-round interview scorecards, deterministic consensus scores, and explainable recommendations',
    'INTERVIEW_CALIBRATION',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.decisions.approval_workflows',
    'Multi-Stage Hiring Decision Approval Workflows',
    'Govern hiring decisions through multi-tier approvals, overrides, audit trails, and offer eligibility verification',
    'INTERVIEW_CALIBRATION',
    'ENTERPRISE',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.evaluation.monthly_evaluation_limit',
    'Monthly Submitted Evaluation Quota',
    'Maximum number of interview evaluation scorecards submitted per monthly billing cycle',
    'INTERVIEW_CALIBRATION',
    'PREMIUM',
    'NUMERIC_LIMIT',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON CONFLICT (feature_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    classification = EXCLUDED.classification,
    entitlement_type = EXCLUDED.entitlement_type,
    audience = EXCLUDED.audience,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 8) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
        ) VALUES
            (8, 'interview.evaluation.structured_scorecards', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.evaluation.custom_templates', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.evaluation.completion_tracking', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.evaluation.consolidated_workspace', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.decisions.approval_workflows', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.evaluation.monthly_evaluation_limit', 'NUMERIC_LIMIT', true, 25, true, '{"defaultLimit":25}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            value_type = EXCLUDED.value_type,
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_included = EXCLUDED.is_included,
            config_json = EXCLUDED.config_json,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 9) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
        ) VALUES
            (9, 'interview.evaluation.structured_scorecards', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.evaluation.custom_templates', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.evaluation.completion_tracking', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.evaluation.consolidated_workspace', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.decisions.approval_workflows', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.evaluation.monthly_evaluation_limit', 'NUMERIC_LIMIT', true, 500, true, '{"defaultLimit":500}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            value_type = EXCLUDED.value_type,
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_included = EXCLUDED.is_included,
            config_json = EXCLUDED.config_json,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

-- --------------------------------------------------------------------
-- Migration: V125_1__advanced_interview_scheduling_and_communication_entitlements.sql
-- --------------------------------------------------------------------
ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS reschedule_count INTEGER DEFAULT 0 NOT NULL,
    ADD COLUMN IF NOT EXISTS last_rescheduled_at TIMESTAMP WITH TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_interviews_reschedule_count ON interviews(company_id, reschedule_count)^^^

INSERT INTO billing_usage_metrics (
    metric_key,
    display_name,
    description,
    measurement_unit,
    metric_type,
    aggregation_method,
    is_billable,
    is_quota_limited,
    status,
    created_at,
    updated_at
)
VALUES (
    'company.interviews.scheduled',
    'Scheduled Interviews Count',
    'Count of candidate interviews scheduled per monthly billing cycle',
    'interviews',
    'EVENT_COUNT',
    'COUNT',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    metric_type = EXCLUDED.metric_type,
    aggregation_method = EXCLUDED.aggregation_method,
    is_billable = EXCLUDED.is_billable,
    is_quota_limited = EXCLUDED.is_quota_limited,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP^^^

INSERT INTO billing_feature_catalog (
    feature_key,
    display_name,
    description,
    category,
    classification,
    entitlement_type,
    audience,
    status,
    is_mandatory,
    schema_version,
    created_at,
    updated_at
)
VALUES
(
    'interview.scheduling.conflict_detection',
    'Advanced Conflict Detection & Availability Matrix',
    'Real-time multi-calendar conflict detection, working hours enforcement, and exception windows',
    'INTERVIEW_SCHEDULING',
    'CORE',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.scheduling.custom_timezones',
    'Timezone Translation & Global Scheduling',
    'Automated multi-timezone translation, DST transitions, and international candidate coordination',
    'INTERVIEW_SCHEDULING',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.scheduling.multi_interviewer',
    'Multi-Interviewer Panel Coordination',
    'Coordinate panel interviews, multi-interviewer schedules, and collaborative assignments',
    'INTERVIEW_SCHEDULING',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.communication.custom_templates',
    'Custom Interview Communication Templates',
    'Customizable email and notification templates for interview invitations, updates, and cancellations',
    'INTERVIEW_COMMUNICATION',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.communication.automated_reminders',
    'Automated Candidate & Interviewer Reminders',
    'Configurable automated interview reminder notifications and deadline alerts',
    'INTERVIEW_COMMUNICATION',
    'CORE',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'interview.scheduling.monthly_scheduled_limit',
    'Monthly Scheduled Interview Quota',
    'Maximum number of interviews scheduled per monthly billing cycle',
    'INTERVIEW_SCHEDULING',
    'PREMIUM',
    'NUMERIC_LIMIT',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON CONFLICT (feature_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    classification = EXCLUDED.classification,
    entitlement_type = EXCLUDED.entitlement_type,
    audience = EXCLUDED.audience,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 8) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
        ) VALUES
            (8, 'interview.scheduling.conflict_detection', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.scheduling.custom_timezones', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.scheduling.multi_interviewer', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.communication.custom_templates', 'BOOLEAN', false, NULL, false, '{"enabled":false}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.communication.automated_reminders', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (8, 'interview.scheduling.monthly_scheduled_limit', 'NUMERIC_LIMIT', true, 50, true, '{"defaultLimit":50}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            value_type = EXCLUDED.value_type,
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_included = EXCLUDED.is_included,
            config_json = EXCLUDED.config_json,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 9) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id, feature_code, value_type, boolean_value, numeric_limit, is_included, config_json, status, created_at, updated_at
        ) VALUES
            (9, 'interview.scheduling.conflict_detection', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.scheduling.custom_timezones', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.scheduling.multi_interviewer', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.communication.custom_templates', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.communication.automated_reminders', 'BOOLEAN', true, NULL, true, '{"enabled":true}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP),
            (9, 'interview.scheduling.monthly_scheduled_limit', 'NUMERIC_LIMIT', true, 999999, true, '{"defaultLimit":999999}', 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            value_type = EXCLUDED.value_type,
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_included = EXCLUDED.is_included,
            config_json = EXCLUDED.config_json,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

-- --------------------------------------------------------------------
-- Migration: V126_1__enterprise_recruitment_analytics_and_team_performance_entitlements.sql
-- --------------------------------------------------------------------
CREATE INDEX IF NOT EXISTS idx_job_applications_comp_job_created 
    ON job_applications(company_id, job_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_job_applications_comp_recruiter_status
    ON job_applications(company_id, assigned_recruiter_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_comp_created_status
    ON job_offers(company_id, created_at DESC, status)^^^

INSERT INTO billing_usage_metrics (
    metric_key,
    display_name,
    description,
    measurement_unit,
    metric_type,
    aggregation_method,
    is_billable,
    is_quota_limited,
    status,
    created_at,
    updated_at
)
VALUES (
    'company.analytics.reports_exported',
    'Exported Analytics Reports',
    'Count of recruitment analytics and funnel reports exported to CSV per monthly billing cycle',
    'reports',
    'EVENT_COUNT',
    'COUNT',
    true,
    true,
    'ACTIVE',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON CONFLICT (metric_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    measurement_unit = EXCLUDED.measurement_unit,
    metric_type = EXCLUDED.metric_type,
    aggregation_method = EXCLUDED.aggregation_method,
    is_billable = EXCLUDED.is_billable,
    is_quota_limited = EXCLUDED.is_quota_limited,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP^^^

INSERT INTO billing_feature_catalog (
    feature_key,
    display_name,
    description,
    category,
    classification,
    entitlement_type,
    audience,
    status,
    is_mandatory,
    schema_version,
    created_at,
    updated_at
)
VALUES
(
    'analytics.reporting.standard',
    'Standard Recruitment Pipeline Analytics',
    'Basic company recruitment overview, active job metrics, and high-level candidate counts',
    'ANALYTICS_REPORTING',
    'CORE',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'analytics.recruitment.advanced_funnel',
    'Detailed Hiring Funnel & Stage Conversions',
    'Stage-by-stage hiring funnel analysis, drop-off rates, and granular candidate lifecycle conversions',
    'ANALYTICS_REPORTING',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'analytics.recruitment.time_metrics',
    'Time-to-Hire & Stage-Duration Analytics',
    'Time-to-screen, time-to-interview, time-to-offer, and time-to-hire percentiles and SLA metrics',
    'ANALYTICS_REPORTING',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'analytics.recruitment.team_performance',
    'Recruiter Workload & Hiring Team Activity',
    'Operational recruiter workloads, unreviewed application counts, and overdue evaluation tracking',
    'ANALYTICS_REPORTING',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'analytics.recruitment.job_outcomes',
    'Job Performance & Hiring Outcome Analytics',
    'Job-level conversion drilldowns, offer acceptance analysis, and hiring decision outcome reports',
    'ANALYTICS_REPORTING',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'analytics.recruitment.export',
    'Report Export & Data Extraction',
    'Export sanitized CSV reports for recruitment funnel, applications, and team workloads',
    'ANALYTICS_REPORTING',
    'PREMIUM',
    'BOOLEAN',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
),
(
    'analytics.recruitment.monthly_export_limit',
    'Monthly Exported Report Quota',
    'Maximum number of analytics reports exported to CSV per billing cycle',
    'ANALYTICS_REPORTING',
    'QUOTA',
    'NUMERIC_LIMIT',
    'COMPANY',
    'ACTIVE',
    false,
    1,
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
)
ON CONFLICT (feature_key) DO UPDATE SET
    display_name = EXCLUDED.display_name,
    description = EXCLUDED.description,
    category = EXCLUDED.category,
    classification = EXCLUDED.classification,
    entitlement_type = EXCLUDED.entitlement_type,
    audience = EXCLUDED.audience,
    status = EXCLUDED.status,
    updated_at = CURRENT_TIMESTAMP^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 8) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id,
            feature_code,
            feature_name,
            value_type,
            boolean_value,
            numeric_limit,
            is_included,
            is_unlimited,
            status,
            created_at,
            updated_at,
            version
        )
        VALUES
        (8, 'analytics.reporting.standard', 'Standard Recruitment Pipeline Analytics', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (8, 'analytics.recruitment.advanced_funnel', 'Detailed Hiring Funnel & Stage Conversions', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (8, 'analytics.recruitment.time_metrics', 'Time-to-Hire & Stage-Duration Analytics', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (8, 'analytics.recruitment.team_performance', 'Recruiter Workload & Hiring Team Activity', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (8, 'analytics.recruitment.job_outcomes', 'Job Performance & Hiring Outcome Analytics', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (8, 'analytics.recruitment.export', 'Report Export & Data Extraction', 'BOOLEAN', false, NULL, false, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (8, 'analytics.recruitment.monthly_export_limit', 'Monthly Exported Report Quota', 'NUMERIC', true, 10, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_included = EXCLUDED.is_included,
            is_unlimited = EXCLUDED.is_unlimited,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM billing_subscription_plans WHERE id = 9) THEN
        INSERT INTO billing_plan_capabilities (
            plan_id,
            feature_code,
            feature_name,
            value_type,
            boolean_value,
            numeric_limit,
            is_included,
            is_unlimited,
            status,
            created_at,
            updated_at,
            version
        )
        VALUES
        (9, 'analytics.reporting.standard', 'Standard Recruitment Pipeline Analytics', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (9, 'analytics.recruitment.advanced_funnel', 'Detailed Hiring Funnel & Stage Conversions', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (9, 'analytics.recruitment.time_metrics', 'Time-to-Hire & Stage-Duration Analytics', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (9, 'analytics.recruitment.team_performance', 'Recruiter Workload & Hiring Team Activity', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (9, 'analytics.recruitment.job_outcomes', 'Job Performance & Hiring Outcome Analytics', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (9, 'analytics.recruitment.export', 'Report Export & Data Extraction', 'BOOLEAN', true, NULL, true, false, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
        (9, 'analytics.recruitment.monthly_export_limit', 'Monthly Exported Report Quota', 'NUMERIC', true, 999999, true, true, 'ACTIVE', CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
        ON CONFLICT (plan_id, feature_code) WHERE plan_version_id IS NULL DO UPDATE SET
            boolean_value = EXCLUDED.boolean_value,
            numeric_limit = EXCLUDED.numeric_limit,
            is_included = EXCLUDED.is_included,
            is_unlimited = EXCLUDED.is_unlimited,
            status = EXCLUDED.status,
            updated_at = CURRENT_TIMESTAMP;
    END IF;
END $$^^^

-- --------------------------------------------------------------------
-- Migration: V127_1__recruitment_entitlement_enforcement_and_usage_quotas.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS recruitment_usage_periods (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    period_start TIMESTAMPTZ NOT NULL,
    period_end TIMESTAMPTZ NOT NULL,
    quota_limit BIGINT NOT NULL DEFAULT 0,
    committed_usage BIGINT NOT NULL DEFAULT 0,
    active_reserved_usage BIGINT NOT NULL DEFAULT 0,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_recruitment_usage_period UNIQUE (company_id, feature_key, period_start),
    CONSTRAINT chk_period_order CHECK (period_end > period_start),
    CONSTRAINT chk_positive_limit CHECK (quota_limit >= 0),
    CONSTRAINT chk_positive_committed CHECK (committed_usage >= 0),
    CONSTRAINT chk_positive_reserved CHECK (active_reserved_usage >= 0)
)^^^

CREATE INDEX IF NOT EXISTS idx_usage_period_company_feat ON recruitment_usage_periods (company_id, feature_key)^^^

CREATE INDEX IF NOT EXISTS idx_usage_period_end ON recruitment_usage_periods (period_end)^^^

CREATE TABLE IF NOT EXISTS recruitment_quota_reservations (
    id BIGSERIAL PRIMARY KEY,
    reservation_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    idempotency_key VARCHAR(128),
    quantity BIGINT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'RESERVED',
    period_id BIGINT REFERENCES recruitment_usage_periods(id) ON DELETE SET NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    committed_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata_json TEXT,
    CONSTRAINT uk_recruitment_reservation_company_idempotency UNIQUE (company_id, idempotency_key),
    CONSTRAINT chk_res_quantity CHECK (quantity > 0)
)^^^

CREATE INDEX IF NOT EXISTS idx_quota_res_company_feat ON recruitment_quota_reservations (company_id, feature_key)^^^

CREATE INDEX IF NOT EXISTS idx_quota_res_status_expires ON recruitment_quota_reservations (status, expires_at)^^^

CREATE INDEX IF NOT EXISTS idx_quota_res_idempotency ON recruitment_quota_reservations (idempotency_key)^^^

CREATE TABLE IF NOT EXISTS recruitment_usage_ledgers (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    period_id BIGINT NOT NULL,
    reservation_id VARCHAR(64),
    delta_units BIGINT NOT NULL,
    balance_after BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL,
    idempotency_key VARCHAR(128),
    reason VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_usage_ledger_company_feat ON recruitment_usage_ledgers (company_id, feature_key)^^^

CREATE INDEX IF NOT EXISTS idx_usage_ledger_created ON recruitment_usage_ledgers (created_at)^^^

CREATE TABLE IF NOT EXISTS recruitment_idempotency_records (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    operation VARCHAR(64) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    response_status INT NOT NULL,
    response_body TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_recruitment_idempotency UNIQUE (company_id, idempotency_key, operation)
)^^^

CREATE INDEX IF NOT EXISTS idx_recruitment_idempotency_lookup ON recruitment_idempotency_records (company_id, idempotency_key, operation)^^^

CREATE TABLE IF NOT EXISTS recruitment_enforcement_audits (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    user_id BIGINT,
    masked_user_email VARCHAR(128),
    feature_key VARCHAR(100) NOT NULL,
    decision VARCHAR(32) NOT NULL,
    reason_code VARCHAR(64) NOT NULL,
    requested_units BIGINT,
    remaining_units BIGINT,
    correlation_id VARCHAR(64),
    client_ip VARCHAR(45),
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_enforcement_audit_company ON recruitment_enforcement_audits (company_id)^^^

CREATE INDEX IF NOT EXISTS idx_enforcement_audit_eval_at ON recruitment_enforcement_audits (evaluated_at)^^^

CREATE INDEX IF NOT EXISTS idx_enforcement_audit_corr_id ON recruitment_enforcement_audits (correlation_id)^^^

-- --------------------------------------------------------------------
-- Migration: V128_1__subscription_reconciliation_and_payment_events.sql
-- --------------------------------------------------------------------
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS provider_subscription_id VARCHAR(128)^^^

CREATE INDEX IF NOT EXISTS idx_sub_provider_sub ON billing_subscriptions(provider_subscription_id)^^^

CREATE TABLE IF NOT EXISTS billing_subscription_reconciliation_audits (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    subscription_id BIGINT NOT NULL,
    previous_status VARCHAR(32),
    reconciled_status VARCHAR(32) NOT NULL,
    discrepancy_type VARCHAR(64),
    action_taken VARCHAR(64) NOT NULL,
    discrepancy_details TEXT,
    actor VARCHAR(100) NOT NULL,
    correlation_id VARCHAR(64),
    reconciled_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_sub_rec_audit_company ON billing_subscription_reconciliation_audits(company_id)^^^

CREATE INDEX IF NOT EXISTS idx_sub_rec_audit_sub ON billing_subscription_reconciliation_audits(subscription_id)^^^

CREATE INDEX IF NOT EXISTS idx_sub_rec_audit_time ON billing_subscription_reconciliation_audits(reconciled_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_sub_rec_audit_corr ON billing_subscription_reconciliation_audits(correlation_id)^^^

-- --------------------------------------------------------------------
-- Migration: V129_1__company_policy_overrides_and_feature_eligibility.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS company_policy_overrides (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50) NOT NULL DEFAULT 'COMPANY_POLICY',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    config_json TEXT,
    version INTEGER NOT NULL DEFAULT 1,
    effective_from TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    created_by VARCHAR(150),
    updated_by VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_comp_override_feat_cat UNIQUE (company_id, feature_key, policy_category)
)^^^

CREATE INDEX IF NOT EXISTS idx_comp_override_company 
    ON company_policy_overrides (company_id)^^^

CREATE INDEX IF NOT EXISTS idx_comp_override_lookup 
    ON company_policy_overrides (company_id, feature_key)^^^

CREATE TABLE IF NOT EXISTS company_policy_override_audits (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50),
    action VARCHAR(50) NOT NULL, -- CREATED, UPDATED, DELETED
    previous_value TEXT,
    new_value TEXT,
    version INTEGER,
    actor VARCHAR(150) NOT NULL,
    reason VARCHAR(500),
    correlation_id VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_policy_audit_company 
    ON company_policy_override_audits (company_id)^^^

CREATE INDEX IF NOT EXISTS idx_policy_audit_created 
    ON company_policy_override_audits (created_at DESC)^^^

-- --------------------------------------------------------------------
-- Migration: V130_1__recommendation_governance_and_quality.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS recommendation_evaluation_runs (
    id BIGSERIAL PRIMARY KEY,
    evaluation_id VARCHAR(64) NOT NULL UNIQUE,
    scope VARCHAR(32) NOT NULL,
    tenant_id BIGINT,
    metric_definitions_version VARCHAR(32) NOT NULL DEFAULT 'v1.0',
    recommendation_rule_version VARCHAR(32) NOT NULL DEFAULT 'v1.0-deterministic',
    window_start TIMESTAMP NOT NULL,
    window_end TIMESTAMP NOT NULL,
    eligible_records_count BIGINT NOT NULL DEFAULT 0,
    evaluated_records_count BIGINT NOT NULL DEFAULT 0,
    excluded_records_count BIGINT NOT NULL DEFAULT 0,
    feedback_coverage_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    positive_feedback_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    dismissal_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    action_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    stale_recommendation_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    explanation_completeness_rate DOUBLE PRECISION NOT NULL DEFAULT 100.0,
    data_quality_failure_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    duplicate_recommendation_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    execution_summary VARCHAR(1000),
    triggered_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_eval_run_id ON recommendation_evaluation_runs (evaluation_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_eval_scope_tenant ON recommendation_evaluation_runs (scope, tenant_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_eval_status_created ON recommendation_evaluation_runs (status, created_at)^^^

CREATE TABLE IF NOT EXISTS recommendation_governance_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_id VARCHAR(64) NOT NULL UNIQUE,
    evaluation_run_id VARCHAR(64),
    company_id BIGINT,
    finding_type VARCHAR(40) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    review_status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    title VARCHAR(255) NOT NULL,
    description VARCHAR(2000) NOT NULL,
    impact_assessment VARCHAR(1000),
    recommended_remediation VARCHAR(1000),
    reviewed_by VARCHAR(100),
    review_notes VARCHAR(2000),
    reviewed_at TIMESTAMP,
    resolved_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_finding_id ON recommendation_governance_findings (finding_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_finding_eval_run ON recommendation_governance_findings (evaluation_run_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_finding_status_sev ON recommendation_governance_findings (review_status, severity)^^^

CREATE INDEX IF NOT EXISTS idx_rec_finding_company ON recommendation_governance_findings (company_id)^^^

CREATE TABLE IF NOT EXISTS recommendation_fairness_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id VARCHAR(64) NOT NULL UNIQUE,
    evaluation_run_id VARCHAR(64),
    company_id BIGINT,
    methodology_version VARCHAR(32) NOT NULL DEFAULT 'v1.0-operational-disparity',
    operational_group_dimension VARCHAR(40) NOT NULL,
    operational_group_value VARCHAR(100) NOT NULL,
    eligible_count BIGINT NOT NULL DEFAULT 0,
    evaluated_count BIGINT NOT NULL DEFAULT 0,
    action_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    dismissal_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    stale_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    explanation_completeness_rate DOUBLE PRECISION NOT NULL DEFAULT 100.0,
    disparity_index DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    findings_summary VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_fairness_assessment_id ON recommendation_fairness_assessments (assessment_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_fairness_eval_run ON recommendation_fairness_assessments (evaluation_run_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_fairness_dimension ON recommendation_fairness_assessments (operational_group_dimension, operational_group_value)^^^

CREATE TABLE IF NOT EXISTS recommendation_governance_audits (
    id BIGSERIAL PRIMARY KEY,
    action VARCHAR(50) NOT NULL,
    entity_type VARCHAR(50) NOT NULL,
    entity_id VARCHAR(100) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    tenant_id BIGINT,
    details VARCHAR(2000),
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_gov_audit_action_time ON recommendation_governance_audits (action, timestamp)^^^

CREATE INDEX IF NOT EXISTS idx_rec_gov_audit_entity ON recommendation_governance_audits (entity_type, entity_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_gov_audit_tenant ON recommendation_governance_audits (tenant_id, timestamp)^^^

-- --------------------------------------------------------------------
-- Migration: V131_1__workflow_automation_and_emergency_controls.sql
-- --------------------------------------------------------------------
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS lifecycle_status VARCHAR(50) DEFAULT 'DRAFT'^^^

ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approved_by VARCHAR(100)^^^

ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP^^^

ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS published_at TIMESTAMP^^^

ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approval_notes VARCHAR(1000)^^^

UPDATE automation_rules SET lifecycle_status = 'PUBLISHED' WHERE status = 'ACTIVE' AND lifecycle_status IS NULL^^^

UPDATE automation_rules SET lifecycle_status = 'PAUSED' WHERE status = 'PAUSED' AND lifecycle_status IS NULL^^^

UPDATE automation_rules SET lifecycle_status = 'RETIRED' WHERE status IN ('DISABLED', 'ARCHIVED') AND lifecycle_status IS NULL^^^

UPDATE automation_rules SET lifecycle_status = 'DRAFT' WHERE lifecycle_status IS NULL^^^

CREATE INDEX IF NOT EXISTS idx_automation_rules_lifecycle ON automation_rules (lifecycle_status)^^^

CREATE TABLE IF NOT EXISTS workflow_kill_switches (
    id BIGSERIAL PRIMARY KEY,
    control_type VARCHAR(50) NOT NULL,
    target_identifier VARCHAR(100) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    reason VARCHAR(500),
    updated_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_wf_kill_switch_type_target UNIQUE (control_type, target_identifier)
)^^^

CREATE INDEX IF NOT EXISTS idx_wf_kill_switch_active ON workflow_kill_switches (control_type, active)^^^

CREATE TABLE IF NOT EXISTS workflow_emergency_audits (
    id BIGSERIAL PRIMARY KEY,
    action VARCHAR(60) NOT NULL,
    target_identifier VARCHAR(100) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    reason VARCHAR(500),
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_wf_emerg_audit_time ON workflow_emergency_audits (timestamp)^^^

CREATE INDEX IF NOT EXISTS idx_wf_emerg_audit_target ON workflow_emergency_audits (target_identifier)^^^

-- --------------------------------------------------------------------
-- Migration: V132_1__super_admin_operations_governance.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS admin_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    affected_service VARCHAR(100),
    tenant_id BIGINT,
    assigned_to VARCHAR(100),
    reported_by VARCHAR(100) NOT NULL,
    linked_alert_id VARCHAR(64),
    correlation_id VARCHAR(64),
    trace_id VARCHAR(64),
    resolution_summary TEXT,
    root_cause TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acknowledged_at TIMESTAMP,
    resolved_at TIMESTAMP,
    closed_at TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_admin_incidents_status_sev ON admin_incidents (status, severity)^^^

CREATE INDEX IF NOT EXISTS idx_admin_incidents_created_at ON admin_incidents (created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_admin_incidents_tenant_id ON admin_incidents (tenant_id)^^^

CREATE INDEX IF NOT EXISTS idx_admin_incidents_linked_alert ON admin_incidents (linked_alert_id)^^^

CREATE INDEX IF NOT EXISTS idx_admin_incidents_correlation_id ON admin_incidents (correlation_id)^^^

CREATE TABLE IF NOT EXISTS admin_incident_timeline (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(64) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    action VARCHAR(64) NOT NULL,
    note TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_admin_incident_timeline_inc_id ON admin_incident_timeline (incident_id, created_at ASC)^^^

CREATE TABLE IF NOT EXISTS platform_configuration_changes (
    id BIGSERIAL PRIMARY KEY,
    change_ref VARCHAR(64) NOT NULL UNIQUE,
    config_key VARCHAR(100) NOT NULL,
    category VARCHAR(64) NOT NULL,
    current_value TEXT,
    proposed_value TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    version INTEGER NOT NULL DEFAULT 1,
    requested_by VARCHAR(100) NOT NULL,
    approved_by VARCHAR(100),
    justification TEXT NOT NULL,
    rejection_reason TEXT,
    correlation_id VARCHAR(64),
    published_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_cfg_changes_key_ver ON platform_configuration_changes (config_key, version DESC)^^^

CREATE INDEX IF NOT EXISTS idx_cfg_changes_status ON platform_configuration_changes (status)^^^

CREATE INDEX IF NOT EXISTS idx_cfg_changes_created ON platform_configuration_changes (created_at DESC)^^^

-- --------------------------------------------------------------------
-- Migration: V133_1__messaging_reliability_dead_letter_and_reconciliation.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS dead_letter_messages (
    id BIGSERIAL PRIMARY KEY,
    dlq_id VARCHAR(64) NOT NULL UNIQUE,
    event_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    event_version INTEGER NOT NULL DEFAULT 1,
    producer VARCHAR(100) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    destination VARCHAR(200),
    failure_category VARCHAR(64) NOT NULL,
    failure_reason TEXT NOT NULL,
    error_details TEXT,
    attempt_count INTEGER NOT NULL DEFAULT 1,
    payload_preview TEXT,
    payload_reference VARCHAR(255),
    status VARCHAR(32) NOT NULL DEFAULT 'DEAD_LETTERED',
    tenant_id VARCHAR(128),
    correlation_id VARCHAR(64),
    trace_id VARCHAR(64),
    replay_count INTEGER NOT NULL DEFAULT 0,
    last_replayed_at TIMESTAMP WITHOUT TIME ZONE,
    last_replayed_by VARCHAR(100),
    quarantined_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_dlq_status_cat ON dead_letter_messages (status, failure_category)^^^

CREATE INDEX IF NOT EXISTS idx_dlq_type_consumer ON dead_letter_messages (event_type, consumer_name)^^^

CREATE INDEX IF NOT EXISTS idx_dlq_tenant_time ON dead_letter_messages (tenant_id, quarantined_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_dlq_event_id ON dead_letter_messages (event_id)^^^

CREATE INDEX IF NOT EXISTS idx_dlq_correlation_id ON dead_letter_messages (correlation_id)^^^

CREATE TABLE IF NOT EXISTS event_reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL UNIQUE,
    scope VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    tenant_id VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'STARTED',
    checkpoint_timestamp TIMESTAMP WITHOUT TIME ZONE,
    records_inspected BIGINT NOT NULL DEFAULT 0,
    consistent_count BIGINT NOT NULL DEFAULT 0,
    inconsistent_count BIGINT NOT NULL DEFAULT 0,
    repaired_count BIGINT NOT NULL DEFAULT 0,
    unresolved_count BIGINT NOT NULL DEFAULT 0,
    initiated_by VARCHAR(100) NOT NULL,
    justification TEXT,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    error_message TEXT
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_runs_status ON event_reconciliation_runs (status)^^^

CREATE INDEX IF NOT EXISTS idx_rec_runs_started ON event_reconciliation_runs (started_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_rec_runs_tenant ON event_reconciliation_runs (tenant_id, started_at DESC)^^^

CREATE TABLE IF NOT EXISTS event_reconciliation_items (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL,
    item_ref VARCHAR(64) NOT NULL,
    inconsistency_type VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    event_id VARCHAR(255),
    event_type VARCHAR(100),
    source_table VARCHAR(64),
    source_record_id BIGINT,
    details TEXT,
    repair_action VARCHAR(64) DEFAULT 'NONE',
    repair_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    repaired_at TIMESTAMP WITHOUT TIME ZONE,
    repaired_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_items_run ON event_reconciliation_items (run_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_items_event_id ON event_reconciliation_items (event_id)^^^

CREATE INDEX IF NOT EXISTS idx_rec_items_type_status ON event_reconciliation_items (inconsistency_type, repair_status)^^^

-- --------------------------------------------------------------------
-- Migration: V134_1__distributed_cache_strategy_and_invalidation.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS distributed_cache_policies (
    namespace VARCHAR(100) PRIMARY KEY,
    service_name VARCHAR(100) NOT NULL,
    domain VARCHAR(100) NOT NULL,
    canonical_source VARCHAR(100) NOT NULL,
    default_ttl_seconds BIGINT NOT NULL DEFAULT 300,
    max_ttl_seconds BIGINT NOT NULL DEFAULT 3600,
    jitter_ratio NUMERIC(4,2) NOT NULL DEFAULT 0.15,
    allow_negative_caching BOOLEAN NOT NULL DEFAULT FALSE,
    negative_ttl_seconds BIGINT NOT NULL DEFAULT 60,
    tenant_isolated BOOLEAN NOT NULL DEFAULT TRUE,
    eviction_eligible BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
)^^^

CREATE TABLE IF NOT EXISTS distributed_cache_invalidation_events (
    id BIGSERIAL PRIMARY KEY,
    invalidation_id VARCHAR(64) NOT NULL UNIQUE,
    namespace VARCHAR(100) NOT NULL,
    cache_key_pattern VARCHAR(255) NOT NULL,
    tenant_id VARCHAR(128),
    resource_type VARCHAR(100),
    resource_id VARCHAR(100),
    resource_version BIGINT,
    reason VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    error_message TEXT,
    triggered_by VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_dist_cache_inval_status ON distributed_cache_invalidation_events (status)^^^

CREATE INDEX IF NOT EXISTS idx_dist_cache_inval_namespace ON distributed_cache_invalidation_events (namespace)^^^

CREATE INDEX IF NOT EXISTS idx_dist_cache_inval_tenant ON distributed_cache_invalidation_events (tenant_id)^^^

CREATE INDEX IF NOT EXISTS idx_dist_cache_inval_created ON distributed_cache_invalidation_events (created_at)^^^

-- --------------------------------------------------------------------
-- Migration: V135_1__search_history_and_popular_queries.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS search_recent_history (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    query VARCHAR(255) NOT NULL,
    category VARCHAR(50) DEFAULT 'ALL',
    tenant_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

ALTER TABLE IF EXISTS search_recent_history
    ADD COLUMN IF NOT EXISTS tenant_id BIGINT^^^

CREATE INDEX IF NOT EXISTS idx_recent_history_user_query
    ON search_recent_history(user_id, query)^^^

CREATE TABLE IF NOT EXISTS search_popular_queries (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    query VARCHAR(255) NOT NULL,
    normalized_query VARCHAR(255) NOT NULL,
    category VARCHAR(50) DEFAULT 'ALL',
    tenant_id BIGINT,
    search_count BIGINT DEFAULT 1,
    unique_users_count BIGINT DEFAULT 1,
    last_searched_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_popular_queries_lookup
    ON search_popular_queries(tenant_id, category, search_count DESC)^^^

CREATE INDEX IF NOT EXISTS idx_popular_queries_norm
    ON search_popular_queries(normalized_query)^^^

-- --------------------------------------------------------------------
-- Migration: V136_1__user_search_preferences_and_relevance_optimization.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS user_search_preferences (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT,
    personalization_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    preferred_locations TEXT, -- JSON array of strings e.g. ["Bengaluru", "Remote", "Hyderabad"]
    remote_only BOOLEAN DEFAULT FALSE,
    location_boost_weight DOUBLE PRECISION DEFAULT 0.25,
    preferred_employment_types TEXT, -- JSON array e.g. ["FULL_TIME", "CONTRACT"]
    employment_boost_weight DOUBLE PRECISION DEFAULT 0.20,
    min_experience_years DOUBLE PRECISION DEFAULT 0.0,
    max_experience_years DOUBLE PRECISION DEFAULT 30.0,
    experience_boost_weight DOUBLE PRECISION DEFAULT 0.20,
    preferred_skills TEXT, -- JSON array e.g. ["Java", "Spring Boot", "Docker", "PostgreSQL"]
    required_skills TEXT,  -- JSON array of user-designated must-haves
    skill_boost_weight DOUBLE PRECISION DEFAULT 0.35,
    preferred_industries TEXT,   -- JSON array e.g. ["Software & IT", "Financial Services"]
    preferred_departments TEXT,  -- JSON array e.g. ["Engineering", "Cloud Infrastructure"]
    industry_boost_weight DOUBLE PRECISION DEFAULT 0.15,
    default_sort VARCHAR(50) DEFAULT 'relevance',
    default_page_size INT DEFAULT 20,
    default_domain VARCHAR(50) DEFAULT 'JOB',
    filter_sidebar_default_open BOOLEAN DEFAULT TRUE,
    compact_card_view BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT DEFAULT 0,
    CONSTRAINT uq_user_search_preferences_user UNIQUE (user_id),
    CONSTRAINT chk_exp_range CHECK (min_experience_years <= max_experience_years)
)^^^

ALTER TABLE user_search_preferences ALTER COLUMN location_boost_weight TYPE DOUBLE PRECISION^^^
ALTER TABLE user_search_preferences ALTER COLUMN employment_boost_weight TYPE DOUBLE PRECISION^^^
ALTER TABLE user_search_preferences ALTER COLUMN min_experience_years TYPE DOUBLE PRECISION^^^
ALTER TABLE user_search_preferences ALTER COLUMN max_experience_years TYPE DOUBLE PRECISION^^^
ALTER TABLE user_search_preferences ALTER COLUMN experience_boost_weight TYPE DOUBLE PRECISION^^^
ALTER TABLE user_search_preferences ALTER COLUMN skill_boost_weight TYPE DOUBLE PRECISION^^^
ALTER TABLE user_search_preferences ALTER COLUMN industry_boost_weight TYPE DOUBLE PRECISION^^^

CREATE INDEX IF NOT EXISTS idx_user_search_prefs_user_id ON user_search_preferences(user_id)^^^

CREATE INDEX IF NOT EXISTS idx_user_search_prefs_tenant_id ON user_search_preferences(tenant_id)^^^

CREATE INDEX IF NOT EXISTS idx_user_search_prefs_enabled ON user_search_preferences(personalization_enabled)^^^

-- --------------------------------------------------------------------
-- Migration: V137_1__saved_searches_and_automated_search_alerts.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS search_saved_searches (
    id BIGSERIAL PRIMARY KEY,
    search_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    domain VARCHAR(50) NOT NULL DEFAULT 'JOB',
    owner_user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    query_text VARCHAR(500),
    query_definition_json TEXT NOT NULL,
    schema_version INT NOT NULL DEFAULT 1,
    alert_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    alert_frequency VARCHAR(50) NOT NULL DEFAULT 'DAILY', -- EVERY_15_MINUTES, HOURLY, DAILY, WEEKLY
    notification_channel VARCHAR(50) NOT NULL DEFAULT 'IN_APP_AND_EMAIL', -- IN_APP_AND_EMAIL, IN_APP_ONLY, EMAIL_ONLY
    status VARCHAR(50) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, PAUSED, DISABLED
    last_executed_at TIMESTAMP,
    last_notified_at TIMESTAMP,
    next_execution_at TIMESTAMP,
    last_result_count INT NOT NULL DEFAULT 0,
    last_new_result_count INT NOT NULL DEFAULT 0,
    execution_count INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_saved_searches_owner_domain ON search_saved_searches (owner_user_id, domain)^^^

CREATE INDEX IF NOT EXISTS idx_saved_searches_alert_status ON search_saved_searches (alert_enabled, status, next_execution_at)^^^

CREATE INDEX IF NOT EXISTS idx_saved_searches_tenant ON search_saved_searches (tenant_id, owner_user_id)^^^

CREATE TABLE IF NOT EXISTS search_alert_deliveries (
    id BIGSERIAL PRIMARY KEY,
    saved_search_id BIGINT NOT NULL,
    result_id VARCHAR(128) NOT NULL,
    result_type VARCHAR(50) NOT NULL,
    user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    delivered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notification_id BIGINT
)^^^

CREATE INDEX IF NOT EXISTS idx_alert_deliveries_search_result ON search_alert_deliveries (saved_search_id, result_id)^^^

CREATE INDEX IF NOT EXISTS idx_alert_deliveries_user ON search_alert_deliveries (user_id)^^^

CREATE INDEX IF NOT EXISTS idx_alert_deliveries_search_delivered ON search_alert_deliveries (saved_search_id, delivered_at)^^^

CREATE TABLE IF NOT EXISTS search_alert_execution_history (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(64) NOT NULL UNIQUE,
    saved_search_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING', -- PENDING, RUNNING, COMPLETED, COMPLETED_WITH_ERRORS, FAILED, SKIPPED, CANCELLED
    total_matches INT NOT NULL DEFAULT 0,
    new_matches_count INT NOT NULL DEFAULT 0,
    notification_status VARCHAR(50) NOT NULL DEFAULT 'NOT_SENT', -- SENT, NOT_SENT, FAILED, SKIPPED
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_alert_hist_search_started ON search_alert_execution_history (saved_search_id, started_at)^^^

CREATE INDEX IF NOT EXISTS idx_alert_hist_user ON search_alert_execution_history (user_id)^^^

CREATE INDEX IF NOT EXISTS idx_alert_hist_status ON search_alert_execution_history (status)^^^

-- --------------------------------------------------------------------
-- Migration: V138_1__search_history_and_search_templates.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS search_execution_histories (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    domain VARCHAR(50) NOT NULL DEFAULT 'JOB',
    title VARCHAR(255),
    query_text VARCHAR(500),
    query_definition_json TEXT NOT NULL,
    filters_summary VARCHAR(1000),
    sort_criteria VARCHAR(100),
    status VARCHAR(50) NOT NULL DEFAULT 'SUCCESS',
    result_count INT NOT NULL DEFAULT 0,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    source VARCHAR(50) NOT NULL DEFAULT 'DIRECT_SEARCH',
    schema_version INT NOT NULL DEFAULT 1,
    executed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_search_exec_hist_user_time
    ON search_execution_histories(user_id, executed_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_exec_hist_user_domain
    ON search_execution_histories(user_id, domain)^^^

CREATE INDEX IF NOT EXISTS idx_search_exec_hist_user_status
    ON search_execution_histories(user_id, status)^^^

CREATE TABLE IF NOT EXISTS search_templates (
    id BIGSERIAL PRIMARY KEY,
    template_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    category VARCHAR(100) NOT NULL DEFAULT 'GENERAL',
    tags_json TEXT,
    domain VARCHAR(50) NOT NULL DEFAULT 'JOB',
    query_definition_json TEXT NOT NULL,
    schema_version INT NOT NULL DEFAULT 1,
    usage_count INT NOT NULL DEFAULT 0,
    last_used_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_search_templates_user_cat
    ON search_templates(user_id, category)^^^

CREATE INDEX IF NOT EXISTS idx_search_templates_user_domain
    ON search_templates(user_id, domain)^^^

CREATE INDEX IF NOT EXISTS idx_search_templates_user_updated
    ON search_templates(user_id, updated_at DESC)^^^

-- --------------------------------------------------------------------
-- Migration: V139_1__search_export_and_report_management.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS search_export_jobs (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    job_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    export_name VARCHAR(255) NOT NULL,
    file_format VARCHAR(20) NOT NULL,
    export_scope VARCHAR(30) NOT NULL,
    search_query_snapshot_json TEXT,
    selected_ids_json TEXT,
    selected_columns_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'REQUESTED',
    total_records INT NOT NULL DEFAULT 0,
    processed_records INT NOT NULL DEFAULT 0,
    progress_percent INT NOT NULL DEFAULT 0,
    error_category VARCHAR(100),
    error_message VARCHAR(1000),
    report_id VARCHAR(64),
    created_at TIMESTAMP NOT NULL,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    expires_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_search_export_jobs_user_status ON search_export_jobs (user_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_search_export_jobs_user_created ON search_export_jobs (user_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_export_jobs_tenant_created ON search_export_jobs (tenant_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_export_jobs_status_expires ON search_export_jobs (status, expires_at)^^^

CREATE TABLE IF NOT EXISTS search_reports (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    report_id VARCHAR(64) NOT NULL UNIQUE,
    job_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    report_name VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    file_format VARCHAR(20) NOT NULL,
    file_storage_path VARCHAR(500) NOT NULL,
    file_size_bytes BIGINT NOT NULL DEFAULT 0,
    file_sha256 VARCHAR(64) NOT NULL,
    record_count INT NOT NULL DEFAULT 0,
    download_count INT NOT NULL DEFAULT 0,
    last_downloaded_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    expires_at TIMESTAMP NOT NULL,
    deleted_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_search_reports_user_created ON search_reports (user_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_reports_tenant_created ON search_reports (tenant_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_reports_expires_deleted ON search_reports (expires_at, deleted_at)^^^

CREATE TABLE IF NOT EXISTS search_export_audit_records (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    user_email VARCHAR(255) NOT NULL,
    action_type VARCHAR(50) NOT NULL,
    job_id VARCHAR(64),
    report_id VARCHAR(64),
    details VARCHAR(1000),
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_search_export_audit_user_created ON search_export_audit_records (user_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_export_audit_tenant_created ON search_export_audit_records (tenant_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_export_audit_action_created ON search_export_audit_records (action_type, created_at DESC)^^^

-- --------------------------------------------------------------------
-- Migration: V140_1__search_workspace_and_collections.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS search_workspace_collections (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    collection_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    color VARCHAR(30) DEFAULT '#0A66C2',
    icon VARCHAR(50) DEFAULT 'folder',
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_workspace_cols_user_updated ON search_workspace_collections (user_id, updated_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_workspace_cols_tenant_user ON search_workspace_collections (tenant_id, user_id)^^^

CREATE TABLE IF NOT EXISTS search_workspace_collection_items (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    item_id VARCHAR(64) NOT NULL UNIQUE,
    collection_id VARCHAR(64) NOT NULL,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    resource_type VARCHAR(50) NOT NULL,
    resource_id VARCHAR(64) NOT NULL,
    display_order INT NOT NULL DEFAULT 0,
    notes VARCHAR(500),
    added_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_collection_resource UNIQUE (collection_id, resource_type, resource_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_workspace_col_items_col_order ON search_workspace_collection_items (collection_id, display_order)^^^

CREATE INDEX IF NOT EXISTS idx_workspace_col_items_user_type ON search_workspace_collection_items (user_id, resource_type)^^^

CREATE TABLE IF NOT EXISTS search_workspace_resource_preferences (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    resource_type VARCHAR(50) NOT NULL,
    resource_id VARCHAR(64) NOT NULL,
    is_favorite BOOLEAN NOT NULL DEFAULT FALSE,
    is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
    access_count INT NOT NULL DEFAULT 0,
    last_accessed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL,
    updated_at TIMESTAMP NOT NULL,
    CONSTRAINT uq_user_resource_pref UNIQUE (user_id, resource_type, resource_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_workspace_pref_user_fav ON search_workspace_resource_preferences (user_id, is_favorite)^^^

CREATE INDEX IF NOT EXISTS idx_workspace_pref_user_pinned ON search_workspace_resource_preferences (user_id, is_pinned)^^^

CREATE INDEX IF NOT EXISTS idx_workspace_pref_user_access ON search_workspace_resource_preferences (user_id, last_accessed_at DESC)^^^

CREATE TABLE IF NOT EXISTS search_workspace_user_settings (
    id BIGINT GENERATED BY DEFAULT AS IDENTITY PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    default_view VARCHAR(50) NOT NULL DEFAULT 'OVERVIEW',
    preferred_sort VARCHAR(50) NOT NULL DEFAULT 'LAST_ACCESSED_DESC',
    default_collection_id VARCHAR(64),
    compact_view BOOLEAN NOT NULL DEFAULT FALSE,
    updated_at TIMESTAMP NOT NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_workspace_settings_user ON search_workspace_user_settings (user_id)^^^

-- --------------------------------------------------------------------
-- Migration: V141_1__search_zero_result_recovery_and_recommendations.sql
-- --------------------------------------------------------------------
CREATE TABLE IF NOT EXISTS search_recovery_audits (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    company_id BIGINT,
    search_domain VARCHAR(32) NOT NULL DEFAULT 'JOB',
    original_query TEXT NOT NULL,
    result_count INT NOT NULL DEFAULT 0,
    classification VARCHAR(64) NOT NULL,
    recommendation_count INT NOT NULL DEFAULT 0,
    selected_recommendation_id VARCHAR(128),
    selected_category VARCHAR(64),
    applied_query TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    applied_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_search_recovery_audits_user ON search_recovery_audits(user_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_recovery_audits_company ON search_recovery_audits(company_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_search_recovery_audits_class ON search_recovery_audits(classification)^^^


-- --------------------------------------------------------------------
-- Migration: V142_1__canonical_billing_database_and_integrity_constraints.sql
-- --------------------------------------------------------------------
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM billing_subscription_plans WHERE code = 'FREE') THEN
        INSERT INTO billing_subscription_plans (
            name, code, description, audience, billing_interval, price, currency, trial_period_days, status, display_order, created_at, updated_at, version
        ) VALUES (
            'Free Plan', 'FREE', 'Authoritative Free Tier Plan', 'COMPANY', 'MONTHLY', 1.00, 'INR', 0, 'ACTIVE', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
        );
    END IF;

    IF NOT EXISTS (SELECT 1 FROM billing_subscription_plans WHERE code = 'PREMIUM') THEN
        INSERT INTO billing_subscription_plans (
            name, code, description, audience, billing_interval, price, currency, trial_period_days, status, display_order, created_at, updated_at, version
        ) VALUES (
            'Premium Plan', 'PREMIUM', 'Authoritative Premium Tier Plan', 'COMPANY', 'MONTHLY', 5.00, 'INR', 0, 'ACTIVE', 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
        );
    END IF;

    IF NOT EXISTS (SELECT 1 FROM billing_subscription_plans WHERE code = 'PRO') THEN
        INSERT INTO billing_subscription_plans (
            name, code, description, audience, billing_interval, price, currency, trial_period_days, status, display_order, created_at, updated_at, version
        ) VALUES (
            'Pro Enterprise Plan', 'PRO', 'Authoritative Pro Tier Plan', 'COMPANY', 'MONTHLY', 15.00, 'INR', 0, 'ACTIVE', 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
        );
    END IF;
END $$^^^

DO $$
DECLARE
    default_plan_id BIGINT;
BEGIN
    SELECT id INTO default_plan_id FROM billing_subscription_plans WHERE code = 'FREE' LIMIT 1;
    IF default_plan_id IS NOT NULL THEN
        UPDATE billing_subscriptions 
        SET plan_id = default_plan_id 
        WHERE plan_id IS NULL OR plan_id NOT IN (SELECT id FROM billing_subscription_plans);
    END IF;
END $$^^^

DO $$
BEGIN
    UPDATE billing_subscriptions
    SET status = 'CANCELED',
        cancellation_reason = 'SUPERSEDED_BY_CANONICAL_SUBSCRIPTION',
        canceled_at = CURRENT_TIMESTAMP,
        updated_at = CURRENT_TIMESTAMP
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY company_id 
                       ORDER BY updated_at DESC, id DESC
                   ) as rn
            FROM billing_subscriptions
            WHERE company_id IS NOT NULL 
              AND status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD')
        ) duplicates
        WHERE duplicates.rn > 1
    );

    UPDATE billing_subscriptions
    SET status = 'CANCELED',
        cancellation_reason = 'SUPERSEDED_BY_CANONICAL_SUBSCRIPTION',
        canceled_at = CURRENT_TIMESTAMP,
        updated_at = CURRENT_TIMESTAMP
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY user_id 
                       ORDER BY updated_at DESC, id DESC
                   ) as rn
            FROM billing_subscriptions
            WHERE user_id IS NOT NULL 
              AND status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD')
        ) duplicates
        WHERE duplicates.rn > 1
    );
END $$^^^

DO $$
BEGIN
    UPDATE billing_payment_transactions
    SET provider_payment_id = provider_payment_id || '_dup_' || id
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY provider_payment_id 
                       ORDER BY id ASC
                   ) as rn
            FROM billing_payment_transactions
            WHERE provider_payment_id IS NOT NULL
        ) dup_tx
        WHERE dup_tx.rn > 1
    );

    UPDATE billing_payment_transactions
    SET idempotency_key = idempotency_key || '_dup_' || id
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY idempotency_key 
                       ORDER BY id ASC
                   ) as rn
            FROM billing_payment_transactions
            WHERE idempotency_key IS NOT NULL
        ) dup_ik
        WHERE dup_ik.rn > 1
    );

    UPDATE billing_refunds
    SET provider_refund_id = provider_refund_id || '_dup_' || id
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY provider_refund_id 
                       ORDER BY id ASC
                   ) as rn
            FROM billing_refunds
            WHERE provider_refund_id IS NOT NULL
        ) dup_ref
        WHERE dup_ref.rn > 1
    );
END $$^^^

DO $$
BEGIN
    UPDATE billing_subscriptions
    SET billing_account_id = NULL
    WHERE billing_account_id IS NOT NULL 
      AND billing_account_id NOT IN (SELECT id FROM billing_accounts);

    UPDATE billing_payment_transactions
    SET subscription_id = NULL
    WHERE subscription_id IS NOT NULL 
      AND subscription_id NOT IN (SELECT id FROM billing_subscriptions);

    UPDATE billing_payment_transactions
    SET plan_id = NULL
    WHERE plan_id IS NOT NULL 
      AND plan_id NOT IN (SELECT id FROM billing_subscription_plans);

    UPDATE billing_payment_transactions
    SET billing_account_id = NULL
    WHERE billing_account_id IS NOT NULL 
      AND billing_account_id NOT IN (SELECT id FROM billing_accounts);

    UPDATE billing_invoices
    SET subscription_id = NULL
    WHERE subscription_id IS NOT NULL 
      AND subscription_id NOT IN (SELECT id FROM billing_subscriptions);

    UPDATE billing_invoices
    SET transaction_id = NULL
    WHERE transaction_id IS NOT NULL 
      AND transaction_id NOT IN (SELECT id FROM billing_payment_transactions);

    UPDATE billing_invoices
    SET billing_account_id = NULL
    WHERE billing_account_id IS NOT NULL 
      AND billing_account_id NOT IN (SELECT id FROM billing_accounts);

    UPDATE billing_refunds
    SET subscription_id = NULL
    WHERE subscription_id IS NOT NULL 
      AND subscription_id NOT IN (SELECT id FROM billing_subscriptions);

    UPDATE billing_refunds
    SET invoice_id = NULL
    WHERE invoice_id IS NOT NULL 
      AND invoice_id NOT IN (SELECT id FROM billing_invoices);
END $$^^^

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_sub_plan') THEN
        ALTER TABLE billing_subscriptions
            ADD CONSTRAINT fk_billing_sub_plan
            FOREIGN KEY (plan_id) REFERENCES billing_subscription_plans(id) ON DELETE RESTRICT;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_sub_account') THEN
        ALTER TABLE billing_subscriptions
            ADD CONSTRAINT fk_billing_sub_account
            FOREIGN KEY (billing_account_id) REFERENCES billing_accounts(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_tx_sub') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT fk_billing_tx_sub
            FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_tx_plan') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT fk_billing_tx_plan
            FOREIGN KEY (plan_id) REFERENCES billing_subscription_plans(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_tx_account') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT fk_billing_tx_account
            FOREIGN KEY (billing_account_id) REFERENCES billing_accounts(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_inv_sub') THEN
        ALTER TABLE billing_invoices
            ADD CONSTRAINT fk_billing_inv_sub
            FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_inv_tx') THEN
        ALTER TABLE billing_invoices
            ADD CONSTRAINT fk_billing_inv_tx
            FOREIGN KEY (transaction_id) REFERENCES billing_payment_transactions(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_inv_account') THEN
        ALTER TABLE billing_invoices
            ADD CONSTRAINT fk_billing_inv_account
            FOREIGN KEY (billing_account_id) REFERENCES billing_accounts(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_refund_tx') THEN
        ALTER TABLE billing_refunds
            ADD CONSTRAINT fk_billing_refund_tx
            FOREIGN KEY (transaction_id) REFERENCES billing_payment_transactions(id) ON DELETE RESTRICT;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_refund_sub') THEN
        ALTER TABLE billing_refunds
            ADD CONSTRAINT fk_billing_refund_sub
            FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_refund_inv') THEN
        ALTER TABLE billing_refunds
            ADD CONSTRAINT fk_billing_refund_inv
            FOREIGN KEY (invoice_id) REFERENCES billing_invoices(id) ON DELETE SET NULL;
    END IF;
END $$^^^

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_sub_price_non_negative') THEN
        ALTER TABLE billing_subscriptions
            ADD CONSTRAINT chk_billing_sub_price_non_negative
            CHECK (current_price >= 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_sub_status_valid') THEN
        ALTER TABLE billing_subscriptions
            ADD CONSTRAINT chk_billing_sub_status_valid
            CHECK (status IN ('ACTIVE', 'TRIALING', 'PAST_DUE', 'CANCEL_SCHEDULED', 'CANCELED', 'EXPIRED', 'IN_GRACE_PERIOD', 'SUSPENDED'));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_tx_amount_non_negative') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT chk_billing_tx_amount_non_negative
            CHECK (amount >= 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_tx_status_valid') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT chk_billing_tx_status_valid
            CHECK (status IN ('PENDING', 'SUCCESS', 'SUCCEEDED', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED', 'PROCESSING'));
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_inv_amounts_non_negative') THEN
        ALTER TABLE billing_invoices
            ADD CONSTRAINT chk_billing_inv_amounts_non_negative
            CHECK (total_amount >= 0 AND subtotal >= 0 AND amount_paid >= 0 AND amount_due >= 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_refund_amount_positive') THEN
        ALTER TABLE billing_refunds
            ADD CONSTRAINT chk_billing_refund_amount_positive
            CHECK (amount > 0);
    END IF;

    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_plan_price_non_negative') THEN
        ALTER TABLE billing_subscription_plans
            ADD CONSTRAINT chk_billing_plan_price_non_negative
            CHECK (price >= 0);
    END IF;
END $$^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_sub_active_company
    ON billing_subscriptions (company_id)
    WHERE status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD')
      AND company_id IS NOT NULL^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_sub_active_user
    ON billing_subscriptions (user_id)
    WHERE status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD')
      AND user_id IS NOT NULL^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_tx_provider_payment
    ON billing_payment_transactions (provider_payment_id)
    WHERE provider_payment_id IS NOT NULL^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_tx_idempotency_key
    ON billing_payment_transactions (idempotency_key)
    WHERE idempotency_key IS NOT NULL^^^

CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_refund_provider_id
    ON billing_refunds (provider_refund_id)
    WHERE provider_refund_id IS NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_billing_sub_company_status
    ON billing_subscriptions (company_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_billing_sub_user_status
    ON billing_subscriptions (user_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_billing_tx_cust_date
    ON billing_payment_transactions (customer_id, customer_type, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_billing_inv_company_date
    ON billing_invoices (company_id, invoice_date DESC)^^^

CREATE INDEX IF NOT EXISTS idx_billing_inv_user_date
    ON billing_invoices (user_id, invoice_date DESC)^^^


-- =========================================================================
-- HIRRAPP BILLING — MODULE 19: ADVANCED ABUSE DETECTION, RATE LIMITING & SECURITY INCIDENTS
-- =========================================================================

CREATE TABLE IF NOT EXISTS billing_security_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(128) NOT NULL UNIQUE,
    incident_type VARCHAR(64) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    actor_id VARCHAR(128),
    actor_email VARCHAR(150),
    tenant_id VARCHAR(100),
    client_ip VARCHAR(45),
    endpoint VARCHAR(255),
    correlation_id VARCHAR(128),
    summary VARCHAR(500) NOT NULL,
    details_json TEXT,
    status VARCHAR(30) NOT NULL DEFAULT 'NEW',
    event_count INT NOT NULL DEFAULT 1,
    last_observed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    investigated_by VARCHAR(150),
    investigation_notes TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_sec_incidents_status_created ON billing_security_incidents (status, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sec_incidents_type_actor ON billing_security_incidents (incident_type, actor_id)^^^
CREATE INDEX IF NOT EXISTS idx_sec_incidents_tenant ON billing_security_incidents (tenant_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sec_incidents_ip ON billing_security_incidents (client_ip, created_at DESC)^^^

CREATE TABLE IF NOT EXISTS billing_temporary_restrictions (
    id BIGSERIAL PRIMARY KEY,
    restriction_id VARCHAR(128) NOT NULL UNIQUE,
    restriction_type VARCHAR(32) NOT NULL,
    target_identifier VARCHAR(150) NOT NULL,
    scope VARCHAR(64) NOT NULL DEFAULT 'ALL_BILLING',
    reason VARCHAR(500) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    released_by VARCHAR(150),
    released_at TIMESTAMP WITHOUT TIME ZONE,
    release_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_sec_restrictions_target ON billing_temporary_restrictions (target_identifier, scope, active, expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_sec_restrictions_active ON billing_temporary_restrictions (active, expires_at)^^^

-- =========================================================================
-- HIRRAPP BILLING — MODULE 10: PAYMENT-TO-INVOICE ALLOCATIONS
-- =========================================================================

CREATE TABLE IF NOT EXISTS billing_payment_allocations (
    id BIGSERIAL PRIMARY KEY,
    allocation_reference VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    invoice_id BIGINT NOT NULL,
    billing_account_id BIGINT,
    allocated_amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    idempotency_key VARCHAR(150) UNIQUE,
    allocated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    allocated_by VARCHAR(150) NOT NULL DEFAULT 'SYSTEM',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_alloc_amount_positive CHECK (allocated_amount > 0)
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_alloc_ref ON billing_payment_allocations (allocation_reference)^^^
CREATE UNIQUE INDEX IF NOT EXISTS idx_alloc_idemp ON billing_payment_allocations (idempotency_key)^^^
CREATE INDEX IF NOT EXISTS idx_alloc_tx ON billing_payment_allocations (transaction_id)^^^
CREATE INDEX IF NOT EXISTS idx_alloc_inv ON billing_payment_allocations (invoice_id)^^^
CREATE INDEX IF NOT EXISTS idx_alloc_account ON billing_payment_allocations (billing_account_id)^^^
CREATE INDEX IF NOT EXISTS idx_alloc_created ON billing_payment_allocations (created_at DESC)^^^


-- =========================================================================
-- RESUME INTELLIGENCE & CANDIDATE PROFILE AUTO-ENRICHMENT (MODULES 01-25)
-- =========================================================================

-- Source: V147_1__resume_intelligence_parsing_domain_and_versioning.sql
-- ============================================================
-- CAREERTRACK / HIRRAPP - MODULE 04 SCHEMA MIGRATION
-- V147_1: Resume Intelligence Parsing Domain Model, Persistence & Versioning
-- ============================================================

-- 1. Resume Versions Table
CREATE TABLE IF NOT EXISTS resume_versions (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    root_document_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    file_checksum VARCHAR(64),
    file_name VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    storage_reference VARCHAR(500) NOT NULL,
    processing_status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    provenance_type VARCHAR(50) NOT NULL DEFAULT 'INITIAL_UPLOAD',
    parent_version_id BIGINT,
    change_summary VARCHAR(500),
    opt_lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_versions_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_versions_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_versions_parent FOREIGN KEY (parent_version_id) REFERENCES resume_versions(id) ON DELETE SET NULL,
    CONSTRAINT uq_resume_versions_root_version UNIQUE (root_document_id, version_number)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_versions_candidate ON resume_versions (candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_versions_current ON resume_versions (candidate_id, is_current)^^^
CREATE INDEX IF NOT EXISTS idx_resume_versions_root ON resume_versions (root_document_id, version_number)^^^
CREATE INDEX IF NOT EXISTS idx_resume_versions_checksum ON resume_versions (candidate_id, file_checksum)^^^
CREATE INDEX IF NOT EXISTS idx_resume_versions_doc_id ON resume_versions (document_id)^^^

-- 2. Resume Extraction Results Table (Module 03 Integration)
CREATE TABLE IF NOT EXISTS resume_extraction_results (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    detected_format VARCHAR(20) NOT NULL,
    extraction_engine VARCHAR(100) NOT NULL,
    page_count INT NOT NULL DEFAULT 1,
    line_count INT NOT NULL DEFAULT 0,
    word_count INT NOT NULL DEFAULT 0,
    character_count INT NOT NULL DEFAULT 0,
    normalized_text TEXT,
    raw_text TEXT,
    warnings TEXT,
    failure_reason VARCHAR(1000),
    requires_ocr BOOLEAN NOT NULL DEFAULT FALSE,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_extraction_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_extraction_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_extraction_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_extraction_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_extraction_version ON resume_extraction_results (resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_extraction_candidate ON resume_extraction_results (candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_extraction_doc ON resume_extraction_results (document_id)^^^

-- 3. Resume Parsing Results Table (Downstream Modules 06-12 Persistence Contract)
CREATE TABLE IF NOT EXISTS resume_parsing_results (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    parser_version VARCHAR(50) NOT NULL DEFAULT '1.0.0',
    schema_version VARCHAR(50) NOT NULL DEFAULT 'v1',
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    structured_payload TEXT,
    sections_detected VARCHAR(500),
    confidence_score NUMERIC(5,2),
    failure_reason VARCHAR(1000),
    parsed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_parsing_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_parsing_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_parsing_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_parsing_version ON resume_parsing_results (resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_parsing_candidate ON resume_parsing_results (candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_parsing_status ON resume_parsing_results (status)^^^

-- 4. Resume Version Audit History Table
CREATE TABLE IF NOT EXISTS resume_version_audits (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT,
    document_id BIGINT,
    candidate_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    details VARCHAR(1000),
    ip_address VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_audits_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_audits_candidate ON resume_version_audits (candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_audits_version ON resume_version_audits (resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_audits_created ON resume_version_audits (created_at)^^^


-- Source: V148_1__resume_intelligence_layout_adaptation.sql
-- ============================================================
-- CAREERTRACK / HIRRAPP - MODULE 05 SCHEMA MIGRATION
-- V148_1: Resume Format Compatibility & Layout Adaptation Engine
-- ============================================================

CREATE TABLE IF NOT EXISTS resume_layout_adaptations (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    layout_profile VARCHAR(50) NOT NULL,
    compatibility_status VARCHAR(50) NOT NULL,
    adapted_text TEXT,
    structural_blocks_json TEXT,
    stripped_headers_count INT NOT NULL DEFAULT 0,
    stripped_footers_count INT NOT NULL DEFAULT 0,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    adapted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_layout_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_layout_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_layout_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_layout_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_layout_version ON resume_layout_adaptations (resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_layout_candidate ON resume_layout_adaptations (candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_layout_doc ON resume_layout_adaptations (document_id)^^^


-- Source: V149_1__resume_intelligence_section_recognition.sql
-- ============================================================
-- CAREERTRACK / HIRRAPP - MODULE 06 SCHEMA MIGRATION
-- V149_1: Finite-State-Machine Resume Section Recognition
-- ============================================================

CREATE TABLE IF NOT EXISTS resume_section_recognitions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    engine_version VARCHAR(50) NOT NULL DEFAULT '1.0.0',
    status VARCHAR(50) NOT NULL,
    sections_count INT NOT NULL DEFAULT 0,
    sections_detected VARCHAR(500),
    sections_json TEXT,
    unclassified_content TEXT,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    recognized_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_section_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_section_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_section_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_section_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_section_version ON resume_section_recognitions (resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_section_candidate ON resume_section_recognitions (candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_section_doc ON resume_section_recognitions (document_id)^^^


-- Source: V150_1__resume_intelligence_contact_extraction.sql
-- ==============================================================================
-- V150_1__resume_intelligence_contact_extraction.sql
-- Module 07: Candidate Contact & Personal Information Extraction
-- HirrApp Enterprise Resume Intelligence & Profile Enrichment
-- ==============================================================================

CREATE TABLE IF NOT EXISTS resume_contact_extractions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL UNIQUE,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    full_name VARCHAR(150),
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    primary_email VARCHAR(255),
    additional_emails TEXT,
    primary_phone VARCHAR(50),
    phone_country_code VARCHAR(10),
    additional_phones TEXT,
    city VARCHAR(100),
    state_or_region VARCHAR(100),
    country VARCHAR(100),
    postal_code VARCHAR(30),
    formatted_location VARCHAR(255),
    linkedin_url VARCHAR(255),
    github_url VARCHAR(255),
    portfolio_url VARCHAR(255),
    website_url VARCHAR(255),
    additional_links TEXT,
    status VARCHAR(50) NOT NULL,
    fields_extracted_count INT NOT NULL DEFAULT 0,
    missing_fields TEXT,
    ambiguous_fields TEXT,
    evidence_json TEXT,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_contact_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_contact_doc FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_contact_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_contact_version ON resume_contact_extractions(resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_contact_candidate ON resume_contact_extractions(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_contact_doc ON resume_contact_extractions(document_id)^^^


-- Source: V151_1__resume_intelligence_experience_extraction.sql
-- ============================================================================
-- V151_1: Resume Intelligence Module 08 - Employment History & Career Record Extraction
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_experience_extractions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL,
    records_count INT NOT NULL DEFAULT 0,
    complete_records_count INT NOT NULL DEFAULT 0,
    missing_fields_count INT NOT NULL DEFAULT 0,
    ambiguous_dates_count INT NOT NULL DEFAULT 0,
    records_json TEXT,
    warnings TEXT,
    duration_ms BIGINT DEFAULT 0,
    extracted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_experience_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_experience_candidate ON resume_experience_extractions(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_experience_document ON resume_experience_extractions(document_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_experience_status ON resume_experience_extractions(status)^^^


-- Source: V152_1__resume_intelligence_qualifications_extraction.sql
-- V152_1__resume_intelligence_qualifications_extraction.sql
-- Module 09: Education, Certification, Project & Language Extraction Persistence Schema

CREATE TABLE IF NOT EXISTS resume_qualification_extractions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL UNIQUE,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    status_display VARCHAR(255),
    education_count INT NOT NULL DEFAULT 0,
    certifications_count INT NOT NULL DEFAULT 0,
    projects_count INT NOT NULL DEFAULT 0,
    languages_count INT NOT NULL DEFAULT 0,
    education_json TEXT,
    certifications_json TEXT,
    projects_json TEXT,
    languages_json TEXT,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_resume_qualifications_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_qualifications_doc FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_qualifications_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_qualifications_version ON resume_qualification_extractions (resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_qualifications_doc ON resume_qualification_extractions (document_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_qualifications_candidate ON resume_qualification_extractions (candidate_id)^^^


-- Source: V153_1__resume_intelligence_skill_taxonomy_and_canonicalization.sql
-- ============================================================
-- V153_1: RESUME INTELLIGENCE MODULE 10: ENTERPRISE SKILL TAXONOMY, CANONICALIZATION & MATCHING
-- ============================================================

-- 1. Extend Canonical Skills Table
ALTER TABLE skills ADD COLUMN IF NOT EXISTS parent_skill_id BIGINT^^^
ALTER TABLE skills ADD COLUMN IF NOT EXISTS is_deprecated BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE skills ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP WITHOUT TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_skills_parent_skill_id ON skills (parent_skill_id)^^^
CREATE INDEX IF NOT EXISTS idx_skills_is_deprecated ON skills (is_deprecated)^^^

-- 2. Extend Skill Aliases Table
ALTER TABLE skill_aliases ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE^^^
CREATE INDEX IF NOT EXISTS idx_skill_aliases_active ON skill_aliases (is_active)^^^

-- 3. Resume Skill Canonicalizations Table
CREATE TABLE IF NOT EXISTS resume_skill_canonicalizations (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    status_display VARCHAR(255),
    canonical_skills_count INT NOT NULL DEFAULT 0,
    ambiguous_skills_count INT NOT NULL DEFAULT 0,
    unrecognized_skills_count INT NOT NULL DEFAULT 0,
    canonicalized_skills_json TEXT,
    ambiguous_skills_json TEXT,
    unrecognized_skills_json TEXT,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_skills_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_skills_doc FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_skills_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_skills_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_skills_version ON resume_skill_canonicalizations (resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_skills_doc ON resume_skill_canonicalizations (document_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_skills_candidate ON resume_skill_canonicalizations (candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_skills_status ON resume_skill_canonicalizations (status)^^^

-- 4. Taxonomy Review Items Table (Ambiguous & Unrecognized Terms)
CREATE TABLE IF NOT EXISTS skill_review_items (
    id BIGSERIAL PRIMARY KEY,
    term VARCHAR(150) NOT NULL,
    normalized_term VARCHAR(150) NOT NULL,
    source_type VARCHAR(50) NOT NULL DEFAULT 'RESUME_EXTRACTION',
    document_id BIGINT,
    candidate_id BIGINT,
    review_type VARCHAR(50) NOT NULL,
    suggested_skill_ids VARCHAR(255),
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    resolved_skill_id BIGINT,
    resolved_by VARCHAR(100),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_skill_review_status ON skill_review_items (status)^^^
CREATE INDEX IF NOT EXISTS idx_skill_review_norm_term ON skill_review_items (normalized_term)^^^
CREATE INDEX IF NOT EXISTS idx_skill_review_candidate ON skill_review_items (candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_skill_review_doc ON skill_review_items (document_id)^^^

-- 5. Seed Core Skill Aliases
INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Core Java', 'core java', TRUE FROM skills s WHERE LOWER(s.name) = 'java'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Java 21', 'java 21', TRUE FROM skills s WHERE LOWER(s.name) = 'java'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Python 3', 'python 3', TRUE FROM skills s WHERE LOWER(s.name) = 'python'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'JS', 'js', TRUE FROM skills s WHERE LOWER(s.name) = 'javascript'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'TS', 'ts', TRUE FROM skills s WHERE LOWER(s.name) = 'typescript'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Golang', 'golang', TRUE FROM skills s WHERE LOWER(s.name) IN ('go', 'golang') LIMIT 1
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'React.js', 'react.js', TRUE FROM skills s WHERE LOWER(s.name) = 'react'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'ReactJS', 'reactjs', TRUE FROM skills s WHERE LOWER(s.name) = 'react'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'SpringBoot', 'springboot', TRUE FROM skills s WHERE LOWER(s.name) = 'spring boot'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Postgres', 'postgres', TRUE FROM skills s WHERE LOWER(s.name) = 'postgresql'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'K8s', 'k8s', TRUE FROM skills s WHERE LOWER(s.name) = 'kubernetes'
ON CONFLICT (normalized_alias) DO NOTHING^^^

INSERT INTO skill_aliases (skill_id, alias, normalized_alias, is_active)
SELECT s.id, 'Amazon Web Services', 'amazon web services', TRUE FROM skills s WHERE LOWER(s.name) = 'aws'
ON CONFLICT (normalized_alias) DO NOTHING^^^


-- Source: V154_1__resume_intelligence_employment_timeline.sql
-- ============================================================================
-- V154_1: Resume Intelligence Module 11 - Employment Timeline, Duration & Experience Intelligence
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_employment_timelines (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL,
    gross_duration_months INT NOT NULL DEFAULT 0,
    distinct_duration_months INT NOT NULL DEFAULT 0,
    roles_count INT NOT NULL DEFAULT 0,
    overlaps_count INT NOT NULL DEFAULT 0,
    gaps_count INT NOT NULL DEFAULT 0,
    excluded_roles_count INT NOT NULL DEFAULT 0,
    roles_timeline_json TEXT,
    overlaps_json TEXT,
    gaps_json TEXT,
    warnings TEXT,
    duration_ms BIGINT DEFAULT 0,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_timeline_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_timeline_version ON resume_employment_timelines(resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_timeline_candidate ON resume_employment_timelines(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_timeline_document ON resume_employment_timelines(document_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_timeline_status ON resume_employment_timelines(status)^^^


-- Source: V155_1__resume_intelligence_quality_assessment.sql
-- ============================================================================
-- V155_1: Resume Intelligence Module 12 - Resume Quality Assessment & Completeness Validation
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_quality_assessments (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL,
    overall_score INT NOT NULL DEFAULT 0,
    rule_set_version VARCHAR(20) NOT NULL DEFAULT 'v1.0',
    passed_rules_count INT NOT NULL DEFAULT 0,
    failed_rules_count INT NOT NULL DEFAULT 0,
    skipped_rules_count INT NOT NULL DEFAULT 0,
    total_issues_count INT NOT NULL DEFAULT 0,
    critical_issues_count INT NOT NULL DEFAULT 0,
    error_issues_count INT NOT NULL DEFAULT 0,
    warning_issues_count INT NOT NULL DEFAULT 0,
    info_issues_count INT NOT NULL DEFAULT 0,
    category_results_json TEXT,
    issues_json TEXT,
    recommendations_json TEXT,
    duration_ms BIGINT DEFAULT 0,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_quality_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_quality_version ON resume_quality_assessments(resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_quality_candidate ON resume_quality_assessments(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_quality_document ON resume_quality_assessments(document_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_quality_status ON resume_quality_assessments(status)^^^


-- Source: V156_1__resume_intelligence_extraction_provenance.sql
-- ============================================================================
-- V156_1: Resume Intelligence Module 13 - Extraction Evidence, Confidence & Data Provenance
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_extraction_provenances (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL,
    methodology_version VARCHAR(20) NOT NULL DEFAULT 'v1.0',
    total_fields_count INT NOT NULL DEFAULT 0,
    fields_with_evidence_count INT NOT NULL DEFAULT 0,
    high_confidence_count INT NOT NULL DEFAULT 0,
    moderate_confidence_count INT NOT NULL DEFAULT 0,
    low_confidence_count INT NOT NULL DEFAULT 0,
    unassessed_count INT NOT NULL DEFAULT 0,
    requires_review_count INT NOT NULL DEFAULT 0,
    coverage_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    average_confidence_score NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    provenance_records_json TEXT,
    summary_stats_json TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_provenance_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_resume_provenance_version ON resume_extraction_provenances(resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_provenance_candidate ON resume_extraction_provenances(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_provenance_document ON resume_extraction_provenances(document_id)^^^
CREATE INDEX IF NOT EXISTS idx_resume_provenance_status ON resume_extraction_provenances(status)^^^


-- Source: V157_1__resume_intelligence_async_orchestration.sql
-- ============================================================================
-- V157_1: Resume Intelligence Module 14 - Asynchronous Processing, Event Orchestration & Failure Recovery
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_processing_jobs (
    id BIGSERIAL PRIMARY KEY,
    job_key VARCHAR(64) NOT NULL UNIQUE,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    workflow_type VARCHAR(50) NOT NULL DEFAULT 'STANDARD_PIPELINE',
    status VARCHAR(50) NOT NULL DEFAULT 'QUEUED',
    current_stage VARCHAR(50),
    progress_percentage INT NOT NULL DEFAULT 0,
    total_stages_count INT NOT NULL DEFAULT 12,
    completed_stages_count INT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    next_retry_at TIMESTAMP WITHOUT TIME ZONE,
    last_error_category VARCHAR(50),
    last_error_message VARCHAR(1000),
    lease_worker_id VARCHAR(100),
    lease_expires_at TIMESTAMP WITHOUT TIME ZONE,
    is_cancelled BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE
)^^^

CREATE INDEX IF NOT EXISTS idx_proc_job_status ON resume_processing_jobs(status)^^^
CREATE INDEX IF NOT EXISTS idx_proc_job_version ON resume_processing_jobs(resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_proc_job_doc ON resume_processing_jobs(document_id)^^^
CREATE INDEX IF NOT EXISTS idx_proc_job_candidate ON resume_processing_jobs(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_proc_job_key ON resume_processing_jobs(job_key)^^^
CREATE INDEX IF NOT EXISTS idx_proc_job_retry ON resume_processing_jobs(status, next_retry_at)^^^
CREATE INDEX IF NOT EXISTS idx_proc_job_lease ON resume_processing_jobs(lease_expires_at)^^^

CREATE TABLE IF NOT EXISTS resume_processing_stages (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL REFERENCES resume_processing_jobs(id) ON DELETE CASCADE,
    stage_type VARCHAR(50) NOT NULL,
    sequence_order INT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    duration_ms BIGINT DEFAULT 0,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    error_message VARCHAR(1000),
    skip_reason VARCHAR(500),
    prerequisites_json TEXT,
    diagnostics_json TEXT,
    CONSTRAINT uk_proc_job_stage UNIQUE (job_id, stage_type)
)^^^

CREATE INDEX IF NOT EXISTS idx_proc_stage_job ON resume_processing_stages(job_id)^^^
CREATE INDEX IF NOT EXISTS idx_proc_stage_type ON resume_processing_stages(stage_type)^^^
CREATE INDEX IF NOT EXISTS idx_proc_stage_status ON resume_processing_stages(status)^^^

CREATE TABLE IF NOT EXISTS resume_processing_attempts (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL REFERENCES resume_processing_jobs(id) ON DELETE CASCADE,
    stage_type VARCHAR(50),
    attempt_number INT NOT NULL,
    status VARCHAR(50) NOT NULL,
    error_category VARCHAR(50),
    error_message VARCHAR(1000),
    duration_ms BIGINT DEFAULT 0,
    worker_id VARCHAR(100),
    executed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_proc_attempt_job ON resume_processing_attempts(job_id)^^^
CREATE INDEX IF NOT EXISTS idx_proc_attempt_stage ON resume_processing_attempts(stage_type)^^^
CREATE INDEX IF NOT EXISTS idx_proc_attempt_time ON resume_processing_attempts(executed_at)^^^


-- Source: V158_1__resume_intelligence_extraction_review_staging.sql
-- ============================================================================
-- V158_1: Resume Intelligence Module 15 - Extraction Staging, Candidate Review & Approval Workflow
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_extraction_stagings (
    id BIGSERIAL PRIMARY KEY,
    staging_key VARCHAR(64) NOT NULL UNIQUE,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW',
    revision_number INT NOT NULL DEFAULT 1,
    raw_extracted_json TEXT NOT NULL,
    candidate_edited_json TEXT,
    approved_data_json TEXT,
    conflict_summary_json TEXT,
    rejection_reason VARCHAR(1000),
    reviewed_by_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    approved_by_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    superseded_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_staging_version UNIQUE (resume_version_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_staging_candidate ON resume_extraction_stagings(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_staging_document ON resume_extraction_stagings(document_id)^^^
CREATE INDEX IF NOT EXISTS idx_staging_version ON resume_extraction_stagings(resume_version_id)^^^
CREATE INDEX IF NOT EXISTS idx_staging_status ON resume_extraction_stagings(status)^^^
CREATE INDEX IF NOT EXISTS idx_staging_key ON resume_extraction_stagings(staging_key)^^^

CREATE TABLE IF NOT EXISTS resume_review_audit_events (
    id BIGSERIAL PRIMARY KEY,
    staging_id BIGINT NOT NULL REFERENCES resume_extraction_stagings(id) ON DELETE CASCADE,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    actor_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action_type VARCHAR(50) NOT NULL,
    revision_number INT NOT NULL,
    field_identifier VARCHAR(100),
    previous_value TEXT,
    new_value TEXT,
    notes VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_audit_staging ON resume_review_audit_events(staging_id)^^^
CREATE INDEX IF NOT EXISTS idx_audit_actor ON resume_review_audit_events(actor_id)^^^
CREATE INDEX IF NOT EXISTS idx_audit_action ON resume_review_audit_events(action_type)^^^
CREATE INDEX IF NOT EXISTS idx_audit_created ON resume_review_audit_events(created_at)^^^


-- Source: V159_1__resume_intelligence_profile_enrichment.sql
-- ============================================================================
-- V159_1__resume_intelligence_profile_enrichment.sql
-- Module 16: Candidate Profile Auto-Enrichment, Conflict Resolution & Audit History
-- ============================================================================

-- 1. Profile Enrichment Operations Table
CREATE TABLE IF NOT EXISTS profile_enrichment_operations (
    id BIGSERIAL PRIMARY KEY,
    enrichment_key VARCHAR(64) NOT NULL UNIQUE,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    candidate_id BIGINT NOT NULL,
    staging_id BIGINT NOT NULL,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    fields_examined_count INT NOT NULL DEFAULT 0,
    fields_added_count INT NOT NULL DEFAULT 0,
    fields_updated_count INT NOT NULL DEFAULT 0,
    conflicts_count INT NOT NULL DEFAULT 0,
    duplicates_skipped_count INT NOT NULL DEFAULT 0,
    failures_count INT NOT NULL DEFAULT 0,
    error_message TEXT,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_peo_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_peo_staging FOREIGN KEY (staging_id) REFERENCES resume_extraction_stagings(id) ON DELETE CASCADE,
    CONSTRAINT fk_peo_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_peo_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_peo_candidate ON profile_enrichment_operations(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_peo_staging ON profile_enrichment_operations(staging_id)^^^
CREATE INDEX IF NOT EXISTS idx_peo_status ON profile_enrichment_operations(status)^^^
CREATE INDEX IF NOT EXISTS idx_peo_idempotency ON profile_enrichment_operations(idempotency_key)^^^

-- 2. Profile Enrichment Field Changes Table
CREATE TABLE IF NOT EXISTS profile_enrichment_field_changes (
    id BIGSERIAL PRIMARY KEY,
    enrichment_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    section_name VARCHAR(60) NOT NULL,
    field_identifier VARCHAR(120) NOT NULL,
    previous_value TEXT,
    proposed_value TEXT,
    applied_value TEXT,
    change_type VARCHAR(50) NOT NULL,
    resolution_method VARCHAR(50) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pefc_enrichment FOREIGN KEY (enrichment_id) REFERENCES profile_enrichment_operations(id) ON DELETE CASCADE,
    CONSTRAINT fk_pefc_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_pefc_enrichment ON profile_enrichment_field_changes(enrichment_id)^^^
CREATE INDEX IF NOT EXISTS idx_pefc_candidate ON profile_enrichment_field_changes(candidate_id)^^^

-- 3. Profile Enrichment Conflicts Table
CREATE TABLE IF NOT EXISTS profile_enrichment_conflicts (
    id BIGSERIAL PRIMARY KEY,
    enrichment_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    section_name VARCHAR(60) NOT NULL,
    field_identifier VARCHAR(120) NOT NULL,
    existing_value TEXT,
    proposed_value TEXT,
    conflict_category VARCHAR(60) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'UNRESOLVED',
    resolution_strategy VARCHAR(60),
    resolution_notes TEXT,
    resolved_by_id BIGINT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pec_enrichment FOREIGN KEY (enrichment_id) REFERENCES profile_enrichment_operations(id) ON DELETE CASCADE,
    CONSTRAINT fk_pec_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_pec_resolver FOREIGN KEY (resolved_by_id) REFERENCES users(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_pec_enrichment ON profile_enrichment_conflicts(enrichment_id)^^^
CREATE INDEX IF NOT EXISTS idx_pec_candidate ON profile_enrichment_conflicts(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_pec_status ON profile_enrichment_conflicts(status)^^^

-- 4. Profile Enrichment Audit Events Table
CREATE TABLE IF NOT EXISTS profile_enrichment_audit_events (
    id BIGSERIAL PRIMARY KEY,
    enrichment_id BIGINT,
    candidate_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    action_type VARCHAR(60) NOT NULL,
    field_identifier VARCHAR(120),
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_peae_enrichment FOREIGN KEY (enrichment_id) REFERENCES profile_enrichment_operations(id) ON DELETE SET NULL,
    CONSTRAINT fk_peae_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_peae_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

CREATE INDEX IF NOT EXISTS idx_peae_candidate ON profile_enrichment_audit_events(candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_peae_enrichment ON profile_enrichment_audit_events(enrichment_id)^^^


-- Source: V160_1__resume_intelligence_parsing_quota_and_usage.sql
-- ====================================================================================
-- MODULE 17 â€” SUBSCRIPTION ENTITLEMENTS, PARSING QUOTAS & USAGE ACCOUNTING
-- Migration Script: V160_1__resume_intelligence_parsing_quota_and_usage.sql
-- ====================================================================================

-- 1. Ensure Default System Quota Policy for Resume Parsing
INSERT INTO billing_quota_policies (
    metric_key, feature_key, limit_type, limit_quantity, measurement_unit, 
    billing_period, enforcement_mode, warning_threshold_percent, status
)
SELECT 'resume_parses', 'RESUME_PARSING', 'COUNT', 1.0000, 'parses', 
       'MONTHLY', 'RESERVATION', 100.00, 'ACTIVE'
WHERE NOT EXISTS (
    SELECT 1 FROM billing_quota_policies 
    WHERE metric_key = 'resume_parses' AND plan_id IS NULL AND billing_account_id IS NULL
)^^^

-- 2. Resume Parsing Quota Ledgers Table
CREATE TABLE IF NOT EXISTS resume_parsing_quota_ledgers (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    billing_account_id BIGINT REFERENCES billing_accounts(id) ON DELETE SET NULL,
    subscription_id BIGINT REFERENCES billing_subscriptions(id) ON DELETE SET NULL,
    plan_code VARCHAR(100) NOT NULL DEFAULT 'FREE',
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    allocated_quota INTEGER NOT NULL DEFAULT 1,
    consumed_count INTEGER NOT NULL DEFAULT 0,
    reserved_count INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_resume_parsing_ledger_period UNIQUE (user_id, period_start, period_end)
)^^^

CREATE INDEX IF NOT EXISTS idx_rp_ledger_user ON resume_parsing_quota_ledgers(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_rp_ledger_period ON resume_parsing_quota_ledgers(period_start, period_end)^^^
CREATE INDEX IF NOT EXISTS idx_rp_ledger_active ON resume_parsing_quota_ledgers(user_id, is_active)^^^

-- 3. Resume Parsing Usage Operations Ledger Table
CREATE TABLE IF NOT EXISTS resume_parsing_usage_operations (
    id BIGSERIAL PRIMARY KEY,
    ledger_id BIGINT NOT NULL REFERENCES resume_parsing_quota_ledgers(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    resume_version_id BIGINT REFERENCES resume_versions(id) ON DELETE SET NULL,
    job_key VARCHAR(64),
    idempotency_key VARCHAR(120) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'RESERVED',
    quantity INTEGER NOT NULL DEFAULT 1,
    operation_type VARCHAR(50) NOT NULL DEFAULT 'STANDARD_PARSE',
    reason VARCHAR(255),
    reserved_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    settled_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
)^^^

CREATE INDEX IF NOT EXISTS idx_rp_usage_user ON resume_parsing_usage_operations(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_rp_usage_doc ON resume_parsing_usage_operations(document_id)^^^
CREATE INDEX IF NOT EXISTS idx_rp_usage_status ON resume_parsing_usage_operations(status)^^^
CREATE INDEX IF NOT EXISTS idx_rp_usage_job_key ON resume_parsing_usage_operations(job_key)^^^

-- 4. Resume Parsing Quota Audit Events Table
CREATE TABLE IF NOT EXISTS resume_parsing_quota_audit_events (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    actor_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action_type VARCHAR(60) NOT NULL,
    operation_id BIGINT REFERENCES resume_parsing_usage_operations(id) ON DELETE SET NULL,
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
)^^^

CREATE INDEX IF NOT EXISTS idx_rp_audit_user ON resume_parsing_quota_audit_events(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_rp_audit_created ON resume_parsing_quota_audit_events(created_at DESC)^^^


-- Source: V161_1__resume_intelligence_job_matching_and_explainable_scoring.sql
-- ============================================================
-- MODULE 18: RESUME INTELLIGENCE JOB MATCHING & EXPLAINABLE SCORING
-- Version: V161_1
-- ============================================================

-- 1. Extend candidate_job_matches with explainability and data-completeness metadata
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS scoring_rule_version VARCHAR(32) DEFAULT 'v18.1.0'^^^
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS data_completeness VARCHAR(32) DEFAULT 'COMPLETE'^^^
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS is_provisional BOOLEAN DEFAULT FALSE^^^
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS explanation_json TEXT^^^
ALTER TABLE candidate_job_matches ADD COLUMN IF NOT EXISTS requirements_breakdown_json TEXT^^^

-- 2. Indexes for efficient lookup and freshness querying
CREATE INDEX IF NOT EXISTS idx_cjm_completeness ON candidate_job_matches (data_completeness)^^^
CREATE INDEX IF NOT EXISTS idx_cjm_cand_job_updated ON candidate_job_matches (candidate_id, job_id, updated_at DESC)^^^


-- Source: V162_1__resume_duplicate_detection_and_candidate_reconciliation.sql
-- ====================================================================================
-- Migration: V162_1__resume_duplicate_detection_and_candidate_reconciliation.sql
-- Module 23: Resume Duplicate Detection & Candidate Record Reconciliation
-- ====================================================================================

CREATE TABLE IF NOT EXISTS duplicate_detection_cases (
    id BIGSERIAL PRIMARY KEY,
    category VARCHAR(50) NOT NULL,
    confidence_level VARCHAR(50) NOT NULL,
    confidence_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    source_candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_candidate_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    source_document_id BIGINT REFERENCES user_documents(id) ON DELETE SET NULL,
    target_document_id BIGINT REFERENCES user_documents(id) ON DELETE SET NULL,
    file_checksum VARCHAR(64),
    match_rationale TEXT NOT NULL,
    evidence_summary TEXT,
    review_status VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW',
    reviewed_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMP,
    review_notes TEXT,
    reconciliation_status VARCHAR(50) NOT NULL DEFAULT 'NOT_RECONCILED',
    reconciled_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reconciled_at TIMESTAMP,
    reconciliation_notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_dup_cases_source_cand ON duplicate_detection_cases(source_candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_dup_cases_target_cand ON duplicate_detection_cases(target_candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_dup_cases_source_doc ON duplicate_detection_cases(source_document_id)^^^
CREATE INDEX IF NOT EXISTS idx_dup_cases_target_doc ON duplicate_detection_cases(target_document_id)^^^
CREATE INDEX IF NOT EXISTS idx_dup_cases_checksum ON duplicate_detection_cases(file_checksum)^^^
CREATE INDEX IF NOT EXISTS idx_dup_cases_review_status ON duplicate_detection_cases(review_status)^^^
CREATE INDEX IF NOT EXISTS idx_dup_cases_category ON duplicate_detection_cases(category)^^^

CREATE TABLE IF NOT EXISTS candidate_reconciliation_audits (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT REFERENCES duplicate_detection_cases(id) ON DELETE SET NULL,
    canonical_candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    merged_candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    actor_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    details TEXT,
    reconciled_entities_count INTEGER DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_cand_recon_canonical ON candidate_reconciliation_audits(canonical_candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_cand_recon_merged ON candidate_reconciliation_audits(merged_candidate_id)^^^
CREATE INDEX IF NOT EXISTS idx_cand_recon_case ON candidate_reconciliation_audits(case_id)^^^


-- Source: V163_1__resume_intelligence_admin_operations_and_monitoring.sql
-- ============================================================================
-- V163_1: Resume Intelligence Module 24 - Administrative Operations, Monitoring & Observability
-- ============================================================================

-- Add correlation_id column to resume_processing_jobs if not exists
ALTER TABLE resume_processing_jobs 
    ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(100)^^^

-- Index for correlation_id lookups
CREATE INDEX IF NOT EXISTS idx_proc_job_correlation 
    ON resume_processing_jobs(correlation_id)^^^

-- Composite index for status and created_at filtering
CREATE INDEX IF NOT EXISTS idx_proc_job_status_created 
    ON resume_processing_jobs(status, created_at DESC)^^^

-- Index for error category analysis
CREATE INDEX IF NOT EXISTS idx_proc_job_error_cat 
    ON resume_processing_jobs(last_error_category)^^^

-- Index for stage status and duration reporting
CREATE INDEX IF NOT EXISTS idx_proc_stage_status_duration 
    ON resume_processing_stages(status, duration_ms)^^^




-- Source: V164_1__referral_architecture_and_integration_readiness.sql
-- ============================================================================
-- V164_1: Referral Module 01 - Enterprise Referral Architecture & Existing-System Integration Audit
-- ============================================================================

CREATE TABLE IF NOT EXISTS referral_audit_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_code VARCHAR(50) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(50) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    affected_component VARCHAR(150) NOT NULL,
    description TEXT NOT NULL,
    supporting_evidence TEXT,
    remediation_plan TEXT,
    assigned_owner VARCHAR(100),
    verified_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_at TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_ref_finding_code ON referral_audit_findings(finding_code)^^^
CREATE INDEX IF NOT EXISTS idx_ref_finding_status ON referral_audit_findings(status)^^^
CREATE INDEX IF NOT EXISTS idx_ref_finding_severity ON referral_audit_findings(severity)^^^
CREATE INDEX IF NOT EXISTS idx_ref_finding_category ON referral_audit_findings(category)^^^
CREATE INDEX IF NOT EXISTS idx_ref_finding_created ON referral_audit_findings(created_at DESC)^^^

CREATE TABLE IF NOT EXISTS referral_audit_histories (
    id BIGSERIAL PRIMARY KEY,
    finding_id BIGINT NOT NULL REFERENCES referral_audit_findings(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    actor_username VARCHAR(100) NOT NULL,
    details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_ref_history_finding_id ON referral_audit_histories(finding_id)^^^
CREATE INDEX IF NOT EXISTS idx_ref_history_created ON referral_audit_histories(created_at DESC)^^^

-- =============================================================================
-- Module 84: Global Referral Policy, Credit Reward Configuration & Governance Controls
-- =============================================================================

CREATE TABLE IF NOT EXISTS global_referral_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    description TEXT,
    active_version_number INTEGER,
    current_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_grp_key ON global_referral_policies(policy_key)^^^
CREATE INDEX IF NOT EXISTS idx_grp_category ON global_referral_policies(category)^^^
CREATE INDEX IF NOT EXISTS idx_grp_status ON global_referral_policies(current_status)^^^

CREATE TABLE IF NOT EXISTS global_referral_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL REFERENCES global_referral_policies(id) ON DELETE CASCADE,
    policy_key VARCHAR(64) NOT NULL,
    version_number INTEGER NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    change_rationale TEXT,

    cooling_off_period_days INTEGER NOT NULL DEFAULT 180,
    attribution_window_days INTEGER NOT NULL DEFAULT 90,
    probation_period_days INTEGER NOT NULL DEFAULT 90,
    allow_external_sourcers BOOLEAN NOT NULL DEFAULT FALSE,
    require_email_domain_match BOOLEAN NOT NULL DEFAULT TRUE,
    attribution_model VARCHAR(32) NOT NULL DEFAULT 'FIRST_TOUCH',
    max_campaign_duration_days INTEGER NOT NULL DEFAULT 365,
    require_job_association BOOLEAN NOT NULL DEFAULT TRUE,

    base_reward_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    interview_micro_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    hiring_milestone_credits NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    max_credit_cap NUMERIC(16, 2),

    retention_days INTEGER NOT NULL DEFAULT 90,
    expiration_days INTEGER NOT NULL DEFAULT 365,
    expiration_policy_type VARCHAR(48) NOT NULL DEFAULT 'DAYS_FROM_AVAILABILITY',

    effective_from TIMESTAMP,
    effective_until TIMESTAMP,

    published_by_user_id BIGINT,
    published_at TIMESTAMP,
    retired_by_user_id BIGINT,
    retired_at TIMESTAMP,
    version_checksum VARCHAR(64),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_grp_version UNIQUE (policy_id, version_number)
)^^^

CREATE INDEX IF NOT EXISTS idx_grpv_policy_id ON global_referral_policy_versions(policy_id)^^^
CREATE INDEX IF NOT EXISTS idx_grpv_key_ver ON global_referral_policy_versions(policy_key, version_number DESC)^^^
CREATE INDEX IF NOT EXISTS idx_grpv_status ON global_referral_policy_versions(status)^^^
CREATE INDEX IF NOT EXISTS idx_grpv_effective ON global_referral_policy_versions(status, effective_from, effective_until)^^^

CREATE TABLE IF NOT EXISTS global_referral_policy_audits (
    id BIGSERIAL PRIMARY KEY,
    policy_key VARCHAR(64) NOT NULL,
    version_number INTEGER,
    action VARCHAR(32) NOT NULL,
    operator_user_id BIGINT,
    operator_email VARCHAR(255),
    change_summary TEXT,
    diff_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_grpa_key ON global_referral_policy_audits(policy_key, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_grpa_created ON global_referral_policy_audits(created_at DESC)^^^


-- =============================================================================
-- MODULE 85: EMERGENCY REFERRAL SUSPENSION & CREDIT ISSUANCE KILL-SWITCH
-- =============================================================================

CREATE TABLE IF NOT EXISTS referral_emergency_controls (
    id BIGSERIAL PRIMARY KEY,
    control_type VARCHAR(64) NOT NULL,
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    target_campaign_id BIGINT NULL REFERENCES referral_campaigns(id) ON DELETE SET NULL,
    target_campaign_title VARCHAR(255) NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    reason TEXT NULL,
    incident_reference VARCHAR(100) NULL,
    activated_by_user_id BIGINT NULL,
    activated_by_email VARCHAR(255) NULL,
    activated_at TIMESTAMP NULL,
    deactivated_by_user_id BIGINT NULL,
    deactivated_by_email VARCHAR(255) NULL,
    deactivated_at TIMESTAMP NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_rec_type_scope_campaign UNIQUE (control_type, scope, target_campaign_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_rec_active ON referral_emergency_controls(active)^^^
CREATE INDEX IF NOT EXISTS idx_rec_type_active ON referral_emergency_controls(control_type, active)^^^
CREATE INDEX IF NOT EXISTS idx_rec_campaign_active ON referral_emergency_controls(target_campaign_id, active)^^^

CREATE TABLE IF NOT EXISTS referral_emergency_control_audits (
    id BIGSERIAL PRIMARY KEY,
    control_id BIGINT NOT NULL,
    control_type VARCHAR(64) NOT NULL,
    scope VARCHAR(32) NOT NULL,
    target_campaign_id BIGINT NULL,
    action VARCHAR(32) NOT NULL,
    reason TEXT NOT NULL,
    incident_reference VARCHAR(100) NULL,
    operator_user_id BIGINT NULL,
    operator_email VARCHAR(255) NULL,
    previous_state_active BOOLEAN NULL,
    new_state_active BOOLEAN NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_reca_control_id ON referral_emergency_control_audits(control_id)^^^
CREATE INDEX IF NOT EXISTS idx_reca_created_at ON referral_emergency_control_audits(created_at DESC)^^^

-- SUPPORT CHAT: durable sessions and ordered message history.
CREATE TABLE IF NOT EXISTS support_chat_sessions (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(40) NOT NULL,
    customer_user_id BIGINT NOT NULL,
    customer_email VARCHAR(255) NOT NULL,
    customer_name VARCHAR(200),
    company_id VARCHAR(100),
    assigned_agent_id BIGINT,
    assigned_agent_email VARCHAR(255),
    assigned_agent_name VARCHAR(200),
    queue_id VARCHAR(100) NOT NULL,
    queue_name VARCHAR(200),
    status VARCHAR(40) NOT NULL,
    subject VARCHAR(255) NOT NULL,
    initial_message TEXT NOT NULL,
    message_count INTEGER NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    last_activity_at TIMESTAMP WITH TIME ZONE NOT NULL,
    ended_at TIMESTAMP WITH TIME ZONE,
    end_reason VARCHAR(100),
    converted_ticket_reference VARCHAR(80),
    converted_at TIMESTAMP WITH TIME ZONE,
    client_idempotency_key VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_chat_session_public_id UNIQUE (session_id),
    CONSTRAINT uk_chat_session_customer_idempotency UNIQUE (customer_user_id, client_idempotency_key)
)^^^
CREATE INDEX IF NOT EXISTS idx_chat_session_customer_created ON support_chat_sessions(customer_user_id, created_at DESC, id DESC)^^^
CREATE INDEX IF NOT EXISTS idx_chat_session_queue_status_created ON support_chat_sessions(queue_id, status, created_at, id)^^^
CREATE INDEX IF NOT EXISTS idx_chat_session_agent_status_activity ON support_chat_sessions(assigned_agent_id, status, last_activity_at DESC)^^^

CREATE TABLE IF NOT EXISTS support_chat_messages (
    id BIGSERIAL PRIMARY KEY,
    message_id VARCHAR(80) NOT NULL,
    chat_session_id BIGINT NOT NULL,
    sender_user_id BIGINT,
    sender_email VARCHAR(255),
    sender_name VARCHAR(200),
    sender_role VARCHAR(80),
    sender_type VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    delivery_status VARCHAR(20) NOT NULL,
    client_idempotency_key VARCHAR(128),
    sent_at TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_chat_message_public_id UNIQUE (message_id),
    CONSTRAINT uk_chat_message_idempotency UNIQUE (chat_session_id, client_idempotency_key),
    CONSTRAINT fk_chat_message_session FOREIGN KEY (chat_session_id) REFERENCES support_chat_sessions(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_chat_message_session_sent ON support_chat_messages(chat_session_id, sent_at, id)^^^

-- SUPPORT AGENT AVAILABILITY: persisted self-reported state and append-only change history.
-- SUPPORT CONVERSATIONS: durable ticket conversations and customer-visible messages.
CREATE TABLE IF NOT EXISTS support_conversations (
    id BIGSERIAL PRIMARY KEY,
    conversation_id VARCHAR(100) NOT NULL,
    ticket_reference VARCHAR(40) NOT NULL,
    status VARCHAR(20) NOT NULL,
    company_id VARCHAR(100),
    message_count INTEGER NOT NULL DEFAULT 0,
    last_message_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_support_conversation_public_id UNIQUE (conversation_id),
    CONSTRAINT uk_support_conversation_ticket UNIQUE (ticket_reference)
)^^^
CREATE INDEX IF NOT EXISTS idx_support_conversation_company_updated ON support_conversations(company_id, updated_at)^^^

CREATE TABLE IF NOT EXISTS support_messages (
    id BIGSERIAL PRIMARY KEY,
    message_id VARCHAR(80) NOT NULL,
    conversation_id BIGINT NOT NULL,
    ticket_reference VARCHAR(40) NOT NULL,
    sender_user_id BIGINT,
    sender_email VARCHAR(255),
    sender_name VARCHAR(200),
    sender_role VARCHAR(80),
    sender_type VARCHAR(20) NOT NULL,
    content TEXT NOT NULL,
    visibility VARCHAR(20) NOT NULL,
    company_id VARCHAR(100),
    is_edited BOOLEAN NOT NULL DEFAULT FALSE,
    edited_at TIMESTAMP WITH TIME ZONE,
    client_idempotency_key VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_support_message_public_id UNIQUE (message_id),
    CONSTRAINT uk_support_message_idempotency UNIQUE (conversation_id, client_idempotency_key),
    CONSTRAINT fk_support_message_conversation FOREIGN KEY (conversation_id) REFERENCES support_conversations(id) ON DELETE CASCADE
)^^^
CREATE INDEX IF NOT EXISTS idx_support_message_conversation_created ON support_messages(conversation_id, created_at, id)^^^
CREATE TABLE IF NOT EXISTS support_inbound_email_events (
    id BIGSERIAL PRIMARY KEY,
    message_id VARCHAR(998) NOT NULL,
    provider_event_id VARCHAR(255),
    ticket_reference VARCHAR(40),
    processing_status VARCHAR(20) NOT NULL DEFAULT 'PROCESSING',
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_support_inbound_email_message_id UNIQUE (message_id),
    CONSTRAINT uk_support_inbound_email_provider_event UNIQUE (provider_event_id),
    CONSTRAINT chk_support_inbound_email_status CHECK (processing_status IN ('PROCESSING', 'COMPLETED'))
)^^^
CREATE INDEX IF NOT EXISTS idx_support_inbound_email_ticket_received
    ON support_inbound_email_events(ticket_reference, received_at, id)^^^

-- SUPPORT AGENT AVAILABILITY: persisted self-reported state and append-only change history.
CREATE TABLE IF NOT EXISTS support_agent_availabilities (
    agent_user_id BIGINT PRIMARY KEY,
    display_name VARCHAR(200) NOT NULL,
    email VARCHAR(255) NOT NULL,
    role VARCHAR(80) NOT NULL,
    company_scope VARCHAR(100) NOT NULL,
    status VARCHAR(20) NOT NULL,
    status_reason VARCHAR(500),
    max_capacity INTEGER NOT NULL,
    last_updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_by_user_id BIGINT,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT chk_agent_availability_status CHECK (status IN ('AVAILABLE', 'BUSY', 'AWAY', 'OFFLINE')),
    CONSTRAINT chk_agent_availability_capacity CHECK (max_capacity BETWEEN 1 AND 50)
)^^^
CREATE INDEX IF NOT EXISTS idx_agent_availability_company_status ON support_agent_availabilities(company_scope, status)^^^

CREATE TABLE IF NOT EXISTS support_agent_availability_history (
    id BIGSERIAL PRIMARY KEY,
    agent_user_id BIGINT NOT NULL,
    previous_status VARCHAR(20),
    new_status VARCHAR(20) NOT NULL,
    reason VARCHAR(500),
    actor_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL
)^^^
CREATE INDEX IF NOT EXISTS idx_agent_availability_history_agent_created ON support_agent_availability_history(agent_user_id, created_at, id)^^^

-- SUPPORT TICKETS: durable core records and actor audit history.
CREATE TABLE IF NOT EXISTS support_tickets (
    id BIGSERIAL PRIMARY KEY,
    public_reference VARCHAR(32) NOT NULL,
    requester_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    requester_email VARCHAR(128) NOT NULL,
    requester_name VARCHAR(128),
    company_id VARCHAR(64),
    subject VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    priority VARCHAR(32) NOT NULL DEFAULT 'NORMAL',
    channel VARCHAR(32) NOT NULL DEFAULT 'WEB_PORTAL',
    category_id BIGINT,
    category_code VARCHAR(64),
    category_name VARCHAR(128),
    subcategory_id BIGINT,
    subcategory_code VARCHAR(64),
    subcategory_name VARCHAR(128),
    tags_json TEXT,
    custom_fields_json TEXT,
    severity VARCHAR(32) NOT NULL DEFAULT 'SEV_3',
    urgency VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    customer_impact VARCHAR(32) NOT NULL DEFAULT 'INDIVIDUAL_USER',
    customer_reported_urgency VARCHAR(32),
    customer_reported_impact VARCHAR(32),
    recommended_priority VARCHAR(32),
    priority_override_reason TEXT,
    resolution_summary TEXT,
    waiting_reason TEXT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    closed_at TIMESTAMP WITHOUT TIME ZONE,
    assigned_queue_id VARCHAR(64),
    assigned_queue_name VARCHAR(128),
    assigned_team_id VARCHAR(64),
    assigned_team_name VARCHAR(128),
    assigned_agent_id BIGINT,
    assigned_agent_name VARCHAR(128),
    assigned_agent_email VARCHAR(128),
    assigned_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS category_code VARCHAR(64)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS subcategory_code VARCHAR(64)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS category_id BIGINT^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS category_name VARCHAR(128)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS subcategory_id BIGINT^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS subcategory_name VARCHAR(128)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS tags_json TEXT^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS custom_fields_json TEXT^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS severity VARCHAR(32) NOT NULL DEFAULT 'SEV_3'^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS urgency VARCHAR(32) NOT NULL DEFAULT 'MEDIUM'^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_impact VARCHAR(32) NOT NULL DEFAULT 'INDIVIDUAL_USER'^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_reported_urgency VARCHAR(32)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_reported_impact VARCHAR(32)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS recommended_priority VARCHAR(32)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS priority_override_reason TEXT^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS resolution_summary TEXT^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS waiting_reason TEXT^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS resolved_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS closed_at TIMESTAMP WITHOUT TIME ZONE^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_queue_id VARCHAR(64)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_queue_name VARCHAR(128)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_team_id VARCHAR(64)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_team_name VARCHAR(128)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_agent_id BIGINT^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_agent_name VARCHAR(128)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_agent_email VARCHAR(128)^^^
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS assigned_at TIMESTAMP WITHOUT TIME ZONE^^^
CREATE INDEX IF NOT EXISTS idx_st_requester_created ON support_tickets(requester_user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_st_company_status_created ON support_tickets(company_id, status, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_st_requester_created_id ON support_tickets(requester_user_id, created_at DESC, id DESC)^^^
CREATE INDEX IF NOT EXISTS idx_st_company_status_created_id ON support_tickets(company_id, status, created_at DESC, id DESC)^^^
CREATE INDEX IF NOT EXISTS idx_st_created_id ON support_tickets(created_at DESC, id DESC)^^^
CREATE INDEX IF NOT EXISTS idx_st_status_updated ON support_tickets(status, updated_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_st_company_status ON support_tickets(company_id, status)^^^

CREATE TABLE IF NOT EXISTS customer_support_preferences (
    user_id BIGINT PRIMARY KEY REFERENCES users(id) ON DELETE CASCADE,
    email_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    in_app_notifications_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    feedback_invitations_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    preferred_channel VARCHAR(32) NOT NULL DEFAULT 'IN_APP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_csp_preferred_channel ON customer_support_preferences(preferred_channel)^^^

CREATE TABLE IF NOT EXISTS support_ticket_feedback (
    id BIGSERIAL PRIMARY KEY,
    feedback_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL UNIQUE,
    requester_user_id BIGINT NOT NULL,
    requester_email VARCHAR(128) NOT NULL,
    requester_name VARCHAR(128),
    rating INT NOT NULL CHECK (rating >= 1 AND rating <= 5),
    feedback_category VARCHAR(64),
    comment TEXT,
    idempotency_key VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_stf_ticket_requester UNIQUE (ticket_id, requester_user_id)
)^^^
CREATE UNIQUE INDEX IF NOT EXISTS idx_stf_feedback_id ON support_ticket_feedback(feedback_id)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_stf_public_reference ON support_ticket_feedback(LOWER(public_reference))^^^
CREATE INDEX IF NOT EXISTS idx_stf_ticket_id ON support_ticket_feedback(ticket_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_stf_public_ref ON support_ticket_feedback(public_reference, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_stf_requester_user ON support_ticket_feedback(requester_user_id)^^^
CREATE INDEX IF NOT EXISTS idx_stf_rating ON support_ticket_feedback(rating)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_stf_reference_idempotency ON support_ticket_feedback(LOWER(public_reference), idempotency_key) WHERE idempotency_key IS NOT NULL^^^

CREATE TABLE IF NOT EXISTS support_ticket_status_definitions (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    is_terminal BOOLEAN NOT NULL DEFAULT FALSE,
    display_color VARCHAR(16) NOT NULL DEFAULT '#3B82F6',
    rank_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^
ALTER TABLE support_ticket_status_definitions ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0^^^
CREATE INDEX IF NOT EXISTS idx_st_status_def_rank ON support_ticket_status_definitions(rank_order ASC)^^^
CREATE INDEX IF NOT EXISTS idx_st_status_def_active ON support_ticket_status_definitions(is_active)^^^

CREATE TABLE IF NOT EXISTS support_ticket_allowed_transitions (
    id BIGSERIAL PRIMARY KEY,
    transition_key VARCHAR(64) NOT NULL UNIQUE,
    from_status VARCHAR(32) NOT NULL,
    to_status VARCHAR(32) NOT NULL,
    allowed_roles VARCHAR(128) NOT NULL DEFAULT 'SUPPORT_AGENT,ADMIN,SUPER_ADMIN',
    requires_reason BOOLEAN NOT NULL DEFAULT FALSE,
    requires_resolution_summary BOOLEAN NOT NULL DEFAULT FALSE,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_support_ticket_transition_from_to UNIQUE (from_status, to_status)
)^^^
ALTER TABLE support_ticket_allowed_transitions ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0^^^
CREATE INDEX IF NOT EXISTS idx_st_trans_from ON support_ticket_allowed_transitions(from_status)^^^
CREATE INDEX IF NOT EXISTS idx_st_trans_active ON support_ticket_allowed_transitions(is_active)^^^

CREATE TABLE IF NOT EXISTS support_ticket_lifecycle_config_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(36) NOT NULL UNIQUE,
    configuration_type VARCHAR(32) NOT NULL,
    configuration_key VARCHAR(64) NOT NULL,
    action VARCHAR(32) NOT NULL,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(255) NOT NULL,
    change_reason VARCHAR(500) NOT NULL,
    previous_configuration TEXT,
    new_configuration TEXT NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_st_lifecycle_audit_time ON support_ticket_lifecycle_config_audits(created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_st_lifecycle_audit_key ON support_ticket_lifecycle_config_audits(configuration_type, configuration_key, created_at DESC)^^^

CREATE TABLE IF NOT EXISTS support_ticket_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT,
    public_reference VARCHAR(32) NOT NULL,
    actor_user_id BIGINT NOT NULL,
    actor_email VARCHAR(128) NOT NULL,
    action VARCHAR(32) NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    details TEXT,
    client_ip VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_sta_ticket_ref_time ON support_ticket_audits(public_reference, timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sta_actor_time ON support_ticket_audits(actor_user_id, timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sta_timestamp_id ON support_ticket_audits(timestamp DESC, id DESC)^^^
CREATE OR REPLACE FUNCTION prevent_support_ticket_audit_mutation() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'support_ticket_audits is append-only';
END;
$$ LANGUAGE plpgsql^^^
DROP TRIGGER IF EXISTS trg_support_ticket_audit_append_only ON support_ticket_audits^^^
CREATE TRIGGER trg_support_ticket_audit_append_only
    BEFORE UPDATE OR DELETE ON support_ticket_audits
    FOR EACH ROW EXECUTE FUNCTION prevent_support_ticket_audit_mutation()^^^
  DROP TRIGGER IF EXISTS trg_support_ticket_audit_no_truncate ON support_ticket_audits^^^
  CREATE TRIGGER trg_support_ticket_audit_no_truncate
      BEFORE TRUNCATE ON support_ticket_audits
      FOR EACH STATEMENT EXECUTE FUNCTION prevent_support_ticket_audit_mutation()^^^


CREATE TABLE IF NOT EXISTS support_ticket_history (
    id BIGSERIAL PRIMARY KEY,
    history_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    activity_type VARCHAR(64) NOT NULL,
    summary VARCHAR(255) NOT NULL,
    description TEXT,
    actor_user_id BIGINT,
    actor_email VARCHAR(128),
    actor_display_name VARCHAR(128),
    actor_type VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER',
    previous_value TEXT,
    new_value TEXT,
    field_name VARCHAR(64),
    reason TEXT,
    visibility VARCHAR(32) NOT NULL DEFAULT 'CUSTOMER_VISIBLE',
    metadata_json TEXT,
    correlation_id VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
ALTER TABLE support_ticket_history ALTER COLUMN actor_user_id DROP NOT NULL^^^
ALTER TABLE support_ticket_history ALTER COLUMN actor_email DROP NOT NULL^^^
CREATE INDEX IF NOT EXISTS idx_sth_ticket_time ON support_ticket_history(ticket_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sth_ref_time ON support_ticket_history(public_reference, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sth_visibility ON support_ticket_history(visibility)^^^

CREATE TABLE IF NOT EXISTS support_ticket_resolutions (
    id BIGSERIAL PRIMARY KEY,
    resolution_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_id BIGINT NOT NULL REFERENCES support_tickets(id) ON DELETE CASCADE,
    public_reference VARCHAR(32) NOT NULL,
    resolution_summary TEXT NOT NULL,
    resolution_category VARCHAR(64) NOT NULL DEFAULT 'WORKAROUND_PROVIDED',
    resolution_method VARCHAR(64) NOT NULL DEFAULT 'IN_APP_CONFIGURATION',
    resolved_by_user_id BIGINT NOT NULL,
    resolved_by_email VARCHAR(128) NOT NULL,
    resolved_by_name VARCHAR(128),
    supporting_evidence_url VARCHAR(255),
    resolution_version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_str_ticket_id ON support_ticket_resolutions(ticket_id)^^^
CREATE INDEX IF NOT EXISTS idx_str_public_ref ON support_ticket_resolutions(public_reference)^^^

CREATE TABLE IF NOT EXISTS support_attachments (
    id BIGSERIAL PRIMARY KEY,
    attachment_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(32) NOT NULL,
    conversation_id VARCHAR(64),
    message_id VARCHAR(64),
    note_id VARCHAR(64),
    uploader_user_id BIGINT NOT NULL,
    uploader_email VARCHAR(255) NOT NULL,
    uploader_name VARCHAR(150) NOT NULL,
    uploader_role VARCHAR(100) NOT NULL,
    uploader_type VARCHAR(32) NOT NULL,
    company_id VARCHAR(64),
    original_filename VARCHAR(255) NOT NULL,
    sanitized_filename VARCHAR(255) NOT NULL,
    media_type VARCHAR(128) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_key VARCHAR(512) NOT NULL,
    storage_provider VARCHAR(32) NOT NULL DEFAULT 'LOCAL_FILESYSTEM',
    visibility VARCHAR(32) NOT NULL DEFAULT 'PUBLIC',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_VALIDATION',
    sha256_checksum VARCHAR(64),
    validation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    scan_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    scanned_at TIMESTAMP WITH TIME ZONE,
    scanner_name VARCHAR(128),
    scan_details VARCHAR(255),
    quarantine_reason VARCHAR(255),
    sensitive_data_detected BOOLEAN NOT NULL DEFAULT FALSE,
    sensitive_data_category VARCHAR(128),
    scan_attempt_count INT NOT NULL DEFAULT 1,
    content_version INT NOT NULL DEFAULT 1,
    integrity_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    integrity_verified_at TIMESTAMP WITH TIME ZONE,
    observed_checksum VARCHAR(64),
    retention_policy_id VARCHAR(64),
    retention_deadline TIMESTAMP WITH TIME ZONE,
    retention_hold BOOLEAN NOT NULL DEFAULT FALSE,
    retention_hold_reason VARCHAR(255),
    retention_hold_by_user_id BIGINT,
    retention_hold_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS validation_status VARCHAR(32) NOT NULL DEFAULT 'PENDING'^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS scan_status VARCHAR(32) NOT NULL DEFAULT 'PENDING'^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS scanned_at TIMESTAMP WITH TIME ZONE^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS scanner_name VARCHAR(128)^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS scan_details VARCHAR(255)^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS quarantine_reason VARCHAR(255)^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS sensitive_data_detected BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS sensitive_data_category VARCHAR(128)^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS scan_attempt_count INT NOT NULL DEFAULT 1^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS content_version INT NOT NULL DEFAULT 1^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS integrity_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED'^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS integrity_verified_at TIMESTAMP WITH TIME ZONE^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS observed_checksum VARCHAR(64)^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS retention_policy_id VARCHAR(64)^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS retention_deadline TIMESTAMP WITH TIME ZONE^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS retention_hold BOOLEAN NOT NULL DEFAULT FALSE^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS retention_hold_reason VARCHAR(255)^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS retention_hold_by_user_id BIGINT^^^
ALTER TABLE support_attachments ADD COLUMN IF NOT EXISTS retention_hold_at TIMESTAMP WITH TIME ZONE^^^
CREATE INDEX IF NOT EXISTS idx_sa_ticket_ref ON support_attachments(ticket_reference, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sa_message_id ON support_attachments(message_id)^^^
CREATE INDEX IF NOT EXISTS idx_sa_note_id ON support_attachments(note_id)^^^
CREATE INDEX IF NOT EXISTS idx_sa_company ON support_attachments(company_id)^^^
CREATE INDEX IF NOT EXISTS idx_sa_visibility ON support_attachments(visibility)^^^
CREATE INDEX IF NOT EXISTS idx_sa_status ON support_attachments(status)^^^
CREATE INDEX IF NOT EXISTS idx_sa_scan_status ON support_attachments(scan_status)^^^
CREATE INDEX IF NOT EXISTS idx_sa_validation_status ON support_attachments(validation_status)^^^
CREATE INDEX IF NOT EXISTS idx_sa_integrity_status ON support_attachments(integrity_status)^^^
CREATE INDEX IF NOT EXISTS idx_sa_retention_deadline ON support_attachments(retention_deadline)^^^
CREATE INDEX IF NOT EXISTS idx_sa_retention_hold ON support_attachments(retention_hold)^^^

-- Support SLA persistence baseline: clocks, transitions, deadlines, breaches and history.
CREATE TABLE IF NOT EXISTS support_holiday_calendars (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    tenant_id VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(128),
    last_updated_by VARCHAR(128)
)^^^
CREATE TABLE IF NOT EXISTS support_business_schedules (
    id VARCHAR(64) PRIMARY KEY,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(512),
    timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    tenant_id VARCHAR(64),
    is_default BOOLEAN NOT NULL DEFAULT FALSE,
    holiday_calendar_id VARCHAR(64) REFERENCES support_holiday_calendars(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    activated_at TIMESTAMP WITH TIME ZONE,
    deactivated_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(128),
    last_updated_by VARCHAR(128)
)^^^
CREATE TABLE IF NOT EXISTS support_schedule_operating_periods (
    id VARCHAR(64) PRIMARY KEY,
    schedule_id VARCHAR(64) NOT NULL REFERENCES support_business_schedules(id) ON DELETE CASCADE,
    day_of_week VARCHAR(16) NOT NULL,
    start_time TIME NOT NULL,
    end_time TIME NOT NULL
)^^^
CREATE TABLE IF NOT EXISTS support_ticket_sla_clocks (
    id VARCHAR(64) PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    commitment_type VARCHAR(32) NOT NULL,
    target_minutes BIGINT NOT NULL,
    business_hours_only BOOLEAN NOT NULL DEFAULT TRUE,
    clock_state VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    schedule_id VARCHAR(64) REFERENCES support_business_schedules(id) ON DELETE SET NULL,
    policy_id VARCHAR(64),
    policy_version INT NOT NULL DEFAULT 1,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_transition_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    paused_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    accumulated_business_minutes BIGINT NOT NULL DEFAULT 0,
    accumulated_calendar_minutes BIGINT NOT NULL DEFAULT 0,
    deadline TIMESTAMP WITH TIME ZONE
)^^^
CREATE TABLE IF NOT EXISTS support_sla_clock_transitions (
    id VARCHAR(64) PRIMARY KEY,
    clock_id VARCHAR(64) NOT NULL REFERENCES support_ticket_sla_clocks(id) ON DELETE CASCADE,
    from_state VARCHAR(32),
    to_state VARCHAR(32) NOT NULL,
    reason VARCHAR(256),
    transitioned_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actor VARCHAR(128),
    accumulated_business_minutes BIGINT NOT NULL DEFAULT 0
)^^^
CREATE TABLE IF NOT EXISTS support_ticket_sla_deadlines (
    id VARCHAR(64) PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    commitment_type VARCHAR(32) NOT NULL,
    policy_id VARCHAR(64) NOT NULL,
    policy_version INT NOT NULL DEFAULT 1,
    clock_id VARCHAR(64) REFERENCES support_ticket_sla_clocks(id) ON DELETE SET NULL,
    schedule_id VARCHAR(64) REFERENCES support_business_schedules(id) ON DELETE SET NULL,
    schedule_timezone VARCHAR(64) NOT NULL DEFAULT 'UTC',
    target_minutes BIGINT NOT NULL,
    business_hours_only BOOLEAN NOT NULL DEFAULT TRUE,
    calculated_deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    actual_completion_at TIMESTAMP WITH TIME ZONE,
    breached_at TIMESTAMP WITH TIME ZONE,
    evaluated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    business_minutes_accumulated BIGINT NOT NULL DEFAULT 0,
    remaining_business_minutes BIGINT NOT NULL DEFAULT 0,
    overdue_minutes BIGINT NOT NULL DEFAULT 0,
    recalculation_count INT NOT NULL DEFAULT 0,
    last_recalculation_reason VARCHAR(256),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 1
)^^^
CREATE TABLE IF NOT EXISTS support_sla_breach_records (
    id VARCHAR(64) PRIMARY KEY,
    ticket_reference VARCHAR(64) NOT NULL,
    commitment_type VARCHAR(32) NOT NULL,
    deadline_id VARCHAR(64) REFERENCES support_ticket_sla_deadlines(id) ON DELETE CASCADE,
    deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    breach_confirmed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    actual_completion_at TIMESTAMP WITH TIME ZONE,
    policy_id VARCHAR(64) NOT NULL,
    policy_version INT NOT NULL DEFAULT 1,
    schedule_id VARCHAR(64),
    target_minutes BIGINT NOT NULL,
    business_minutes_accumulated_at_breach BIGINT NOT NULL DEFAULT 0,
    overdue_minutes BIGINT NOT NULL DEFAULT 0,
    breach_reason VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'CONFIRMED',
    evaluated_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_EVALUATOR',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sla_breach_occurrence UNIQUE (ticket_reference, commitment_type, breach_reason)
)^^^
CREATE TABLE IF NOT EXISTS support_sla_deadline_history (
    id VARCHAR(64) PRIMARY KEY,
    deadline_id VARCHAR(64) NOT NULL REFERENCES support_ticket_sla_deadlines(id) ON DELETE CASCADE,
    previous_deadline TIMESTAMP WITH TIME ZONE,
    new_deadline TIMESTAMP WITH TIME ZONE NOT NULL,
    recalculation_reason VARCHAR(256) NOT NULL,
    trigger_event VARCHAR(64) NOT NULL,
    recalculated_by VARCHAR(128) NOT NULL,
    recalculated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_sla_clock_ticket_commitment ON support_ticket_sla_clocks (LOWER(ticket_reference), commitment_type)^^^
CREATE UNIQUE INDEX IF NOT EXISTS uk_sla_deadline_ticket_commitment ON support_ticket_sla_deadlines (LOWER(ticket_reference), commitment_type)^^^
CREATE INDEX IF NOT EXISTS idx_sla_clock_ticket ON support_ticket_sla_clocks(ticket_reference)^^^
CREATE INDEX IF NOT EXISTS idx_sla_clock_state ON support_ticket_sla_clocks(clock_state)^^^
CREATE INDEX IF NOT EXISTS idx_sla_clock_trans_clock ON support_sla_clock_transitions(clock_id)^^^
CREATE INDEX IF NOT EXISTS idx_sla_dl_ticket ON support_ticket_sla_deadlines(ticket_reference)^^^
CREATE INDEX IF NOT EXISTS idx_sla_dl_status ON support_ticket_sla_deadlines(status)^^^
CREATE INDEX IF NOT EXISTS idx_sla_dl_deadline ON support_ticket_sla_deadlines(calculated_deadline)^^^
CREATE INDEX IF NOT EXISTS idx_sla_brch_ticket ON support_sla_breach_records(ticket_reference)^^^
CREATE INDEX IF NOT EXISTS idx_sla_brch_status ON support_sla_breach_records(status)^^^
CREATE INDEX IF NOT EXISTS idx_sla_brch_time ON support_sla_breach_records(breach_confirmed_at)^^^
CREATE INDEX IF NOT EXISTS idx_sla_dl_hist_dl ON support_sla_deadline_history(deadline_id)^^^
ALTER TABLE users ADD COLUMN IF NOT EXISTS credential_version BIGINT NOT NULL DEFAULT 0^^^
CREATE TABLE IF NOT EXISTS auth_password_reset_tokens (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    token_hash VARCHAR(64) NOT NULL UNIQUE,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    consumed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
CREATE INDEX IF NOT EXISTS idx_password_reset_token_user ON auth_password_reset_tokens(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_password_reset_token_expiry ON auth_password_reset_tokens(expires_at)^^^
CREATE TABLE IF NOT EXISTS auth_trusted_devices (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    token_hash VARCHAR(64) NOT NULL,
    device_name VARCHAR(120) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    last_used_at TIMESTAMP WITH TIME ZONE,
    revoked_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT fk_auth_trusted_devices_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_auth_trusted_devices_token_hash UNIQUE (token_hash)
)^^^
CREATE INDEX IF NOT EXISTS idx_auth_trusted_devices_user_expiry ON auth_trusted_devices(user_id, expires_at)^^^
CREATE INDEX IF NOT EXISTS idx_auth_trusted_devices_expiry ON auth_trusted_devices(expires_at)^^^
INSERT INTO support_business_schedules (id, name, timezone, status, scope, is_default)
VALUES ('SCHED-GLOBAL-STANDARD', 'Global Standard Business Hours (Mon-Fri 09:00-18:00 IST)', 'Asia/Kolkata', 'ACTIVE', 'GLOBAL', TRUE)
ON CONFLICT (id) DO NOTHING^^^
CREATE TABLE IF NOT EXISTS app_audit_chain_partitions (
    id BIGSERIAL PRIMARY KEY,
    partition_key VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT,
    current_sequence BIGINT NOT NULL DEFAULT 0,
    latest_hash VARCHAR(64) NOT NULL DEFAULT '0000000000000000000000000000000000000000000000000000000000000000',
    last_event_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_audit_part_company ON app_audit_chain_partitions(company_id)^^^

CREATE TABLE IF NOT EXISTS app_audit_platform_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    event_category VARCHAR(64) NOT NULL,
    schema_version VARCHAR(20) NOT NULL DEFAULT '1.0.0',
    actor_type VARCHAR(32) NOT NULL DEFAULT 'USER',
    actor_id VARCHAR(64),
    actor_email VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    company_id BIGINT,
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    target_resource_type VARCHAR(64) NOT NULL,
    target_resource_id VARCHAR(255) NOT NULL,
    action VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    reason TEXT,
    correlation_id VARCHAR(128),
    source_component VARCHAR(100) NOT NULL DEFAULT 'HIRRAPP_CORE',
    metadata_json TEXT,
    retention_category VARCHAR(64) NOT NULL DEFAULT 'GENERAL_AUDIT',
    chain_partition_key VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    chain_sequence BIGINT NOT NULL DEFAULT 1,
    previous_record_hash VARCHAR(64) NOT NULL,
    integrity_hash VARCHAR(64) NOT NULL,
    event_timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_audit_partition_sequence UNIQUE (chain_partition_key, chain_sequence)
)^^^

CREATE INDEX IF NOT EXISTS idx_audit_evt_category ON app_audit_platform_events(event_category, recorded_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_audit_evt_actor ON app_audit_platform_events(actor_email, recorded_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_audit_evt_correlation ON app_audit_platform_events(correlation_id)^^^
CREATE INDEX IF NOT EXISTS idx_audit_evt_chain ON app_audit_platform_events(chain_partition_key, chain_sequence)^^^
CREATE INDEX IF NOT EXISTS idx_audit_evt_auth_company_time
    ON app_audit_platform_events(company_id, recorded_at DESC)
    WHERE event_category = 'AUTHORIZATION'^^^

CREATE OR REPLACE FUNCTION reject_audit_platform_event_mutation()
RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'Audit platform events are append-only';
END;
$$^^^

DROP TRIGGER IF EXISTS trg_audit_platform_events_append_only ON app_audit_platform_events^^^
CREATE TRIGGER trg_audit_platform_events_append_only
BEFORE UPDATE OR DELETE ON app_audit_platform_events
FOR EACH ROW EXECUTE FUNCTION reject_audit_platform_event_mutation()^^^

CREATE TABLE IF NOT EXISTS iam_role_assignments (
    id BIGSERIAL NOT NULL,
    principal_id BIGINT NOT NULL,
    canonical_role VARCHAR(120) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT,
    scope_id VARCHAR(120),
    source VARCHAR(32) NOT NULL,
    status VARCHAR(20) NOT NULL,
    assigned_by VARCHAR(160) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    effective_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ,
    activated_at TIMESTAMPTZ,
    suspended_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    security_revision BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_role_assignments PRIMARY KEY (id),
    CONSTRAINT chk_iam_role_assignment_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_role_assignment_status CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'REVOKED', 'EXPIRED', 'INVALID', 'ARCHIVED')),
    CONSTRAINT chk_iam_role_assignment_scope_id CHECK (scope_id IS NULL),
    CONSTRAINT chk_iam_role_assignment_validity CHECK (expires_at IS NULL OR expires_at > effective_at),
    CONSTRAINT uk_iam_role_assignment_scope UNIQUE (principal_id, canonical_role, scope_type, tenant_id, scope_id, source)
)^^^

CREATE INDEX IF NOT EXISTS idx_iam_role_assignments_principal_status
    ON iam_role_assignments (principal_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_iam_role_assignments_tenant_status
    ON iam_role_assignments (tenant_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_iam_role_assignments_lifecycle
    ON iam_role_assignments (status, effective_at, expires_at)^^^

CREATE TABLE IF NOT EXISTS iam_direct_permission_grants (
    id BIGSERIAL NOT NULL,
    principal_id BIGINT NOT NULL,
    canonical_permission VARCHAR(180) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT,
    scope_id VARCHAR(120),
    source VARCHAR(32) NOT NULL,
    effect VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL,
    granted_by VARCHAR(160) NOT NULL,
    justification VARCHAR(500) NOT NULL,
    effective_at TIMESTAMPTZ NOT NULL,
    expires_at TIMESTAMPTZ,
    activated_at TIMESTAMPTZ,
    suspended_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    expired_at TIMESTAMPTZ,
    security_revision BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_direct_permission_grants PRIMARY KEY (id),
    CONSTRAINT chk_iam_permission_grant_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_iam_permission_grant_status CHECK (status IN ('PENDING', 'ACTIVE', 'SUSPENDED', 'REVOKED', 'EXPIRED', 'INVALID', 'ARCHIVED')),
    CONSTRAINT chk_iam_permission_grant_scope_id CHECK (scope_id IS NULL),
    CONSTRAINT chk_iam_permission_grant_effect CHECK (effect IN ('ALLOW', 'DENY')),
    CONSTRAINT chk_iam_permission_grant_validity CHECK (expires_at IS NULL OR expires_at > effective_at),
    CONSTRAINT uk_iam_permission_grant_scope UNIQUE (principal_id, canonical_permission, effect, scope_type, tenant_id, scope_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_iam_permission_grants_principal_status
    ON iam_direct_permission_grants (principal_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_iam_permission_grants_lifecycle
    ON iam_direct_permission_grants (status, effective_at, expires_at)^^^

CREATE TABLE IF NOT EXISTS iam_access_assignment_audit (
    id BIGSERIAL NOT NULL,
    target_type VARCHAR(30) NOT NULL,
    target_id BIGINT NOT NULL,
    principal_id BIGINT NOT NULL,
    tenant_id BIGINT,
    action VARCHAR(40) NOT NULL,
    actor VARCHAR(160) NOT NULL,
    details VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_iam_access_assignment_audit PRIMARY KEY (id)
)^^^

CREATE INDEX IF NOT EXISTS idx_iam_access_assignment_audit_target_created
    ON iam_access_assignment_audit (target_type, target_id, created_at)^^^


-- Forward-only integrity remediation. Existing duplicates/orphans deliberately
-- fail migration; investigate them before deployment rather than deleting history.
CREATE UNIQUE INDEX uk_iam_role_assignment_live_scope
    ON iam_role_assignments (principal_id, canonical_role, scope_type, tenant_id, scope_id, source)
    NULLS NOT DISTINCT WHERE status IN ('PENDING', 'ACTIVE', 'SUSPENDED')^^^

CREATE UNIQUE INDEX uk_iam_permission_grant_live_scope
    ON iam_direct_permission_grants (principal_id, canonical_permission, effect, scope_type, tenant_id, scope_id)
    NULLS NOT DISTINCT WHERE status IN ('PENDING', 'ACTIVE', 'SUSPENDED')^^^

ALTER TABLE iam_role_assignments
    ADD CONSTRAINT fk_iam_role_assignments_principal FOREIGN KEY (principal_id) REFERENCES users(id),
    ADD CONSTRAINT fk_iam_role_assignments_tenant FOREIGN KEY (tenant_id) REFERENCES companies(id),
    ADD CONSTRAINT chk_iam_role_assignments_version CHECK (version >= 0),
    ADD CONSTRAINT chk_iam_role_assignments_source CHECK (source IN
        ('SYSTEM_MANAGED', 'ADMINISTRATIVE', 'MEMBERSHIP', 'INVITATION', 'APPROVED_PROVISIONING', 'LEGACY_COMPATIBILITY', 'MACHINE_CONFIGURATION'))^^^

ALTER TABLE iam_direct_permission_grants
    ADD CONSTRAINT fk_iam_permission_grants_principal FOREIGN KEY (principal_id) REFERENCES users(id),
    ADD CONSTRAINT fk_iam_permission_grants_tenant FOREIGN KEY (tenant_id) REFERENCES companies(id),
    ADD CONSTRAINT chk_iam_permission_grants_version CHECK (version >= 0),
    ADD CONSTRAINT chk_iam_permission_grants_source CHECK (source IN
        ('SYSTEM_MANAGED', 'ADMINISTRATIVE', 'MEMBERSHIP', 'INVITATION', 'APPROVED_PROVISIONING', 'LEGACY_COMPATIBILITY', 'MACHINE_CONFIGURATION'))^^^

CREATE INDEX idx_iam_permission_grants_tenant_status ON iam_direct_permission_grants (tenant_id, status)^^^

CREATE FUNCTION reject_iam_assignment_audit_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'IAM assignment audit is append-only' USING ERRCODE = '42501';
END;
$$^^^

CREATE TRIGGER trg_iam_assignment_audit_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_access_assignment_audit
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_assignment_audit_mutation()^^^


-- Sync application status CHECK constraints with ApplicationStatus enum (including SHORTLISTED, HIRED)
DO $$
BEGIN
    ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS application_status_history_new_status_check;
    ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS application_status_history_previous_status_check;
    ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS chk_app_status_history_new_status;
    ALTER TABLE application_status_history DROP CONSTRAINT IF EXISTS chk_app_status_history_prev_status;

    ALTER TABLE application_status_history
        ADD CONSTRAINT chk_app_status_history_new_status
            CHECK (new_status IN ('APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER', 'HIRED', 'REJECTED', 'WITHDRAWN'));
    ALTER TABLE application_status_history
        ADD CONSTRAINT chk_app_status_history_prev_status
            CHECK (previous_status IS NULL OR previous_status IN ('APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER', 'HIRED', 'REJECTED', 'WITHDRAWN'));

    ALTER TABLE job_applications DROP CONSTRAINT IF EXISTS job_applications_status_check;
    ALTER TABLE job_applications DROP CONSTRAINT IF EXISTS chk_job_applications_status;
    ALTER TABLE job_applications
        ADD CONSTRAINT chk_job_applications_status
            CHECK (status IN ('APPLIED', 'SCREENING', 'SHORTLISTED', 'INTERVIEW', 'OFFER', 'HIRED', 'REJECTED', 'WITHDRAWN'));
END $$^^^

-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V223.1
-- DOMAIN: TRUSTED_JOB_SEARCH_RESPONSIVENESS
-- DESCRIPTION: Module 37 - Recruiter Response Commitments & Pre-Application Responsiveness Signals
-- AUTHOR: HirrApp Recruitment Engineering Team
-- ============================================================================

CREATE TABLE IF NOT EXISTS recruiter_response_commitments (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    job_id BIGINT,
    commitment_scope VARCHAR(20) NOT NULL,
    expected_duration_value INT NOT NULL,
    expected_duration_unit VARCHAR(20) NOT NULL,
    candidate_explanation TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    effective_to TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_rrc_duration_val CHECK (expected_duration_value > 0),
    CONSTRAINT chk_rrc_scope CHECK (commitment_scope IN ('COMPANY', 'JOB')),
    CONSTRAINT chk_rrc_unit CHECK (expected_duration_unit IN ('HOURS', 'BUSINESS_DAYS', 'CALENDAR_DAYS')),
    CONSTRAINT chk_rrc_status CHECK (status IN ('DRAFT', 'ACTIVE', 'EXPIRED', 'WITHDRAWN')),
    CONSTRAINT fk_rrc_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_rrc_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_rrc_user FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE SET NULL
)^^^

CREATE INDEX IF NOT EXISTS idx_rrc_company_status ON recruiter_response_commitments (company_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_rrc_job_status ON recruiter_response_commitments (job_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_rrc_scope ON recruiter_response_commitments (commitment_scope)^^^
CREATE INDEX IF NOT EXISTS idx_rrc_effective ON recruiter_response_commitments (effective_from, effective_to)^^^

COMMENT ON TABLE recruiter_response_commitments IS 'Pre-application employer and job-level recruiter response commitments'^^^
COMMENT ON COLUMN recruiter_response_commitments.company_id IS 'Target hiring company owner'^^^
COMMENT ON COLUMN recruiter_response_commitments.job_id IS 'Specific job posting reference if job-scoped, null if company-wide'^^^
COMMENT ON COLUMN recruiter_response_commitments.commitment_scope IS 'Scope of commitment: COMPANY or JOB'^^^
COMMENT ON COLUMN recruiter_response_commitments.expected_duration_value IS 'Number of units (e.g. 2, 3, 5)'^^^
COMMENT ON COLUMN recruiter_response_commitments.expected_duration_unit IS 'Time unit: HOURS, BUSINESS_DAYS, or CALENDAR_DAYS'^^^
COMMENT ON COLUMN recruiter_response_commitments.candidate_explanation IS 'Candidate-visible transparent explanation of the response expectation'^^^
COMMENT ON COLUMN recruiter_response_commitments.status IS 'Lifecycle state: DRAFT, ACTIVE, EXPIRED, WITHDRAWN'^^^



-- ====================================================================
-- MODULE 38: Meaningful Recruiter Response Measurement, Historical Aggregation & Confidence Rules
-- Migration: V224_1__meaningful_recruiter_response_measurement_and_confidence.sql
-- Description: Creates responsiveness snapshot table for high-throughput public views,
--              historical trend tracking, unanswered application accounting, and evidence sufficiency audits.
-- ====================================================================

CREATE TABLE IF NOT EXISTS recruiter_responsiveness_snapshots (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    job_id BIGINT,
    observation_window_days INT NOT NULL DEFAULT 180,
    total_applications_observed INT NOT NULL DEFAULT 0,
    eligible_applications_count INT NOT NULL DEFAULT 0,
    responded_applications_count INT NOT NULL DEFAULT 0,
    unanswered_applications_count INT NOT NULL DEFAULT 0,
    withdrawn_applications_count INT NOT NULL DEFAULT 0,
    response_rate_pct NUMERIC(5, 2),
    median_response_days NUMERIC(6, 2),
    median_response_hours NUMERIC(7, 2),
    average_response_days NUMERIC(6, 2),
    average_response_hours NUMERIC(7, 2),
    compliance_rate_pct NUMERIC(5, 2),
    evidence_sufficiency VARCHAR(30) NOT NULL,
    public_display_mode VARCHAR(30) NOT NULL,
    is_publicly_displayable BOOLEAN NOT NULL DEFAULT FALSE,
    evidence_caveat_text TEXT,
    methodology_version VARCHAR(20) NOT NULL DEFAULT 'v38.1.0',
    calculated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP NOT NULL DEFAULT (CURRENT_TIMESTAMP + INTERVAL '6 hours')
)^^^

CREATE INDEX IF NOT EXISTS idx_rrs_company_window ON recruiter_responsiveness_snapshots (company_id, observation_window_days)^^^
CREATE INDEX IF NOT EXISTS idx_rrs_job_window ON recruiter_responsiveness_snapshots (job_id, observation_window_days)^^^
CREATE INDEX IF NOT EXISTS idx_rrs_calculated_at ON recruiter_responsiveness_snapshots (calculated_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_rrs_expires_at ON recruiter_responsiveness_snapshots (expires_at ASC)^^^



-- V226.1 compound indexes for trusted job search parity
CREATE INDEX IF NOT EXISTS idx_job_postings_comp_published ON job_postings (company_id, status, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_arc_app_status ON application_response_commitments (application_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_rrc_company_job ON recruiter_response_commitments (company_id, job_id, status)^^^
