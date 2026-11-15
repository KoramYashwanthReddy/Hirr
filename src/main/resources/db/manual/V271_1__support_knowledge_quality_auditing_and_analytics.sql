-- ============================================================================
-- V271_1__support_knowledge_quality_auditing_and_analytics.sql
-- Module 60: Knowledge Quality Auditing, Feedback & Content Effectiveness Analytics
-- Phase 12: Knowledge Base & Self-Service Services
-- ============================================================================

-- 1. Table: support_knowledge_article_feedback
CREATE TABLE IF NOT EXISTS support_knowledge_article_feedback (
    id BIGSERIAL PRIMARY KEY,
    feedback_id VARCHAR(64) NOT NULL UNIQUE,
    article_id VARCHAR(64) NOT NULL,
    revision_number INT NOT NULL DEFAULT 1,
    user_id BIGINT,
    user_email VARCHAR(128),
    user_role VARCHAR(64),
    company_id VARCHAR(64),
    is_helpful BOOLEAN NOT NULL,
    feedback_category VARCHAR(64) NOT NULL,
    comment_text TEXT,
    review_status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP,
    moderation_notes TEXT,
    client_ip VARCHAR(64),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_skaf_article_id ON support_knowledge_article_feedback(article_id);
CREATE INDEX IF NOT EXISTS idx_skaf_review_status ON support_knowledge_article_feedback(review_status);
CREATE INDEX IF NOT EXISTS idx_skaf_category ON support_knowledge_article_feedback(feedback_category);
CREATE INDEX IF NOT EXISTS idx_skaf_created_at ON support_knowledge_article_feedback(created_at DESC);
CREATE INDEX IF NOT EXISTS idx_skaf_user_article ON support_knowledge_article_feedback(user_id, article_id);

-- 2. Table: support_knowledge_quality_audits
CREATE TABLE IF NOT EXISTS support_knowledge_quality_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    article_id VARCHAR(64) NOT NULL,
    revision_number INT NOT NULL DEFAULT 1,
    audit_type VARCHAR(64) NOT NULL DEFAULT 'PERIODIC_REVIEW',
    auditor_id VARCHAR(128) NOT NULL,
    auditor_name VARCHAR(128) NOT NULL,
    audit_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    checklist_json TEXT NOT NULL DEFAULT '[]',
    total_score INT NOT NULL DEFAULT 0,
    conclusion_notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_skqa_article_id ON support_knowledge_quality_audits(article_id);
CREATE INDEX IF NOT EXISTS idx_skqa_audit_status ON support_knowledge_quality_audits(audit_status);
CREATE INDEX IF NOT EXISTS idx_skqa_auditor ON support_knowledge_quality_audits(auditor_id);
CREATE INDEX IF NOT EXISTS idx_skqa_completed_at ON support_knowledge_quality_audits(completed_at DESC);

-- 3. Table: support_knowledge_quality_findings
CREATE TABLE IF NOT EXISTS support_knowledge_quality_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_id VARCHAR(64) NOT NULL UNIQUE,
    audit_id VARCHAR(64) NOT NULL,
    article_id VARCHAR(64) NOT NULL,
    revision_number INT NOT NULL DEFAULT 1,
    finding_category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    description TEXT NOT NULL,
    evidence_reference TEXT,
    recommended_action TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_skqf_audit_id ON support_knowledge_quality_findings(audit_id);
CREATE INDEX IF NOT EXISTS idx_skqf_article_id ON support_knowledge_quality_findings(article_id);
CREATE INDEX IF NOT EXISTS idx_skqf_severity ON support_knowledge_quality_findings(severity);
CREATE INDEX IF NOT EXISTS idx_skqf_status ON support_knowledge_quality_findings(status);

-- 4. Table: support_knowledge_review_schedules
CREATE TABLE IF NOT EXISTS support_knowledge_review_schedules (
    id BIGSERIAL PRIMARY KEY,
    schedule_id VARCHAR(64) NOT NULL UNIQUE,
    article_id VARCHAR(64) NOT NULL UNIQUE,
    review_interval_days INT NOT NULL DEFAULT 90,
    last_reviewed_at TIMESTAMP,
    last_audit_id VARCHAR(64),
    next_review_due_at TIMESTAMP NOT NULL,
    responsible_team VARCHAR(64) DEFAULT 'KNOWLEDGE_MANAGEMENT',
    review_status VARCHAR(32) NOT NULL DEFAULT 'CURRENT',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_skrs_article_id ON support_knowledge_review_schedules(article_id);
CREATE INDEX IF NOT EXISTS idx_skrs_due_at ON support_knowledge_review_schedules(next_review_due_at);
CREATE INDEX IF NOT EXISTS idx_skrs_status ON support_knowledge_review_schedules(review_status);

-- 5. Table: support_knowledge_content_gaps
CREATE TABLE IF NOT EXISTS support_knowledge_content_gaps (
    id BIGSERIAL PRIMARY KEY,
    gap_id VARCHAR(64) NOT NULL UNIQUE,
    grouping_key VARCHAR(128) NOT NULL UNIQUE,
    gap_category VARCHAR(64) NOT NULL,
    topic_title VARCHAR(256) NOT NULL,
    context_id VARCHAR(64),
    issue_type VARCHAR(64),
    related_article_id VARCHAR(64),
    related_flow_id VARCHAR(64),
    evidence_summary TEXT NOT NULL,
    occurrence_count INT NOT NULL DEFAULT 1,
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    assigned_owner VARCHAR(128),
    first_observed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_observed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    resolved_at TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_skcg_grouping_key ON support_knowledge_content_gaps(grouping_key);
CREATE INDEX IF NOT EXISTS idx_skcg_gap_category ON support_knowledge_content_gaps(gap_category);
CREATE INDEX IF NOT EXISTS idx_skcg_priority ON support_knowledge_content_gaps(priority);
CREATE INDEX IF NOT EXISTS idx_skcg_status ON support_knowledge_content_gaps(status);

-- 6. Table: support_knowledge_corrective_actions
CREATE TABLE IF NOT EXISTS support_knowledge_corrective_actions (
    id BIGSERIAL PRIMARY KEY,
    action_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(256) NOT NULL,
    description TEXT NOT NULL,
    source_type VARCHAR(64) NOT NULL,
    source_id VARCHAR(64),
    article_id VARCHAR(64),
    assigned_owner VARCHAR(128),
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    due_date TIMESTAMP,
    status VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    resolution_notes TEXT,
    verified_by VARCHAR(128),
    verified_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_skca_article_id ON support_knowledge_corrective_actions(article_id);
CREATE INDEX IF NOT EXISTS idx_skca_source ON support_knowledge_corrective_actions(source_type, source_id);
CREATE INDEX IF NOT EXISTS idx_skca_status ON support_knowledge_corrective_actions(status);
CREATE INDEX IF NOT EXISTS idx_skca_owner ON support_knowledge_corrective_actions(assigned_owner);

-- ============================================================================
-- Seed Initial Canonical Data
-- ============================================================================

-- Seed review schedules for existing canonical articles
INSERT INTO support_knowledge_review_schedules (
    schedule_id, article_id, review_interval_days, last_reviewed_at, next_review_due_at, responsible_team, review_status
) VALUES
(
    'SCH-ART-AUTH-01',
    'ART-AUTH-RESET-01',
    90,
    CURRENT_TIMESTAMP - INTERVAL '30 days',
    CURRENT_TIMESTAMP + INTERVAL '60 days',
    'SECURITY_TEAM',
    'CURRENT'
),
(
    'SCH-ART-BILL-01',
    'ART-BILL-INVOICE-01',
    60,
    CURRENT_TIMESTAMP - INTERVAL '80 days',
    CURRENT_TIMESTAMP - INTERVAL '20 days',
    'BILLING_TEAM',
    'OVERDUE'
),
(
    'SCH-ART-SOP-01',
    'ART-SOP-ESCALATE-01',
    90,
    CURRENT_TIMESTAMP - INTERVAL '15 days',
    CURRENT_TIMESTAMP + INTERVAL '75 days',
    'SUPPORT_OPS',
    'CURRENT'
)
ON CONFLICT (article_id) DO NOTHING;

-- Seed canonical completed audit and finding
INSERT INTO support_knowledge_quality_audits (
    audit_id, article_id, revision_number, audit_type, auditor_id, auditor_name,
    audit_status, checklist_json, total_score, conclusion_notes, started_at, completed_at
) VALUES (
    'AUD-INIT-AUTH-01',
    'ART-AUTH-RESET-01',
    1,
    'PERIODIC_REVIEW',
    'lead-auditor-01',
    'Lead Quality Auditor',
    'COMPLETED',
    '[{"checkId":"CHK-ACCURACY","itemText":"Instructions accurately describe password reset behavior","passed":true,"notes":"Verified in production staging"},{"checkId":"CHK-LINKS","itemText":"Links work and point to correct destinations","passed":true,"notes":"All anchors verified"},{"checkId":"CHK-SECURITY","itemText":"Security requirements stated clearly","passed":true,"notes":"Password complexity rules documented"}]',
    95,
    'High quality article meeting all enterprise security and clarity guidelines.',
    CURRENT_TIMESTAMP - INTERVAL '30 days',
    CURRENT_TIMESTAMP - INTERVAL '30 days'
)
ON CONFLICT (audit_id) DO NOTHING;

-- Seed canonical feedback
INSERT INTO support_knowledge_article_feedback (
    feedback_id, article_id, revision_number, user_id, user_email, user_role,
    is_helpful, feedback_category, comment_text, review_status, client_ip
) VALUES
(
    'FB-INIT-001',
    'ART-AUTH-RESET-01',
    1,
    101,
    'candidate@hirrapp.com',
    'ROLE_USER',
    TRUE,
    'HELPFUL',
    'Reset instructions worked on my first attempt.',
    'RESOLVED',
    '127.0.0.1'
),
(
    'FB-INIT-002',
    'ART-BILL-INVOICE-01',
    1,
    102,
    'recruiter@acme.com',
    'ROLE_COMPANY_ADMIN',
    FALSE,
    'OUTDATED_INFORMATION',
    'Invoice dispute email address mentions legacy support portal address.',
    'NEW',
    '127.0.0.1'
)
ON CONFLICT (feedback_id) DO NOTHING;

-- Seed canonical content gap
INSERT INTO support_knowledge_content_gaps (
    gap_id, grouping_key, gap_category, topic_title, context_id, issue_type,
    evidence_summary, occurrence_count, priority, status, assigned_owner
) VALUES (
    'GAP-INIT-MFA-01',
    'AUTH:MFA_KEY_LOSS',
    'MISSING_TOPIC',
    'Hardware Security Key Backup Registration',
    'USER_PROFILE',
    'AUTHENTICATION',
    'Repeated user feedback and escalation from login flow regarding secondary FIDO2 key pairing.',
    4,
    'HIGH',
    'OPEN',
    'kb-editor-01'
)
ON CONFLICT (grouping_key) DO NOTHING;

