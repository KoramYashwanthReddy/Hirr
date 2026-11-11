-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 45: Referral Reward Tax Classification, Withholding Rules & Financial Compliance Controls
-- Script: V205_1__referral_reward_tax_classification_withholding_and_compliance.sql
-- =============================================================================

-- 1. RECIPIENT TAX PROFILES
CREATE TABLE IF NOT EXISTS recipient_tax_profiles (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    company_id BIGINT,
    recipient_category VARCHAR(32) NOT NULL DEFAULT 'INDIVIDUAL',
    tax_residency_country VARCHAR(64) NOT NULL,
    tax_id_provided BOOLEAN NOT NULL DEFAULT FALSE,
    tax_id_masked VARCHAR(32),
    documentation_status VARCHAR(32) NOT NULL DEFAULT 'NONE',
    documentation_type VARCHAR(32) NOT NULL DEFAULT 'NONE',
    documentation_reference VARCHAR(128),
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    verified_by_user_id BIGINT,
    verification_notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_recip_tax_prof_user_comp UNIQUE (user_id, company_id),
    CONSTRAINT chk_recip_tax_prof_cat CHECK (recipient_category IN ('INDIVIDUAL', 'BUSINESS', 'NON_RESIDENT', 'ANY')),
    CONSTRAINT chk_recip_tax_prof_doc_status CHECK (documentation_status IN ('NONE', 'PENDING_REVIEW', 'VERIFIED', 'EXPIRED', 'REJECTED')),
    CONSTRAINT chk_recip_tax_prof_doc_type CHECK (documentation_type IN ('W9', 'W8BEN', 'PAN_DECLARATION', 'GST_DECLARATION', 'VAT_CERTIFICATE', 'SELF_CERTIFICATION', 'NONE'))
);

CREATE INDEX IF NOT EXISTS idx_recip_tax_prof_user ON recipient_tax_profiles(user_id);
CREATE INDEX IF NOT EXISTS idx_recip_tax_prof_comp ON recipient_tax_profiles(company_id);
CREATE INDEX IF NOT EXISTS idx_recip_tax_prof_status ON recipient_tax_profiles(documentation_status);

-- 2. REFERRAL TAX POLICIES
CREATE TABLE IF NOT EXISTS referral_tax_policies (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    policy_code VARCHAR(64) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    description TEXT,
    jurisdiction VARCHAR(64) NOT NULL,
    recipient_category VARCHAR(32) NOT NULL DEFAULT 'ANY',
    reward_category VARCHAR(32) NOT NULL DEFAULT 'ANY',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    current_version INTEGER NOT NULL DEFAULT 1,
    calculation_method VARCHAR(32) NOT NULL DEFAULT 'PERCENTAGE',
    rate_percentage NUMERIC(7, 4) DEFAULT 0.0000,
    flat_amount NUMERIC(18, 4) DEFAULT 0.0000,
    withholding_base_type VARCHAR(32) NOT NULL DEFAULT 'GROSS_BOUNTY',
    threshold_amount NUMERIC(18, 4) DEFAULT 0.0000,
    min_withholding_amount NUMERIC(18, 4),
    max_withholding_amount NUMERIC(18, 4),
    requires_tax_documentation BOOLEAN NOT NULL DEFAULT FALSE,
    required_documentation_type VARCHAR(32) NOT NULL DEFAULT 'NONE',
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    created_by_user_id BIGINT,
    published_by_user_id BIGINT,
    published_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_tax_pol_code_comp UNIQUE (company_id, policy_code),
    CONSTRAINT chk_ref_tax_pol_status CHECK (status IN ('DRAFT', 'UNDER_REVIEW', 'APPROVED', 'ACTIVE', 'SUSPENDED', 'RETIRED')),
    CONSTRAINT chk_ref_tax_pol_method CHECK (calculation_method IN ('PERCENTAGE', 'FIXED_AMOUNT', 'TIERED_BRACKET', 'EXEMPT')),
    CONSTRAINT chk_ref_tax_pol_base CHECK (withholding_base_type IN ('GROSS_BOUNTY', 'NET_AFTER_PLATFORM_FEES')),
    CONSTRAINT chk_ref_tax_pol_recip_cat CHECK (recipient_category IN ('INDIVIDUAL', 'BUSINESS', 'NON_RESIDENT', 'ANY')),
    CONSTRAINT chk_ref_tax_pol_rew_cat CHECK (reward_category IN ('BOUNTY', 'COMMISSION', 'MICRO_REWARD', 'ANY'))
);

