-- ============================================================
-- CAREERTRACK / HIRRAPP - MODULE 04 SCHEMA MIGRATION
-- V147_1: Resume Intelligence Parsing Domain Model, Persistence & Versioning
-- ============================================================

-- 1. Resume Versions Table
CREATE TABLE IF NOT EXISTS resume_versions (
    id BIGSERIAL PRIMARY KEY,
    candidate_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    root_document_id BIGINT NOT NULL,
    version_number INT NOT NULL,
    is_current BOOLEAN NOT NULL DEFAULT FALSE,
    file_checksum VARCHAR(64),
    file_name VARCHAR(255) NOT NULL,
    file_size BIGINT NOT NULL,
    mime_type VARCHAR(100) NOT NULL,
    storage_reference VARCHAR(500) NOT NULL,
    processing_status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    provenance_type VARCHAR(50) NOT NULL DEFAULT 'INITIAL_UPLOAD',
    parent_version_id BIGINT,
    change_summary VARCHAR(500),
    opt_lock_version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_versions_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_versions_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_versions_parent FOREIGN KEY (parent_version_id) REFERENCES resume_versions(id) ON DELETE SET NULL,
    CONSTRAINT uq_resume_versions_root_version UNIQUE (root_document_id, version_number)
);

CREATE INDEX IF NOT EXISTS idx_resume_versions_candidate ON resume_versions (candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_versions_current ON resume_versions (candidate_id, is_current);
CREATE INDEX IF NOT EXISTS idx_resume_versions_root ON resume_versions (root_document_id, version_number);
CREATE INDEX IF NOT EXISTS idx_resume_versions_checksum ON resume_versions (candidate_id, file_checksum);
CREATE INDEX IF NOT EXISTS idx_resume_versions_doc_id ON resume_versions (document_id);

-- 2. Resume Extraction Results Table (Module 03 Integration)
CREATE TABLE IF NOT EXISTS resume_extraction_results (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    detected_format VARCHAR(20) NOT NULL,
    extraction_engine VARCHAR(100) NOT NULL,
    page_count INT NOT NULL DEFAULT 1,
    line_count INT NOT NULL DEFAULT 0,
    word_count INT NOT NULL DEFAULT 0,
    character_count INT NOT NULL DEFAULT 0,
    normalized_text TEXT,
    raw_text TEXT,
    warnings TEXT,
    failure_reason VARCHAR(1000),
    requires_ocr BOOLEAN NOT NULL DEFAULT FALSE,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_extraction_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_extraction_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_extraction_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_extraction_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_extraction_version ON resume_extraction_results (resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_extraction_candidate ON resume_extraction_results (candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_extraction_doc ON resume_extraction_results (document_id);

-- 3. Resume Parsing Results Table (Downstream Modules 06-12 Persistence Contract)
CREATE TABLE IF NOT EXISTS resume_parsing_results (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    parser_version VARCHAR(50) NOT NULL DEFAULT '1.0.0',
    schema_version VARCHAR(50) NOT NULL DEFAULT 'v1',
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    structured_payload TEXT,
    sections_detected VARCHAR(500),
    confidence_score NUMERIC(5,2),
    failure_reason VARCHAR(1000),
    parsed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_parsing_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_parsing_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_parsing_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_parsing_version ON resume_parsing_results (resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_parsing_candidate ON resume_parsing_results (candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_parsing_status ON resume_parsing_results (status);

-- 4. Resume Version Audit History Table
CREATE TABLE IF NOT EXISTS resume_version_audits (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT,
    document_id BIGINT,
    candidate_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    action VARCHAR(50) NOT NULL,
    details VARCHAR(1000),
    ip_address VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_audits_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_resume_audits_candidate ON resume_version_audits (candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_audits_version ON resume_version_audits (resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_audits_created ON resume_version_audits (created_at);

