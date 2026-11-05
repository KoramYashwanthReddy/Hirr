-- ============================================================================
-- HirrApp Module 29: Payment Event Processing, Subscription Reconciliation,
-- Upgrades, Downgrades, Expiry & Recovery
-- Schema definitions for subscription provider correlation and reconciliation audits.
-- ============================================================================

-- 1. Extend billing_subscriptions with provider_subscription_id mapping
ALTER TABLE billing_subscriptions ADD COLUMN IF NOT EXISTS provider_subscription_id VARCHAR(128);
CREATE INDEX IF NOT EXISTS idx_sub_provider_sub ON billing_subscriptions(provider_subscription_id);

-- 2. Create billing_subscription_reconciliation_audits Table
CREATE TABLE IF NOT EXISTS billing_subscription_reconciliation_audits (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    subscription_id BIGINT NOT NULL,
    previous_status VARCHAR(32),
    reconciled_status VARCHAR(32) NOT NULL,
    discrepancy_type VARCHAR(64),
    action_taken VARCHAR(64) NOT NULL,
    discrepancy_details TEXT,
    actor VARCHAR(100) NOT NULL,
    correlation_id VARCHAR(64),
    reconciled_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sub_rec_audit_company ON billing_subscription_reconciliation_audits(company_id);
CREATE INDEX IF NOT EXISTS idx_sub_rec_audit_sub ON billing_subscription_reconciliation_audits(subscription_id);
CREATE INDEX IF NOT EXISTS idx_sub_rec_audit_time ON billing_subscription_reconciliation_audits(reconciled_at DESC);
CREATE INDEX IF NOT EXISTS idx_sub_rec_audit_corr ON billing_subscription_reconciliation_audits(correlation_id);

