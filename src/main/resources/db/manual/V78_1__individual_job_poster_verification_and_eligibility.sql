-- ==============================================================================
-- HIRRAPP JOBS DOMAIN MIGRATION: MODULE 09
-- File: V78_1__individual_job_poster_verification_and_eligibility.sql
-- Description: Individual Job Poster Verification, Eligibility Lifecycle States,
--              and Administrative Review Tracking.
-- ==============================================================================

CREATE TABLE IF NOT EXISTS individual_poster_verifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'NOT_REQUESTED',
    professional_title VARCHAR(150),
    organization_or_business_name VARCHAR(150),
    website_url VARCHAR(255),
    linkedin_url VARCHAR(255),
    verification_method VARCHAR(50),
    work_email VARCHAR(150),
    work_email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    identity_proof_reference VARCHAR(255),
    submission_notes VARCHAR(2000),
    rejection_reason VARCHAR(2000),
    admin_notes VARCHAR(2000),
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    reviewed_by_user_id BIGINT,
    reviewed_at TIMESTAMP WITHOUT TIME ZONE,
    expires_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_individual_poster_verifications_user UNIQUE (user_id),
    CONSTRAINT fk_individual_poster_verifications_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_individual_poster_verifications_status ON individual_poster_verifications(status);
CREATE INDEX IF NOT EXISTS idx_individual_poster_verifications_user_id ON individual_poster_verifications(user_id);
