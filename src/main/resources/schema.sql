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
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_users_email ON users (email);
ALTER TABLE users DROP CONSTRAINT IF EXISTS users_role_check;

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
);

CREATE INDEX IF NOT EXISTS idx_job_applications_user_id ON job_applications (user_id);
CREATE INDEX IF NOT EXISTS idx_job_applications_user_created ON job_applications (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_job_applications_user_status ON job_applications (user_id, status);
CREATE INDEX IF NOT EXISTS idx_job_applications_created_at ON job_applications (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_job_applications_company ON job_applications (company_name);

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
);

CREATE INDEX IF NOT EXISTS idx_status_history_app_id ON application_status_history (application_id);
CREATE INDEX IF NOT EXISTS idx_status_history_app_changed ON application_status_history (application_id, changed_at ASC);
CREATE INDEX IF NOT EXISTS idx_status_history_changed_at ON application_status_history (changed_at DESC);

-- 4. INTERVIEWS TABLE
CREATE TABLE IF NOT EXISTS interviews (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    round VARCHAR(30) NOT NULL,
    interview_type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED',
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    duration_minutes INTEGER NOT NULL,
    location VARCHAR(500),
    meeting_link VARCHAR(1000),
    interviewer_name VARCHAR(150),
    interviewer_email VARCHAR(150),
    notes VARCHAR(2000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_interviews_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT chk_interviews_duration CHECK (duration_minutes >= 15 AND duration_minutes <= 480)
);

CREATE INDEX IF NOT EXISTS idx_interviews_application_id ON interviews (application_id);
CREATE INDEX IF NOT EXISTS idx_interviews_scheduled_at ON interviews (scheduled_at ASC);
CREATE INDEX IF NOT EXISTS idx_interviews_status ON interviews (status);
CREATE INDEX IF NOT EXISTS idx_interviews_app_scheduled ON interviews (application_id, scheduled_at ASC);
CREATE INDEX IF NOT EXISTS idx_interviews_status_scheduled ON interviews (status, scheduled_at ASC);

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
);

CREATE INDEX IF NOT EXISTS idx_interview_status_hist_interview_id ON interview_status_history (interview_id);
CREATE INDEX IF NOT EXISTS idx_interview_status_hist_int_changed ON interview_status_history (interview_id, changed_at ASC);
CREATE INDEX IF NOT EXISTS idx_interview_status_hist_changed_at ON interview_status_history (changed_at DESC);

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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    read_at TIMESTAMP WITHOUT TIME ZONE,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_notifications_user_id ON notifications (user_id);
CREATE INDEX IF NOT EXISTS idx_notifications_user_created ON notifications (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_notifications_user_status_created ON notifications (user_id, status, created_at DESC);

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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_notification_pref_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_notification_pref_user UNIQUE (user_id)
);

CREATE INDEX IF NOT EXISTS idx_notification_pref_user_id ON notification_preferences (user_id);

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
    sent_at TIMESTAMP WITHOUT TIME ZONE,
    failed_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    related_resource_type VARCHAR(50),
    related_resource_id BIGINT,
    idempotency_key VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_email_messages_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

ALTER TABLE email_messages DROP CONSTRAINT IF EXISTS email_messages_email_type_check;

CREATE INDEX IF NOT EXISTS idx_email_messages_user_created ON email_messages (user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_email_messages_user_status_created ON email_messages (user_id, status, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_email_messages_user_type_created ON email_messages (user_id, email_type, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_email_messages_status_created ON email_messages (status, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_email_messages_idempotency ON email_messages (idempotency_key);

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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_cal_conn_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_cal_conn_user_id ON calendar_connections (user_id);
CREATE INDEX IF NOT EXISTS idx_cal_conn_user_provider ON calendar_connections (user_id, provider);
CREATE INDEX IF NOT EXISTS idx_cal_conn_user_status ON calendar_connections (user_id, status);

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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_ext_cal_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_ext_cal_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_ext_cal_conn FOREIGN KEY (calendar_connection_id) REFERENCES calendar_connections(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_ext_cal_events_user_interview ON external_calendar_events (user_id, interview_id);
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_conn_event ON external_calendar_events (calendar_connection_id, external_event_id);
CREATE INDEX IF NOT EXISTS idx_ext_cal_events_interview_id ON external_calendar_events (interview_id);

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
);

CREATE INDEX IF NOT EXISTS idx_oauth_states_state ON oauth_states (state);
CREATE INDEX IF NOT EXISTS idx_oauth_states_expires_at ON oauth_states (expires_at);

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
);

CREATE INDEX IF NOT EXISTS idx_outbox_events_status_avail ON outbox_events (status, available_at);
CREATE INDEX IF NOT EXISTS idx_outbox_events_type_created ON outbox_events (event_type, created_at);
CREATE INDEX IF NOT EXISTS idx_outbox_events_event_id ON outbox_events (event_id);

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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_auto_rules_event_enabled ON automation_rules (event_type, enabled);

-- 14. AUTOMATION EXECUTIONS TABLE
CREATE TABLE IF NOT EXISTS automation_executions (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    rule_id BIGINT NOT NULL,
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
);

CREATE INDEX IF NOT EXISTS idx_auto_exec_status_next_attempt ON automation_executions (status, next_attempt_at);
CREATE INDEX IF NOT EXISTS idx_auto_exec_event_id ON automation_executions (event_id);
CREATE INDEX IF NOT EXISTS idx_auto_exec_user_created ON automation_executions (user_id, created_at);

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
    description VARCHAR(2000),
    contact_person_name VARCHAR(255),
    contact_job_title VARCHAR(255),
    contact_email VARCHAR(255),
    contact_phone VARCHAR(255),
    send_direct_message BOOLEAN DEFAULT TRUE,
    status VARCHAR(255) DEFAULT 'ACTIVE',
    verification VARCHAR(255) DEFAULT 'VERIFIED',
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
    risk_score INTEGER DEFAULT 0,
    risk_level VARCHAR(20) DEFAULT 'LOW',
    verification_status VARCHAR(50) DEFAULT 'DRAFT',
    annual_hiring_volume VARCHAR(100),
    primary_hiring_regions VARCHAR(255),
    expected_recruiters INTEGER DEFAULT 1,
    expected_interviewers INTEGER DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 16. COMPANY MEMBERS TABLE
CREATE TABLE IF NOT EXISTS company_members (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    role VARCHAR(30) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    invited_by_user_id BIGINT,
    joined_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_members_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_members_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_members_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT uk_company_members_user_company UNIQUE (user_id, company_id)
);

CREATE INDEX IF NOT EXISTS idx_company_members_company_id ON company_members (company_id);
CREATE INDEX IF NOT EXISTS idx_company_members_user_id ON company_members (user_id);
CREATE INDEX IF NOT EXISTS idx_company_members_role ON company_members (role);

-- 17. INTERVIEW EVALUATIONS TABLE
CREATE TABLE IF NOT EXISTS interview_evaluations (
    id BIGSERIAL PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    interviewer_id BIGINT NOT NULL,
    technical_score INTEGER NOT NULL CHECK (technical_score >= 1 AND technical_score <= 5),
    communication_score INTEGER NOT NULL CHECK (communication_score >= 1 AND communication_score <= 5),
    problem_solving_score INTEGER NOT NULL CHECK (problem_solving_score >= 1 AND problem_solving_score <= 5),
    overall_score NUMERIC(3, 1) NOT NULL CHECK (overall_score >= 1.0 AND overall_score <= 5.0),
    recommendation VARCHAR(30) NOT NULL,
    feedback VARCHAR(2000),
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_interview_eval_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_interview_eval_interviewer FOREIGN KEY (interviewer_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_interview_eval_interview_interviewer UNIQUE (interview_id, interviewer_id)
);

CREATE INDEX IF NOT EXISTS idx_interview_eval_interview_id ON interview_evaluations (interview_id);
CREATE INDEX IF NOT EXISTS idx_interview_eval_interviewer_id ON interview_evaluations (interviewer_id);

-- ADD INTERVIEWER_ID TO INTERVIEWS TABLE
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS interviewer_id BIGINT;
ALTER TABLE interviews ADD CONSTRAINT IF NOT EXISTS fk_interviews_interviewer FOREIGN KEY (interviewer_id) REFERENCES users(id) ON DELETE SET NULL;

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
);

CREATE INDEX IF NOT EXISTS idx_company_verifications_status ON company_verifications (status);
CREATE INDEX IF NOT EXISTS idx_company_verifications_risk ON company_verifications (risk_level);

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
);

CREATE INDEX IF NOT EXISTS idx_verification_events_company ON verification_events (company_id, created_at DESC);

-- 20. COMPANY INVITATIONS TABLE
CREATE TABLE IF NOT EXISTS company_invitations (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    email VARCHAR(100) NOT NULL,
    role VARCHAR(30) NOT NULL,
    token VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    invited_by_user_id BIGINT NOT NULL,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_invitations_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_invitations_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_company_invitations_token ON company_invitations (token);
CREATE INDEX IF NOT EXISTS idx_company_invitations_company ON company_invitations (company_id);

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
);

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
);

-- 23. SUPER ADMIN AUDIT LOGS TABLE
CREATE TABLE IF NOT EXISTS super_admin_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    actor_id BIGINT,
    actor_email VARCHAR(100) NOT NULL,
    target_id BIGINT,
    target_email VARCHAR(100),
    action VARCHAR(50) NOT NULL,
    details VARCHAR(500),
    ip_address VARCHAR(45),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_timestamp ON super_admin_audit_logs (timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_audit_action ON super_admin_audit_logs (action);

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
);

CREATE INDEX IF NOT EXISTS idx_user_profiles_user_id ON user_profiles (user_id);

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
);

CREATE INDEX IF NOT EXISTS idx_user_exp_profiles_user_id ON user_experience_profiles (user_id);

-- 26. SKILLS CATALOGUE TABLE
CREATE TABLE IF NOT EXISTS skills (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(100) NOT NULL,
    category VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_skills_name UNIQUE (name)
);

CREATE INDEX IF NOT EXISTS idx_skills_name ON skills (name);

-- 27. USER SKILLS TABLE
CREATE TABLE IF NOT EXISTS user_skills (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    skill_id BIGINT NOT NULL,
    is_primary BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_skills_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_skills_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_skills_user_skill UNIQUE (user_id, skill_id)
);

CREATE INDEX IF NOT EXISTS idx_user_skills_user_id ON user_skills (user_id);
CREATE INDEX IF NOT EXISTS idx_user_skills_skill_id ON user_skills (skill_id);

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
);

