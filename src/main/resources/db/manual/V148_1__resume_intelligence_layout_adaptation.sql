-- ============================================================
-- CAREERTRACK / HIRRAPP - MODULE 05 SCHEMA MIGRATION
-- V148_1: Resume Format Compatibility & Layout Adaptation Engine
-- ============================================================

CREATE TABLE IF NOT EXISTS resume_layout_adaptations (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    layout_profile VARCHAR(50) NOT NULL,
    compatibility_status VARCHAR(50) NOT NULL,
    adapted_text TEXT,
    structural_blocks_json TEXT,
    stripped_headers_count INT NOT NULL DEFAULT 0,
    stripped_footers_count INT NOT NULL DEFAULT 0,
    warnings TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    adapted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_resume_layout_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_layout_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE,
    CONSTRAINT fk_resume_layout_user FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uq_resume_layout_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_layout_version ON resume_layout_adaptations (resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_layout_candidate ON resume_layout_adaptations (candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_layout_doc ON resume_layout_adaptations (document_id);

