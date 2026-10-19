-- ============================================================================
-- V46_1__recommendation_configuration_and_flags.sql
-- HirrApp Recommendation Engine — Module 04: Configuration & Feature Flag Management
-- ============================================================================

CREATE TABLE IF NOT EXISTS recommendation_configs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT UNIQUE,
    engine_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    jobs_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    similar_jobs_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    companies_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    people_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    candidates_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    skills_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    career_growth_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    hiring_actions_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    interview_prep_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    default_page_size INT NOT NULL DEFAULT 20,
    max_page_size INT NOT NULL DEFAULT 50,
    min_match_score INT NOT NULL DEFAULT 0,
    cache_ttl_minutes INT NOT NULL DEFAULT 60,
    refresh_interval_hours INT NOT NULL DEFAULT 24,
    updated_by VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_rec_configs_company FOREIGN KEY (company_id) REFERENCES companies(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_rec_configs_company ON recommendation_configs (company_id);
