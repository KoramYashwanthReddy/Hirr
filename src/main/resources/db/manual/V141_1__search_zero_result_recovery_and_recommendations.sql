-- V141_1__search_zero_result_recovery_and_recommendations.sql
-- HUSP Module 78: Zero-Result Recovery and Alternative Query Recommendations

CREATE TABLE IF NOT EXISTS search_recovery_audits (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT,
    company_id BIGINT,
    search_domain VARCHAR(32) NOT NULL DEFAULT 'JOB',
    original_query TEXT NOT NULL,
    result_count INT NOT NULL DEFAULT 0,
    classification VARCHAR(64) NOT NULL,
    recommendation_count INT NOT NULL DEFAULT 0,
    selected_recommendation_id VARCHAR(128),
    selected_category VARCHAR(64),
    applied_query TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    applied_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_search_recovery_audits_user ON search_recovery_audits(user_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_search_recovery_audits_company ON search_recovery_audits(company_id, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_search_recovery_audits_class ON search_recovery_audits(classification);

