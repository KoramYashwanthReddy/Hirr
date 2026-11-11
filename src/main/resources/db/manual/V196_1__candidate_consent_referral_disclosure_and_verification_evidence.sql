-- =============================================================================
-- Migration: V196_1__candidate_consent_referral_disclosure_and_verification_evidence.sql
-- Module 36: Candidate Consent, Referral Disclosure & Employment Verification Evidence
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. CREATE CANDIDATE CONSENTS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_candidate_consents (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    company_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    job_application_id BIGINT,
    referral_submission_id BIGINT REFERENCES referral_submissions(id) ON DELETE SET NULL,
    consent_purpose VARCHAR(64) NOT NULL,
    consent_status VARCHAR(32) NOT NULL DEFAULT 'GRANTED',
    policy_version VARCHAR(32) NOT NULL DEFAULT 'v1',
    notice_version VARCHAR(32) NOT NULL DEFAULT 'v1',
    presented_text_hash VARCHAR(64),
    presented_text_snapshot TEXT,
    capture_method VARCHAR(64) NOT NULL DEFAULT 'WEB_FORM_AFFIRMATIVE',
    captured_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    withdrawn_at TIMESTAMP WITHOUT TIME ZONE,
    withdrawal_reason VARCHAR(1000),
    superseded_by_id BIGINT,
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_cand_consent_user ON referral_candidate_consents(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_cand_consent_app ON referral_candidate_consents(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_cand_consent_sub ON referral_candidate_consents(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_cand_consent_comp ON referral_candidate_consents(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_cand_consent_purpose ON referral_candidate_consents(consent_purpose);
CREATE INDEX IF NOT EXISTS idx_ref_cand_consent_status ON referral_candidate_consents(consent_status);
CREATE INDEX IF NOT EXISTS idx_ref_cand_consent_idem ON referral_candidate_consents(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_cand_consent_created ON referral_candidate_consents(created_at);

-- 2. CREATE CONSENT HISTORY TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_consent_history (
    id BIGSERIAL PRIMARY KEY,
    consent_id BIGINT NOT NULL REFERENCES referral_candidate_consents(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    consent_purpose VARCHAR(64) NOT NULL,
    action VARCHAR(32) NOT NULL,
    policy_version VARCHAR(32) NOT NULL DEFAULT 'v1',
    capture_method VARCHAR(64) NOT NULL,
    actor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    notes TEXT,
    ip_address VARCHAR(64),
    user_agent VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_consent_hist_consent ON referral_consent_history(consent_id);
CREATE INDEX IF NOT EXISTS idx_ref_consent_hist_user ON referral_consent_history(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_consent_hist_created ON referral_consent_history(created_at);

-- 3. CREATE CANDIDATE DISCLOSURES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_candidate_disclosures (
    id BIGSERIAL PRIMARY KEY,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    job_application_id BIGINT,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    job_id BIGINT NOT NULL,
    referrer_display_name VARCHAR(255),
    campaign_code VARCHAR(64),
    disclosure_status VARCHAR(32) NOT NULL DEFAULT 'PRESENTED',
    disclosure_notice_version VARCHAR(32) NOT NULL DEFAULT 'v1',
    presented_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acknowledged_at TIMESTAMP WITHOUT TIME ZONE,
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_cand_disc_user ON referral_candidate_disclosures(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_cand_disc_sub ON referral_candidate_disclosures(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_cand_disc_app ON referral_candidate_disclosures(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_cand_disc_comp ON referral_candidate_disclosures(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_cand_disc_status ON referral_candidate_disclosures(disclosure_status);
CREATE INDEX IF NOT EXISTS idx_ref_cand_disc_idem ON referral_candidate_disclosures(idempotency_key);

-- 4. CREATE VERIFICATION EVIDENCES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_verification_evidences (
    id BIGSERIAL PRIMARY KEY,
    job_application_id BIGINT NOT NULL,
    referral_submission_id BIGINT REFERENCES referral_submissions(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    verification_record_id BIGINT,
    verification_record_type VARCHAR(64),
    evidence_category VARCHAR(64) NOT NULL,
    document_reference VARCHAR(500) NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    content_type VARCHAR(128) NOT NULL,
    file_size_bytes BIGINT NOT NULL,
    file_checksum_sha256 VARCHAR(64),
    evidence_source VARCHAR(64) NOT NULL DEFAULT 'CANDIDATE_SUBMISSION',
    submitted_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    submitted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verification_status VARCHAR(40) NOT NULL DEFAULT 'PENDING_REVIEW',
    review_decision_notes TEXT,
    reviewed_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    retention_classification VARCHAR(64) NOT NULL DEFAULT 'STANDARD_RECRUITMENT',
    retention_expires_at TIMESTAMP WITHOUT TIME ZONE,
    is_archived BOOLEAN NOT NULL DEFAULT FALSE,
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_app ON referral_verification_evidences(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_sub ON referral_verification_evidences(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_comp ON referral_verification_evidences(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_cand ON referral_verification_evidences(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_record ON referral_verification_evidences(verification_record_id, verification_record_type);
CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_status ON referral_verification_evidences(verification_status);
CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_cat ON referral_verification_evidences(evidence_category);
CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_idem ON referral_verification_evidences(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_verif_evid_created ON referral_verification_evidences(created_at);

-- 5. CREATE EVIDENCE ACCESS AUDIT TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_evidence_access_audits (
    id BIGSERIAL PRIMARY KEY,
    evidence_id BIGINT NOT NULL REFERENCES referral_verification_evidences(id) ON DELETE CASCADE,
    actor_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    actor_role VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    access_type VARCHAR(64) NOT NULL,
    access_reason VARCHAR(500),
    ip_address VARCHAR(64),
    user_agent VARCHAR(255),
    accessed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_evid_audit_evid ON referral_evidence_access_audits(evidence_id);
CREATE INDEX IF NOT EXISTS idx_ref_evid_audit_actor ON referral_evidence_access_audits(actor_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_evid_audit_comp ON referral_evidence_access_audits(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_evid_audit_created ON referral_evidence_access_audits(accessed_at);

-- 6. RECORD SCHEMA MIGRATION INTO REFERRAL CATALOG
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank,
    version_script,
    module_number,
    description,
    checksum,
    installed_by,
    execution_time_ms,
    success
) VALUES (
    33,
    'V196_1__candidate_consent_referral_disclosure_and_verification_evidence.sql',
    36,
    'Module 36 — Candidate Consent, Referral Disclosure & Employment Verification Evidence schema',
    'sha256_v196_candidate_consent_disclosure_evidence',
    'SYSTEM',
    0,
    TRUE
) ON CONFLICT (version_rank) DO UPDATE SET
    version_script = EXCLUDED.version_script,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    success = EXCLUDED.success;

