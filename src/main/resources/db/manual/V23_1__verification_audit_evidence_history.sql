-- ==============================================================================
-- Migration: V23_1__verification_audit_evidence_history.sql
-- Module 23: Verification Audit Trail & Evidence History Extension
-- Description: Extends verification_audit_events with categorization, before-and-after
--              change tracking, decision evidence snapshots, and performance indexes.
-- ==============================================================================

-- 1. Add category, field diff, and evidence snapshot columns to verification_audit_events
ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS event_category VARCHAR(50) DEFAULT 'GENERAL';

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS field_name VARCHAR(500);

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS previous_value TEXT;

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS new_value TEXT;

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS outcome VARCHAR(30) DEFAULT 'SUCCESS';

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS document_id BIGINT;

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS document_version INT;

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS document_checksum VARCHAR(64);

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS evidence_snapshot TEXT;

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS is_company_facing BOOLEAN DEFAULT TRUE;

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS ip_address VARCHAR(45);

ALTER TABLE IF EXISTS verification_audit_events
    ADD COLUMN IF NOT EXISTS user_agent VARCHAR(255);

-- 2. Add performance indexes for enterprise audit retrieval and timeline queries
CREATE INDEX IF NOT EXISTS idx_verif_audit_category
    ON verification_audit_events (verification_case_id, event_category);

CREATE INDEX IF NOT EXISTS idx_verif_audit_facing
    ON verification_audit_events (verification_case_id, is_company_facing);

CREATE INDEX IF NOT EXISTS idx_verif_audit_doc_id
    ON verification_audit_events (document_id);

CREATE INDEX IF NOT EXISTS idx_verif_audit_outcome
    ON verification_audit_events (outcome);