CREATE INDEX IF NOT EXISTS idx_user_job_pref_user_id ON user_job_preferences (user_id);

-- 29. USER PREFERRED JOB TITLES
CREATE TABLE IF NOT EXISTS user_preferred_job_titles (
    job_preference_id BIGINT NOT NULL,
    job_title VARCHAR(100) NOT NULL,
    CONSTRAINT fk_user_pref_titles_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_pref_titles_pref_id ON user_preferred_job_titles (job_preference_id);

-- 30. USER PREFERRED WORK MODES
CREATE TABLE IF NOT EXISTS user_preferred_work_modes (
    job_preference_id BIGINT NOT NULL,
    work_mode VARCHAR(50) NOT NULL,
    CONSTRAINT fk_user_pref_modes_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_pref_modes_pref_id ON user_preferred_work_modes (job_preference_id);

-- 31. USER PREFERRED LOCATIONS
CREATE TABLE IF NOT EXISTS user_preferred_locations (
    job_preference_id BIGINT NOT NULL,
    location VARCHAR(100) NOT NULL,
    CONSTRAINT fk_user_pref_locs_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_pref_locs_pref_id ON user_preferred_locations (job_preference_id);

-- 32. USER PREFERRED EMPLOYMENT TYPES
CREATE TABLE IF NOT EXISTS user_preferred_employment_types (
    job_preference_id BIGINT NOT NULL,
    employment_type VARCHAR(50) NOT NULL,
    CONSTRAINT fk_user_pref_types_pref FOREIGN KEY (job_preference_id) REFERENCES user_job_preferences(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_pref_types_pref_id ON user_preferred_employment_types (job_preference_id);

-- 33. USER CAREER GOALS TABLE
CREATE TABLE IF NOT EXISTS user_career_goals (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    goal VARCHAR(150) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_career_goals_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_career_goals_user_goal UNIQUE (user_id, goal)
);

CREATE INDEX IF NOT EXISTS idx_user_career_goals_user_id ON user_career_goals (user_id);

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
);

CREATE INDEX IF NOT EXISTS idx_user_onboarding_user_id ON user_onboarding_progress (user_id);
CREATE INDEX IF NOT EXISTS idx_user_onboarding_status ON user_onboarding_progress (status);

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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_role_activation_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_activation_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_activation_invitation FOREIGN KEY (invitation_id) REFERENCES company_invitations(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_role_activation_user_company ON role_activation_profiles (user_id, company_id);
CREATE INDEX IF NOT EXISTS idx_role_activation_invitation ON role_activation_profiles (invitation_id);
CREATE INDEX IF NOT EXISTS idx_role_activation_status ON role_activation_profiles (status);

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
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_verif_cases_case_number ON company_verification_cases (case_number);
CREATE INDEX IF NOT EXISTS idx_verif_cases_company_id ON company_verification_cases (company_id);
CREATE INDEX IF NOT EXISTS idx_verif_cases_owner_id ON company_verification_cases (owner_user_id);
CREATE INDEX IF NOT EXISTS idx_verif_cases_status ON company_verification_cases (status);
CREATE INDEX IF NOT EXISTS idx_verif_cases_current_stage ON company_verification_cases (current_stage);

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
);

CREATE INDEX IF NOT EXISTS idx_verif_stages_case_id ON verification_stages (verification_case_id);
CREATE INDEX IF NOT EXISTS idx_verif_stages_status ON verification_stages (status);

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
END $$;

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
);

CREATE INDEX IF NOT EXISTS idx_verif_docs_case_id ON verification_documents (verification_case_id);
CREATE INDEX IF NOT EXISTS idx_verif_docs_status ON verification_documents (status);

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
);

CREATE INDEX IF NOT EXISTS idx_verif_reviews_case_id ON verification_reviews (verification_case_id);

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
);

CREATE INDEX IF NOT EXISTS idx_verif_audit_case_id ON verification_audit_events (verification_case_id);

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
);

