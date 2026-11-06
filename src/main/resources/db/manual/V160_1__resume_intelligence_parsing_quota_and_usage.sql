-- ====================================================================================
-- MODULE 17 — SUBSCRIPTION ENTITLEMENTS, PARSING QUOTAS & USAGE ACCOUNTING
-- Migration Script: V160_1__resume_intelligence_parsing_quota_and_usage.sql
-- ====================================================================================

-- 1. Ensure Default System Quota Policy for Resume Parsing
INSERT INTO billing_quota_policies (
    metric_key, feature_key, limit_type, limit_quantity, measurement_unit, 
    billing_period, enforcement_mode, warning_threshold_percent, status
)
SELECT 'resume_parses', 'RESUME_PARSING', 'COUNT', 1.0000, 'parses', 
       'MONTHLY', 'RESERVATION', 100.00, 'ACTIVE'
WHERE NOT EXISTS (
    SELECT 1 FROM billing_quota_policies 
    WHERE metric_key = 'resume_parses' AND plan_id IS NULL AND billing_account_id IS NULL
);

-- 2. Resume Parsing Quota Ledgers Table
CREATE TABLE IF NOT EXISTS resume_parsing_quota_ledgers (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    billing_account_id BIGINT REFERENCES billing_accounts(id) ON DELETE SET NULL,
    subscription_id BIGINT REFERENCES billing_subscriptions(id) ON DELETE SET NULL,
    plan_code VARCHAR(100) NOT NULL DEFAULT 'FREE',
    period_start TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    period_end TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    allocated_quota INTEGER NOT NULL DEFAULT 1,
    consumed_count INTEGER NOT NULL DEFAULT 0,
    reserved_count INTEGER NOT NULL DEFAULT 0,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_resume_parsing_ledger_period UNIQUE (user_id, period_start, period_end)
);

CREATE INDEX IF NOT EXISTS idx_rp_ledger_user ON resume_parsing_quota_ledgers(user_id);
CREATE INDEX IF NOT EXISTS idx_rp_ledger_period ON resume_parsing_quota_ledgers(period_start, period_end);
CREATE INDEX IF NOT EXISTS idx_rp_ledger_active ON resume_parsing_quota_ledgers(user_id, is_active);

-- 3. Resume Parsing Usage Operations Ledger Table
CREATE TABLE IF NOT EXISTS resume_parsing_usage_operations (
    id BIGSERIAL PRIMARY KEY,
    ledger_id BIGINT NOT NULL REFERENCES resume_parsing_quota_ledgers(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    resume_version_id BIGINT REFERENCES resume_versions(id) ON DELETE SET NULL,
    job_key VARCHAR(64),
    idempotency_key VARCHAR(120) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL DEFAULT 'RESERVED',
    quantity INTEGER NOT NULL DEFAULT 1,
    operation_type VARCHAR(50) NOT NULL DEFAULT 'STANDARD_PARSE',
    reason VARCHAR(255),
    reserved_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    settled_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_rp_usage_user ON resume_parsing_usage_operations(user_id);
CREATE INDEX IF NOT EXISTS idx_rp_usage_doc ON resume_parsing_usage_operations(document_id);
CREATE INDEX IF NOT EXISTS idx_rp_usage_status ON resume_parsing_usage_operations(status);
CREATE INDEX IF NOT EXISTS idx_rp_usage_job_key ON resume_parsing_usage_operations(job_key);

-- 4. Resume Parsing Quota Audit Events Table
CREATE TABLE IF NOT EXISTS resume_parsing_quota_audit_events (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    actor_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action_type VARCHAR(60) NOT NULL,
    operation_id BIGINT REFERENCES resume_parsing_usage_operations(id) ON DELETE SET NULL,
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_rp_audit_user ON resume_parsing_quota_audit_events(user_id);
CREATE INDEX IF NOT EXISTS idx_rp_audit_created ON resume_parsing_quota_audit_events(created_at DESC);

