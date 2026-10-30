-- ============================================================================
-- HIRRAPP DATABASE MIGRATION V89.1
-- DOMAIN: JOB_MANAGEMENT
-- DESCRIPTION: Module 02 - Unified Job Benefits and Custom Metadata Fields
-- AUTHOR: HirrApp Engineering Team
-- ============================================================================

ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS benefits VARCHAR(2000);
ALTER TABLE job_postings ADD COLUMN IF NOT EXISTS custom_fields TEXT;

