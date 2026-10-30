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
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_users_email UNIQUE (email)
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_email ON users (email)^^^
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check^^^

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
CREATE INDEX IF NOT EXISTS idx_auto_rules_owner ON automation_rules (owner_user_id, status)^^^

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
-- are issuer + subject^^^ retain legacy provider/subject uniqueness for old links.
ALTER TABLE IF EXISTS external_identities ADD COLUMN IF NOT EXISTS issuer VARCHAR(500)^^^
CREATE INDEX IF NOT EXISTS idx_external_identity_issuer_subject ON external_identities(issuer, provider_subject)^^^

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
    billing_phone VARCHAR(30),
    billing_address VARCHAR(500),
    tax_id VARCHAR(50),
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
CREATE INDEX IF NOT EXISTS idx_chk_idempotency ON billing_checkout_sessions (billing_account_id, idempotency_key)^^^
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
    customer_tax_id VARCHAR(100),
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
CREATE INDEX IF NOT EXISTS idx_invoice_event ON billing_invoices (billing_event_type, business_event_id)^^^
CREATE INDEX IF NOT EXISTS idx_invoice_idempotency ON billing_invoices (idempotency_key)^^^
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
CREATE INDEX IF NOT EXISTS idx_refund_idempotency ON billing_refunds (idempotency_key)^^^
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
CREATE INDEX IF NOT EXISTS idx_refund_idempotency ON billing_refunds (idempotency_key)^^^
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

CREATE INDEX IF NOT EXISTS idx_invoice_event ON billing_invoices (billing_event_type, business_event_id)^^^
CREATE INDEX IF NOT EXISTS idx_invoice_idempotency ON billing_invoices (idempotency_key)^^^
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
    processed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_consumer_inbox_event_consumer UNIQUE (event_id, consumer_name)
)^^^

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

CREATE INDEX IF NOT EXISTS idx_emp_verif_req_company_id ON employer_verification_requests(company_id)^^^
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_user_id ON employer_verification_requests(user_id)^^^
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_status ON employer_verification_requests(status)^^^
CREATE INDEX IF NOT EXISTS idx_emp_verif_req_created_at ON employer_verification_requests(created_at DESC)^^^

-- ==============================================================================
-- MODULE 30: BULK JOB IMPORT, EXPORT, VALIDATION & DUPLICATE DETECTION
-- ==============================================================================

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

-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V86.1
-- DOMAIN: JOBS_SEO_SHARING_AND_SYNDICATION
-- DESCRIPTION: Module 31 - Shareable URLs, SEO Metadata, Sitemap & External Syndication
-- AUTHOR: HirrApp Architecture & Database Engineering Team
-- ============================================================================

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

-- ==============================================================================
-- MODULE 23: JOB ALERT DELIVERY LEDGER
-- ==============================================================================

