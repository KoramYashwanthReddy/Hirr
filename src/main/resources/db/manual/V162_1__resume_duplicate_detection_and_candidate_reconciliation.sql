-- ====================================================================================
-- Migration: V162_1__resume_duplicate_detection_and_candidate_reconciliation.sql
-- Module 23: Resume Duplicate Detection & Candidate Record Reconciliation
-- ====================================================================================

CREATE TABLE IF NOT EXISTS duplicate_detection_cases (
    id BIGSERIAL PRIMARY KEY,
    category VARCHAR(50) NOT NULL,
    confidence_level VARCHAR(50) NOT NULL,
    confidence_score DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    source_candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    target_candidate_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    source_document_id BIGINT REFERENCES user_documents(id) ON DELETE SET NULL,
    target_document_id BIGINT REFERENCES user_documents(id) ON DELETE SET NULL,
    file_checksum VARCHAR(64),
    match_rationale TEXT NOT NULL,
    evidence_summary TEXT,
    review_status VARCHAR(50) NOT NULL DEFAULT 'PENDING_REVIEW',
    reviewed_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reviewed_at TIMESTAMP,
    review_notes TEXT,
    reconciliation_status VARCHAR(50) NOT NULL DEFAULT 'NOT_RECONCILED',
    reconciled_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    reconciled_at TIMESTAMP,
    reconciliation_notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dup_cases_source_cand ON duplicate_detection_cases(source_candidate_id);
CREATE INDEX IF NOT EXISTS idx_dup_cases_target_cand ON duplicate_detection_cases(target_candidate_id);
CREATE INDEX IF NOT EXISTS idx_dup_cases_source_doc ON duplicate_detection_cases(source_document_id);
CREATE INDEX IF NOT EXISTS idx_dup_cases_target_doc ON duplicate_detection_cases(target_document_id);
CREATE INDEX IF NOT EXISTS idx_dup_cases_checksum ON duplicate_detection_cases(file_checksum);
CREATE INDEX IF NOT EXISTS idx_dup_cases_review_status ON duplicate_detection_cases(review_status);
CREATE INDEX IF NOT EXISTS idx_dup_cases_category ON duplicate_detection_cases(category);

CREATE TABLE IF NOT EXISTS candidate_reconciliation_audits (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT REFERENCES duplicate_detection_cases(id) ON DELETE SET NULL,
    canonical_candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    merged_candidate_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    actor_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    details TEXT,
    reconciled_entities_count INTEGER DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cand_recon_canonical ON candidate_reconciliation_audits(canonical_candidate_id);
CREATE INDEX IF NOT EXISTS idx_cand_recon_merged ON candidate_reconciliation_audits(merged_candidate_id);
CREATE INDEX IF NOT EXISTS idx_cand_recon_case ON candidate_reconciliation_audits(case_id);

