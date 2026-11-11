-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 20: Self-Referral Detection & Identity Relationship Validation
-- Script: V180_1__referral_self_referral_and_identity_validation.sql
-- =============================================================================

-- =============================================================================
-- 1. REFERRAL IDENTITY EVALUATIONS TABLE
-- Captures evaluation metadata, relationship classifications, and self-referral flags.
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_identity_evaluations (
    id BIGSERIAL PRIMARY KEY,
    evaluation_reference VARCHAR(64) NOT NULL,
    referral_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    referrer_user_id BIGINT NOT NULL,
    candidate_user_id BIGINT,
    primary_relationship VARCHAR(64) NOT NULL,
    evaluation_status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    is_self_referral BOOLEAN NOT NULL DEFAULT FALSE,
    requires_human_review BOOLEAN NOT NULL DEFAULT FALSE,
    detection_policy_version VARCHAR(64) NOT NULL DEFAULT 'IDENTITY-POL-V1',
    evaluation_summary TEXT,
    idempotency_key VARCHAR(128),
    evaluated_by_user_id BIGINT NOT NULL,
    evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_ref_ident_eval_ref UNIQUE (evaluation_reference),
    CONSTRAINT fk_ref_ident_eval_referral FOREIGN KEY (referral_id) REFERENCES referral_submissions(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_ident_eval_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_ident_eval_referrer FOREIGN KEY (referrer_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ref_ident_eval_candidate FOREIGN KEY (candidate_user_id) REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_ident_eval_evaluator FOREIGN KEY (evaluated_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,

    CONSTRAINT chk_ref_ident_eval_relationship CHECK (
        primary_relationship IN (
            'SAME_VERIFIED_ACCOUNT',
            'SAME_VERIFIED_EMAIL',
            'SAME_VERIFIED_PHONE',
            'SAME_VERIFIED_EXTERNAL_IDENTITY',
            'POTENTIAL_IDENTITY_OVERLAP',
            'INSUFFICIENT_IDENTITY_EVIDENCE',
            'NO_SUPPORTED_MATCH',
            'EVALUATION_FAILED'
        )
    ),
    CONSTRAINT chk_ref_ident_eval_status CHECK (
        evaluation_status IN ('COMPLETED', 'INSUFFICIENT_DATA', 'FAILED')
    )
);

CREATE INDEX IF NOT EXISTS idx_ref_ident_eval_company ON referral_identity_evaluations (company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ident_eval_referral ON referral_identity_evaluations (referral_id);
CREATE INDEX IF NOT EXISTS idx_ref_ident_eval_referrer ON referral_identity_evaluations (referrer_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_ident_eval_candidate ON referral_identity_evaluations (candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_ident_eval_rel_status ON referral_identity_evaluations (company_id, primary_relationship);
CREATE INDEX IF NOT EXISTS idx_ref_ident_eval_idempotency ON referral_identity_evaluations (company_id, idempotency_key);
CREATE INDEX IF NOT EXISTS idx_ref_ident_eval_timestamp ON referral_identity_evaluations (company_id, evaluated_at DESC);

-- =============================================================================
-- 2. REFERRAL IDENTITY FINDINGS TABLE
-- Atomic, explainable evidence-backed findings for relationship evaluation.
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_identity_findings (
    id BIGSERIAL PRIMARY KEY,
    evaluation_id BIGINT NOT NULL,
    referral_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    relationship_type VARCHAR(64) NOT NULL,
    detection_method VARCHAR(64) NOT NULL,
    reason_code VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    explanation TEXT NOT NULL,
    evidence_source VARCHAR(64) NOT NULL,
    evidence_reference VARCHAR(255) NOT NULL,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    match_confidence VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    finding_status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    evidence_metadata TEXT,
    detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ref_ident_find_eval FOREIGN KEY (evaluation_id) REFERENCES referral_identity_evaluations(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_ident_find_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,

    CONSTRAINT chk_ref_ident_find_ver_status CHECK (
        verification_status IN ('VERIFIED', 'UNVERIFIED', 'INCONCLUSIVE', 'UNAVAILABLE')
    ),
    CONSTRAINT chk_ref_ident_find_confidence CHECK (
        match_confidence IN ('CONFIRMED', 'HIGH', 'MEDIUM', 'LOW', 'NONE')
    ),
    CONSTRAINT chk_ref_ident_find_status CHECK (
        finding_status IN ('ACTIVE', 'SUPERSEDED', 'DISMISSED')
    )
);

CREATE INDEX IF NOT EXISTS idx_ref_ident_find_eval ON referral_identity_findings (evaluation_id);
CREATE INDEX IF NOT EXISTS idx_ref_ident_find_referral ON referral_identity_findings (referral_id);
CREATE INDEX IF NOT EXISTS idx_ref_ident_find_company ON referral_identity_findings (company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ident_find_reason ON referral_identity_findings (reason_code);

-- =============================================================================
-- 3. ROW-LEVEL SECURITY POLICIES (MULTI-TENANT ENFORCEMENT)
-- =============================================================================
ALTER TABLE referral_identity_evaluations ENABLE ROW LEVEL SECURITY;
ALTER TABLE referral_identity_findings ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS app_tenant_isolation_policy_referral_identity_evaluations ON referral_identity_evaluations;
CREATE POLICY app_tenant_isolation_policy_referral_identity_evaluations ON referral_identity_evaluations
    FOR ALL
    USING (
        current_setting('app.current_company_id', true) IS NULL
        OR current_setting('app.current_company_id', true) = ''
        OR company_id = NULLIF(current_setting('app.current_company_id', true), '')::bigint
    );

DROP POLICY IF EXISTS app_tenant_isolation_policy_referral_identity_findings ON referral_identity_findings;
CREATE POLICY app_tenant_isolation_policy_referral_identity_findings ON referral_identity_findings
    FOR ALL
    USING (
        current_setting('app.current_company_id', true) IS NULL
        OR current_setting('app.current_company_id', true) = ''
        OR company_id = NULLIF(current_setting('app.current_company_id', true), '')::bigint
    );

-- =============================================================================
-- 4. SEED CANONICAL IDENTITY RISK RULES INTO MODULE 19 RULE CATALOG
-- =============================================================================
INSERT INTO referral_risk_rules (
    rule_code, rule_name, description, category, weight, severity, evidence_type, enabled, rule_version
) VALUES
    ('IDENTITY_DIRECT_SELF_REFERRAL', 'Direct Account Self-Referral', 'Referrer authenticated account and referred candidate account share the identical user identifier.', 'IDENTITY_BASELINE', 50, 'CRITICAL', 'USER_ACCOUNT', TRUE, 1),
    ('IDENTITY_VERIFIED_CONTACT_OVERLAP', 'Verified Contact Identity Overlap', 'Referrer and candidate share an authoritatively verified email address or phone number.', 'IDENTITY_BASELINE', 35, 'HIGH', 'VERIFIED_CONTACT', TRUE, 1),
    ('IDENTITY_UNVERIFIED_CONTACT_OVERLAP', 'Unverified Profile Attribute Overlap', 'Potential identity overlap detected on self-reported phone or unverified contact attribute.', 'IDENTITY_BASELINE', 15, 'MEDIUM', 'UNVERIFIED_CONTACT', TRUE, 1)
ON CONFLICT (rule_code) DO NOTHING;

-- =============================================================================
-- 5. REGISTER MIGRATION IN LEDGER (Rank 17)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    17,
    'V180_1__referral_self_referral_and_identity_validation.sql',
    20,
    'Self-Referral Detection & Identity Relationship Validation',
    'c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3f4',
    'SYSTEM_BOOTSTRAP',
    60,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

