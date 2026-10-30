-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V113.1
-- DOMAIN: RECRUITMENT_FAIR_HIRING
-- DESCRIPTION: Module 49 - Fair Hiring Mode: Blind Screening & Structured Bias Guardrails
-- AUTHOR: HirrApp Recruitment Engineering Team
-- ============================================================================

CREATE TABLE IF NOT EXISTS fair_hiring_configurations (
    id BIGSERIAL PRIMARY KEY,
    job_id BIGINT,
    company_id BIGINT NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    masked_stages VARCHAR(255) NOT NULL DEFAULT 'APPLIED,SCREENING,SHORTLISTED',
    masked_fields VARCHAR(255) NOT NULL DEFAULT 'NAME,PHOTO,EMAIL,PHONE,LOCATION,RESUME_DIRECT_DOWNLOAD',
    unmasked_roles VARCHAR(255) NOT NULL DEFAULT 'ROLE_COMPANY_ADMIN,ROLE_SUPER_ADMIN',
    evaluation_required_before_reveal BOOLEAN NOT NULL DEFAULT TRUE,
    reveal_permitted_stages VARCHAR(255) NOT NULL DEFAULT 'INTERVIEW,OFFER,HIRED',
    require_structured_criteria BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_by_user_id BIGINT,
    updated_by_user_id BIGINT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fair_hiring_config_job FOREIGN KEY (job_id) REFERENCES job_postings(id) ON DELETE CASCADE,
    CONSTRAINT fk_fair_hiring_config_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE UNIQUE INDEX IF NOT EXISTS uq_fair_hiring_config_job
    ON fair_hiring_configurations(job_id) WHERE job_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_fair_hiring_config_comp
    ON fair_hiring_configurations(company_id);

CREATE TABLE IF NOT EXISTS fair_hiring_reveal_events (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    revealed_by_user_id BIGINT,
    revealed_by_email VARCHAR(150),
    revealed_at_stage VARCHAR(50) NOT NULL,
    reason TEXT NOT NULL,
    revealed_fields VARCHAR(255) NOT NULL DEFAULT 'ALL',
    revealed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fair_hiring_reveal_app FOREIGN KEY (application_id) REFERENCES job_applications(id) ON DELETE CASCADE,
    CONSTRAINT fk_fair_hiring_reveal_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_fair_hiring_reveal_app
    ON fair_hiring_reveal_events(application_id, revealed_at DESC);

CREATE INDEX IF NOT EXISTS idx_fair_hiring_reveal_comp
    ON fair_hiring_reveal_events(company_id);

CREATE TABLE IF NOT EXISTS fair_hiring_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    job_id BIGINT,
    application_id BIGINT,
    actor_user_id BIGINT,
    actor_email VARCHAR(150),
    action_type VARCHAR(50) NOT NULL,
    details TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_fair_hiring_audit_comp FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_fair_hiring_audit_comp
    ON fair_hiring_audit_logs(company_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_fair_hiring_audit_job
    ON fair_hiring_audit_logs(job_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_fair_hiring_audit_app
    ON fair_hiring_audit_logs(application_id, created_at DESC);

COMMENT ON TABLE fair_hiring_configurations IS 'Fair hiring and blind screening policies per job or company tenant';
COMMENT ON TABLE fair_hiring_reveal_events IS 'Immutable audit records of authorized candidate reveal actions';
COMMENT ON TABLE fair_hiring_audit_logs IS 'Operational audit logs for Fair Hiring configuration changes, views, and security checks';
