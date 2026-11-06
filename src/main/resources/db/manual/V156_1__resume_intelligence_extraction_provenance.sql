-- ============================================================================
-- V156_1: Resume Intelligence Module 13 - Extraction Evidence, Confidence & Data Provenance
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_extraction_provenances (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL,
    methodology_version VARCHAR(20) NOT NULL DEFAULT 'v1.0',
    total_fields_count INT NOT NULL DEFAULT 0,
    fields_with_evidence_count INT NOT NULL DEFAULT 0,
    high_confidence_count INT NOT NULL DEFAULT 0,
    moderate_confidence_count INT NOT NULL DEFAULT 0,
    low_confidence_count INT NOT NULL DEFAULT 0,
    unassessed_count INT NOT NULL DEFAULT 0,
    requires_review_count INT NOT NULL DEFAULT 0,
    coverage_percentage NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    average_confidence_score NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    provenance_records_json TEXT,
    summary_stats_json TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_provenance_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_provenance_version ON resume_extraction_provenances(resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_provenance_candidate ON resume_extraction_provenances(candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_provenance_document ON resume_extraction_provenances(document_id);
CREATE INDEX IF NOT EXISTS idx_resume_provenance_status ON resume_extraction_provenances(status);

