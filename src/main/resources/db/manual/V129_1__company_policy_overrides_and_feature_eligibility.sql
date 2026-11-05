-- =========================================================================
-- Flyway / Manual Migration: V129_1__company_policy_overrides_and_feature_eligibility.sql
-- Module 30: Subscription-Aware Notification & Recommendation Policies, Company Overrides & Feature Eligibility
-- =========================================================================

-- 1. Create company_policy_overrides table
CREATE TABLE IF NOT EXISTS company_policy_overrides (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50) NOT NULL DEFAULT 'COMPANY_POLICY',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    config_json TEXT,
    version INTEGER NOT NULL DEFAULT 1,
    effective_from TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    created_by VARCHAR(150),
    updated_by VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_comp_override_feat_cat UNIQUE (company_id, feature_key, policy_category)
);

CREATE INDEX IF NOT EXISTS idx_comp_override_company 
    ON company_policy_overrides (company_id);

CREATE INDEX IF NOT EXISTS idx_comp_override_lookup 
    ON company_policy_overrides (company_id, feature_key);

-- 2. Create company_policy_override_audits table
CREATE TABLE IF NOT EXISTS company_policy_override_audits (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50),
    action VARCHAR(50) NOT NULL, -- CREATED, UPDATED, DELETED
    previous_value TEXT,
    new_value TEXT,
    version INTEGER,
    actor VARCHAR(150) NOT NULL,
    reason VARCHAR(500),
    correlation_id VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_policy_audit_company 
    ON company_policy_override_audits (company_id);

CREATE INDEX IF NOT EXISTS idx_policy_audit_created 
    ON company_policy_override_audits (created_at DESC);

