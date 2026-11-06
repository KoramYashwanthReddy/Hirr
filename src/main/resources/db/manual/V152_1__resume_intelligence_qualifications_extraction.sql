-- V152_1__resume_intelligence_qualifications_extraction.sql
-- Module 09: Education, Certification, Project & Language Extraction Persistence Schema

CREATE TABLE IF NOT EXISTS resume_qualification_extractions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL UNIQUE,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL,
    status_display VARCHAR(255),
    education_count INT NOT NULL DEFAULT 0,
    certifications_count INT NOT NULL DEFAULT 0,
    projects_count INT NOT NULL DEFAULT 0,
    languages_count INT NOT NULL DEFAULT 0,
    education_json TEXT,
    certifications_json TEXT,
    projects_json TEXT,
    languages_json TEXT,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_resume_qualifications_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_qualifications_doc FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_qualifications_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_resume_qualifications_version ON resume_qualification_extractions (resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_qualifications_doc ON resume_qualification_extractions (document_id);
CREATE INDEX IF NOT EXISTS idx_resume_qualifications_candidate ON resume_qualification_extractions (candidate_id);

