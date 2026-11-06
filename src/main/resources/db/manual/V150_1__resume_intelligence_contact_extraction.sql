-- ==============================================================================
-- V150_1__resume_intelligence_contact_extraction.sql
-- Module 07: Candidate Contact & Personal Information Extraction
-- HirrApp Enterprise Resume Intelligence & Profile Enrichment
-- ==============================================================================

CREATE TABLE IF NOT EXISTS resume_contact_extractions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL UNIQUE,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    full_name VARCHAR(150),
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    primary_email VARCHAR(255),
    additional_emails TEXT,
    primary_phone VARCHAR(50),
    phone_country_code VARCHAR(10),
    additional_phones TEXT,
    city VARCHAR(100),
    state_or_region VARCHAR(100),
    country VARCHAR(100),
    postal_code VARCHAR(30),
    formatted_location VARCHAR(255),
    linkedin_url VARCHAR(255),
    github_url VARCHAR(255),
    portfolio_url VARCHAR(255),
    website_url VARCHAR(255),
    additional_links TEXT,
    status VARCHAR(50) NOT NULL,
    fields_extracted_count INT NOT NULL DEFAULT 0,
    missing_fields TEXT,
    ambiguous_fields TEXT,
    evidence_json TEXT,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    extracted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_contact_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_contact_doc FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_contact_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_resume_contact_version ON resume_contact_extractions(resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_contact_candidate ON resume_contact_extractions(candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_contact_doc ON resume_contact_extractions(document_id);