CREATE INDEX IF NOT EXISTS idx_verif_signals_case_id ON verification_signals (verification_case_id);

-- 42. COMPANY REGISTRATION DRAFTS TABLE
CREATE TABLE IF NOT EXISTS company_registration_drafts (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL UNIQUE,
    current_step INTEGER NOT NULL DEFAULT 1,
    draft_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_reg_drafts_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_reg_drafts_user_id ON company_registration_drafts (user_id);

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
);

CREATE INDEX IF NOT EXISTS idx_verif_change_req_case_id ON verification_change_requests (verification_case_id);
CREATE INDEX IF NOT EXISTS idx_verif_change_req_status ON verification_change_requests (status);

ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS assigned_reviewer_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS version_number INTEGER NOT NULL DEFAULT 1;
ALTER TABLE verification_documents ADD COLUMN IF NOT EXISTS parent_document_id BIGINT;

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
);

CREATE INDEX IF NOT EXISTS idx_reg_email_verif_hash ON company_registration_email_verifications (email_hash);
CREATE INDEX IF NOT EXISTS idx_reg_email_verif_token ON company_registration_email_verifications (verification_session_token);
CREATE INDEX IF NOT EXISTS idx_reg_email_verif_status ON company_registration_email_verifications (status);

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
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_plan_code ON billing_subscription_plans (code);
CREATE INDEX IF NOT EXISTS idx_plan_audience_status ON billing_subscription_plans (audience, status);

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
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_addon_code ON billing_addon_products (code);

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
    canceled_at TIMESTAMP WITHOUT TIME ZONE,
    cancellation_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sub_company ON billing_subscriptions (company_id);
