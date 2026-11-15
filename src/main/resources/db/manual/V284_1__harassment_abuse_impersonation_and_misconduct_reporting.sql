-- ====================================================================================
-- HirrApp Module 73: Harassment, Abuse, Impersonation & Misconduct Reporting
-- Phase 15 — Trust, Safety & Confidential Investigations (Module 73 of 120)
-- Migration: V284_1
-- ====================================================================================

-- 1. Trust & Safety Misconduct Reports
CREATE TABLE IF NOT EXISTS trust_safety_misconduct_reports (
    id BIGSERIAL PRIMARY KEY,
    report_reference VARCHAR(64) NOT NULL UNIQUE,
    reporter_user_id BIGINT NOT NULL,
    reporter_email VARCHAR(255),
    reporter_role VARCHAR(64) NOT NULL DEFAULT 'USER',
    report_type VARCHAR(64) NOT NULL, -- HARASSMENT, ABUSE, IMPERSONATION, MISCONDUCT, OTHER_POLICY_CONCERN
    report_category VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL, -- USER, RECRUITER, COMPANY, JOB_POSTING, COMMUNICATION_MESSAGE, OTHER
    target_id BIGINT NOT NULL,
    target_name VARCHAR(255),
    description TEXT NOT NULL,
    incident_date TIMESTAMP WITH TIME ZONE,
    incident_context TEXT,
    status VARCHAR(64) NOT NULL DEFAULT 'SUBMITTED', -- SUBMITTED, AWAITING_TRIAGE, UNDER_REVIEW, ADDITIONAL_INFO_REQUESTED, LINKED_TO_INVESTIGATION, RESOLVED, CLOSED
    user_visible_status VARCHAR(64) NOT NULL DEFAULT 'RECEIVED', -- RECEIVED, UNDER_REVIEW, INFORMATION_REQUESTED, RESOLVED, CLOSED
    priority VARCHAR(64) NOT NULL DEFAULT 'STANDARD', -- STANDARD, ELEVATED, HIGH, URGENT
    urgency_indicator VARCHAR(64) NOT NULL DEFAULT 'NONE', -- CREDIBLE_THREAT_ALLEGED, INTIMIDATION_OR_RETALIATION, REPEATED_UNWANTED_CONTACT, SENSITIVE_INFO_HARVESTING, ONGOING_IMMINENT_HARM, NONE
    urgency_rationale TEXT,
    requires_confidentiality_handling BOOLEAN NOT NULL DEFAULT FALSE,
    good_faith_confirmed BOOLEAN NOT NULL DEFAULT TRUE,
    evidence_reference_url VARCHAR(512),
    evidence_notes TEXT,
    assigned_investigator_id VARCHAR(64),
    assigned_investigator_name VARCHAR(255),
    investigation_id BIGINT REFERENCES trust_safety_investigations(id) ON DELETE SET NULL,
    investigation_reference VARCHAR(64),
    module72_investigation_id BIGINT REFERENCES trust_safety_recruitment_investigations(id) ON DELETE SET NULL,
    is_duplicate BOOLEAN NOT NULL DEFAULT FALSE,
    duplicate_of_report_id BIGINT REFERENCES trust_safety_misconduct_reports(id) ON DELETE SET NULL,
    safe_closure_summary TEXT,
    closed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsmr_reference ON trust_safety_misconduct_reports(report_reference);
CREATE INDEX IF NOT EXISTS idx_tsmr_reporter_id ON trust_safety_misconduct_reports(reporter_user_id);
CREATE INDEX IF NOT EXISTS idx_tsmr_type_category ON trust_safety_misconduct_reports(report_type, report_category);
CREATE INDEX IF NOT EXISTS idx_tsmr_target ON trust_safety_misconduct_reports(target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_tsmr_status ON trust_safety_misconduct_reports(status);
CREATE INDEX IF NOT EXISTS idx_tsmr_priority ON trust_safety_misconduct_reports(priority);
CREATE INDEX IF NOT EXISTS idx_tsmr_urgency ON trust_safety_misconduct_reports(urgency_indicator);
CREATE INDEX IF NOT EXISTS idx_tsmr_investigation_id ON trust_safety_misconduct_reports(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsmr_created_at ON trust_safety_misconduct_reports(created_at);

-- 2. Additional Information Requests & Responses
CREATE TABLE IF NOT EXISTS trust_safety_report_info_requests (
    id BIGSERIAL PRIMARY KEY,
    report_id BIGINT NOT NULL REFERENCES trust_safety_misconduct_reports(id) ON DELETE CASCADE,
    report_reference VARCHAR(64) NOT NULL,
    requested_by_id VARCHAR(64) NOT NULL,
    requested_by_name VARCHAR(255) NOT NULL,
    question_text TEXT NOT NULL,
    is_responded BOOLEAN NOT NULL DEFAULT FALSE,
    response_text TEXT,
    responded_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsrir_report_id ON trust_safety_report_info_requests(report_id);
CREATE INDEX IF NOT EXISTS idx_tsrir_responded ON trust_safety_report_info_requests(is_responded);

-- 3. Report Triage Decisions
CREATE TABLE IF NOT EXISTS trust_safety_report_triage_decisions (
    id BIGSERIAL PRIMARY KEY,
    report_id BIGINT NOT NULL REFERENCES trust_safety_misconduct_reports(id) ON DELETE CASCADE,
    report_reference VARCHAR(64) NOT NULL,
    decision VARCHAR(64) NOT NULL, -- ACCEPT_FOR_REVIEW, REQUEST_ADDITIONAL_INFO, LINK_TO_INVESTIGATION, REFER_TO_MODULE_72, ESCALATE_TO_SENIOR, CLOSE_OUT_OF_SCOPE, CLOSE_DUPLICATE, CLOSE_AFTER_REVIEW
    decision_reason TEXT NOT NULL,
    decided_by_id VARCHAR(64) NOT NULL,
    decided_by_name VARCHAR(255) NOT NULL,
    previous_status VARCHAR(64),
    new_status VARCHAR(64) NOT NULL,
    previous_priority VARCHAR(64),
    new_priority VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsrtd_report_id ON trust_safety_report_triage_decisions(report_id);
CREATE INDEX IF NOT EXISTS idx_tsrtd_decision ON trust_safety_report_triage_decisions(decision);

-- 4. Misconduct Protective Action Recommendations
CREATE TABLE IF NOT EXISTS trust_safety_misconduct_recommendations (
    id BIGSERIAL PRIMARY KEY,
    report_id BIGINT NOT NULL REFERENCES trust_safety_misconduct_reports(id) ON DELETE CASCADE,
    report_reference VARCHAR(64) NOT NULL,
    investigation_id BIGINT REFERENCES trust_safety_investigations(id) ON DELETE SET NULL,
    recommendation_type VARCHAR(64) NOT NULL, -- REQUEST_ADDITIONAL_VERIFICATION, REFER_PROFILE_FOR_REVIEW, REFER_COMPANY_FOR_VERIFICATION, REFER_JOB_FOR_MODERATION, RECOMMEND_CONTACT_RESTRICTION, RECOMMEND_ACCOUNT_RESTRICTION, REFER_TO_TRUST_SAFETY_WORKFLOW, CLOSE_WITHOUT_ENFORCEMENT
    justification TEXT NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_id BIGINT NOT NULL,
    status VARCHAR(64) NOT NULL DEFAULT 'DRAFT', -- DRAFT, SUBMITTED, APPROVED, REJECTED, WITHDRAWN, EXECUTED
    requested_by_id VARCHAR(64) NOT NULL,
    requested_by_name VARCHAR(255) NOT NULL,
    reviewed_by_id VARCHAR(64),
    reviewed_by_name VARCHAR(255),
    review_notes TEXT,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    executed_by_id VARCHAR(64),
    executed_by_name VARCHAR(255),
    execution_notes TEXT,
    executed_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsmr_rec_report_id ON trust_safety_misconduct_recommendations(report_id);
CREATE INDEX IF NOT EXISTS idx_tsmr_rec_status ON trust_safety_misconduct_recommendations(status);

-- 5. Confidential Report Notes (Staff & Investigators only)
CREATE TABLE IF NOT EXISTS trust_safety_report_notes (
    id BIGSERIAL PRIMARY KEY,
    report_id BIGINT NOT NULL REFERENCES trust_safety_misconduct_reports(id) ON DELETE CASCADE,
    report_reference VARCHAR(64) NOT NULL,
    author_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    author_role VARCHAR(64) NOT NULL,
    note_text TEXT NOT NULL,
    is_confidential BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsrn_report_id ON trust_safety_report_notes(report_id);

-- 6. Baseline Seed Data
INSERT INTO trust_safety_misconduct_reports (
    id, report_reference, reporter_user_id, reporter_email, reporter_role,
    report_type, report_category, target_type, target_id, target_name,
    description, incident_date, incident_context, status, user_visible_status,
    priority, urgency_indicator, urgency_rationale, requires_confidentiality_handling,
    good_faith_confirmed, evidence_reference_url, evidence_notes,
    assigned_investigator_id, assigned_investigator_name,
    investigation_id, investigation_reference,
    created_at, updated_at
) VALUES (
    1,
    'MCR-2026-0001',
    105,
    'candidate.marcus@example.com',
    'CANDIDATE',
    'IMPERSONATION',
    'FAKE_RECRUITER_IDENTITY',
    'USER',
    205,
    'David Miller (Alleged Recruiter)',
    'Individual claimed to represent Acme Cloud Services and conducted an unsolicited interview over encrypted messaging, soliciting passport details and registration fee.',
    CURRENT_TIMESTAMP - INTERVAL '2 days',
    'Recruiter contacted candidate via direct message citing job application CT-8842.',
    'LINKED_TO_INVESTIGATION',
    'UNDER_REVIEW',
    'HIGH',
    'SENSITIVE_INFO_HARVESTING',
    'Applicant reported immediate request for personal government identification and passport copies.',
    TRUE,
    TRUE,
    'https://evidence.careertrack.internal/ts/ref-8842-dm.png',
    'Screenshots of messaging conversation showing payment and passport request.',
    'ts-specialist-01',
    'Alex Vance (Trust & Safety Lead)',
    1,
    'TSI-2026-0001',
    CURRENT_TIMESTAMP - INTERVAL '2 days',
    CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (report_reference) DO NOTHING;

INSERT INTO trust_safety_report_triage_decisions (
    id, report_id, report_reference, decision, decision_reason,
    decided_by_id, decided_by_name, previous_status, new_status,
    previous_priority, new_priority, created_at
) VALUES (
    1,
    1,
    'MCR-2026-0001',
    'LINK_TO_INVESTIGATION',
    'Correlated with existing credential stuffing and recruiter impersonation case TSI-2026-0001.',
    'ts-specialist-01',
    'Alex Vance (Trust & Safety Lead)',
    'AWAITING_TRIAGE',
    'LINKED_TO_INVESTIGATION',
    'STANDARD',
    'HIGH',
    CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_report_info_requests (
    id, report_id, report_reference, requested_by_id, requested_by_name,
    question_text, is_responded, response_text, responded_at,
    created_at, updated_at
) VALUES (
    1,
    1,
    'MCR-2026-0001',
    'ts-specialist-01',
    'Alex Vance (Trust & Safety Lead)',
    'Could you provide the email address from which the interview invitation originated?',
    TRUE,
    'The invitation came from david.miller@acme-cloud-careers.net, not the official acme.com domain.',
    CURRENT_TIMESTAMP - INTERVAL '18 hours',
    CURRENT_TIMESTAMP - INTERVAL '20 hours',
    CURRENT_TIMESTAMP - INTERVAL '18 hours'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_report_notes (
    id, report_id, report_reference, author_id, author_name, author_role,
    note_text, is_confidential, created_at
) VALUES (
    1,
    1,
    'MCR-2026-0001',
    'ts-specialist-01',
    'Alex Vance (Trust & Safety Lead)',
    'ROLE_TRUST_SAFETY_SPECIALIST',
    'Domain acme-cloud-careers.net registered 4 days ago via privacy proxy. Clear phishing infrastructure targeting job seekers.',
    TRUE,
    CURRENT_TIMESTAMP - INTERVAL '18 hours'
) ON CONFLICT (id) DO NOTHING;

-- Reset sequence values
SELECT setval(pg_get_serial_sequence('trust_safety_misconduct_reports', 'id'), COALESCE(MAX(id), 1), true) FROM trust_safety_misconduct_reports;
SELECT setval(pg_get_serial_sequence('trust_safety_report_info_requests', 'id'), COALESCE(MAX(id), 1), true) FROM trust_safety_report_info_requests;
SELECT setval(pg_get_serial_sequence('trust_safety_report_triage_decisions', 'id'), COALESCE(MAX(id), 1), true) FROM trust_safety_report_triage_decisions;
SELECT setval(pg_get_serial_sequence('trust_safety_misconduct_recommendations', 'id'), COALESCE(MAX(id), 1), true) FROM trust_safety_misconduct_recommendations;
SELECT setval(pg_get_serial_sequence('trust_safety_report_notes', 'id'), COALESCE(MAX(id), 1), true) FROM trust_safety_report_notes;

