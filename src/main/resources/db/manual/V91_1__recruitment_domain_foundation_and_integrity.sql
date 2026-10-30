-- ==============================================================================
-- HIRRAPP RECRUITMENT DOMAIN FOUNDATION & INTEGRITY MIGRATION: MODULE 11
-- File: V91_1__recruitment_domain_foundation_and_integrity.sql
-- Description: Establishes recruitment domain foundation, fixes tenant isolation
--              gaps (AUD-RISK-005), creates job_offers domain table (AUD-RISK-001),
--              enforces optimistic concurrency locking (@Version), and adds active
--              application uniqueness and cooling-off integrity constraints (AUD-RISK-004).
-- ==============================================================================

-- 1. REMEDIATE AUD-RISK-005: ADD COMPANY_ID AND VERSION TO INTERVIEWS
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS company_id BIGINT;
ALTER TABLE interviews ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1;

-- Backfill company_id from job_applications where available
DO $$
BEGIN
    UPDATE interviews i
    SET company_id = ja.company_id
    FROM job_applications ja
    WHERE i.application_id = ja.id
      AND i.company_id IS NULL
      AND ja.company_id IS NOT NULL;
END $$;

-- Add foreign key constraint for company_id on interviews
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_interviews_company'
    ) THEN
        ALTER TABLE interviews
            ADD CONSTRAINT fk_interviews_company
            FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE;
    END IF;
END $$;

-- Indexes for tenant-isolated interview queries
CREATE INDEX IF NOT EXISTS idx_interviews_company_id ON interviews(company_id);
CREATE INDEX IF NOT EXISTS idx_interviews_comp_status ON interviews(company_id, status);
CREATE INDEX IF NOT EXISTS idx_interviews_comp_scheduled ON interviews(company_id, scheduled_at);
CREATE INDEX IF NOT EXISTS idx_interviews_comp_app_id ON interviews(company_id, application_id);

-- 2. REMEDIATE AUD-RISK-001: CREATE JOB_OFFERS TABLE & SUPPORTING TABLES
CREATE TABLE IF NOT EXISTS job_offers (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    job_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL DEFAULT 'DRAFT',
    base_salary NUMERIC(15, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    variable_compensation NUMERIC(15, 2) DEFAULT 0.00,
    equity_grant_details VARCHAR(1000),
    sign_on_bonus NUMERIC(15, 2) DEFAULT 0.00,
    benefits_summary TEXT,
    special_conditions TEXT,
    offer_letter_document_id BIGINT,
    extended_at TIMESTAMP WITHOUT TIME ZONE,
    expiration_date TIMESTAMP WITHOUT TIME ZONE,
    decision_date TIMESTAMP WITHOUT TIME ZONE,
    created_by_user_id BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_job_offers_application FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_job_offers_creator FOREIGN KEY (created_by_user_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT chk_job_offers_base_salary_non_negative CHECK (base_salary >= 0),
    CONSTRAINT chk_job_offers_var_comp_non_negative CHECK (variable_compensation IS NULL OR variable_compensation >= 0),
    CONSTRAINT chk_job_offers_sign_on_non_negative CHECK (sign_on_bonus IS NULL OR sign_on_bonus >= 0)
);

CREATE INDEX IF NOT EXISTS idx_job_offers_app_id ON job_offers(application_id);
CREATE INDEX IF NOT EXISTS idx_job_offers_job_id ON job_offers(job_id);
CREATE INDEX IF NOT EXISTS idx_job_offers_company_id ON job_offers(company_id);
CREATE INDEX IF NOT EXISTS idx_job_offers_candidate_id ON job_offers(candidate_id);
CREATE INDEX IF NOT EXISTS idx_job_offers_comp_status ON job_offers(company_id, status);
CREATE INDEX IF NOT EXISTS idx_job_offers_comp_exp ON job_offers(company_id, expiration_date);

-- Supporting table for detailed offer terms (breakdown of compensation and allowances)
CREATE TABLE IF NOT EXISTS offer_terms (
    id BIGSERIAL PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    term_category VARCHAR(50) NOT NULL,
    term_key VARCHAR(100) NOT NULL,
    term_value TEXT NOT NULL,
    is_taxable BOOLEAN DEFAULT TRUE,
    display_order INT DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_offer_terms_offer FOREIGN KEY (offer_id) REFERENCES job_offers(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_offer_terms_offer_id ON offer_terms(offer_id);

-- Supporting table for offer negotiations history
CREATE TABLE IF NOT EXISTS offer_negotiations (
    id BIGSERIAL PRIMARY KEY,
    offer_id BIGINT NOT NULL,
    round_number INT NOT NULL DEFAULT 1,
    counter_base_salary NUMERIC(15, 2),
    counter_currency VARCHAR(10),
    candidate_notes TEXT,
    employer_response TEXT,
    status VARCHAR(40) NOT NULL DEFAULT 'PENDING_REVIEW',
    submitted_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_offer_neg_offer FOREIGN KEY (offer_id) REFERENCES job_offers(id) ON DELETE CASCADE,
    CONSTRAINT fk_offer_neg_user FOREIGN KEY (submitted_by_user_id) REFERENCES users(id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_offer_neg_offer_id ON offer_negotiations(offer_id);

-- 3. REMEDIATE OPTIMISTIC CONCURRENCY ON HIRING DECISIONS
ALTER TABLE hiring_decisions ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 1;

-- 4. REMEDIATE AUD-RISK-004: CONSTRAINTS & ACCELERATION INDEXES ON JOB_APPLICATIONS
-- Partial unique index ensuring at most one active application per candidate per job posting
-- (Statuses REJECTED, WITHDRAWN, HIRED, ARCHIVED allow subsequent applications per cooldown policy)
CREATE UNIQUE INDEX IF NOT EXISTS uk_active_job_application 
    ON job_applications (job_id, user_id) 
    WHERE status NOT IN ('REJECTED', 'WITHDRAWN', 'HIRED', 'ARCHIVED') 
      AND job_id IS NOT NULL 
      AND user_id IS NOT NULL;

-- Query acceleration index for 90-day cooldown enforcement (REC-001)
CREATE INDEX IF NOT EXISTS idx_job_applications_cooldown_check 
    ON job_applications (job_id, user_id, created_at DESC);

-- Tenant lookup acceleration for candidate & company combination
CREATE INDEX IF NOT EXISTS idx_job_applications_comp_user 
    ON job_applications (company_id, user_id);

