-- ==============================================================================
-- HIRRAPP JOBS DOMAIN MIGRATION: MODULE 04
-- File: V90_1__job_database_integrity_and_tenant_security.sql
-- Description: Database Schema Integrity, Foreign Keys, Non-Negative Constraints,
--              Compound Tenant Isolation Indexes, and Performance Optimization.
-- ==============================================================================

-- 1. FOREIGN KEY INTEGRITY FOR TAXONOMY AND LOCATION REFERENCES
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_postings_category'
    ) THEN
        ALTER TABLE job_postings 
            ADD CONSTRAINT fk_job_postings_category 
            FOREIGN KEY (category_id) REFERENCES job_categories(id) ON DELETE SET NULL;
    END IF;

    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_postings_location'
    ) THEN
        ALTER TABLE job_postings 
            ADD CONSTRAINT fk_job_postings_location 
            FOREIGN KEY (location_id) REFERENCES location_references(id) ON DELETE SET NULL;
    END IF;
END $$;

-- 2. NON-NEGATIVE DATA INTEGRITY CONSTRAINTS
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'chk_job_postings_counts_non_negative'
    ) THEN
        ALTER TABLE job_postings
            ADD CONSTRAINT chk_job_postings_counts_non_negative
            CHECK (
                COALESCE(applications_count, 0) >= 0 AND
                COALESCE(views_count, 0) >= 0 AND
                COALESCE(saved_count, 0) >= 0
            );
    END IF;
END $$;

-- 3. COMPOUND TENANT ISOLATION & QUERY ACCELERATION INDEXES
CREATE INDEX IF NOT EXISTS idx_job_postings_comp_id_status ON job_postings (company_id, id, status);
CREATE INDEX IF NOT EXISTS idx_job_postings_user_id_status ON job_postings (user_id, id, status);
CREATE INDEX IF NOT EXISTS idx_job_postings_tenant_recruiter ON job_postings (company_id, assigned_recruiter_id, status);

