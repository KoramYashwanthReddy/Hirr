-- Module 28: Company Verification Security, Privacy, Rate Limiting & Data Retention
-- PostgreSQL 18.4 Migration Script

CREATE INDEX IF NOT EXISTS idx_verif_job_completed_at ON verification_background_jobs (status, completed_at);
CREATE INDEX IF NOT EXISTS idx_verif_job_dead_letter ON verification_background_jobs (status, updated_at);
CREATE INDEX IF NOT EXISTS idx_verif_sync_status_created ON company_verification_sync_events (status, created_at);
CREATE INDEX IF NOT EXISTS idx_verif_doc_quarantine ON verification_documents (validation_status, uploaded_at);