CREATE TABLE IF NOT EXISTS job_alert_deliveries (
    id BIGSERIAL PRIMARY KEY,
    alert_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    idempotency_key VARCHAR(255) NOT NULL UNIQUE,
    delivered_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_alert ON job_alert_deliveries(alert_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_job ON job_alert_deliveries(job_id)^^^
CREATE INDEX IF NOT EXISTS idx_job_alert_deliveries_user ON job_alert_deliveries(user_id)^^^
CREATE UNIQUE INDEX IF NOT EXISTS idx_job_alert_deliveries_idempotency ON job_alert_deliveries(idempotency_key)^^^

-- ==============================================================================
-- MODULE 35: JOB AUDIT OBSERVABILITY INDEXES (V87.1)
-- ==============================================================================

CREATE INDEX IF NOT EXISTS idx_audit_target_id ON super_admin_audit_logs(target_id)^^^
CREATE INDEX IF NOT EXISTS idx_audit_target_tenant ON super_admin_audit_logs(target_id, tenant_id)^^^

-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V88.1
-- DOMAIN: RECRUITMENT_WORKFLOWS
-- DESCRIPTION: Module 39 - Advanced Recruitment Workflows, Screening & Hiring Collaboration
-- ============================================================================

-- 1. Job-specific Screening Criteria and Scorecards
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

-- 2. Screening Criterion Items (Rubric & Weights)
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

-- 3. Application Screening Assessments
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

-- 4. Criterion-level Assessment Responses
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

-- 5. Collaborative Hiring Decisions, Approvals & Overrides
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

-- 6. Reviewer Assignments & Recruitment SLA Tracking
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

-- ============================================================
-- MODULE 61: ADVANCED HIRING REQUISITION, MULTI-STAGE APPROVAL & SUBSCRIPTION ENTITLEMENTS
-- ============================================================

ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS headcount_approved INTEGER DEFAULT 1^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS headcount_filled INTEGER NOT NULL DEFAULT 0^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS allocated_budget NUMERIC(15, 2)^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS currency VARCHAR(10) DEFAULT 'USD'^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS min_salary NUMERIC(15, 2)^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS max_salary NUMERIC(15, 2)^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS min_experience_years INTEGER^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS max_experience_years INTEGER^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS education_requirements TEXT^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS team VARCHAR(100)^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS current_approval_stage INTEGER DEFAULT 0^^^
ALTER TABLE job_requisitions ADD COLUMN IF NOT EXISTS total_approval_stages INTEGER DEFAULT 0^^^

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


-- ==============================================================================
-- MODULE 63: Advanced Interview Evaluation, Scorecards, Hiring Decisions & Subscription Entitlement Management
-- ==============================================================================

ALTER TABLE scorecards
    ADD COLUMN IF NOT EXISTS job_id BIGINT,
    ADD COLUMN IF NOT EXISTS is_custom BOOLEAN DEFAULT FALSE NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_scorecards_job_id ON scorecards(job_id)^^^

ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS evaluation_deadline_at TIMESTAMP WITH TIME ZONE,
    ADD COLUMN IF NOT EXISTS reminder_sent_count INTEGER DEFAULT 0 NOT NULL,
    ADD COLUMN IF NOT EXISTS last_reminded_at TIMESTAMP WITH TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_interviews_eval_deadline ON interviews(company_id, status, evaluation_deadline_at)^^^

ALTER TABLE interview_evaluations
    ADD COLUMN IF NOT EXISTS company_id BIGINT,
    ADD COLUMN IF NOT EXISTS is_confidential BOOLEAN DEFAULT FALSE NOT NULL^^^

CREATE INDEX IF NOT EXISTS idx_interview_eval_company_id ON interview_evaluations(company_id)^^^

-- ==============================================================================
-- MODULE 64: Advanced Interview Scheduling, Candidate Communication & Subscription Entitlement Management
-- ==============================================================================

ALTER TABLE interviews
    ADD COLUMN IF NOT EXISTS reschedule_count INTEGER DEFAULT 0 NOT NULL,
    ADD COLUMN IF NOT EXISTS last_rescheduled_at TIMESTAMP WITH TIME ZONE^^^

CREATE INDEX IF NOT EXISTS idx_interviews_reschedule_count ON interviews(company_id, reschedule_count)^^^

-- ==============================================================================
-- MODULE 65: Enterprise Recruitment Analytics, Team Performance & Subscription Entitlement Management
-- ==============================================================================

CREATE INDEX IF NOT EXISTS idx_job_applications_comp_job_created 
    ON job_applications(company_id, job_id, created_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_job_applications_comp_recruiter_status
    ON job_applications(company_id, assigned_recruiter_id, status)^^^

CREATE INDEX IF NOT EXISTS idx_job_offers_comp_created_status
    ON job_offers(company_id, created_at DESC, status)^^^


-- Canonical Candidate Features for Individual User Plans
INSERT INTO billing_feature_catalog (
    feature_key, display_name, description, category, classification, entitlement_type, audience,
    is_mandatory, schema_version, status, config_schema_json, default_config_json, supported_plans_json, dependencies_json
) VALUES
('candidate.ai_resume.optimization', 'AI Resume Optimization & ATS Keyword Insights', 'AI-powered section-by-section resume tailoring and ATS match optimization score', 'CANDIDATE_SERVICES', 'SUBSCRIPTION_CONTROLLED', 'BOOLEAN', 'INDIVIDUAL_USER', false, 1, 'ACTIVE', '{"type":"boolean"}', '{"enabled":true}', '["PRO","PREMIUM"]', '[]'),
('candidate.recruiter.messaging', 'Direct InMail & Recruiter Outreach', 'Direct messaging and confidential InMail outreach to hiring managers and verified recruiters', 'CANDIDATE_SERVICES', 'SUBSCRIPTION_CONTROLLED', 'NUMERIC_LIMIT', 'INDIVIDUAL_USER', false, 1, 'ACTIVE', '{"type":"integer"}', '{"limit":10}', '["PRO","PREMIUM"]', '[]'),
('candidate.profile.view_insights', 'Who Viewed My Profile & Search Appearances', 'Detailed telemetry on which companies and recruiters searched for or viewed your candidate profile', 'CANDIDATE_SERVICES', 'SUBSCRIPTION_CONTROLLED', 'BOOLEAN', 'INDIVIDUAL_USER', false, 1, 'ACTIVE', '{"type":"boolean"}', '{"enabled":true}', '["PRO","PREMIUM"]', '[]'),
('candidate.profile.featured_badge', 'Featured Talent Spotlight Badge', 'Verified candidate spotlight badge displayed prominently in employer search results', 'CANDIDATE_SERVICES', 'SUBSCRIPTION_CONTROLLED', 'BOOLEAN', 'INDIVIDUAL_USER', false, 1, 'ACTIVE', '{"type":"boolean"}', '{"enabled":true}', '["PREMIUM"]', '[]'),
('candidate.career.coaching', '1-on-1 Dedicated Career Coach Consultation', 'Private advisory consultation with senior recruitment specialists and career advisors', 'CANDIDATE_SERVICES', 'SUBSCRIPTION_CONTROLLED', 'BOOLEAN', 'INDIVIDUAL_USER', false, 1, 'ACTIVE', '{"type":"boolean"}', '{"enabled":true}', '["PREMIUM"]', '[]'),
('candidate.interviews.mock_ai', 'AI Mock Interview Simulator & Feedback', 'Interactive AI technical and behavioral mock interview sessions with speech and answer scoring', 'CANDIDATE_SERVICES', 'SUBSCRIPTION_CONTROLLED', 'NUMERIC_LIMIT', 'INDIVIDUAL_USER', false, 1, 'ACTIVE', '{"type":"integer"}', '{"limit":5}', '["PRO","PREMIUM"]', '[]'),
('candidate.applications.priority_inbox', 'Priority Placement in Recruiter Applicant Inbox', 'Pins submitted applications to the top of the recruiter candidate screening queue', 'CANDIDATE_SERVICES', 'SUBSCRIPTION_CONTROLLED', 'BOOLEAN', 'INDIVIDUAL_USER', false, 1, 'ACTIVE', '{"type":"boolean"}', '{"enabled":true}', '["PREMIUM"]', '[]'),
('candidate.hiring_manager.warm_intro', 'Direct Hiring Manager Warm Introductions', 'Facilitated warm introductions directly to hiring managers for high-match requisitions', 'CANDIDATE_SERVICES', 'SUBSCRIPTION_CONTROLLED', 'BOOLEAN', 'INDIVIDUAL_USER', false, 1, 'ACTIVE', '{"type":"boolean"}', '{"enabled":true}', '["PREMIUM"]', '[]')
ON CONFLICT (feature_key) DO NOTHING^^^

UPDATE billing_feature_catalog
SET classification = 'SUBSCRIPTION_CONTROLLED'
WHERE classification = 'PREMIUM' OR classification IS NULL^^^
