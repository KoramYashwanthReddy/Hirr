-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V86.1
-- DOMAIN: JOBS_SEO_SHARING_AND_SYNDICATION
-- DESCRIPTION: Module 31 - Shareable URLs, SEO Metadata, Sitemap & External Syndication
-- AUTHOR: HirrApp Architecture & Database Engineering Team
-- ============================================================================

-- 1. Create table for External Job Syndication Publications
CREATE TABLE IF NOT EXISTS job_syndication_publications (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT NOT NULL,
    company_id BIGINT,
    provider VARCHAR(64) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    external_job_id VARCHAR(255),
    external_url VARCHAR(1000),
    feed_export_count INT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 5,
    last_synced_at TIMESTAMP WITH TIME ZONE,
    last_attempt_at TIMESTAMP WITH TIME ZONE,
    next_retry_at TIMESTAMP WITH TIME ZONE,
    error_message TEXT,
    payload_snapshot_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_job_syndication_provider UNIQUE (job_id, provider)
);

CREATE INDEX IF NOT EXISTS idx_job_syndication_job_id ON job_syndication_publications(job_id);
CREATE INDEX IF NOT EXISTS idx_job_syndication_company_id ON job_syndication_publications(company_id);
CREATE INDEX IF NOT EXISTS idx_job_syndication_provider_status ON job_syndication_publications(provider, status);
CREATE INDEX IF NOT EXISTS idx_job_syndication_created_at ON job_syndication_publications(created_at DESC);
