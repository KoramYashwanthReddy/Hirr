-- ==============================================================================
-- HIRRAPP JOBS DOMAIN MIGRATION: MODULE 03
-- File: V76_1__jobs_domain_schema_and_data_integrity.sql
-- Description: Canonical Jobs Schema Enrichment, Individual Poster Support,
--              Temporal Lifecycle Timestamps, GitHub-Style Job Stars,
--              Job Posting Quota Ledger, and Foreign Key Integrity Constraints.
-- ==============================================================================

-- 1. ENRICH CANONICAL job_postings TABLE
-- Add individual user_id ownership, temporal lifecycle timestamps (published_at, expires_at),
-- and relax strict NOT NULL on company column to support individual job posters.
ALTER TABLE job_postings 
    ADD COLUMN IF NOT EXISTS user_id BIGINT,
    ADD COLUMN IF NOT EXISTS published_at TIMESTAMP WITHOUT TIME ZONE,
    ADD COLUMN IF NOT EXISTS expires_at TIMESTAMP WITHOUT TIME ZONE;

ALTER TABLE job_postings ALTER COLUMN company DROP NOT NULL;

-- Safe foreign keys for job_postings
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_postings_user'
    ) THEN
        ALTER TABLE job_postings 
            ADD CONSTRAINT fk_job_postings_user 
            FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_postings_company'
    ) THEN
        ALTER TABLE job_postings 
            ADD CONSTRAINT fk_job_postings_company 
            FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE SET NULL;
    END IF;
END $$;

-- Essential performance & filtering indexes for job_postings
CREATE INDEX IF NOT EXISTS idx_job_postings_user_id ON job_postings(user_id);
CREATE INDEX IF NOT EXISTS idx_job_postings_published_at ON job_postings(published_at DESC);
CREATE INDEX IF NOT EXISTS idx_job_postings_expires_at ON job_postings(expires_at);
CREATE INDEX IF NOT EXISTS idx_job_postings_status_published ON job_postings(status, published_at DESC);
CREATE INDEX IF NOT EXISTS idx_job_postings_user_status ON job_postings(user_id, status);

-- 2. GITHUB-STYLE JOB STARS TABLE
-- Replaces legacy likes/dislikes with authoritative stars (unique per user/job pair)
CREATE TABLE IF NOT EXISTS job_stars (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_stars_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_stars_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT uq_job_stars_user_job UNIQUE (user_id, job_id)
);

CREATE INDEX IF NOT EXISTS idx_job_stars_user_created ON job_stars(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_job_stars_job_id ON job_stars(job_id);

-- 3. INDIVIDUAL & COMPANY JOB POSTING QUOTAS TABLE
-- Supports Free (1 lifetime, max 1 active), Premium (5/mo, max 3 active), Pro (10/mo, max 7 active)
-- with optimistic locking and configurable 30-day listing durations.
CREATE TABLE IF NOT EXISTS job_posting_quotas (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    company_id BIGINT,
    account_type VARCHAR(30) NOT NULL DEFAULT 'INDIVIDUAL',
    plan_tier VARCHAR(50) NOT NULL DEFAULT 'FREE',
    billing_period_start TIMESTAMP WITHOUT TIME ZONE,
    billing_period_end TIMESTAMP WITHOUT TIME ZONE,
    total_posts_allocated INT NOT NULL DEFAULT 1,
    posts_consumed INT NOT NULL DEFAULT 0,
    max_active_jobs INT NOT NULL DEFAULT 1,
    active_jobs_count INT NOT NULL DEFAULT 0,
    listing_duration_days INT NOT NULL DEFAULT 30,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_job_posting_quotas_user_period UNIQUE (user_id, billing_period_start),
    CONSTRAINT fk_job_posting_quotas_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_posting_quotas_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_job_posting_quotas_user ON job_posting_quotas(user_id);
CREATE INDEX IF NOT EXISTS idx_job_posting_quotas_company ON job_posting_quotas(company_id);
CREATE INDEX IF NOT EXISTS idx_job_posting_quotas_period ON job_posting_quotas(billing_period_start, billing_period_end);
