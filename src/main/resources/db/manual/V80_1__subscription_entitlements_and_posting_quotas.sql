-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V80.1
-- DOMAIN: JOB_MANAGEMENT / BILLING_ENTITLEMENT
-- DESCRIPTION: Module 17 - Individual & Company Subscription Entitlements, Posting Quotas & Usage Metering Ledger
-- AUTHOR: HirrApp Database Engineering Team
-- ============================================================================

-- 1. Create company period unique index on job_posting_quotas if not exists
CREATE UNIQUE INDEX IF NOT EXISTS uq_job_posting_quotas_company_period
    ON job_posting_quotas (company_id, billing_period_start)
    WHERE company_id IS NOT NULL;

-- 2. Create authoritative, immutable usage metering ledger for job quota transactions
CREATE TABLE IF NOT EXISTS job_quota_usage_ledger (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    company_id BIGINT,
    job_id BIGINT,
    account_type VARCHAR(30) NOT NULL DEFAULT 'INDIVIDUAL',
    plan_tier VARCHAR(50) NOT NULL DEFAULT 'FREE',
    operation_type VARCHAR(50) NOT NULL,
    credit_delta INT NOT NULL DEFAULT 0,
    posts_consumed_after INT NOT NULL DEFAULT 0,
    active_jobs_after INT NOT NULL DEFAULT 0,
    billing_period_start TIMESTAMP WITHOUT TIME ZONE,
    billing_period_end TIMESTAMP WITHOUT TIME ZONE,
    idempotency_key VARCHAR(128),
    actor_username VARCHAR(150),
    workflow VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_quota_usage_ledger_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_quota_usage_ledger_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_user_period ON job_quota_usage_ledger (user_id, billing_period_start);
CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_company_period ON job_quota_usage_ledger (company_id, billing_period_start);
CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_job_id ON job_quota_usage_ledger (job_id);
CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_idempotency ON job_quota_usage_ledger (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_job_quota_ledger_created ON job_quota_usage_ledger (created_at DESC);
