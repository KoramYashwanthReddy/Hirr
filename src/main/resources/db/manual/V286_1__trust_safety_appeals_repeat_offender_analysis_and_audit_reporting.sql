-- =====================================================================================
-- HIRRAPP DATABASE MIGRATION V286_1
-- Phase 15: Trust, Safety & Confidential Investigations
-- Module 75: Appeals, Repeat-Offender Analysis & Trust and Safety Audit Reporting
-- =====================================================================================

-- Table 1: trust_safety_appeals
CREATE TABLE IF NOT EXISTS trust_safety_appeals (
    id BIGSERIAL PRIMARY KEY,
    appeal_reference VARCHAR(64) NOT NULL UNIQUE,
    enforcement_action_id BIGINT NOT NULL,
    enforcement_reference VARCHAR(64) NOT NULL,
    investigation_id BIGINT NOT NULL,
    investigation_reference VARCHAR(64) NOT NULL,
    appellant_user_id BIGINT NOT NULL,
    appellant_email VARCHAR(255) NOT NULL,
    appellant_role VARCHAR(64) NOT NULL,
    appeal_category VARCHAR(64) NOT NULL,
    appeal_reason TEXT NOT NULL,
    supporting_context TEXT,
    supporting_evidence_references VARCHAR(1024),
    status VARCHAR(64) NOT NULL DEFAULT 'SUBMITTED',
    assigned_reviewer_id VARCHAR(64),
    assigned_reviewer_name VARCHAR(255),
    assigned_at TIMESTAMP,
    review_started_at TIMESTAMP,
    final_outcome VARCHAR(64),
    outcome_rationale TEXT,
    decided_by_id VARCHAR(64),
    decided_by_name VARCHAR(255),
    decided_at TIMESTAMP,
    follow_up_action_type VARCHAR(64) DEFAULT 'NONE',
    follow_up_status VARCHAR(64) DEFAULT 'NONE',
    follow_up_details TEXT,
    follow_up_executed_at TIMESTAMP,
    idempotency_key VARCHAR(128),
    withdrawal_reason TEXT,
    withdrawn_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsa_appeal_reference ON trust_safety_appeals(appeal_reference);
CREATE INDEX IF NOT EXISTS idx_tsa_enforcement_id ON trust_safety_appeals(enforcement_action_id);
CREATE INDEX IF NOT EXISTS idx_tsa_investigation_id ON trust_safety_appeals(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsa_appellant_user_id ON trust_safety_appeals(appellant_user_id);
CREATE INDEX IF NOT EXISTS idx_tsa_status ON trust_safety_appeals(status);
CREATE INDEX IF NOT EXISTS idx_tsa_assigned_reviewer ON trust_safety_appeals(assigned_reviewer_id);
CREATE INDEX IF NOT EXISTS idx_tsa_created_at ON trust_safety_appeals(created_at);

-- Table 2: trust_safety_appeal_status_history
CREATE TABLE IF NOT EXISTS trust_safety_appeal_status_history (
    id BIGSERIAL PRIMARY KEY,
    appeal_id BIGINT NOT NULL,
    appeal_reference VARCHAR(64) NOT NULL,
    from_status VARCHAR(64),
    to_status VARCHAR(64) NOT NULL,
    transition_reason TEXT NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64) NOT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsash_appeal_id ON trust_safety_appeal_status_history(appeal_id);
CREATE INDEX IF NOT EXISTS idx_tsash_appeal_ref ON trust_safety_appeal_status_history(appeal_reference);
CREATE INDEX IF NOT EXISTS idx_tsash_recorded_at ON trust_safety_appeal_status_history(recorded_at);

-- Table 3: trust_safety_reviewer_conflict_declarations
CREATE TABLE IF NOT EXISTS trust_safety_reviewer_conflict_declarations (
    id BIGSERIAL PRIMARY KEY,
    appeal_id BIGINT NOT NULL,
    appeal_reference VARCHAR(64) NOT NULL,
    reviewer_id VARCHAR(64) NOT NULL,
    reviewer_name VARCHAR(255) NOT NULL,
    conflict_category VARCHAR(64) NOT NULL,
    conflict_description TEXT NOT NULL,
    reassignment_action VARCHAR(64) NOT NULL DEFAULT 'UNASSIGNED',
    reassigned_to_id VARCHAR(64),
    declared_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsrcd_appeal_id ON trust_safety_reviewer_conflict_declarations(appeal_id);
CREATE INDEX IF NOT EXISTS idx_tsrcd_reviewer_id ON trust_safety_reviewer_conflict_declarations(reviewer_id);

-- Table 4: trust_safety_repeat_analysis_records
CREATE TABLE IF NOT EXISTS trust_safety_repeat_analysis_records (
    id BIGSERIAL PRIMARY KEY,
    target_type VARCHAR(64) NOT NULL,
    target_id BIGINT NOT NULL,
    target_name VARCHAR(255),
    qualifying_case_count INTEGER NOT NULL DEFAULT 0,
    substantiated_finding_count INTEGER NOT NULL DEFAULT 0,
    executed_enforcement_count INTEGER NOT NULL DEFAULT 0,
    overturned_appeals_excluded INTEGER NOT NULL DEFAULT 0,
    pending_appeals_count INTEGER NOT NULL DEFAULT 0,
    related_investigation_references TEXT,
    matching_criteria_summary TEXT NOT NULL,
    pattern_flag_reason TEXT NOT NULL,
    confidence_assessment VARCHAR(64) NOT NULL DEFAULT 'HUMAN_VERIFICATION_REQUIRED',
    human_reviewed BOOLEAN NOT NULL DEFAULT FALSE,
    human_reviewer_id VARCHAR(64),
    human_review_notes TEXT,
    human_reviewed_at TIMESTAMP,
    analyzed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsrar_target ON trust_safety_repeat_analysis_records(target_type, target_id);
CREATE INDEX IF NOT EXISTS idx_tsrar_analyzed_at ON trust_safety_repeat_analysis_records(analyzed_at);

-- Table 5: trust_safety_audit_report_exports
CREATE TABLE IF NOT EXISTS trust_safety_audit_report_exports (
    id BIGSERIAL PRIMARY KEY,
    export_reference VARCHAR(64) NOT NULL UNIQUE,
    report_type VARCHAR(64) NOT NULL,
    requested_by_id VARCHAR(64) NOT NULL,
    requested_by_name VARCHAR(255) NOT NULL,
    date_range_start TIMESTAMP,
    date_range_end TIMESTAMP,
    filters_applied_json TEXT,
    record_count INTEGER NOT NULL DEFAULT 0,
    file_format VARCHAR(16) NOT NULL DEFAULT 'CSV',
    download_status VARCHAR(32) NOT NULL DEFAULT 'GENERATED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsare_export_ref ON trust_safety_audit_report_exports(export_reference);
CREATE INDEX IF NOT EXISTS idx_tsare_requested_by ON trust_safety_audit_report_exports(requested_by_id);
CREATE INDEX IF NOT EXISTS idx_tsare_created_at ON trust_safety_audit_report_exports(created_at);

-- =====================================================================================
-- Baseline Seed Data
-- =====================================================================================

INSERT INTO trust_safety_appeals (
    id, appeal_reference, enforcement_action_id, enforcement_reference, investigation_id,
    investigation_reference, appellant_user_id, appellant_email, appellant_role, appeal_category,
    appeal_reason, supporting_context, supporting_evidence_references, status, assigned_reviewer_id,
    assigned_reviewer_name, assigned_at, final_outcome, follow_up_action_type, follow_up_status,
    created_at, updated_at
) VALUES (
    1, 'APL-2026-0001', 1, 'ENF-2026-0001', 1,
    'TSI-2026-0001', 501, 'recruiter.contact@apextech.com', 'ROLE_RECRUITER', 'FACTUAL_INACCURACY',
    'The wire transfer instructions were generated by an unauthorized third-party vendor during a system trial, not by our recruitment staff. We have revoked the vendor integration and seek reinstatement of our posting.',
    'Evidence includes vendor contract cancellation and access revocation audit logs.',
    'EVD-2026-0001', 'AWAITING_REVIEW', NULL,
    NULL, NULL, NULL, 'NONE', 'NONE',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
) ON CONFLICT (appeal_reference) DO NOTHING;

INSERT INTO trust_safety_appeal_status_history (
    appeal_id, appeal_reference, from_status, to_status, transition_reason,
    actor_id, actor_name, actor_role, recorded_at
) VALUES (
    1, 'APL-2026-0001', NULL, 'SUBMITTED', 'Initial appeal submitted by appellant',
    '501', 'recruiter.contact@apextech.com', 'ROLE_RECRUITER', CURRENT_TIMESTAMP
), (
    1, 'APL-2026-0001', 'SUBMITTED', 'AWAITING_REVIEW', 'Eligibility confirmed and queued for independent reviewer assignment',
    'SYSTEM', 'Trust & Safety Gateway', 'ROLE_SYSTEM', CURRENT_TIMESTAMP
) ON CONFLICT DO NOTHING;

INSERT INTO trust_safety_repeat_analysis_records (
    id, target_type, target_id, target_name, qualifying_case_count,
    substantiated_finding_count, executed_enforcement_count, overturned_appeals_excluded,
    pending_appeals_count, related_investigation_references, matching_criteria_summary,
    pattern_flag_reason, confidence_assessment, human_reviewed, analyzed_at
) VALUES (
    1, 'JOB_POSTING', 8801, 'Apex Tech Senior Engineer Opportunity', 1,
    1, 1, 0,
    1, 'TSI-2026-0001', 'Matched by entity target id across confirmed executed enforcement actions',
    'Target has 1 active executed enforcement action under investigation TSI-2026-0001 with 1 pending appeal',
    'HUMAN_VERIFICATION_REQUIRED', FALSE, CURRENT_TIMESTAMP
) ON CONFLICT DO NOTHING;

INSERT INTO trust_safety_audit_report_exports (
    id, export_reference, report_type, requested_by_id, requested_by_name,
    record_count, file_format, download_status, created_at
) VALUES (
    1, 'EXP-2026-0001', 'APPEALS_SUMMARY', '1', 'admin@hyrrapp.internal',
    1, 'CSV', 'GENERATED', CURRENT_TIMESTAMP
) ON CONFLICT (export_reference) DO NOTHING;

