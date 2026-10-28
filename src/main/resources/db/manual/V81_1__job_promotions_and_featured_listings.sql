-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V81.1
-- DOMAIN: JOB_MANAGEMENT / BILLING_ENTITLEMENT
-- DESCRIPTION: Module 18 - Premium/Pro Job Features, Featured Listings & Promotion Controls
-- AUTHOR: HirrApp Database Engineering Team
-- ============================================================================

-- 1. Extend job_postings with featured and promotion tracking columns
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS is_featured BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS promotion_tier VARCHAR(50);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS promotion_expires_at TIMESTAMP WITHOUT TIME ZONE;

-- Index for high-performance featured job discovery and search ranking
CREATE INDEX IF NOT EXISTS idx_job_postings_featured_discovery
    ON job_postings (is_featured, status, approval_status)
    WHERE is_featured = TRUE;

-- 2. Create authoritative job_promotions table
CREATE TABLE IF NOT EXISTS job_promotions (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    account_type VARCHAR(30) NOT NULL DEFAULT 'INDIVIDUAL',
    user_id BIGINT,
    company_id BIGINT,
    promotion_tier VARCHAR(50) NOT NULL DEFAULT 'FEATURED',
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    scheduled_start_at TIMESTAMP WITHOUT TIME ZONE,
    activated_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    cancelled_at TIMESTAMP WITHOUT TIME ZONE,
    cancelled_by VARCHAR(150),
    cancel_reason VARCHAR(500),
    impressions_count INT NOT NULL DEFAULT 0,
    clicks_count INT NOT NULL DEFAULT 0,
    applications_count INT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(128),
    created_by VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT fk_job_promotions_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_promotions_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_promotions_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

-- Indexes for performance, scheduler sweeps, and tenant lookups
CREATE INDEX IF NOT EXISTS idx_job_promotions_job_status ON job_promotions (job_id, status);
CREATE INDEX IF NOT EXISTS idx_job_promotions_user_status ON job_promotions (user_id, status);
CREATE INDEX IF NOT EXISTS idx_job_promotions_company_status ON job_promotions (company_id, status);
CREATE INDEX IF NOT EXISTS idx_job_promotions_active_expires ON job_promotions (status, expires_at);
CREATE INDEX IF NOT EXISTS idx_job_promotions_scheduled_start ON job_promotions (status, scheduled_start_at);
CREATE INDEX IF NOT EXISTS idx_job_promotions_idempotency ON job_promotions (idempotency_key);
