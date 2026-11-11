-- =============================================================================
-- Module 12: Referral Bounty Rules & Reward Eligibility Configuration
-- Migration: V172_1__referral_bounty_rules_and_eligibility.sql
-- Rank: 9 | Module: 12
-- =============================================================================

-- 1. BOUNTY RULES TABLE
CREATE TABLE IF NOT EXISTS referral_bounty_rules (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    job_id BIGINT REFERENCES job_postings(id) ON DELETE RESTRICT,
    rule_name VARCHAR(255) NOT NULL,
    description TEXT,
    status VARCHAR(50) NOT NULL DEFAULT 'DRAFT',
    reward_type VARCHAR(50) NOT NULL DEFAULT 'FIXED_AMOUNT',
    bounty_amount NUMERIC(14, 2) NOT NULL DEFAULT 0.00,
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    target_milestone VARCHAR(64) NOT NULL DEFAULT 'CANDIDATE_HIRED',
    probation_days INT DEFAULT 90,
    rule_priority INT NOT NULL DEFAULT 0,
    effective_start_date TIMESTAMP WITHOUT TIME ZONE,
    effective_end_date TIMESTAMP WITHOUT TIME ZONE,
    conditions_json TEXT,
    rule_version INT NOT NULL DEFAULT 1,
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    updated_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ref_bounty_amount_positive CHECK (bounty_amount >= 0),
    CONSTRAINT chk_ref_bounty_currency_iso CHECK (LENGTH(currency) = 3),
    CONSTRAINT chk_ref_bounty_status CHECK (status IN ('DRAFT', 'ACTIVE', 'INACTIVE', 'ARCHIVED')),
    CONSTRAINT chk_ref_bounty_reward_type CHECK (reward_type IN ('FIXED_AMOUNT', 'STAGED_REWARD')),
    CONSTRAINT chk_ref_bounty_dates CHECK (effective_end_date IS NULL OR effective_start_date IS NULL OR effective_end_date >= effective_start_date)
);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_comp_camp
    ON referral_bounty_rules (company_id, campaign_id);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_job
    ON referral_bounty_rules (job_id);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_status
    ON referral_bounty_rules (company_id, campaign_id, status);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_milestone
    ON referral_bounty_rules (campaign_id, target_milestone);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_priority
    ON referral_bounty_rules (campaign_id, rule_priority DESC);

ALTER TABLE referral_bounty_rules ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_bounty_rules'
          AND policyname = 'rls_referral_bounty_rules_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_bounty_rules_tenant_isolation ON referral_bounty_rules
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            )
            WITH CHECK (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;


-- 2. BOUNTY RULE VERSION HISTORY TABLE (Immutable Snapshots)
CREATE TABLE IF NOT EXISTS referral_bounty_rule_versions (
    id BIGSERIAL PRIMARY KEY,
    rule_id BIGINT NOT NULL REFERENCES referral_bounty_rules(id) ON DELETE CASCADE,
    rule_version INT NOT NULL,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    rule_name VARCHAR(255) NOT NULL,
    description TEXT,
    reward_type VARCHAR(50) NOT NULL,
    bounty_amount NUMERIC(14, 2) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    target_milestone VARCHAR(64) NOT NULL,
    probation_days INT,
    rule_priority INT DEFAULT 0,
    effective_start_date TIMESTAMP WITHOUT TIME ZONE,
    effective_end_date TIMESTAMP WITHOUT TIME ZONE,
    conditions_json TEXT,
    snapshot_reason VARCHAR(255),
    created_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_ref_bounty_rule_ver UNIQUE (rule_id, rule_version)
);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_ver_rule
    ON referral_bounty_rule_versions (rule_id, rule_version);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_ver_comp
    ON referral_bounty_rule_versions (company_id, rule_id);

ALTER TABLE referral_bounty_rule_versions ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_bounty_rule_versions'
          AND policyname = 'rls_referral_bounty_rule_versions_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_bounty_rule_versions_tenant_isolation ON referral_bounty_rule_versions
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            )
            WITH CHECK (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;


-- 3. REWARD ELIGIBILITY EVALUATIONS LEDGER
CREATE TABLE IF NOT EXISTS referral_bounty_evaluations (
    id BIGSERIAL PRIMARY KEY,
    referral_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    job_id BIGINT,
    rule_id BIGINT REFERENCES referral_bounty_rules(id) ON DELETE SET NULL,
    rule_version INT NOT NULL DEFAULT 1,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    evaluation_outcome VARCHAR(50) NOT NULL,
    evaluated_milestone VARCHAR(64) NOT NULL,
    evaluated_amount NUMERIC(14, 2),
    currency VARCHAR(3),
    reason_code VARCHAR(64) NOT NULL,
    reason_message TEXT,
    evidence_json TEXT,
    idempotency_key VARCHAR(128),
    evaluated_by_user_id BIGINT,
    evaluated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_ref_bounty_eval_outcome CHECK (evaluation_outcome IN ('ELIGIBLE', 'NOT_ELIGIBLE', 'PENDING', 'INVALID_CONFIGURATION'))
);

ALTER TABLE referral_bounty_evaluations ADD COLUMN IF NOT EXISTS evaluated_by_user_id BIGINT;

CREATE INDEX IF NOT EXISTS idx_ref_bounty_eval_comp_ref
    ON referral_bounty_evaluations (company_id, referral_id);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_eval_milestone
    ON referral_bounty_evaluations (referral_id, evaluated_milestone);

CREATE INDEX IF NOT EXISTS idx_ref_bounty_eval_idem
    ON referral_bounty_evaluations (idempotency_key);

ALTER TABLE referral_bounty_evaluations ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_bounty_evaluations'
          AND policyname = 'rls_referral_bounty_evaluations_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_bounty_evaluations_tenant_isolation ON referral_bounty_evaluations
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            )
            WITH CHECK (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;


-- 4. UPDATE VERSIONED MIGRATION LEDGER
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
    9,
    'V172_1__referral_bounty_rules_and_eligibility.sql',
    12,
    'Referral Bounty Rules & Reward Eligibility Configuration',
    'c9d3e2f1a0b56789de0123f45a67890b',
    'SYSTEM_BOOTSTRAP',
    52,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;
