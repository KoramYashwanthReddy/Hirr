-- =============================================================================
-- Migration: V188_1__resume_intelligence_referral_integration.sql
-- Module 28: Existing Resume Intelligence Engine Integration
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. CREATE REFERRAL RESUME LINKAGES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_resume_linkages (
    id BIGSERIAL PRIMARY KEY,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE SET NULL,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    resume_version INT NOT NULL DEFAULT 1,
    processing_job_id VARCHAR(128),
    processing_status VARCHAR(32) NOT NULL DEFAULT 'NOT_REQUESTED',
    failure_reason TEXT,
    canonical_skills_count INT NOT NULL DEFAULT 0,
    quality_score DOUBLE PRECISION,
    extracted_skills_summary TEXT,
    parsed_contact_summary TEXT,
    parsed_experience_summary TEXT,
    parsed_qualifications_summary TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    last_processed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_rrl_processing_status CHECK (processing_status IN (
        'NOT_REQUESTED',
        'PENDING',
        'PROCESSING',
        'COMPLETED',
        'FAILED',
        'RETRY_PENDING'
    )),
    CONSTRAINT uq_rrl_submission_doc_ver UNIQUE (referral_submission_id, document_id, resume_version)
);

ALTER TABLE referral_resume_linkages ALTER COLUMN quality_score TYPE DOUBLE PRECISION USING quality_score::DOUBLE PRECISION;
ALTER TABLE referral_resume_linkages ALTER COLUMN extracted_skills_summary TYPE TEXT USING extracted_skills_summary::TEXT;
ALTER TABLE referral_resume_linkages ALTER COLUMN parsed_contact_summary TYPE TEXT USING parsed_contact_summary::TEXT;
ALTER TABLE referral_resume_linkages ALTER COLUMN parsed_experience_summary TYPE TEXT USING parsed_experience_summary::TEXT;
ALTER TABLE referral_resume_linkages ALTER COLUMN parsed_qualifications_summary TYPE TEXT USING parsed_qualifications_summary::TEXT;

CREATE INDEX IF NOT EXISTS idx_rrl_submission_id ON referral_resume_linkages(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_rrl_candidate_user_id ON referral_resume_linkages(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_rrl_company_id ON referral_resume_linkages(company_id);
CREATE INDEX IF NOT EXISTS idx_rrl_document_id ON referral_resume_linkages(document_id);
CREATE INDEX IF NOT EXISTS idx_rrl_processing_status ON referral_resume_linkages(processing_status);
CREATE INDEX IF NOT EXISTS idx_rrl_active ON referral_resume_linkages(is_active);

-- 2. CREATE REFERRAL RESUME EVENT IDEMPOTENCY TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_resume_event_idempotency (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(128) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    candidate_user_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    status VARCHAR(32) NOT NULL,
    processed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_rrei_status CHECK (status IN (
        'PROCESSED',
        'SKIPPED_OUT_OF_ORDER',
        'DUPLICATE',
        'FAILED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_rrei_event_id ON referral_resume_event_idempotency(event_id);
CREATE INDEX IF NOT EXISTS idx_rrei_candidate ON referral_resume_event_idempotency(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_rrei_doc_ver ON referral_resume_event_idempotency(document_id, version_number);

-- 3. REGISTER MIGRATION IN LEDGER (Rank 25)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    25,
    'V188_1__resume_intelligence_referral_integration.sql',
    28,
    'Existing Resume Intelligence Engine Integration',
    'a1b2c3d4e5f60718293a4b5c6d7e8f90',
    'SYSTEM_BOOTSTRAP',
    85,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

