-- ============================================================================
-- V159_1__resume_intelligence_profile_enrichment.sql
-- Module 16: Candidate Profile Auto-Enrichment, Conflict Resolution & Audit History
-- ============================================================================

-- 1. Profile Enrichment Operations Table
CREATE TABLE IF NOT EXISTS profile_enrichment_operations (
    id BIGSERIAL PRIMARY KEY,
    enrichment_key VARCHAR(64) NOT NULL UNIQUE,
    idempotency_key VARCHAR(100) NOT NULL UNIQUE,
    candidate_id BIGINT NOT NULL,
    staging_id BIGINT NOT NULL,
    resume_version_id BIGINT NOT NULL,
    document_id BIGINT NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'PENDING',
    fields_examined_count INT NOT NULL DEFAULT 0,
    fields_added_count INT NOT NULL DEFAULT 0,
    fields_updated_count INT NOT NULL DEFAULT 0,
    conflicts_count INT NOT NULL DEFAULT 0,
    duplicates_skipped_count INT NOT NULL DEFAULT 0,
    failures_count INT NOT NULL DEFAULT 0,
    error_message TEXT,
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_peo_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_peo_staging FOREIGN KEY (staging_id) REFERENCES resume_extraction_stagings(id) ON DELETE CASCADE,
    CONSTRAINT fk_peo_version FOREIGN KEY (resume_version_id) REFERENCES resume_versions(id) ON DELETE CASCADE,
    CONSTRAINT fk_peo_document FOREIGN KEY (document_id) REFERENCES user_documents(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_peo_candidate ON profile_enrichment_operations(candidate_id);
CREATE INDEX IF NOT EXISTS idx_peo_staging ON profile_enrichment_operations(staging_id);
CREATE INDEX IF NOT EXISTS idx_peo_status ON profile_enrichment_operations(status);
CREATE INDEX IF NOT EXISTS idx_peo_idempotency ON profile_enrichment_operations(idempotency_key);

-- 2. Profile Enrichment Field Changes Table
CREATE TABLE IF NOT EXISTS profile_enrichment_field_changes (
    id BIGSERIAL PRIMARY KEY,
    enrichment_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    section_name VARCHAR(60) NOT NULL,
    field_identifier VARCHAR(120) NOT NULL,
    previous_value TEXT,
    proposed_value TEXT,
    applied_value TEXT,
    change_type VARCHAR(50) NOT NULL,
    resolution_method VARCHAR(50) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pefc_enrichment FOREIGN KEY (enrichment_id) REFERENCES profile_enrichment_operations(id) ON DELETE CASCADE,
    CONSTRAINT fk_pefc_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_pefc_enrichment ON profile_enrichment_field_changes(enrichment_id);
CREATE INDEX IF NOT EXISTS idx_pefc_candidate ON profile_enrichment_field_changes(candidate_id);

-- 3. Profile Enrichment Conflicts Table
CREATE TABLE IF NOT EXISTS profile_enrichment_conflicts (
    id BIGSERIAL PRIMARY KEY,
    enrichment_id BIGINT NOT NULL,
    candidate_id BIGINT NOT NULL,
    section_name VARCHAR(60) NOT NULL,
    field_identifier VARCHAR(120) NOT NULL,
    existing_value TEXT,
    proposed_value TEXT,
    conflict_category VARCHAR(60) NOT NULL,
    status VARCHAR(50) NOT NULL DEFAULT 'UNRESOLVED',
    resolution_strategy VARCHAR(60),
    resolution_notes TEXT,
    resolved_by_id BIGINT,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_pec_enrichment FOREIGN KEY (enrichment_id) REFERENCES profile_enrichment_operations(id) ON DELETE CASCADE,
    CONSTRAINT fk_pec_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_pec_resolver FOREIGN KEY (resolved_by_id) REFERENCES users(id) ON DELETE SET NULL
);

CREATE INDEX IF NOT EXISTS idx_pec_enrichment ON profile_enrichment_conflicts(enrichment_id);
CREATE INDEX IF NOT EXISTS idx_pec_candidate ON profile_enrichment_conflicts(candidate_id);
CREATE INDEX IF NOT EXISTS idx_pec_status ON profile_enrichment_conflicts(status);

-- 4. Profile Enrichment Audit Events Table
CREATE TABLE IF NOT EXISTS profile_enrichment_audit_events (
    id BIGSERIAL PRIMARY KEY,
    enrichment_id BIGINT,
    candidate_id BIGINT NOT NULL,
    actor_id BIGINT NOT NULL,
    action_type VARCHAR(60) NOT NULL,
    field_identifier VARCHAR(120),
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_peae_enrichment FOREIGN KEY (enrichment_id) REFERENCES profile_enrichment_operations(id) ON DELETE SET NULL,
    CONSTRAINT fk_peae_candidate FOREIGN KEY (candidate_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT fk_peae_actor FOREIGN KEY (actor_id) REFERENCES users(id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_peae_candidate ON profile_enrichment_audit_events(candidate_id);
CREATE INDEX IF NOT EXISTS idx_peae_enrichment ON profile_enrichment_audit_events(enrichment_id);

