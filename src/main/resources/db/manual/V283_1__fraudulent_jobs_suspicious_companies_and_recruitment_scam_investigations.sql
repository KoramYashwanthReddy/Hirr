-- ====================================================================================
-- HirrApp Module 72: Fraudulent Jobs, Suspicious Companies & Recruitment Scam Investigations
-- Phase 15 — Trust, Safety & Confidential Investigations (Module 72 of 120)
-- Migration: V283_1
-- ====================================================================================

-- 1. Recruitment Integrity Investigation Context
CREATE TABLE IF NOT EXISTS trust_safety_recruitment_investigations (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL UNIQUE,
    investigation_sub_type VARCHAR(64) NOT NULL, -- FRAUDULENT_JOB, SUSPICIOUS_COMPANY, RECRUITMENT_SCAM, EMPLOYMENT_OFFER_FRAUD
    target_job_id BIGINT,
    target_company_id BIGINT,
    target_recruiter_user_id BIGINT,
    source_report_id BIGINT,
    source_report_type VARCHAR(64) DEFAULT 'INTERNAL_DETECTION',
    job_snapshot_title VARCHAR(255),
    job_snapshot_company_name VARCHAR(255),
    job_snapshot_location VARCHAR(255),
    job_snapshot_compensation VARCHAR(255),
    job_snapshot_status VARCHAR(64),
    company_snapshot_domain VARCHAR(255),
    company_snapshot_verification_status VARCHAR(64),
    final_finding VARCHAR(64), -- INSUFFICIENT_INFORMATION, UNABLE_TO_SUBSTANTIATE, POLICY_CONCERN_IDENTIFIED, VIOLATION_SUBSTANTIATED, REFERRED_FOR_REVIEW, NO_VIOLATION_IDENTIFIED, INCONCLUSIVE
    finding_rationale TEXT,
    follow_up_required BOOLEAN NOT NULL DEFAULT FALSE,
    follow_up_notes TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsri_investigation_id ON trust_safety_recruitment_investigations(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsri_sub_type ON trust_safety_recruitment_investigations(investigation_sub_type);
CREATE INDEX IF NOT EXISTS idx_tsri_target_job ON trust_safety_recruitment_investigations(target_job_id);
CREATE INDEX IF NOT EXISTS idx_tsri_target_company ON trust_safety_recruitment_investigations(target_company_id);
CREATE INDEX IF NOT EXISTS idx_tsri_final_finding ON trust_safety_recruitment_investigations(final_finding);

-- 2. Structured Recruitment Allegations
CREATE TABLE IF NOT EXISTS trust_safety_recruitment_allegations (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL,
    allegation_category VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    target_job_id BIGINT,
    target_company_id BIGINT,
    source_report_id BIGINT,
    is_payment_requested BOOLEAN NOT NULL DEFAULT FALSE,
    reported_payment_amount NUMERIC(12, 2),
    reported_payment_currency VARCHAR(8) DEFAULT 'USD',
    reported_payment_purpose VARCHAR(255),
    allegation_status VARCHAR(64) NOT NULL DEFAULT 'UNVERIFIED', -- UNVERIFIED, UNDER_REVIEW, SUBSTANTIATED, UNSUBSTANTIATED, REFUTED
    supporting_evidence_notes TEXT,
    contradicting_evidence_notes TEXT,
    investigator_conclusion TEXT,
    created_by_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsra_investigation_id ON trust_safety_recruitment_allegations(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsra_category ON trust_safety_recruitment_allegations(allegation_category);
CREATE INDEX IF NOT EXISTS idx_tsra_status ON trust_safety_recruitment_allegations(allegation_status);

-- 3. Structured Risk Indicators
CREATE TABLE IF NOT EXISTS trust_safety_risk_indicators (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL,
    indicator_type VARCHAR(64) NOT NULL,
    indicator_description VARCHAR(512) NOT NULL,
    plain_language_explanation TEXT NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    is_system_generated BOOLEAN NOT NULL DEFAULT TRUE,
    originating_record_ref VARCHAR(128),
    detection_timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    review_status VARCHAR(64) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, REVIEWED_RELEVANT, REVIEWED_IRRELEVANT, DISMISSED
    reviewed_by_id VARCHAR(64),
    reviewed_by_name VARCHAR(255),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    reviewer_assessment TEXT,
    dismissal_reason TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tsri_inv_id ON trust_safety_risk_indicators(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsri_ind_type ON trust_safety_risk_indicators(indicator_type);
CREATE INDEX IF NOT EXISTS idx_tsri_review_status ON trust_safety_risk_indicators(review_status);

-- 4. Protective-Action Recommendations
CREATE TABLE IF NOT EXISTS trust_safety_protective_recommendations (
    id BIGSERIAL PRIMARY KEY,
    investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    investigation_reference VARCHAR(64) NOT NULL,
    recommendation_type VARCHAR(64) NOT NULL, -- REQUEST_COMPANY_VERIFICATION, REQUEST_ADDITIONAL_INFO, REFER_MODERATION_REVIEW, RESTRICT_JOB_POSTING, REMOVE_JOB_POSTING, REVIEW_COMPANY_PROFILE, FURTHER_INVESTIGATION, CLOSE_WITHOUT_ACTION
    target_entity_type VARCHAR(64) NOT NULL, -- JOB_POSTING, COMPANY, RECRUITER
    target_entity_id VARCHAR(128) NOT NULL,
    target_entity_name VARCHAR(255),
    rationale TEXT NOT NULL,
    status VARCHAR(64) NOT NULL DEFAULT 'DRAFT', -- DRAFT, SUBMITTED_FOR_REVIEW, APPROVED, REJECTED, WITHDRAWN, EXECUTED
    requested_by_id VARCHAR(64) NOT NULL,
    requested_by_name VARCHAR(255) NOT NULL,
    requested_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed_by_id VARCHAR(64),
    reviewed_by_name VARCHAR(255),
    reviewed_at TIMESTAMP WITH TIME ZONE,
    review_decision_notes TEXT,
    execution_actor_id VARCHAR(64),
    execution_timestamp TIMESTAMP WITH TIME ZONE,
    execution_reference VARCHAR(128),
    execution_outcome TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_tspr_investigation_id ON trust_safety_protective_recommendations(investigation_id);
CREATE INDEX IF NOT EXISTS idx_tspr_status ON trust_safety_protective_recommendations(status);
CREATE INDEX IF NOT EXISTS idx_tspr_recommendation_type ON trust_safety_protective_recommendations(recommendation_type);

-- 5. Related Investigation Links
CREATE TABLE IF NOT EXISTS trust_safety_related_investigation_links (
    id BIGSERIAL PRIMARY KEY,
    source_investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    target_investigation_id BIGINT NOT NULL REFERENCES trust_safety_investigations(id) ON DELETE CASCADE,
    relationship_type VARCHAR(64) NOT NULL, -- RELATED_TO, SAME_COMPANY, SAME_JOB, SHARED_REPORT, DUPLICATE_REPORT, FOLLOW_UP, REFERRED_FROM, PARENT_INVESTIGATION
    notes TEXT,
    created_by_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_inv_link UNIQUE(source_investigation_id, target_investigation_id, relationship_type)
);

CREATE INDEX IF NOT EXISTS idx_tsril_source ON trust_safety_related_investigation_links(source_investigation_id);
CREATE INDEX IF NOT EXISTS idx_tsril_target ON trust_safety_related_investigation_links(target_investigation_id);

-- 6. Baseline Seed Data
INSERT INTO trust_safety_recruitment_investigations (
    id, investigation_id, investigation_reference, investigation_sub_type,
    target_job_id, target_company_id, target_recruiter_user_id, source_report_id,
    source_report_type, job_snapshot_title, job_snapshot_company_name,
    job_snapshot_location, job_snapshot_compensation, job_snapshot_status,
    company_snapshot_domain, company_snapshot_verification_status,
    final_finding, finding_rationale, follow_up_required, created_at, updated_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    'FRAUDULENT_JOB',
    101,
    1,
    992,
    5001,
    'JOB_FEEDBACK',
    'Senior Cloud Systems Architect (Remote)',
    'Acme Technologies Inc',
    'Remote - US',
    '$180,000 - $220,000/yr',
    'PUBLISHED',
    'acme-tech.example.com',
    'UNVERIFIED',
    NULL,
    NULL,
    TRUE,
    CURRENT_TIMESTAMP - INTERVAL '1 day',
    CURRENT_TIMESTAMP - INTERVAL '2 hours'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_recruitment_allegations (
    id, investigation_id, investigation_reference, allegation_category, description,
    target_job_id, target_company_id, source_report_id, is_payment_requested,
    reported_payment_amount, reported_payment_currency, reported_payment_purpose,
    allegation_status, supporting_evidence_notes, contradicting_evidence_notes,
    created_by_id, created_at, updated_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    'APPLICANT_PAYMENT_REQUEST',
    'Candidate alleged receiving an unbranded email claiming to represent Acme Technologies requiring $150 onboarding background check fee before interview.',
    101,
    1,
    5001,
    TRUE,
    150.00,
    'USD',
    'Pre-interview background check processing fee',
    'UNDER_REVIEW',
    'Candidate provided email headers matching non-company external proxy domain.',
    'Official company contact confirms no background fees are ever charged to candidates.',
    'ts-specialist-01',
    CURRENT_TIMESTAMP - INTERVAL '20 hours',
    CURRENT_TIMESTAMP - INTERVAL '20 hours'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_risk_indicators (
    id, investigation_id, investigation_reference, indicator_type, indicator_description,
    plain_language_explanation, severity, is_system_generated, originating_record_ref,
    detection_timestamp, review_status, created_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    'PAYMENT_REQUEST_ALLEGED',
    'Allegation reported applicant payment request for recruitment',
    'Source report indicates an advance fee or processing payment request was sent to an applicant.',
    'HIGH',
    TRUE,
    'RPT-5001',
    CURRENT_TIMESTAMP - INTERVAL '20 hours',
    'ACTIVE',
    CURRENT_TIMESTAMP - INTERVAL '20 hours'
),
(
    2,
    1,
    'TSI-2026-0001',
    'UNVERIFIED_RECRUITMENT_DOMAIN',
    'Recruitment communication origin mismatch with company registered domain',
    'Communication sent to applicant originated from external webmail domain differing from company domain acme-tech.example.com.',
    'HIGH',
    TRUE,
    'HDR-EML-9921',
    CURRENT_TIMESTAMP - INTERVAL '19 hours',
    'ACTIVE',
    CURRENT_TIMESTAMP - INTERVAL '19 hours'
) ON CONFLICT (id) DO NOTHING;

INSERT INTO trust_safety_protective_recommendations (
    id, investigation_id, investigation_reference, recommendation_type,
    target_entity_type, target_entity_id, target_entity_name, rationale,
    status, requested_by_id, requested_by_name, requested_at, created_at, updated_at
) VALUES (
    1,
    1,
    'TSI-2026-0001',
    'RESTRICT_JOB_POSTING',
    'JOB_POSTING',
    '101',
    'Senior Cloud Systems Architect (Remote)',
    'Temporary restriction recommended pending verification of recruiter account integrity following credential stuff telemetry.',
    'SUBMITTED_FOR_REVIEW',
    'ts-specialist-01',
    'Alex Vance (Trust & Safety Lead)',
    CURRENT_TIMESTAMP - INTERVAL '4 hours',
    CURRENT_TIMESTAMP - INTERVAL '4 hours',
    CURRENT_TIMESTAMP - INTERVAL '4 hours'
) ON CONFLICT (id) DO NOTHING;

-- Reset Sequences
SELECT setval(pg_get_serial_sequence('trust_safety_recruitment_investigations', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_recruitment_investigations), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_recruitment_allegations', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_recruitment_allegations), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_risk_indicators', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_risk_indicators), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_protective_recommendations', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_protective_recommendations), 1), true);
SELECT setval(pg_get_serial_sequence('trust_safety_related_investigation_links', 'id'), COALESCE((SELECT MAX(id) FROM trust_safety_related_investigation_links), 1), true);

