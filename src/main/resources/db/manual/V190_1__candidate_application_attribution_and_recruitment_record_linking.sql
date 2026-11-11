-- =============================================================================
-- Migration: V190_1__candidate_application_attribution_and_recruitment_record_linking.sql
-- Module 30: Candidate Application Attribution & Recruitment Record Linking
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. CREATE REFERRAL APPLICATION LINKAGES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_application_linkages (
    id BIGSERIAL PRIMARY KEY,
    linkage_reference VARCHAR(64) NOT NULL UNIQUE,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    job_application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL REFERENCES job_postings(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    referrer_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    campaign_id BIGINT REFERENCES referral_campaigns(id) ON DELETE SET NULL,
    attribution_id BIGINT REFERENCES referral_attributions(id) ON DELETE SET NULL,
    resume_document_id BIGINT REFERENCES user_documents(id) ON DELETE SET NULL,
    resume_completeness_validation_id BIGINT REFERENCES referral_resume_validations(id) ON DELETE SET NULL,
    linkage_status VARCHAR(32) NOT NULL DEFAULT 'LINKED',
    attribution_source VARCHAR(64) NOT NULL DEFAULT 'REFERRAL_SUBMISSION',
    attribution_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_authoritative BOOLEAN NOT NULL DEFAULT TRUE,
    metadata TEXT,
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_ral_status CHECK (linkage_status IN ('LINKED', 'UNRESOLVED', 'CONFLICT', 'SUPERSEDED', 'REVOKED')),
    CONSTRAINT chk_ral_source CHECK (attribution_source IN ('REFERRAL_SUBMISSION', 'REFERRAL_LINK_CLICK', 'APPLICATION_SUBMISSION', 'RECRUITER_MANUAL', 'ADMIN_OVERRIDE'))
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_ral_auth_app ON referral_application_linkages(job_application_id) WHERE is_authoritative = TRUE;
CREATE INDEX IF NOT EXISTS idx_ral_submission ON referral_application_linkages(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ral_candidate ON referral_application_linkages(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ral_referrer ON referral_application_linkages(referrer_user_id);
CREATE INDEX IF NOT EXISTS idx_ral_company ON referral_application_linkages(company_id);
CREATE INDEX IF NOT EXISTS idx_ral_job ON referral_application_linkages(job_id);
CREATE INDEX IF NOT EXISTS idx_ral_status ON referral_application_linkages(linkage_status);

-- 2. CREATE REFERRAL APPLICATION LINKAGE CONFLICTS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_application_linkage_conflicts (
    id BIGSERIAL PRIMARY KEY,
    conflict_reference VARCHAR(64) NOT NULL UNIQUE,
    job_application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    existing_linkage_id BIGINT REFERENCES referral_application_linkages(id) ON DELETE CASCADE,
    competing_referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    conflict_type VARCHAR(64) NOT NULL,
    conflict_status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
    conflict_details TEXT,
    resolution_decision VARCHAR(64),
    resolution_reason TEXT,
    resolved_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_ralc_status CHECK (conflict_status IN ('PENDING_REVIEW', 'RESOLVED_PRESERVED', 'RESOLVED_REASSIGNED', 'DISMISSED')),
    CONSTRAINT chk_ralc_type CHECK (conflict_type IN ('EXISTING_AUTHORITATIVE_ATTRIBUTION', 'CANDIDATE_MISMATCH', 'JOB_MISMATCH', 'COMPANY_MISMATCH', 'ELIGIBILITY_FAILED', 'STALE_RESUME'))
);

CREATE INDEX IF NOT EXISTS idx_ralc_app ON referral_application_linkage_conflicts(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ralc_company ON referral_application_linkage_conflicts(company_id);
CREATE INDEX IF NOT EXISTS idx_ralc_status ON referral_application_linkage_conflicts(conflict_status);

-- 3. CREATE REFERRAL APPLICATION LINKAGE HISTORY TABLE (AUDIT TRAIL)
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_application_linkage_history (
    id BIGSERIAL PRIMARY KEY,
    linkage_id BIGINT NOT NULL REFERENCES referral_application_linkages(id) ON DELETE CASCADE,
    action_type VARCHAR(64) NOT NULL,
    previous_state TEXT,
    new_state TEXT,
    change_reason TEXT,
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    actor_role VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ralh_linkage ON referral_application_linkage_history(linkage_id);

-- 4. REGISTER MIGRATION IN LEDGER (Rank 27)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    27,
    'V190_1__candidate_application_attribution_and_recruitment_record_linking.sql',
    30,
    'Module 30 — Candidate Application Attribution & Recruitment Record Linking schema',
    'sha256_v190_1_candidate_app_attribution_linking',
    'SYSTEM',
    0,
    TRUE
) ON CONFLICT (version_rank) DO UPDATE SET
    version_script = EXCLUDED.version_script,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    success = EXCLUDED.success;

