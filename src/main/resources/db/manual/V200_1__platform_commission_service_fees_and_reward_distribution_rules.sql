-- ==============================================================================
-- HIRRAPP MODULE 40: PLATFORM COMMISSION, SERVICE FEES & REWARD DISTRIBUTION RULES
-- Phase 5: Enterprise Bounty Economics & Campaign Budgets
-- ==============================================================================

-- 1. Commission & Service Fee Policies Master Table
CREATE TABLE IF NOT EXISTS referral_commission_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL,
    policy_name VARCHAR(255) NOT NULL,
    description TEXT,
    scope VARCHAR(32) NOT NULL DEFAULT 'COMPANY_OVERRIDE',
    company_id BIGINT,
    campaign_id BIGINT,
    policy_type VARCHAR(32) NOT NULL DEFAULT 'COMMISSION',
    fee_calculation_type VARCHAR(32) NOT NULL DEFAULT 'PERCENTAGE',
    rate_percentage NUMERIC(7, 4),
    fixed_amount NUMERIC(16, 2),
    min_fee_amount NUMERIC(16, 2),
    max_fee_amount NUMERIC(16, 2),
    calculation_base VARCHAR(32) NOT NULL DEFAULT 'GROSS_BOUNTY',
    fee_bearing_party VARCHAR(32) NOT NULL DEFAULT 'DEDUCTED_FROM_GROSS',
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    current_version_number INT NOT NULL DEFAULT 1,
    effective_from TIMESTAMP WITH TIME ZONE,
    effective_to TIMESTAMP WITH TIME ZONE,
    created_by_user_id BIGINT,
    activated_by_user_id BIGINT,
    retired_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_rcp_code UNIQUE (policy_code),
    CONSTRAINT chk_rcp_scope CHECK (scope IN ('PLATFORM_DEFAULT', 'COMPANY_OVERRIDE', 'CAMPAIGN_OVERRIDE')),
    CONSTRAINT chk_rcp_policy_type CHECK (policy_type IN ('COMMISSION', 'SERVICE_FEE')),
    CONSTRAINT chk_rcp_fee_type CHECK (fee_calculation_type IN ('PERCENTAGE', 'FIXED_AMOUNT', 'COMBINED')),
    CONSTRAINT chk_rcp_bearing_party CHECK (fee_bearing_party IN ('DEDUCTED_FROM_GROSS', 'COMPANY_ADDITIONAL', 'PLATFORM_ABSORBED')),
    CONSTRAINT chk_rcp_status CHECK (status IN ('DRAFT', 'ACTIVE', 'RETIRED')),
    CONSTRAINT chk_rcp_amounts CHECK (
        (rate_percentage IS NULL OR rate_percentage >= 0.0000) AND
        (fixed_amount IS NULL OR fixed_amount >= 0.00) AND
        (min_fee_amount IS NULL OR min_fee_amount >= 0.00) AND
        (max_fee_amount IS NULL OR max_fee_amount >= 0.00)
    )
);

CREATE INDEX IF NOT EXISTS idx_rcp_scope ON referral_commission_policies (scope);
CREATE INDEX IF NOT EXISTS idx_rcp_company ON referral_commission_policies (company_id);
CREATE INDEX IF NOT EXISTS idx_rcp_campaign ON referral_commission_policies (campaign_id);
CREATE INDEX IF NOT EXISTS idx_rcp_status ON referral_commission_policies (status);
CREATE INDEX IF NOT EXISTS idx_rcp_type ON referral_commission_policies (policy_type);

