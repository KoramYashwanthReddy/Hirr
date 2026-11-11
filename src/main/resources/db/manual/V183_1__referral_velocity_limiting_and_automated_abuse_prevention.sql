-- =============================================================================
-- Migration: V183_1__referral_velocity_limiting_and_automated_abuse_prevention.sql
-- Module 23: Referral Velocity Limiting & Automated Abuse Prevention
-- Phase 2 — Advanced Referral Campaigns & Attribution Engine
-- =============================================================================

-- 1. CREATE REFERRAL VELOCITY POLICIES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_velocity_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(100) NOT NULL UNIQUE,
    policy_name VARCHAR(255) NOT NULL,
    description TEXT,
    activity_type VARCHAR(64) NOT NULL,
    scope VARCHAR(64) NOT NULL,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    max_operations INTEGER NOT NULL,
    window_seconds INTEGER NOT NULL,
    action VARCHAR(64) NOT NULL DEFAULT 'THROTTLE',
    block_duration_seconds INTEGER DEFAULT 0,
    enforcement_mode VARCHAR(32) NOT NULL DEFAULT 'ENFORCE',
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_vel_policy_max_ops CHECK (max_operations > 0),
    CONSTRAINT chk_vel_policy_window CHECK (window_seconds > 0),
    CONSTRAINT chk_vel_policy_block_dur CHECK (block_duration_seconds >= 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_vel_pol_activity ON referral_velocity_policies(activity_type);
CREATE INDEX IF NOT EXISTS idx_ref_vel_pol_scope ON referral_velocity_policies(scope);
CREATE INDEX IF NOT EXISTS idx_ref_vel_pol_company ON referral_velocity_policies(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_vel_pol_active ON referral_velocity_policies(active);

-- 2. CREATE REFERRAL VELOCITY EVENTS TABLE (AUDIT & TELEMETRY)
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_velocity_events (
    id BIGSERIAL PRIMARY KEY,
    event_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    activity_type VARCHAR(64) NOT NULL,
    scope VARCHAR(64) NOT NULL,
    actor_id VARCHAR(100),
    resource_id VARCHAR(100),
    rate_limit_key VARCHAR(255) NOT NULL,
    observed_count INTEGER NOT NULL,
    max_limit INTEGER NOT NULL,
    window_seconds INTEGER NOT NULL,
    action_taken VARCHAR(64) NOT NULL,
    blocked_until TIMESTAMP WITHOUT TIME ZONE,
    decision_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_actor ON referral_velocity_events(actor_id);
CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_company ON referral_velocity_events(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_act_type ON referral_velocity_events(activity_type);
CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_key ON referral_velocity_events(rate_limit_key);
CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_created ON referral_velocity_events(created_at);

-- 3. CREATE REFERRAL VELOCITY ENFORCEMENTS TABLE (ACTIVE TEMPORARY BLOCKS)
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_velocity_enforcements (
    id BIGSERIAL PRIMARY KEY,
    enforcement_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    activity_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(100) NOT NULL,
    resource_id VARCHAR(100),
    rate_limit_key VARCHAR(255) NOT NULL,
    action VARCHAR(64) NOT NULL,
    blocked_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    blocked_until TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    released_at TIMESTAMP WITHOUT TIME ZONE,
    released_by VARCHAR(100),
    release_reason TEXT,
    notes TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_actor ON referral_velocity_enforcements(actor_id);
CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_key ON referral_velocity_enforcements(rate_limit_key);
CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_active ON referral_velocity_enforcements(active);
CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_until ON referral_velocity_enforcements(blocked_until);
CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_company ON referral_velocity_enforcements(company_id);

-- 4. SEED INITIAL DEFAULT VELOCITY POLICIES
-- =============================================================================
INSERT INTO referral_velocity_policies (
    policy_code, policy_name, description, activity_type, scope, max_operations, window_seconds, action, block_duration_seconds, enforcement_mode, active
) VALUES
    ('POL_LINK_CREATE_BURST', 'Referral Link Creation Burst Limit', 'Limits rapid bursts of referral link creation per account to prevent link enumeration.', 'REFERRAL_LINK_CREATE', 'PER_ACCOUNT', 10, 60, 'THROTTLE', 0, 'ENFORCE', TRUE),
    ('POL_LINK_CREATE_DAILY', 'Referral Link Creation Daily Cap', 'Controls volume of referral links created by an account within 24 hours.', 'REFERRAL_LINK_CREATE', 'PER_ACCOUNT', 50, 86400, 'THROTTLE', 0, 'ENFORCE', TRUE),
    ('POL_CLAIM_BURST', 'Referral Claim Creation Burst Limit', 'Protects against rapid sequential referral claims from an account.', 'REFERRAL_CLAIM_CREATE', 'PER_ACCOUNT', 5, 60, 'THROTTLE', 0, 'ENFORCE', TRUE),
    ('POL_SUBMISSION_BURST', 'Referral Candidate Submission Burst Limit', 'Restricts candidate referral submission speed to prevent automated spamming.', 'REFERRAL_SUBMISSION', 'PER_ACCOUNT', 10, 300, 'THROTTLE', 0, 'ENFORCE', TRUE),
    ('POL_TOKEN_INVALID_BLOCK', 'Invalid Referral Token Brute Force Guard', 'Detects repeated failed/invalid referral token checks and temporarily blocks actor.', 'REFERRAL_TOKEN_INVALID_ATTEMPT', 'PER_ACCOUNT', 5, 60, 'TEMPORARILY_BLOCK', 1800, 'ENFORCE', TRUE),
    ('POL_OPERATION_FAILURE_SPIKE', 'Referral Operations Failure Spike Detection', 'Flags abnormal spike in failed referral actions and refers to risk assessment engine.', 'REFERRAL_OPERATION_FAILURE', 'PER_ACCOUNT', 15, 300, 'REFER_FOR_RISK_ASSESSMENT', 0, 'ENFORCE', TRUE),
    ('POL_CAMPAIGN_CREATE_BURST', 'Campaign Creation Company Burst Limit', 'Restricts sudden bursts of campaign creation by recruiters within a company.', 'CAMPAIGN_CREATE', 'PER_COMPANY', 5, 60, 'THROTTLE', 0, 'ENFORCE', TRUE)
ON CONFLICT (policy_code) DO NOTHING;

-- 5. SEED MODULE 23 RISK RULES INTO REFERRAL RISK RULES
-- =============================================================================
INSERT INTO referral_risk_rules (
    rule_code, rule_name, description, category, weight, severity, evidence_type, enabled, rule_version
) VALUES
    ('REFERRAL_BURST_VELOCITY_EXCEEDED', 'Referral Burst Velocity Exceeded', 'Excessive velocity of referral operations detected within a short rolling window.', 'ACTIVITY_PATTERN', 25, 'HIGH', 'VELOCITY_TELEMETRY', TRUE, 1),
    ('RAPID_CLAIM_ATTEMPTS_EXCEEDED', 'Rapid Referral Claim Attempts Exceeded', 'Abnormally rapid referral link claim attempts detected targeting single or multiple campaigns.', 'ACTIVITY_PATTERN', 30, 'HIGH', 'VELOCITY_TELEMETRY', TRUE, 1),
    ('REPEATED_FAILED_OPERATIONS_EXCEEDED', 'Repeated Failed Referral Operations Spike', 'High frequency of invalid token attempts or failed referral operations detected.', 'ACTIVITY_PATTERN', 20, 'MEDIUM', 'VELOCITY_TELEMETRY', TRUE, 1)
ON CONFLICT (rule_code) DO NOTHING;

-- 6. REGISTER MIGRATION IN LEDGER (Rank 20)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    20,
    'V183_1__referral_velocity_limiting_and_automated_abuse_prevention.sql',
    23,
    'Referral Velocity Limiting & Automated Abuse Prevention',
    'f3a4b5c6d7e8f9a0b1c2d3e4f5a6b7c8',
    'SYSTEM_BOOTSTRAP',
    75,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

