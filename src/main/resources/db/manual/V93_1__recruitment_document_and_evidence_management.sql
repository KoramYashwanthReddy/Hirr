-- ==============================================================================
-- MODULE 19: RECRUITMENT DOCUMENT, RESUME & EVIDENCE MANAGEMENT
-- ==============================================================================

CREATE TABLE IF NOT EXISTS application_documents (
    id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES job_applications(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    user_document_id BIGINT REFERENCES user_documents(id) ON DELETE SET NULL,
    document_category VARCHAR(50) NOT NULL,
    original_filename VARCHAR(255) NOT NULL,
    storage_reference VARCHAR(500) NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    file_checksum VARCHAR(64),
    verification_status VARCHAR(50) NOT NULL DEFAULT 'UNVERIFIED',
    verified_by_user_id BIGINT REFERENCES users(id),
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    verification_notes VARCHAR(1000),
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_docs_app_id ON application_documents(application_id);
CREATE INDEX IF NOT EXISTS idx_app_docs_company_id ON application_documents(company_id);
CREATE INDEX IF NOT EXISTS idx_app_docs_candidate_id ON application_documents(candidate_id);
CREATE INDEX IF NOT EXISTS idx_app_docs_category ON application_documents(document_category);
CREATE INDEX IF NOT EXISTS idx_app_docs_verif_status ON application_documents(verification_status);

