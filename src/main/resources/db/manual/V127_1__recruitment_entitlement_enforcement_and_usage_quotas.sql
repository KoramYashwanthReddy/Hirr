-- ============================================================================
-- HirrApp Module 28: Recruitment Entitlement Enforcement & Usage Quotas
-- Authoritative Schema Definition for Usage Periods, Reservations, Ledger,
-- Idempotency Records, and Non-PII Enforcement Audits.
-- ============================================================================

-- 1. Recruitment Usage Periods Table
CREATE TABLE IF NOT EXISTS recruitment_usage_periods (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    period_start TIMESTAMPTZ NOT NULL,
    period_end TIMESTAMPTZ NOT NULL,
    quota_limit BIGINT NOT NULL DEFAULT 0,
    committed_usage BIGINT NOT NULL DEFAULT 0,
    active_reserved_usage BIGINT NOT NULL DEFAULT 0,
    version BIGINT DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_recruitment_usage_period UNIQUE (company_id, feature_key, period_start),
    CONSTRAINT chk_period_order CHECK (period_end > period_start),
    CONSTRAINT chk_positive_limit CHECK (quota_limit >= 0),
    CONSTRAINT chk_positive_committed CHECK (committed_usage >= 0),
    CONSTRAINT chk_positive_reserved CHECK (active_reserved_usage >= 0)
);

CREATE INDEX IF NOT EXISTS idx_usage_period_company_feat ON recruitment_usage_periods (company_id, feature_key);
CREATE INDEX IF NOT EXISTS idx_usage_period_end ON recruitment_usage_periods (period_end);

-- 2. Recruitment Quota Reservations Table
CREATE TABLE IF NOT EXISTS recruitment_quota_reservations (
    id BIGSERIAL PRIMARY KEY,
    reservation_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    idempotency_key VARCHAR(128),
    quantity BIGINT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'RESERVED',
    period_id BIGINT REFERENCES recruitment_usage_periods(id) ON DELETE SET NULL,
    expires_at TIMESTAMPTZ NOT NULL,
    committed_at TIMESTAMPTZ,
    released_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    metadata_json TEXT,
    CONSTRAINT uk_recruitment_reservation_company_idempotency UNIQUE (company_id, idempotency_key),
    CONSTRAINT chk_res_quantity CHECK (quantity > 0)
);

CREATE INDEX IF NOT EXISTS idx_quota_res_company_feat ON recruitment_quota_reservations (company_id, feature_key);
CREATE INDEX IF NOT EXISTS idx_quota_res_status_expires ON recruitment_quota_reservations (status, expires_at);
CREATE INDEX IF NOT EXISTS idx_quota_res_idempotency ON recruitment_quota_reservations (idempotency_key);

-- 3. Recruitment Usage Ledger Table (Append-Only)
CREATE TABLE IF NOT EXISTS recruitment_usage_ledgers (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    feature_key VARCHAR(100) NOT NULL,
    period_id BIGINT NOT NULL,
    reservation_id VARCHAR(64),
    delta_units BIGINT NOT NULL,
    balance_after BIGINT NOT NULL,
    action VARCHAR(32) NOT NULL,
    idempotency_key VARCHAR(128),
    reason VARCHAR(255),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_usage_ledger_company_feat ON recruitment_usage_ledgers (company_id, feature_key);
CREATE INDEX IF NOT EXISTS idx_usage_ledger_created ON recruitment_usage_ledgers (created_at);

-- 4. Recruitment Idempotency Records Table
CREATE TABLE IF NOT EXISTS recruitment_idempotency_records (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    operation VARCHAR(64) NOT NULL,
    request_hash VARCHAR(64) NOT NULL,
    response_status INT NOT NULL,
    response_body TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_recruitment_idempotency UNIQUE (company_id, idempotency_key, operation)
);

CREATE INDEX IF NOT EXISTS idx_recruitment_idempotency_lookup ON recruitment_idempotency_records (company_id, idempotency_key, operation);

-- 5. Recruitment Enforcement Audits Table (Zero Sensitive PII)
CREATE TABLE IF NOT EXISTS recruitment_enforcement_audits (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    user_id BIGINT,
    masked_user_email VARCHAR(128),
    feature_key VARCHAR(100) NOT NULL,
    decision VARCHAR(32) NOT NULL,
    reason_code VARCHAR(64) NOT NULL,
    requested_units BIGINT,
    remaining_units BIGINT,
    correlation_id VARCHAR(64),
    client_ip VARCHAR(45),
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_enforcement_audit_company ON recruitment_enforcement_audits (company_id);
CREATE INDEX IF NOT EXISTS idx_enforcement_audit_eval_at ON recruitment_enforcement_audits (evaluated_at);
CREATE INDEX IF NOT EXISTS idx_enforcement_audit_corr_id ON recruitment_enforcement_audits (correlation_id);

