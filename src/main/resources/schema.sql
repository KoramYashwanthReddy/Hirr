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
)^^^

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
)^^^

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
)^^^

CREATE INDEX IF NOT EXISTS idx_company_members_company_id ON company_members (company_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_user_id ON company_members (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_company_members_role ON company_members (role)^^^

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
    overall_score NUMERIC(3, 1) NOT NULL CHECK (overall_score >= 1.0 AND overall_score <= 5.0),
    recommendation VARCHAR(30) NOT NULL,
    feedback VARCHAR(2000),
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_interview_eval_interview FOREIGN KEY (interview_id) REFERENCES interviews(id) ON DELETE CASCADE,
    CONSTRAINT fk_interview_eval_interviewer FOREIGN KEY (interviewer_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_interview_eval_interview_interviewer UNIQUE (interview_id, interviewer_id)
)^^^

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
    role VARCHAR(30) NOT NULL,
    token VARCHAR(255) NOT NULL UNIQUE,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    invited_by_user_id BIGINT NOT NULL,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_company_invitations_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_company_invitations_invited_by FOREIGN KEY (invited_by_user_id) REFERENCES users(id) ON DELETE CASCADE
)^^^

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
    actor_id BIGINT,
    actor_email VARCHAR(100) NOT NULL,
    target_id BIGINT,
    target_email VARCHAR(100),
    action VARCHAR(50) NOT NULL,
    details VARCHAR(500),
    ip_address VARCHAR(45),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_audit_timestamp ON super_admin_audit_logs (timestamp DESC)^^^
CREATE INDEX IF NOT EXISTS idx_audit_action ON super_admin_audit_logs (action)^^^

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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_user_skills_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_user_skills_skill FOREIGN KEY (skill_id) REFERENCES skills(id) ON DELETE CASCADE,
    CONSTRAINT uk_user_skills_user_skill UNIQUE (user_id, skill_id)
)^^^

CREATE INDEX IF NOT EXISTS idx_user_skills_user_id ON user_skills (user_id)^^^
CREATE INDEX IF NOT EXISTS idx_user_skills_skill_id ON user_skills (skill_id)^^^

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
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_role_activation_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_activation_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_role_activation_invitation FOREIGN KEY (invitation_id) REFERENCES company_invitations(id) ON DELETE CASCADE
)^^^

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
    canceled_at TIMESTAMP WITHOUT TIME ZONE,
    cancellation_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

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
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_invoice_no ON billing_invoices (invoice_number)^^^
CREATE INDEX IF NOT EXISTS idx_invoice_status ON billing_invoices (status)^^^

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
)^^^

CREATE UNIQUE INDEX IF NOT EXISTS idx_refund_no ON billing_refunds (refund_no)^^^
CREATE INDEX IF NOT EXISTS idx_refund_tx_id ON billing_refunds (transaction_id)^^^
CREATE INDEX IF NOT EXISTS idx_refund_status ON billing_refunds (status)^^^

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
    credential_type VARCHAR(50) NOT NULL,
    encrypted_payload TEXT NOT NULL,
    nonce VARCHAR(64) NOT NULL,
    key_version VARCHAR(20) NOT NULL,
    algorithm VARCHAR(50) NOT NULL,
    status VARCHAR(50) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_rotated_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT DEFAULT 0,
    CONSTRAINT fk_integration_credential_instance FOREIGN KEY (instance_id) REFERENCES integration_instances(id) ON DELETE CASCADE
)^^^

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
    match_score NUMERIC(5, 2) NOT NULL DEFAULT 0.0,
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
