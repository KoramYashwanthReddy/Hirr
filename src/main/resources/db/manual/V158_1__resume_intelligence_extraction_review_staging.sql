-- ============================================================================
-- V158_1: Resume Intelligence Module 15 - Extraction Staging, Candidate Review & Approval Workflow
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_extraction_stagings (
    id BIGSERIAL PRIMARY KEY,
    staging_key VARCHAR(64) NOT NULL UNIQUE,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW',
    revision_number INT NOT NULL DEFAULT 1,
    raw_extracted_json TEXT NOT NULL,
    candidate_edited_json TEXT,
    approved_data_json TEXT,
    conflict_summary_json TEXT,
    rejection_reason VARCHAR(1000),
    reviewed_by_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    approved_by_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    submitted_at TIMESTAMP WITHOUT TIME ZONE,
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    superseded_at TIMESTAMP WITHOUT TIME ZONE,
    CONSTRAINT uk_staging_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_staging_candidate ON resume_extraction_stagings(candidate_id);
CREATE INDEX IF NOT EXISTS idx_staging_document ON resume_extraction_stagings(document_id);
CREATE INDEX IF NOT EXISTS idx_staging_version ON resume_extraction_stagings(resume_version_id);
CREATE INDEX IF NOT EXISTS idx_staging_status ON resume_extraction_stagings(status);
CREATE INDEX IF NOT EXISTS idx_staging_key ON resume_extraction_stagings(staging_key);

CREATE TABLE IF NOT EXISTS resume_review_audit_events (
    id BIGSERIAL PRIMARY KEY,
    staging_id BIGINT NOT NULL REFERENCES resume_extraction_stagings(id) ON DELETE CASCADE,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    actor_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action_type VARCHAR(50) NOT NULL,
    revision_number INT NOT NULL,
    field_identifier VARCHAR(100),
    previous_value TEXT,
    new_value TEXT,
    notes VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_staging ON resume_review_audit_events(staging_id);
CREATE INDEX IF NOT EXISTS idx_audit_actor ON resume_review_audit_events(actor_id);
CREATE INDEX IF NOT EXISTS idx_audit_action ON resume_review_audit_events(action_type);
CREATE INDEX IF NOT EXISTS idx_audit_created ON resume_review_audit_events(created_at);

