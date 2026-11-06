-- ============================================================
-- CAREERTRACK / HIRRAPP - MODULE 06 SCHEMA MIGRATION
-- V149_1: Finite-State-Machine Resume Section Recognition
-- ============================================================

CREATE TABLE IF NOT EXISTS resume_section_recognitions (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    engine_version VARCHAR(50) NOT NULL DEFAULT '1.0.0',
    status VARCHAR(50) NOT NULL,
    sections_count INT NOT NULL DEFAULT 0,
    sections_detected VARCHAR(500),
    sections_json TEXT,
    unclassified_content TEXT,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    recognized_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_section_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_section_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_section_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_section_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_section_version ON resume_section_recognitions (resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_section_candidate ON resume_section_recognitions (candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_section_doc ON resume_section_recognitions (document_id);

