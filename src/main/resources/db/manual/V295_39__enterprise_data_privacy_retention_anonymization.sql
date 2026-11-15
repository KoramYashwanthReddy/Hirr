-- =============================================================================
-- HIRRAPP MODULE 125: ENTERPRISE DATA PRIVACY, RETENTION, DELETION & ANONYMIZATION
-- Flyway Migration V295_39
-- =============================================================================

-- 1. app_privacy_data_categories: Registry of personal data categories and sensitivity tiers
CREATE TABLE IF NOT EXISTS app_privacy_data_categories (
    id BIGSERIAL PRIMARY KEY,
    category_code VARCHAR(60) NOT NULL UNIQUE,
    category_name VARCHAR(120) NOT NULL,
    sensitivity_tier VARCHAR(40) NOT NULL,
    retention_duration_days INTEGER NOT NULL DEFAULT 365,
    is_anonymizable BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(500),
    storage_location VARCHAR(150) DEFAULT 'PostgreSQL / Main DB',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_prv_cat_code ON app_privacy_data_categories(category_code);
CREATE INDEX IF NOT EXISTS idx_prv_cat_tier ON app_privacy_data_categories(sensitivity_tier);

-- 2. app_data_retention_policies: Configurable lifecycle and retention policies
CREATE TABLE IF NOT EXISTS app_data_retention_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(60) NOT NULL UNIQUE,
    policy_name VARCHAR(150) NOT NULL,
    category_code VARCHAR(60) NOT NULL,
    company_scope VARCHAR(100) NOT NULL DEFAULT 'GLOBAL',
    retention_duration_days INTEGER NOT NULL,
    triggering_event VARCHAR(60) NOT NULL,
    post_retention_action VARCHAR(60) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_prv_pol_cat ON app_data_retention_policies(category_code);
CREATE INDEX IF NOT EXISTS idx_prv_pol_company ON app_data_retention_policies(company_scope);
CREATE INDEX IF NOT EXISTS idx_prv_pol_active ON app_data_retention_policies(is_active);

-- 3. app_privacy_requests: Data Subject Requests (DSR)
CREATE TABLE IF NOT EXISTS app_privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    request_id VARCHAR(60) NOT NULL UNIQUE,
    request_type VARCHAR(40) NOT NULL,
    subject_identifier VARCHAR(150) NOT NULL,
    requester_email VARCHAR(150) NOT NULL,
    company_scope VARCHAR(100) NOT NULL DEFAULT 'GLOBAL',
    category_code VARCHAR(60),
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING',
    is_verified BOOLEAN NOT NULL DEFAULT TRUE,
    reason VARCHAR(500),
    rejection_reason VARCHAR(500),
    processed_by VARCHAR(100),
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_prv_req_type ON app_privacy_requests(request_type);
CREATE INDEX IF NOT EXISTS idx_prv_req_subject ON app_privacy_requests(subject_identifier);
CREATE INDEX IF NOT EXISTS idx_prv_req_status ON app_privacy_requests(status);
CREATE INDEX IF NOT EXISTS idx_prv_req_company ON app_privacy_requests(company_scope);

-- 4. app_privacy_deletion_plans: Dependency-aware deletion previews & execution tracking
CREATE TABLE IF NOT EXISTS app_privacy_deletion_plans (
    id BIGSERIAL PRIMARY KEY,
    plan_id VARCHAR(60) NOT NULL UNIQUE,
    request_id VARCHAR(60),
    target_subject_identifier VARCHAR(150) NOT NULL,
    company_scope VARCHAR(100) NOT NULL DEFAULT 'GLOBAL',
    action_type VARCHAR(40) NOT NULL DEFAULT 'HARD_DELETE',
    affected_tables_count INTEGER NOT NULL DEFAULT 0,
    affected_records_count INTEGER NOT NULL DEFAULT 0,
    impact_summary_json TEXT,
    has_active_hold BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(40) NOT NULL DEFAULT 'PREVIEW_GENERATED',
    executed_by VARCHAR(100),
    execution_summary TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    executed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_prv_plan_target ON app_privacy_deletion_plans(target_subject_identifier);
CREATE INDEX IF NOT EXISTS idx_prv_plan_status ON app_privacy_deletion_plans(status);

-- 5. app_privacy_retention_holds: Legal, regulatory & operational holds overriding deletions
CREATE TABLE IF NOT EXISTS app_privacy_retention_holds (
    id BIGSERIAL PRIMARY KEY,
    hold_id VARCHAR(60) NOT NULL UNIQUE,
    hold_name VARCHAR(150) NOT NULL,
    hold_type VARCHAR(60) NOT NULL,
    target_subject_identifier VARCHAR(150) NOT NULL,
    company_scope VARCHAR(100) NOT NULL DEFAULT 'GLOBAL',
    reason TEXT NOT NULL,
    initiator_email VARCHAR(150) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    released_at TIMESTAMP WITH TIME ZONE,
    released_by VARCHAR(100),
    release_notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_prv_hold_target ON app_privacy_retention_holds(target_subject_identifier);
CREATE INDEX IF NOT EXISTS idx_prv_hold_status ON app_privacy_retention_holds(status);
CREATE INDEX IF NOT EXISTS idx_prv_hold_company ON app_privacy_retention_holds(company_scope);

-- 6. app_privacy_audit_ledger: Cryptographic append-only ledger for privacy operations
CREATE TABLE IF NOT EXISTS app_privacy_audit_ledger (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(60) NOT NULL UNIQUE,
    event_type VARCHAR(60) NOT NULL,
    entity_type VARCHAR(60) NOT NULL,
    entity_identifier VARCHAR(150) NOT NULL,
    actor_email VARCHAR(150) NOT NULL,
    actor_role VARCHAR(60) NOT NULL,
    company_scope VARCHAR(100) NOT NULL DEFAULT 'GLOBAL',
    action VARCHAR(60) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'SUCCESS',
    details_json TEXT,
    sha256_hash VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_prv_audit_event ON app_privacy_audit_ledger(event_type);
CREATE INDEX IF NOT EXISTS idx_prv_audit_entity ON app_privacy_audit_ledger(entity_type, entity_identifier);
CREATE INDEX IF NOT EXISTS idx_prv_audit_actor ON app_privacy_audit_ledger(actor_email);

-- =============================================================================
-- SEED BASELINE DATA
-- =============================================================================

INSERT INTO app_privacy_data_categories (category_code, category_name, sensitivity_tier, retention_duration_days, is_anonymizable, description, storage_location)
VALUES
('USER_PROFILE', 'User Account & Profile PII', 'RESTRICTED_PII', 730, TRUE, 'Full name, email address, phone numbers, bio, contact preferences, login credentials, and profile attributes.', 'PostgreSQL / users, user_profiles'),
('JOB_APPLICATION', 'Job Applications & Submissions', 'CONFIDENTIAL', 365, TRUE, 'Candidate job applications, stage history, candidate answers, recruiter notes, and hiring team feedback.', 'PostgreSQL / job_applications, candidate_stages'),
('RESUME_DOCUMENT', 'Resumes, CVs & Portfolios', 'RESTRICTED_PII', 365, FALSE, 'Uploaded resume PDF/DOC files, portfolio attachments, certifications, and work samples.', 'Object Storage / resume_buckets'),
('INTERVIEW_EVALUATION', 'Interview Evaluations & Scorecards', 'CONFIDENTIAL', 730, TRUE, 'Interviewer ratings, rubric scorecards, debrief comments, and recommendation logs.', 'PostgreSQL / interview_feedbacks, scorecards'),
('SUPPORT_TICKET', 'Support Tickets & Service Inquiries', 'CONFIDENTIAL', 1095, TRUE, 'Support tickets, customer messages, internal agent notes, and support attachments.', 'PostgreSQL / support_tickets, ticket_messages'),
('COMMUNICATION_MESSAGE', 'Communication & Notification Logs', 'CONFIDENTIAL', 180, TRUE, 'Transactional emails, SMS logs, interview invite notifications, and delivery logs.', 'PostgreSQL / email_logs, notification_dispatches'),
('AUDIT_SECURITY_LOG', 'Audit & Security Access Logs', 'RESTRICTED_PII', 2555, FALSE, 'Privileged access logs, authentication attempts, security audit trails, and privacy request ledgers.', 'PostgreSQL / audit_events, security_logs')
ON CONFLICT (category_code) DO NOTHING;

INSERT INTO app_data_retention_policies (policy_id, policy_name, category_code, company_scope, retention_duration_days, triggering_event, post_retention_action, is_active, version)
VALUES
('POL-RET-001', 'Candidate Application 1-Year Retention', 'JOB_APPLICATION', 'GLOBAL', 365, 'APPLICATION_CLOSED', 'ANONYMIZE', TRUE, 1),
('POL-RET-002', 'Inactive User Profile 2-Year Retention', 'USER_PROFILE', 'GLOBAL', 730, 'USER_INACTIVE', 'HARD_DELETE', TRUE, 1),
('POL-RET-003', 'Resume Document Purge Policy', 'RESUME_DOCUMENT', 'GLOBAL', 365, 'APPLICATION_CLOSED', 'HARD_DELETE', TRUE, 1),
('POL-RET-004', 'Resolved Support Ticket 3-Year Retention', 'SUPPORT_TICKET', 'GLOBAL', 1095, 'TICKET_RESOLVED', 'ANONYMIZE', TRUE, 1),
('POL-RET-005', 'Communication Log 180-Day Purge', 'COMMUNICATION_MESSAGE', 'GLOBAL', 180, 'CREATION_DATE', 'HARD_DELETE', TRUE, 1)
ON CONFLICT (policy_id) DO NOTHING;

INSERT INTO app_privacy_requests (request_id, request_type, subject_identifier, requester_email, company_scope, category_code, status, is_verified, reason, processed_by)
VALUES
('DSR-REQ-001', 'DELETION', 'candidate.smith@example.com', 'candidate.smith@example.com', 'GLOBAL', 'JOB_APPLICATION', 'COMPLETED', TRUE, 'Exercising GDPR Right to Erasure after withdrawn application.', 'support-admin@hyrrapp.com'),
('DSR-REQ-002', 'ACCESS', 'recruiter.jane@acme.org', 'recruiter.jane@acme.org', 'COMP-ACME', 'USER_PROFILE', 'PENDING', TRUE, 'Requesting machine-readable extract of account and profile data.', NULL),
('DSR-REQ-003', 'ANONYMIZATION', 'old.employee@globex.corp', 'old.employee@globex.corp', 'COMP-GLOBEX', 'USER_PROFILE', 'IN_PROGRESS', TRUE, 'Pseudonymize all historical comments while preserving audit trail.', 'support-admin@hyrrapp.com')
ON CONFLICT (request_id) DO NOTHING;

INSERT INTO app_privacy_retention_holds (hold_id, hold_name, hold_type, target_subject_identifier, company_scope, reason, initiator_email, status)
VALUES
('HOLD-LEG-001', 'Litigation Hold - Initech Dispute Case #849', 'LEGAL_HOLD', 'disputed.user@initech.com', 'COMP-INITECH', 'Federal court discovery hold regarding pending intellectual property dispute. All deletion blocked.', 'legal-counsel@initech.com', 'ACTIVE'),
('HOLD-SEC-002', 'Security Incident Forensics - Breach Investigation', 'SECURITY_INVESTIGATION', 'compromised.account@umbrella.org', 'COMP-UMBRELLA', 'Mandatory preservation of system logs and applicant interactions during active forensic analysis.', 'secops-lead@hyrrapp.com', 'ACTIVE')
ON CONFLICT (hold_id) DO NOTHING;

INSERT INTO app_privacy_audit_ledger (event_id, event_type, entity_type, entity_identifier, actor_email, actor_role, company_scope, action, status, details_json, sha256_hash)
VALUES
('PRV-AUD-001', 'RETENTION_POLICY_INITIALIZED', 'POLICY', 'POL-RET-001', 'system@hyrrapp.internal', 'SYSTEM', 'GLOBAL', 'CREATE', 'SUCCESS', '{"version": 1, "action": "ANONYMIZE", "days": 365}', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'),
('PRV-AUD-002', 'LEGAL_HOLD_ESTABLISHED', 'RETENTION_HOLD', 'HOLD-LEG-001', 'legal-counsel@initech.com', 'ROLE_LEGAL_COUNSEL', 'COMP-INITECH', 'CREATE', 'SUCCESS', '{"case": "849", "target": "disputed.user@initech.com"}', 'fa5e46820ff569cb2934ff2ff95f2d1e2e9262cf582cb626eb34fcf3ef8f0b74')
ON CONFLICT (event_id) DO NOTHING;

