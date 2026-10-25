-- ============================================================
-- CAREERTRACK / HIRRAPP - MODULE 20 SCHEMA MIGRATION
-- V67_1: Candidate Profile and Resume Management Hardening
-- ============================================================

-- 1. Extend user_documents with versioning, soft-deactivation, and scan status
ALTER TABLE user_documents ADD COLUMN IF NOT EXISTS version INT NOT NULL DEFAULT 1;
ALTER TABLE user_documents ADD COLUMN IF NOT EXISTS is_active BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE user_documents ADD COLUMN IF NOT EXISTS scan_status VARCHAR(50) NOT NULL DEFAULT 'UNSCANNED';
ALTER TABLE user_documents ADD COLUMN IF NOT EXISTS parent_document_id BIGINT;

-- Foreign key self-reference for document version lineage
DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_user_documents_parent'
    ) THEN
        ALTER TABLE user_documents 
        ADD CONSTRAINT fk_user_documents_parent 
        FOREIGN KEY (parent_document_id) REFERENCES user_documents(id) ON DELETE SET NULL;
    END IF;
END $$;

-- Indexes for versioning and active resume lookups
CREATE INDEX IF NOT EXISTS idx_user_documents_parent ON user_documents (parent_document_id);
CREATE INDEX IF NOT EXISTS idx_user_documents_active ON user_documents (user_id, is_active);
CREATE INDEX IF NOT EXISTS idx_user_documents_candidate_primary ON user_documents (user_id, is_primary, is_active);

-- 2. Link job_applications to immutable resume document references
ALTER TABLE job_applications ADD COLUMN IF NOT EXISTS resume_document_id BIGINT;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_constraint WHERE conname = 'fk_job_applications_resume_doc'
    ) THEN
        ALTER TABLE job_applications 
        ADD CONSTRAINT fk_job_applications_resume_doc 
        FOREIGN KEY (resume_document_id) REFERENCES user_documents(id) ON DELETE SET NULL;
    END IF;
END $$;

CREATE INDEX IF NOT EXISTS idx_job_applications_resume_doc ON job_applications (resume_document_id);
