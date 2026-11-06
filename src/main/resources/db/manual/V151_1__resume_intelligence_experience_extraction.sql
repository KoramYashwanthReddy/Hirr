-- ============================================================================
-- V151_1: Resume Intelligence Module 08 - Employment History & Career Record Extraction
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_experience_extractions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL,
    records_count INT NOT NULL DEFAULT 0,
    complete_records_count INT NOT NULL DEFAULT 0,
    missing_fields_count INT NOT NULL DEFAULT 0,
    ambiguous_dates_count INT NOT NULL DEFAULT 0,
    records_json TEXT,
    warnings TEXT,
    duration_ms BIGINT DEFAULT 0,
    extracted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_experience_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_experience_candidate ON resume_experience_extractions(candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_experience_document ON resume_experience_extractions(document_id);
CREATE INDEX IF NOT EXISTS idx_resume_experience_status ON resume_experience_extractions(status);

