-- =============================================================================
-- Module 85: Emergency Referral Suspension & Credit Issuance Kill-Switch Management
-- Migration: V220_16__emergency_referral_suspension_and_credit_issuance_killswitch.sql
-- =============================================================================

CREATE TABLE IF NOT EXISTS referral_emergency_controls (
    id BIGSERIAL PRIMARY KEY,
    control_type VARCHAR(64) NOT NULL,
    scope VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    target_campaign_id BIGINT NULL REFERENCES referral_campaigns(id) ON DELETE SET NULL,
    target_campaign_title VARCHAR(255) NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    reason TEXT NULL,
    incident_reference VARCHAR(100) NULL,
    activated_by_user_id BIGINT NULL,
    activated_by_email VARCHAR(255) NULL,
    activated_at TIMESTAMP NULL,
    deactivated_by_user_id BIGINT NULL,
    deactivated_by_email VARCHAR(255) NULL,
    deactivated_at TIMESTAMP NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_rec_type_scope_campaign UNIQUE (control_type, scope, target_campaign_id)
);

CREATE INDEX IF NOT EXISTS idx_rec_active ON referral_emergency_controls(active);
CREATE INDEX IF NOT EXISTS idx_rec_type_active ON referral_emergency_controls(control_type, active);
CREATE INDEX IF NOT EXISTS idx_rec_campaign_active ON referral_emergency_controls(target_campaign_id, active);

CREATE TABLE IF NOT EXISTS referral_emergency_control_audits (
    id BIGSERIAL PRIMARY KEY,
    control_id BIGINT NOT NULL,
    control_type VARCHAR(64) NOT NULL,
    scope VARCHAR(32) NOT NULL,
    target_campaign_id BIGINT NULL,
    action VARCHAR(32) NOT NULL,
    reason TEXT NOT NULL,
    incident_reference VARCHAR(100) NULL,
    operator_user_id BIGINT NULL,
    operator_email VARCHAR(255) NULL,
    previous_state_active BOOLEAN NULL,
    new_state_active BOOLEAN NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_reca_control_id ON referral_emergency_control_audits(control_id);
CREATE INDEX IF NOT EXISTS idx_reca_created_at ON referral_emergency_control_audits(created_at DESC);

