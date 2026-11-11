-- =============================================================================
-- Migration: V181_1__duplicate_candidate_application_and_resume_detection.sql
-- Module 21: Duplicate Candidate, Application & Resume Detection
-- Phase 2 — Advanced Referral Campaigns & Attribution Engine
-- =============================================================================

-- 1. EXTEND DUPLICATE DETECTION CASES FOR UNIFIED MULTI-DOMAIN DETECTION
-- =============================================================================
ALTER TABLE duplicate_detection_cases
    ADD COLUMN IF NOT EXISTS company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    ADD COLUMN IF NOT EXISTS detection_reference VARCHAR(64),
    ADD COLUMN IF NOT EXISTS subject_type VARCHAR(50) DEFAULT 'RESUME',
    ADD COLUMN IF NOT EXISTS subject_id BIGINT,
    ADD COLUMN IF NOT EXISTS detection_status VARCHAR(50) DEFAULT 'COMPLETED',
    ADD COLUMN IF NOT EXISTS overall_classification VARCHAR(50) DEFAULT 'POTENTIAL_DUPLICATE',
    ADD COLUMN IF NOT EXISTS algorithm_version VARCHAR(50) DEFAULT 'v1.0.0',
    ADD COLUMN IF NOT EXISTS normalization_version VARCHAR(50) DEFAULT 'v1.0.0',
    ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS total_matches_count INTEGER DEFAULT 0,
    ADD COLUMN IF NOT EXISTS total_findings_count INTEGER DEFAULT 0,
    ADD COLUMN IF NOT EXISTS summary_outcome TEXT;

CREATE INDEX IF NOT EXISTS idx_dup_cases_company ON duplicate_detection_cases(company_id);
CREATE INDEX IF NOT EXISTS idx_dup_cases_subject ON duplicate_detection_cases(subject_type, subject_id);
CREATE INDEX IF NOT EXISTS idx_dup_cases_det_ref ON duplicate_detection_cases(detection_reference);
CREATE INDEX IF NOT EXISTS idx_dup_cases_status ON duplicate_detection_cases(detection_status);

-- 2. CREATE DUPLICATE MATCHES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS duplicate_matches (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES duplicate_detection_cases(id) ON DELETE CASCADE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    source_record_type VARCHAR(50) NOT NULL,
    source_record_id BIGINT NOT NULL,
    matched_record_type VARCHAR(50) NOT NULL,
    matched_record_id BIGINT NOT NULL,
    match_category VARCHAR(50) NOT NULL,
    confidence_level VARCHAR(50) NOT NULL,
    confidence_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    evidence_summary TEXT,
    matched_signals TEXT,
    match_status VARCHAR(50) NOT NULL DEFAULT 'POTENTIAL_DUPLICATE',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dup_matches_case ON duplicate_matches(case_id);
CREATE INDEX IF NOT EXISTS idx_dup_matches_company ON duplicate_matches(company_id);
CREATE INDEX IF NOT EXISTS idx_dup_matches_source ON duplicate_matches(source_record_type, source_record_id);
CREATE INDEX IF NOT EXISTS idx_dup_matches_matched ON duplicate_matches(matched_record_type, matched_record_id);
CREATE INDEX IF NOT EXISTS idx_dup_matches_category ON duplicate_matches(match_category);
CREATE INDEX IF NOT EXISTS idx_dup_matches_status ON duplicate_matches(match_status);

-- 3. CREATE DUPLICATE FINDINGS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS duplicate_findings (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES duplicate_detection_cases(id) ON DELETE CASCADE,
    match_id BIGINT REFERENCES duplicate_matches(id) ON DELETE CASCADE,
    reason_code VARCHAR(100) NOT NULL,
    evidence_category VARCHAR(50) NOT NULL,
    evidence_reference VARCHAR(255),
    matching_method VARCHAR(50) NOT NULL,
    explanation TEXT NOT NULL,
    confidence_contribution DOUBLE PRECISION DEFAULT 0.0,
    algorithm_version VARCHAR(50) DEFAULT 'v1.0.0',
    detection_timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dup_findings_case ON duplicate_findings(case_id);
CREATE INDEX IF NOT EXISTS idx_dup_findings_match ON duplicate_findings(match_id);
CREATE INDEX IF NOT EXISTS idx_dup_findings_reason ON duplicate_findings(reason_code);
CREATE INDEX IF NOT EXISTS idx_dup_findings_category ON duplicate_findings(evidence_category);

-- 4. CREATE RESUME CONTENT FINGERPRINTS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS resume_content_fingerprints (
    id BIGSERIAL PRIMARY KEY,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    binary_sha256 VARCHAR(64) NOT NULL,
    normalized_text_sha256 VARCHAR(64) NOT NULL,
    token_count INTEGER DEFAULT 0,
    normalization_version VARCHAR(50) DEFAULT 'v1.0.0',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_fingerprints_doc UNIQUE (document_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_fp_norm_sha ON resume_content_fingerprints(normalized_text_sha256);
CREATE INDEX IF NOT EXISTS idx_resume_fp_bin_sha ON resume_content_fingerprints(binary_sha256);
CREATE INDEX IF NOT EXISTS idx_resume_fp_candidate ON resume_content_fingerprints(candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_fp_company ON resume_content_fingerprints(company_id);

-- 5. SEED MODULE 21 RISK RULES INTO REFERRAL RISK RULES
-- =============================================================================
ALTER TABLE referral_risk_rules DROP CONSTRAINT IF EXISTS chk_ref_risk_rule_category;
ALTER TABLE referral_risk_rules ADD CONSTRAINT chk_ref_risk_rule_category 
    CHECK (category IN ('ATTRIBUTION_INTEGRITY', 'CAMPAIGN_COMPLIANCE', 'ACTIVITY_PATTERN', 'IDENTITY_BASELINE', 'APPLICATION_INTEGRITY', 'CONTENT_SIMILARITY', 'EMAIL_INTEGRITY'));

INSERT INTO referral_risk_rules (
    rule_code, rule_name, description, category, weight, severity, evidence_type, enabled, rule_version
) VALUES 
    ('DUPLICATE_ACTIVE_APPLICATION', 'Duplicate Active Application Detected', 'Candidate has an existing concurrent or active application for the same job posting.', 'APPLICATION_INTEGRITY', 30, 'HIGH', 'ACTIVE_APPLICATION_DUPLICATE', TRUE, 1),
    ('DUPLICATE_RESUME_CONTENT_COLLISION', 'Duplicate Resume Content Collision', 'Identical resume fingerprint or high content similarity detected across distinct candidate records.', 'CONTENT_SIMILARITY', 25, 'MEDIUM', 'RESUME_CONTENT_COLLISION', TRUE, 1),
    ('DUPLICATE_CANDIDATE_PROFILE_MATCH', 'Duplicate Candidate Record Match', 'Strong matching signals indicate multiple candidate profiles representing the same individual.', 'IDENTITY_BASELINE', 20, 'MEDIUM', 'CANDIDATE_RECORD_MATCH', TRUE, 1)
ON CONFLICT (rule_code) DO NOTHING;

-- 6. REGISTER MIGRATION IN LEDGER (Rank 18)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    18,
    'V181_1__duplicate_candidate_application_and_resume_detection.sql',
    21,
    'Duplicate Candidate, Application & Resume Detection',
    'd1e2f3a4b5c6d7e8f9a0b1c2d3e4f5a6',
    'SYSTEM_BOOTSTRAP',
    65,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

