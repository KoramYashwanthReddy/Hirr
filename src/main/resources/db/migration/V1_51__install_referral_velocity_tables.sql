-- Install the referral velocity schema for databases that never ran historical db/manual/V183_1.
-- Existing installations retain their data; the statements are idempotent.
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

CREATE INDEX IF NOT EXISTS idx_ref_vel_pol_company_activity ON referral_velocity_policies(company_id, activity_type, active);
CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_company_created ON referral_velocity_events(company_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_ref_vel_evt_company_action ON referral_velocity_events(company_id, action_taken);
CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_company_actor ON referral_velocity_enforcements(company_id, actor_id, activity_type, active, blocked_until);
CREATE INDEX IF NOT EXISTS idx_ref_vel_enf_company_active ON referral_velocity_enforcements(company_id, active, blocked_at DESC, id DESC);

INSERT INTO referral_velocity_policies
    (policy_code, policy_name, activity_type, scope, max_operations, window_seconds, action, block_duration_seconds, enforcement_mode, active)
VALUES
    ('POL_LINK_CREATE_BURST', 'Referral link creation burst limit', 'REFERRAL_LINK_CREATE', 'PER_ACCOUNT', 10, 60, 'THROTTLE', 0, 'ENFORCE', TRUE),
    ('POL_CLAIM_BURST', 'Referral claim burst limit', 'REFERRAL_CLAIM_CREATE', 'PER_ACCOUNT', 5, 60, 'THROTTLE', 0, 'ENFORCE', TRUE),
    ('POL_SUBMISSION_BURST', 'Referral submission burst limit', 'REFERRAL_SUBMISSION', 'PER_ACCOUNT', 10, 300, 'THROTTLE', 0, 'ENFORCE', TRUE),
    ('POL_TOKEN_INVALID_BLOCK', 'Invalid token attempt block', 'REFERRAL_TOKEN_INVALID_ATTEMPT', 'PER_ACCOUNT', 5, 60, 'TEMPORARILY_BLOCK', 1800, 'ENFORCE', TRUE),
    ('POL_OPERATION_FAILURE_SPIKE', 'Referral failure spike monitor', 'REFERRAL_OPERATION_FAILURE', 'PER_ACCOUNT', 15, 300, 'REFER_FOR_RISK_ASSESSMENT', 0, 'ENFORCE', TRUE),
    ('POL_CAMPAIGN_CREATE_BURST', 'Campaign creation burst limit', 'CAMPAIGN_CREATE', 'PER_COMPANY', 5, 60, 'THROTTLE', 0, 'ENFORCE', TRUE)
ON CONFLICT (policy_code) DO NOTHING;
