-- Reconcile notification usage, feature flags, and subscription projection tables from schema.sql

-- Module 28: Notification Entitlement Enforcement, Quota Management & Concurrency-Safe Usage Records
CREATE TABLE IF NOT EXISTS notification_usage_records (
    id BIGSERIAL PRIMARY KEY,
    tenant_id BIGINT NOT NULL,
    feature_key VARCHAR(64) NOT NULL,
    period_key VARCHAR(32) NOT NULL,
    quota_limit INT NOT NULL DEFAULT 0,
    consumed_count INT NOT NULL DEFAULT 0,
    reserved_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_notif_usage_tenant_feature_period UNIQUE (tenant_id, feature_key, period_key)
);

CREATE INDEX IF NOT EXISTS idx_notif_usage_tenant_period ON notification_usage_records (tenant_id, period_key);

CREATE TABLE IF NOT EXISTS notification_usage_reservations (
    id BIGSERIAL PRIMARY KEY,
    reservation_id VARCHAR(64) NOT NULL UNIQUE,
    tenant_id BIGINT NOT NULL,
    feature_key VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(255),
    status VARCHAR(32) NOT NULL,
    units INT NOT NULL DEFAULT 1,
    reserved_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolution_reason VARCHAR(255),
    CONSTRAINT uk_notif_usage_res_tenant_idemp UNIQUE (tenant_id, feature_key, idempotency_key)
);

CREATE INDEX IF NOT EXISTS idx_notif_usage_res_status_exp ON notification_usage_reservations (status, expires_at);

-- Module 29: Notification-side Subscription-Derived Eligibility Projection
CREATE TABLE IF NOT EXISTS notification_subscription_projections (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT,
    company_id BIGINT NOT NULL UNIQUE,
    plan_code VARCHAR(64) NOT NULL,
    plan_version INT DEFAULT 1,
    status VARCHAR(32) NOT NULL,
    subscription_active BOOLEAN NOT NULL DEFAULT true,
    current_period_start TIMESTAMP WITHOUT TIME ZONE,
    current_period_end TIMESTAMP WITHOUT TIME ZONE,
    cancel_effective_at TIMESTAMP WITHOUT TIME ZONE,
    entitled_features TEXT,
    last_applied_event_id VARCHAR(255),
    last_applied_event_timestamp TIMESTAMP WITHOUT TIME ZONE,
    last_applied_version BIGINT NOT NULL DEFAULT 1,
    last_reconciled_at TIMESTAMP WITHOUT TIME ZONE,
    reconciliation_status VARCHAR(32) NOT NULL DEFAULT 'IN_SYNC',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_notif_sub_proj_company UNIQUE (company_id)
);

CREATE INDEX IF NOT EXISTS idx_notif_sub_proj_status ON notification_subscription_projections (status);

CREATE INDEX IF NOT EXISTS idx_notif_sub_proj_reconciled ON notification_subscription_projections (last_reconciled_at);

-- Module 43: Feature Flags, Progressive Delivery, Tenant-Safe Rollouts & Emergency Controls
CREATE TABLE IF NOT EXISTS notification_feature_flags (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(120) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    description VARCHAR(500),
    category VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    default_enabled BOOLEAN NOT NULL DEFAULT FALSE,
    emergency_disabled BOOLEAN NOT NULL DEFAULT FALSE,
    rollout_percentage INT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    updated_by VARCHAR(100),
    change_reason VARCHAR(500)
);

CREATE INDEX IF NOT EXISTS idx_notif_ff_key ON notification_feature_flags (flag_key);

CREATE INDEX IF NOT EXISTS idx_notif_ff_status ON notification_feature_flags (status);

CREATE TABLE IF NOT EXISTS notification_tenant_flag_overrides (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(120) NOT NULL,
    tenant_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_by VARCHAR(100),
    reason VARCHAR(500),
    CONSTRAINT uk_notif_tenant_flag UNIQUE (flag_key, tenant_id)
);

CREATE INDEX IF NOT EXISTS idx_notif_tfo_tenant ON notification_tenant_flag_overrides (tenant_id);

CREATE INDEX IF NOT EXISTS idx_notif_tfo_flag ON notification_tenant_flag_overrides (flag_key);

CREATE TABLE IF NOT EXISTS notification_feature_flag_audits (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(120) NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    previous_state_json TEXT,
    new_state_json TEXT,
    reason VARCHAR(500),
    tenant_id BIGINT,
    correlation_id VARCHAR(120),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_ffa_key ON notification_feature_flag_audits (flag_key);

CREATE INDEX IF NOT EXISTS idx_notif_ffa_tenant ON notification_feature_flag_audits (tenant_id);

CREATE INDEX IF NOT EXISTS idx_notif_ffa_timestamp ON notification_feature_flag_audits (timestamp);
