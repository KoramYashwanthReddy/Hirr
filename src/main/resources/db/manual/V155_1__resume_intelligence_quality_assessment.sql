-- ============================================================================
-- V155_1: Resume Intelligence Module 12 - Resume Quality Assessment & Completeness Validation
-- ============================================================================

CREATE TABLE IF NOT EXISTS resume_quality_assessments (
    id BIGSERIAL PRIMARY KEY,
    resume_version_id BIGINT NOT NULL REFERENCES resume_versions(id) ON DELETE CASCADE,
    document_id BIGINT NOT NULL REFERENCES user_documents(id) ON DELETE CASCADE,
    candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    status VARCHAR(50) NOT NULL,
    overall_score INT NOT NULL DEFAULT 0,
    rule_set_version VARCHAR(20) NOT NULL DEFAULT 'v1.0',
    passed_rules_count INT NOT NULL DEFAULT 0,
    failed_rules_count INT NOT NULL DEFAULT 0,
    skipped_rules_count INT NOT NULL DEFAULT 0,
    total_issues_count INT NOT NULL DEFAULT 0,
    critical_issues_count INT NOT NULL DEFAULT 0,
    error_issues_count INT NOT NULL DEFAULT 0,
    warning_issues_count INT NOT NULL DEFAULT 0,
    info_issues_count INT NOT NULL DEFAULT 0,
    category_results_json TEXT,
    issues_json TEXT,
    recommendations_json TEXT,
    duration_ms BIGINT DEFAULT 0,
    calculated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_resume_quality_version UNIQUE (resume_version_id)
);

CREATE INDEX IF NOT EXISTS idx_resume_quality_version ON resume_quality_assessments(resume_version_id);
CREATE INDEX IF NOT EXISTS idx_resume_quality_candidate ON resume_quality_assessments(candidate_id);
CREATE INDEX IF NOT EXISTS idx_resume_quality_document ON resume_quality_assessments(document_id);
CREATE INDEX IF NOT EXISTS idx_resume_quality_status ON resume_quality_assessments(status);