CREATE INDEX IF NOT EXISTS idx_sub_user ON billing_subscriptions (user_id);
CREATE INDEX IF NOT EXISTS idx_sub_status ON billing_subscriptions (status);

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
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_tx_no ON billing_payment_transactions (transaction_no);
CREATE INDEX IF NOT EXISTS idx_tx_provider_order ON billing_payment_transactions (provider_order_id);
CREATE INDEX IF NOT EXISTS idx_tx_provider_payment ON billing_payment_transactions (provider_payment_id);
CREATE INDEX IF NOT EXISTS idx_tx_status ON billing_payment_transactions (status);

-- ============================================================
-- 49. BILLING INVOICES TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_invoices (
    id BIGSERIAL PRIMARY KEY,
    invoice_number VARCHAR(100) NOT NULL UNIQUE,
    subscription_id BIGINT,
    transaction_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    customer_name VARCHAR(150) NOT NULL,
    customer_email VARCHAR(150) NOT NULL,
    billing_address VARCHAR(500),
    invoice_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    due_date TIMESTAMP WITHOUT TIME ZONE,
    subtotal NUMERIC(12, 2) NOT NULL,
    tax_amount NUMERIC(12, 2) NOT NULL DEFAULT 0.00,
    total_amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    tax_rate NUMERIC(5, 2) DEFAULT 0.00,
    tax_label VARCHAR(50) DEFAULT 'GST',
    payment_status VARCHAR(30) NOT NULL DEFAULT 'PAID',
    status VARCHAR(30) NOT NULL DEFAULT 'ISSUED',
    line_items_json TEXT,
    pdf_url VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_invoice_no ON billing_invoices (invoice_number);
CREATE INDEX IF NOT EXISTS idx_invoice_status ON billing_invoices (status);

-- ============================================================
-- 50. BILLING REFUNDS TABLE
-- ============================================================
CREATE TABLE IF NOT EXISTS billing_refunds (
    id BIGSERIAL PRIMARY KEY,
    refund_no VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    transaction_no VARCHAR(100),
    customer_id BIGINT NOT NULL,
    customer_type VARCHAR(30) NOT NULL,
    customer_name VARCHAR(150),
    customer_email VARCHAR(150),
    amount NUMERIC(12, 2) NOT NULL,
    requested_amount NUMERIC(12, 2),
    refunded_amount NUMERIC(12, 2),
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    provider_refund_id VARCHAR(100),
    reason VARCHAR(500) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSING',
    cancellation_policy VARCHAR(50) DEFAULT 'CANCEL_IMMEDIATELY',
    admin_notes VARCHAR(1000),
    failure_reason VARCHAR(500),
    requested_by_user_id BIGINT,
    initiated_by VARCHAR(100),
    processed_by VARCHAR(100),
    requested_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_refund_no ON billing_refunds (refund_no);
CREATE INDEX IF NOT EXISTS idx_refund_tx_id ON billing_refunds (transaction_id);
CREATE INDEX IF NOT EXISTS idx_refund_status ON billing_refunds (status);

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
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_billing_setting_key ON billing_settings (setting_key);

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
);

CREATE INDEX IF NOT EXISTS idx_billing_audit_created ON billing_audit_logs (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_billing_audit_action ON billing_audit_logs (action);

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
);

CREATE INDEX IF NOT EXISTS idx_addon_purch_account ON billing_addon_purchases (account_id, audience);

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
);

CREATE INDEX IF NOT EXISTS idx_credit_ledger_account ON billing_credit_ledger (account_id, audience);









