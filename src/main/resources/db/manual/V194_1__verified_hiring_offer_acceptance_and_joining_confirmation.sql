-- =============================================================================
-- Migration: V194_1__verified_hiring_offer_acceptance_and_joining_confirmation.sql
-- Module 34: Verified Hiring, Offer Acceptance & Joining Confirmation
-- Phase 4 — Resume Intelligence & Recruitment Pipeline Integration
-- =============================================================================

-- 1. CREATE REFERRAL HIRING VERIFICATIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_hiring_verifications (
    id BIGSERIAL PRIMARY KEY,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    job_application_id BIGINT NOT NULL,
    offer_id BIGINT NOT NULL REFERENCES job_offers(id) ON DELETE CASCADE,
    offer_version INT NOT NULL DEFAULT 1,
    candidate_user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING_VERIFICATION',
    decision_reason TEXT NOT NULL,
    evidence_type VARCHAR(64) NOT NULL DEFAULT 'OFFER_LETTER_AND_ACCEPTANCE',
    evidence_reference VARCHAR(255),
    verified_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    policy_version VARCHAR(32) NOT NULL DEFAULT 'v1',
    is_superseded BOOLEAN NOT NULL DEFAULT FALSE,
    superseded_by_id BIGINT,
    source_event_id VARCHAR(128),
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ref_hiring_verif_app UNIQUE (job_application_id, offer_id, offer_version)
);

CREATE INDEX IF NOT EXISTS idx_ref_hire_verif_sub ON referral_hiring_verifications(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_hire_verif_app ON referral_hiring_verifications(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_hire_verif_offer ON referral_hiring_verifications(offer_id);
CREATE INDEX IF NOT EXISTS idx_ref_hire_verif_comp_status ON referral_hiring_verifications(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_hire_verif_candidate ON referral_hiring_verifications(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_hire_verif_idem ON referral_hiring_verifications(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_hire_verif_created ON referral_hiring_verifications(created_at);

-- 2. CREATE REFERRAL JOINING CONFIRMATIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_joining_confirmations (
    id BIGSERIAL PRIMARY KEY,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    job_application_id BIGINT NOT NULL,
    hiring_verification_id BIGINT NOT NULL REFERENCES referral_hiring_verifications(id) ON DELETE CASCADE,
    candidate_user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'CONFIRMED',
    confirmation_source VARCHAR(64) NOT NULL DEFAULT 'HIRING_TEAM',
    actual_joining_date DATE NOT NULL,
    confirmation_notes TEXT,
    evidence_reference VARCHAR(255),
    confirmed_by_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE RESTRICT,
    confirmed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    revocation_reason TEXT,
    revoked_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    revoked_at TIMESTAMP WITHOUT TIME ZONE,
    is_superseded BOOLEAN NOT NULL DEFAULT FALSE,
    superseded_by_id BIGINT,
    source_event_id VARCHAR(128),
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ref_joining_conf_app UNIQUE (job_application_id, hiring_verification_id)
);

CREATE INDEX IF NOT EXISTS idx_ref_join_conf_sub ON referral_joining_confirmations(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_join_conf_app ON referral_joining_confirmations(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_join_conf_verif ON referral_joining_confirmations(hiring_verification_id);
CREATE INDEX IF NOT EXISTS idx_ref_join_conf_comp_status ON referral_joining_confirmations(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_join_conf_date ON referral_joining_confirmations(actual_joining_date);
CREATE INDEX IF NOT EXISTS idx_ref_join_conf_created ON referral_joining_confirmations(created_at);

-- 3. CREATE REFERRAL HIRING REWARD ELIGIBILITIES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_hiring_reward_eligibilities (
    id BIGSERIAL PRIMARY KEY,
    referral_submission_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    job_application_id BIGINT NOT NULL,
    candidate_user_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    bounty_rule_id BIGINT REFERENCES referral_bounty_rules(id) ON DELETE SET NULL,
    rule_version INT NOT NULL DEFAULT 1,
    qualifying_milestone VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_VALIDATION',
    reward_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    decision_reason TEXT NOT NULL,
    hiring_verification_id BIGINT REFERENCES referral_hiring_verifications(id) ON DELETE SET NULL,
    joining_confirmation_id BIGINT REFERENCES referral_joining_confirmations(id) ON DELETE SET NULL,
    source_event_id VARCHAR(128),
    idempotency_key VARCHAR(128) UNIQUE,
    correlation_id VARCHAR(128),
    review_notes TEXT,
    reviewed_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ref_hire_rew_milestone UNIQUE (referral_submission_id, job_application_id, qualifying_milestone)
);

CREATE INDEX IF NOT EXISTS idx_ref_hire_rew_sub ON referral_hiring_reward_eligibilities(referral_submission_id);
CREATE INDEX IF NOT EXISTS idx_ref_hire_rew_app ON referral_hiring_reward_eligibilities(job_application_id);
CREATE INDEX IF NOT EXISTS idx_ref_hire_rew_company_status ON referral_hiring_reward_eligibilities(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_hire_rew_candidate ON referral_hiring_reward_eligibilities(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_hire_rew_idem ON referral_hiring_reward_eligibilities(idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_hire_rew_created ON referral_hiring_reward_eligibilities(created_at);

-- 4. RECORD SCHEMA MIGRATION INTO REFERRAL CATALOG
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
    31,
    'V194_1__verified_hiring_offer_acceptance_and_joining_confirmation.sql',
    34,
    'Module 34 — Verified Hiring, Offer Acceptance & Joining Confirmation schema',
    'sha256_v194_verified_hiring_offer_acceptance',
    'SYSTEM',
    0,
    TRUE
) ON CONFLICT (version_rank) DO UPDATE SET
    version_script = EXCLUDED.version_script,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    success = EXCLUDED.success;

