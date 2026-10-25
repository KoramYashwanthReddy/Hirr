-- ==============================================================================
-- HIRRAPP MICROSERVICES MIGRATION: MODULE 19
-- File: V66_1__job_management_dynamic_form_engine.sql
-- Description: Dynamic Job Form Engine, versioned schemas, and job lifecycle indexes.
-- ==============================================================================

-- 1. Job Forms Table: Definitions for job-specific forms and reusable templates
CREATE TABLE IF NOT EXISTS job_forms (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    job_id BIGINT,
    name VARCHAR(150) NOT NULL,
    description VARCHAR(1000),
    is_template BOOLEAN NOT NULL DEFAULT FALSE,
    template_category VARCHAR(50),
    current_draft_version INT NOT NULL DEFAULT 1,
    published_version INT,
    created_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Job Form Versions Table: Immutable versioned snapshots of dynamic schemas
CREATE TABLE IF NOT EXISTS job_form_versions (
    id BIGSERIAL PRIMARY KEY,
    form_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    schema_json TEXT,
    published_at TIMESTAMP,
    published_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 3. Composite and Fast Query Indexes
CREATE INDEX IF NOT EXISTS idx_job_forms_company_id ON job_forms(company_id);
CREATE INDEX IF NOT EXISTS idx_job_forms_job_id ON job_forms(job_id);
CREATE INDEX IF NOT EXISTS idx_job_forms_is_template ON job_forms(is_template);

CREATE UNIQUE INDEX IF NOT EXISTS idx_job_form_versions_form_ver ON job_form_versions(form_id, version_number);
CREATE INDEX IF NOT EXISTS idx_job_form_versions_status ON job_form_versions(form_id, status);

CREATE INDEX IF NOT EXISTS idx_job_postings_company_status ON job_postings(company_id, status);
CREATE INDEX IF NOT EXISTS idx_job_postings_status_created ON job_postings(status, created_at);