CREATE INDEX IF NOT EXISTS idx_ref_tax_pol_comp ON referral_tax_policies(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_tax_pol_status ON referral_tax_policies(status);
CREATE INDEX IF NOT EXISTS idx_ref_tax_pol_jurisdiction ON referral_tax_policies(jurisdiction);
CREATE INDEX IF NOT EXISTS idx_ref_tax_pol_effective ON referral_tax_policies(effective_from, effective_until);

-- 3. REFERRAL TAX POLICY VERSIONS
CREATE TABLE IF NOT EXISTS referral_tax_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL REFERENCES referral_tax_policies(id) ON DELETE CASCADE,
    company_id BIGINT,
    version_number INTEGER NOT NULL,
    policy_code VARCHAR(64) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    jurisdiction VARCHAR(64) NOT NULL,
    recipient_category VARCHAR(32),
    reward_category VARCHAR(32),
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    calculation_method VARCHAR(32),
    rate_percentage NUMERIC(7, 4),
    flat_amount NUMERIC(18, 4),
    withholding_base_type VARCHAR(32),
    threshold_amount NUMERIC(18, 4),
    min_withholding_amount NUMERIC(18, 4),
    max_withholding_amount NUMERIC(18, 4),
    requires_tax_documentation BOOLEAN NOT NULL DEFAULT FALSE,
    required_documentation_type VARCHAR(32) NOT NULL DEFAULT 'NONE',
    currency VARCHAR(10) NOT NULL,
    change_reason TEXT,
    created_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_tax_pol_ver UNIQUE (policy_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_ref_tax_pol_ver_pol ON referral_tax_policy_versions(policy_id);
CREATE INDEX IF NOT EXISTS idx_ref_tax_pol_ver_comp ON referral_tax_policy_versions(company_id);

-- 4. REFERRAL REWARD TAX CLASSIFICATIONS
CREATE TABLE IF NOT EXISTS referral_reward_tax_classifications (
    id BIGSERIAL PRIMARY KEY,
    classification_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT,
    referral_id BIGINT,
    application_id BIGINT,
    recipient_user_id BIGINT NOT NULL,
    reward_obligation_reference VARCHAR(64) NOT NULL UNIQUE,
    policy_id BIGINT REFERENCES referral_tax_policies(id) ON DELETE SET NULL,
    policy_version_id BIGINT REFERENCES referral_tax_policy_versions(id) ON DELETE SET NULL,
    policy_code VARCHAR(64),
    classification_status VARCHAR(32) NOT NULL DEFAULT 'CLASSIFICATION_PENDING',
    withholding_base_type VARCHAR(32),
    gross_reward_amount NUMERIC(18, 4) NOT NULL,
    platform_commission_amount NUMERIC(18, 4) DEFAULT 0.0000,
    taxable_base_amount NUMERIC(18, 4),
    withholding_rate NUMERIC(7, 4),
    withholding_amount NUMERIC(18, 4) NOT NULL DEFAULT 0.0000,
    net_payable_reward_amount NUMERIC(18, 4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    missing_requirements TEXT,
    compliance_notes TEXT,
    classified_at TIMESTAMP WITHOUT TIME ZONE,
    cleared_at TIMESTAMP WITHOUT TIME ZONE,
    cleared_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ref_tax_cls_status CHECK (classification_status IN ('CLASSIFICATION_PENDING', 'INFORMATION_REQUIRED', 'REVIEW_REQUIRED', 'CLASSIFIED_WITH_WITHHOLDING', 'CLASSIFIED_EXEMPT', 'BLOCKED', 'SUPERSEDED')),
    CONSTRAINT chk_ref_tax_cls_amounts CHECK (withholding_amount >= 0 AND net_payable_reward_amount >= 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_tax_cls_comp ON referral_reward_tax_classifications(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_tax_cls_recip ON referral_reward_tax_classifications(recipient_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_tax_cls_status ON referral_reward_tax_classifications(classification_status);
CREATE INDEX IF NOT EXISTS idx_ref_tax_cls_policy ON referral_reward_tax_classifications(policy_id);

-- 5. REFERRAL TAX AUDIT LOGS
CREATE TABLE IF NOT EXISTS referral_tax_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    event_type VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_reference VARCHAR(64) NOT NULL,
    policy_id BIGINT,
    policy_version INTEGER,
    actor_user_id BIGINT,
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ref_tax_audit_comp ON referral_tax_audit_logs(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_tax_audit_event ON referral_tax_audit_logs(event_type);
CREATE INDEX IF NOT EXISTS idx_ref_tax_audit_ref ON referral_tax_audit_logs(target_reference);
CREATE INDEX IF NOT EXISTS idx_ref_tax_audit_time ON referral_tax_audit_logs(created_at);

-- 6. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
INSERT INTO referral_schema_migrations (
    version_rank,
    module_number,
    version,
    description,
    applied_by,
    applied_at,
    verified_at,
    verification_hash
) VALUES (
    43,
    45,
    'V205_1',
    'Referral Reward Tax Classification, Withholding Rules & Financial Compliance Controls',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V205_1_referral_reward_tax_classification_withholding_and_compliance')
) ON CONFLICT (version) DO NOTHING;