-- 2. Immutable Policy Versions Table
CREATE TABLE IF NOT EXISTS referral_commission_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT NOT NULL REFERENCES referral_commission_policies(id) ON DELETE CASCADE,
    policy_code VARCHAR(64) NOT NULL,
    version_number INT NOT NULL,
    scope VARCHAR(32) NOT NULL,
    company_id BIGINT,
    campaign_id BIGINT,
    policy_type VARCHAR(32) NOT NULL,
    fee_calculation_type VARCHAR(32) NOT NULL,
    rate_percentage NUMERIC(7, 4),
    fixed_amount NUMERIC(16, 2),
    min_fee_amount NUMERIC(16, 2),
    max_fee_amount NUMERIC(16, 2),
    calculation_base VARCHAR(32) NOT NULL,
    fee_bearing_party VARCHAR(32) NOT NULL,
    currency VARCHAR(3) NOT NULL,
    status VARCHAR(32) NOT NULL,
    effective_from TIMESTAMP WITH TIME ZONE,
    effective_to TIMESTAMP WITH TIME ZONE,
    published_by_user_id BIGINT,
    change_log TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_rcpv_policy_version UNIQUE (policy_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_rcpv_policy ON referral_commission_policy_versions (policy_id);
CREATE INDEX IF NOT EXISTS idx_rcpv_company ON referral_commission_policy_versions (company_id);

-- 3. Reward Distribution Ledger Table
CREATE TABLE IF NOT EXISTS referral_reward_distributions (
    id BIGSERIAL PRIMARY KEY,
    distribution_reference VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    referral_id BIGINT NOT NULL,
    application_id BIGINT NOT NULL,
    reward_obligation_reference VARCHAR(128) NOT NULL,
    source_calculation_id BIGINT REFERENCES referral_reward_calculations(id),
    commission_policy_id BIGINT REFERENCES referral_commission_policies(id),
    commission_policy_version_id BIGINT REFERENCES referral_commission_policy_versions(id),
    service_fee_policy_id BIGINT REFERENCES referral_commission_policies(id),
    service_fee_policy_version_id BIGINT REFERENCES referral_commission_policy_versions(id),
    currency VARCHAR(3) NOT NULL DEFAULT 'USD',
    gross_bounty_amount NUMERIC(16, 2) NOT NULL,
    platform_commission_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    service_fee_amount NUMERIC(16, 2) NOT NULL DEFAULT 0.00,
    net_referrer_reward_amount NUMERIC(16, 2) NOT NULL,
    company_total_cost NUMERIC(16, 2) NOT NULL,
    commission_fee_bearing_party VARCHAR(32) NOT NULL,
    service_fee_bearing_party VARCHAR(32) NOT NULL,
    distribution_status VARCHAR(32) NOT NULL DEFAULT 'CALCULATED',
    reservation_reference VARCHAR(64),
    idempotency_key VARCHAR(128),
    breakdown_explanation TEXT,
    calculated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT uk_rrd_reference UNIQUE (distribution_reference),
    CONSTRAINT uk_rrd_obligation UNIQUE (company_id, reward_obligation_reference),
    CONSTRAINT uk_rrd_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_rrd_amounts CHECK (
        gross_bounty_amount >= 0.00 AND
        platform_commission_amount >= 0.00 AND
        service_fee_amount >= 0.00 AND
        net_referrer_reward_amount >= 0.00 AND
        company_total_cost >= 0.00
    )
);

CREATE INDEX IF NOT EXISTS idx_rrd_company ON referral_reward_distributions (company_id);
CREATE INDEX IF NOT EXISTS idx_rrd_campaign ON referral_reward_distributions (campaign_id);
CREATE INDEX IF NOT EXISTS idx_rrd_referral ON referral_reward_distributions (referral_id);
CREATE INDEX IF NOT EXISTS idx_rrd_application ON referral_reward_distributions (application_id);
CREATE INDEX IF NOT EXISTS idx_rrd_obligation ON referral_reward_distributions (reward_obligation_reference);

-- 4. Distribution Audit Logs Table
CREATE TABLE IF NOT EXISTS referral_distribution_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    campaign_id BIGINT,
    policy_id BIGINT,
    distribution_id BIGINT,
    action_type VARCHAR(64) NOT NULL,
    performed_by VARCHAR(128) NOT NULL,
    reward_obligation_reference VARCHAR(128),
    details_json JSONB,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_rdal_company ON referral_distribution_audit_logs (company_id);
CREATE INDEX IF NOT EXISTS idx_rdal_policy ON referral_distribution_audit_logs (policy_id);

-- 5. Catalog Registration
INSERT INTO referral_schema_migrations (version_rank, script_name, module_number, checksum, description, installed_on)
VALUES (
    38,
    'V200_1__platform_commission_service_fees_and_reward_distribution_rules.sql',
    40,
    'SHA256-M40-PLATFORM-COMMISSION-SERVICE-FEES-DISTRIBUTION',
    'Module 40: Platform Commission, Service Fees & Reward Distribution Rules',
    CURRENT_TIMESTAMP
)
ON CONFLICT (version_rank) DO UPDATE SET
    script_name = EXCLUDED.script_name,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    installed_on = EXCLUDED.installed_on;

