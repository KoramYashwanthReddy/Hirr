-- =========================================================================
-- HIRRAPP MODULE 88 — SUPPORT QUALITY SERVICE, AGENT SCORECARDS & RESOLUTION ACCURACY REVIEWS
-- Migration V295_2: Quality Forms, Criteria, Reviews, Responses, Accuracy, Disputes, Calibration & Audit
-- =========================================================================

-- 1. Quality Evaluation Forms Table
CREATE TABLE IF NOT EXISTS sq_forms (
    id BIGSERIAL PRIMARY KEY,
    form_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    description TEXT,
    applicable_category VARCHAR(64) NOT NULL DEFAULT 'ALL',
    review_type VARCHAR(64) NOT NULL DEFAULT 'POST_RESOLUTION', -- POST_RESOLUTION, IN_FLIGHT, ESCALATION, ACCURACY_AUDIT
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', -- DRAFT, PUBLISHED, RETIRED
    current_version INTEGER NOT NULL DEFAULT 1,
    scoring_model VARCHAR(32) NOT NULL DEFAULT 'WEIGHTED_PERCENTAGE',
    pass_threshold DOUBLE PRECISION NOT NULL DEFAULT 85.0,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sqf_form_id ON sq_forms (form_id);
CREATE INDEX IF NOT EXISTS idx_sqf_status ON sq_forms (status);
CREATE INDEX IF NOT EXISTS idx_sqf_cat ON sq_forms (applicable_category);

-- 2. Quality Form Published Versions Table (Immutable Snapshots)
CREATE TABLE IF NOT EXISTS sq_form_versions (
    id BIGSERIAL PRIMARY KEY,
    version_id VARCHAR(64) NOT NULL UNIQUE,
    form_id VARCHAR(64) NOT NULL REFERENCES sq_forms(form_id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED', -- PUBLISHED, RETIRED
    form_snapshot_json TEXT NOT NULL,
    published_by_id BIGINT NOT NULL,
    published_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    retired_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uq_sq_form_version UNIQUE(form_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_sqfv_form_id ON sq_form_versions (form_id);
CREATE INDEX IF NOT EXISTS idx_sqfv_num ON sq_form_versions (form_id, version_number);

-- 3. Evaluation Criteria Table
CREATE TABLE IF NOT EXISTS sq_criteria (
    id BIGSERIAL PRIMARY KEY,
    criterion_id VARCHAR(64) NOT NULL UNIQUE,
    form_id VARCHAR(64) NOT NULL REFERENCES sq_forms(form_id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL, -- COMMUNICATION_QUALITY, ACCURACY_OF_INFORMATION, TROUBLESHOOTING_QUALITY, POLICY_COMPLIANCE, SECURITY_PRIVACY, RESOLUTION_COMPLETENESS, DOCUMENTATION_QUALITY, PROFESSIONAL_CONDUCT
    required_flag BOOLEAN NOT NULL DEFAULT TRUE,
    max_points DOUBLE PRECISION NOT NULL DEFAULT 10.0,
    response_type VARCHAR(32) NOT NULL DEFAULT 'RATING', -- PASS_FAIL, RATING, YES_NO_NA, POINTS, TEXT_FEEDBACK
    critical_failure BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INTEGER NOT NULL DEFAULT 0,
    options_json TEXT, -- Available options e.g. ["1","2","3","4","5"]
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sqc_form_id ON sq_criteria (form_id);
CREATE INDEX IF NOT EXISTS idx_sqc_order ON sq_criteria (display_order);
CREATE INDEX IF NOT EXISTS idx_sqc_cat ON sq_criteria (category);

-- 4. Quality Reviews Table
CREATE TABLE IF NOT EXISTS sq_reviews (
    id BIGSERIAL PRIMARY KEY,
    review_id VARCHAR(64) NOT NULL UNIQUE,
    ticket_reference VARCHAR(32) NOT NULL,
    ticket_id BIGINT,
    company_id BIGINT,
    company_name VARCHAR(255),
    agent_id BIGINT NOT NULL,
    agent_name VARCHAR(128),
    reviewer_id BIGINT NOT NULL,
    reviewer_name VARCHAR(128),
    form_id VARCHAR(64) NOT NULL REFERENCES sq_forms(form_id),
    form_version INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'ASSIGNED', -- DRAFT, ASSIGNED, IN_PROGRESS, SUBMITTED, UNDER_CALIBRATION, DISPUTED, APPROVED, REJECTED, CANCELLED
    final_score DOUBLE PRECISION,
    passed BOOLEAN,
    critical_failure BOOLEAN NOT NULL DEFAULT FALSE,
    critical_failure_reason TEXT,
    resolution_accuracy VARCHAR(32) NOT NULL DEFAULT 'ACCURATE', -- ACCURATE, PARTIALLY_ACCURATE, INACCURATE, INCONCLUSIVE, NOT_APPLICABLE
    accuracy_notes TEXT,
    review_summary TEXT,
    reviewer_notes TEXT,
    approver_id BIGINT,
    approver_name VARCHAR(128),
    assigned_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    started_at TIMESTAMP WITHOUT TIME ZONE,
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sqr_review_id ON sq_reviews (review_id);
CREATE INDEX IF NOT EXISTS idx_sqr_ticket_ref ON sq_reviews (ticket_reference);
CREATE INDEX IF NOT EXISTS idx_sqr_agent_id ON sq_reviews (agent_id);
CREATE INDEX IF NOT EXISTS idx_sqr_reviewer_id ON sq_reviews (reviewer_id);
CREATE INDEX IF NOT EXISTS idx_sqr_status ON sq_reviews (status);
CREATE INDEX IF NOT EXISTS idx_sqr_form_id ON sq_reviews (form_id);
CREATE INDEX IF NOT EXISTS idx_sqr_accuracy ON sq_reviews (resolution_accuracy);
CREATE INDEX IF NOT EXISTS idx_sqr_assigned_at ON sq_reviews (assigned_at);
CREATE INDEX IF NOT EXISTS idx_sqr_submitted_at ON sq_reviews (submitted_at);

-- 5. Criterion Responses Table
CREATE TABLE IF NOT EXISTS sq_criterion_responses (
    id BIGSERIAL PRIMARY KEY,
    response_id VARCHAR(64) NOT NULL UNIQUE,
    review_id VARCHAR(64) NOT NULL REFERENCES sq_reviews(review_id) ON DELETE CASCADE,
    criterion_id VARCHAR(64) NOT NULL,
    criterion_title VARCHAR(255) NOT NULL,
    criterion_category VARCHAR(64) NOT NULL,
    response_value VARCHAR(128),
    awarded_points DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    max_points DOUBLE PRECISION NOT NULL DEFAULT 10.0,
    is_not_applicable BOOLEAN NOT NULL DEFAULT FALSE,
    critical_failure_flag BOOLEAN NOT NULL DEFAULT FALSE,
    evidence_reference VARCHAR(128),
    evidence_summary TEXT,
    reviewer_comment TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sqcr_review_id ON sq_criterion_responses (review_id);
CREATE INDEX IF NOT EXISTS idx_sqcr_crit_id ON sq_criterion_responses (criterion_id);

-- 6. Review Disputes Table
CREATE TABLE IF NOT EXISTS sq_review_disputes (
    id BIGSERIAL PRIMARY KEY,
    dispute_id VARCHAR(64) NOT NULL UNIQUE,
    review_id VARCHAR(64) NOT NULL REFERENCES sq_reviews(review_id) ON DELETE CASCADE,
    disputing_agent_id BIGINT NOT NULL,
    disputing_agent_name VARCHAR(128),
    dispute_reason TEXT NOT NULL,
    supporting_evidence TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'SUBMITTED', -- SUBMITTED, UNDER_ADJUDICATION, UPHELD, OVERTURNED, REVISED, CANCELLED
    adjudicator_id BIGINT,
    adjudicator_name VARCHAR(128),
    adjudication_outcome VARCHAR(64),
    adjudication_notes TEXT,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    adjudicated_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sqrd_dispute_id ON sq_review_disputes (dispute_id);
CREATE INDEX IF NOT EXISTS idx_sqrd_review_id ON sq_review_disputes (review_id);
CREATE INDEX IF NOT EXISTS idx_sqrd_agent_id ON sq_review_disputes (disputing_agent_id);
CREATE INDEX IF NOT EXISTS idx_sqrd_status ON sq_review_disputes (status);

-- 7. Calibration Sessions Table
CREATE TABLE IF NOT EXISTS sq_calibration_sessions (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    scheduled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', -- DRAFT, IN_PROGRESS, COMPLETED, CANCELLED
    form_id VARCHAR(64) NOT NULL REFERENCES sq_forms(form_id),
    form_version INTEGER NOT NULL DEFAULT 1,
    sample_ticket_reference VARCHAR(32) NOT NULL,
    agreement_percentage DOUBLE PRECISION,
    discrepancy_summary TEXT,
    outcome_notes TEXT,
    created_by_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sqcs_session_id ON sq_calibration_sessions (session_id);
CREATE INDEX IF NOT EXISTS idx_sqcs_status ON sq_calibration_sessions (status);

-- 8. Calibration Participants Table
CREATE TABLE IF NOT EXISTS sq_calibration_participants (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL REFERENCES sq_calibration_sessions(session_id) ON DELETE CASCADE,
    reviewer_id BIGINT NOT NULL,
    reviewer_name VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'INVITED', -- INVITED, SUBMITTED, REVIEWED
    score_awarded DOUBLE PRECISION,
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uq_sq_cal_part UNIQUE(session_id, reviewer_id)
);

CREATE INDEX IF NOT EXISTS idx_sqcp_session ON sq_calibration_participants (session_id);

-- 9. Calibration Comparisons Table
CREATE TABLE IF NOT EXISTS sq_calibration_comparisons (
    id BIGSERIAL PRIMARY KEY,
    session_id VARCHAR(64) NOT NULL REFERENCES sq_calibration_sessions(session_id) ON DELETE CASCADE,
    criterion_id VARCHAR(64) NOT NULL,
    criterion_title VARCHAR(255) NOT NULL,
    reviewer_id BIGINT NOT NULL,
    response_value VARCHAR(128),
    awarded_points DOUBLE PRECISION,
    discrepancy_flag BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE INDEX IF NOT EXISTS idx_sqcc_session ON sq_calibration_comparisons (session_id);

-- 10. Quality Audit Events Ledger Table
CREATE TABLE IF NOT EXISTS sq_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    entity_type VARCHAR(64) NOT NULL, -- FORM, REVIEW, DISPUTE, CALIBRATION
    entity_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    actor_id BIGINT NOT NULL,
    actor_name VARCHAR(128),
    actor_role VARCHAR(64),
    details_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_sqae_event_id ON sq_audit_events (event_id);
CREATE INDEX IF NOT EXISTS idx_sqae_entity ON sq_audit_events (entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_sqae_actor ON sq_audit_events (actor_id);
CREATE INDEX IF NOT EXISTS idx_sqae_created_at ON sq_audit_events (created_at);

-- =========================================================================
-- BASELINE SEED DATA
-- =========================================================================

-- Seed 1: General Support Resolution Quality Form
INSERT INTO sq_forms (form_id, name, description, applicable_category, review_type, status, current_version, scoring_model, pass_threshold, created_by_id)
VALUES (
    'SQF-GENERAL-SUPPORT',
    'Customer Support Resolution Quality Form',
    'Standard quality assessment rubric evaluating communication, technical correctness, and customer satisfaction.',
    'ALL',
    'POST_RESOLUTION',
    'PUBLISHED',
    1,
    'WEIGHTED_PERCENTAGE',
    85.0,
    1
) ON CONFLICT (form_id) DO NOTHING;

-- Criteria for SQF-GENERAL-SUPPORT
INSERT INTO sq_criteria (criterion_id, form_id, title, description, category, required_flag, max_points, response_type, critical_failure, display_order, options_json)
VALUES
('CRIT-GEN-01', 'SQF-GENERAL-SUPPORT', 'Empathy & Professional Tone', 'Agent demonstrated polite, supportive, and brand-aligned communication.', 'COMMUNICATION_QUALITY', TRUE, 15.0, 'RATING', FALSE, 1, '["1","2","3","4","5"]'),
('CRIT-GEN-02', 'SQF-GENERAL-SUPPORT', 'Technical Solution Correctness', 'Provided solution accurately resolves the core customer issue.', 'ACCURACY_OF_INFORMATION', TRUE, 25.0, 'RATING', FALSE, 2, '["1","2","3","4","5"]'),
('CRIT-GEN-03', 'SQF-GENERAL-SUPPORT', 'Troubleshooting Depth & Efficiency', 'Logical diagnostics followed without unnecessary customer effort.', 'TROUBLESHOOTING_QUALITY', TRUE, 15.0, 'RATING', FALSE, 3, '["1","2","3","4","5"]'),
('CRIT-GEN-04', 'SQF-GENERAL-SUPPORT', 'HirrApp Policy Compliance', 'Refund, security, and verification policies strictly observed.', 'POLICY_COMPLIANCE', TRUE, 15.0, 'PASS_FAIL', TRUE, 4, '["PASS","FAIL"]'),
('CRIT-GEN-05', 'SQF-GENERAL-SUPPORT', 'Security & Privacy Safeguards', 'No unauthorized disclosure of candidate, corporate, or financial data.', 'SECURITY_PRIVACY', TRUE, 10.0, 'PASS_FAIL', TRUE, 5, '["PASS","FAIL"]'),
('CRIT-GEN-06', 'SQF-GENERAL-SUPPORT', 'Resolution Completeness & Next Steps', 'All user questions answered and clear proactive guidance given.', 'RESOLUTION_COMPLETENESS', TRUE, 10.0, 'RATING', FALSE, 6, '["1","2","3","4","5"]'),
('CRIT-GEN-07', 'SQF-GENERAL-SUPPORT', 'Internal Documentation & Notes', 'Ticket resolution summary and case tags accurately recorded.', 'DOCUMENTATION_QUALITY', TRUE, 10.0, 'YES_NO_NA', FALSE, 7, '["YES","NO","NA"]')
ON CONFLICT (criterion_id) DO NOTHING;

-- Version snapshot for SQF-GENERAL-SUPPORT V1
INSERT INTO sq_form_versions (version_id, form_id, version_number, status, form_snapshot_json, published_by_id)
VALUES (
    'SQV-GENERAL-SUPPORT-V1',
    'SQF-GENERAL-SUPPORT',
    1,
    'PUBLISHED',
    '{"formId":"SQF-GENERAL-SUPPORT","name":"Customer Support Resolution Quality Form","version":1,"criteriaCount":7,"passThreshold":85.0}',
    1
) ON CONFLICT (version_id) DO NOTHING;

-- Seed 2: Enterprise Technical Incident Review Form
INSERT INTO sq_forms (form_id, name, description, applicable_category, review_type, status, current_version, scoring_model, pass_threshold, created_by_id)
VALUES (
    'SQF-ENTERPRISE-TECHNICAL',
    'Enterprise Incident & Technical Escalation Quality Review',
    'Specialized technical quality review for enterprise tier tickets, major incidents, and cross-functional escalations.',
    'TECHNICAL',
    'ESCALATION',
    'PUBLISHED',
    1,
    'WEIGHTED_PERCENTAGE',
    90.0,
    1
) ON CONFLICT (form_id) DO NOTHING;

-- Criteria for SQF-ENTERPRISE-TECHNICAL
INSERT INTO sq_criteria (criterion_id, form_id, title, description, category, required_flag, max_points, response_type, critical_failure, display_order, options_json)
VALUES
('CRIT-ENT-01', 'SQF-ENTERPRISE-TECHNICAL', 'Incident Root Cause Identification', 'Agent/Specialist accurately analyzed underlying system logs and error payloads.', 'TROUBLESHOOTING_QUALITY', TRUE, 30.0, 'RATING', FALSE, 1, '["1","2","3","4","5"]'),
('CRIT-ENT-02', 'SQF-ENTERPRISE-TECHNICAL', 'Executive SLA Communication', 'Timely status updates and accurate recovery estimates provided.', 'COMMUNICATION_QUALITY', TRUE, 20.0, 'RATING', FALSE, 2, '["1","2","3","4","5"]'),
('CRIT-ENT-03', 'SQF-ENTERPRISE-TECHNICAL', 'Data Integrity & Safe Escalation', 'Escalated safely without risk of data loss or service disruption.', 'SECURITY_PRIVACY', TRUE, 30.0, 'PASS_FAIL', TRUE, 3, '["PASS","FAIL"]'),
('CRIT-ENT-04', 'SQF-ENTERPRISE-TECHNICAL', 'Preventive Action Recommendation', 'Identified post-resolution preventive steps or knowledge updates.', 'RESOLUTION_COMPLETENESS', TRUE, 20.0, 'YES_NO_NA', FALSE, 4, '["YES","NO","NA"]')
ON CONFLICT (criterion_id) DO NOTHING;

-- Version snapshot for SQF-ENTERPRISE-TECHNICAL V1
INSERT INTO sq_form_versions (version_id, form_id, version_number, status, form_snapshot_json, published_by_id)
VALUES (
    'SQV-ENTERPRISE-TECHNICAL-V1',
    'SQF-ENTERPRISE-TECHNICAL',
    1,
    'PUBLISHED',
    '{"formId":"SQF-ENTERPRISE-TECHNICAL","name":"Enterprise Incident & Technical Escalation Quality Review","version":1,"criteriaCount":4,"passThreshold":90.0}',
    1
) ON CONFLICT (version_id) DO NOTHING;

