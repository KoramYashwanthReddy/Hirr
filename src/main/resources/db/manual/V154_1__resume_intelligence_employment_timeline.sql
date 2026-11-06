-- ============================================================================
-- V154_1: Resume Intelligence Module 11 - Employment Timeline, Duration & Experience Intelligence
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_employment_timelines (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL,
    gross_duration_months INT NOT NULL DEFAULT 0,
    distinct_duration_months INT NOT NULL DEFAULT 0,
    roles_count INT NOT NULL DEFAULT 0,
    overlaps_count INT NOT NULL DEFAULT 0,
    gaps_count INT NOT NULL DEFAULT 0,
    excluded_roles_count INT NOT NULL DEFAULT 0,
    roles_timeline_json TEXT,
    overlaps_json TEXT,
    gaps_json TEXT,
    warnings TEXT,
    duration_ms BIGINT DEFAULT 0,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_timeline_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_timeline_version ON resume_employment_timelines(resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_timeline_candidate ON resume_employment_timelines(candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_timeline_document ON resume_employment_timelines(document_id);
CREATE INDEX IF NOT EXISTS idx_resume_timeline_status ON resume_employment_timelines(status);

