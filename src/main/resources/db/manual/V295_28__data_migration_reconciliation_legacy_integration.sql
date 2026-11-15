-- ==============================================================================================
-- HIRRAPP MODULE 114: END-TO-END DATA MIGRATION, RECONCILIATION & LEGACY INTEGRATION
-- Phase 23: Delivery, Integration & Migration
-- Migration: V295_28
-- ==============================================================================================

-- 1. Support Migration Definitions Table
CREATE TABLE IF NOT EXISTS support_migration_definitions (
    id BIGSERIAL PRIMARY KEY,
    migration_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    source_type VARCHAR(64) NOT NULL DEFAULT 'JSON_STREAM',
    source_identifier VARCHAR(255) NOT NULL,
    target_domain VARCHAR(64) NOT NULL DEFAULT 'SUPPORT_TICKETS',
    mapping_version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    transformation_version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    batch_size INT NOT NULL DEFAULT 100,
    status VARCHAR(32) NOT NULL DEFAULT 'READY',
    total_records_expected INT NOT NULL DEFAULT 0,
    created_by VARCHAR(128) NOT NULL DEFAULT 'lead-architect',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mig_def_id ON support_migration_definitions (migration_id);
CREATE INDEX IF NOT EXISTS idx_mig_def_status ON support_migration_definitions (status);
CREATE INDEX IF NOT EXISTS idx_mig_def_target ON support_migration_definitions (target_domain);

-- 2. Support Migration Batches Table
CREATE TABLE IF NOT EXISTS support_migration_batches (
    id BIGSERIAL PRIMARY KEY,
    batch_id VARCHAR(64) NOT NULL UNIQUE,
    migration_id VARCHAR(64) NOT NULL,
    batch_sequence INT NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    records_processed INT NOT NULL DEFAULT 0,
    records_failed INT NOT NULL DEFAULT 0,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mig_batch_id ON support_migration_batches (batch_id);
CREATE INDEX IF NOT EXISTS idx_mig_batch_mig_id ON support_migration_batches (migration_id);

-- 3. Support Migration Checkpoints Table
CREATE TABLE IF NOT EXISTS support_migration_checkpoints (
    id BIGSERIAL PRIMARY KEY,
    checkpoint_id VARCHAR(64) NOT NULL UNIQUE,
    migration_id VARCHAR(64) NOT NULL,
    cursor_position VARCHAR(128) NOT NULL DEFAULT '0',
    last_committed_batch INT NOT NULL DEFAULT 0,
    committed_record_count INT NOT NULL DEFAULT 0,
    is_resumable BOOLEAN NOT NULL DEFAULT TRUE,
    checkpoint_metadata TEXT,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mig_chk_id ON support_migration_checkpoints (checkpoint_id);
CREATE INDEX IF NOT EXISTS idx_mig_chk_mig_id ON support_migration_checkpoints (migration_id);

-- 4. Support Migration Records Table (Durable Identity Mapping & Deduplication Ledger)
CREATE TABLE IF NOT EXISTS support_migration_records (
    id BIGSERIAL PRIMARY KEY,
    mapping_id VARCHAR(64) NOT NULL UNIQUE,
    migration_id VARCHAR(64) NOT NULL,
    source_record_id VARCHAR(128) NOT NULL,
    target_record_id VARCHAR(128),
    target_domain VARCHAR(64) NOT NULL,
    tenant_id VARCHAR(64) NOT NULL DEFAULT 'tenant-default',
    status VARCHAR(32) NOT NULL DEFAULT 'MIGRATED',
    payload_hash VARCHAR(128) NOT NULL,
    error_message VARCHAR(500),
    migrated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mig_rec_id ON support_migration_records (mapping_id);
CREATE INDEX IF NOT EXISTS idx_mig_rec_mig_id ON support_migration_records (migration_id);
CREATE INDEX IF NOT EXISTS idx_mig_rec_source_id ON support_migration_records (source_record_id);
CREATE INDEX IF NOT EXISTS idx_mig_rec_status ON support_migration_records (status);

-- 5. Support Migration Reconciliations Table
CREATE TABLE IF NOT EXISTS support_migration_reconciliations (
    id BIGSERIAL PRIMARY KEY,
    reconciliation_id VARCHAR(64) NOT NULL UNIQUE,
    migration_id VARCHAR(64) NOT NULL,
    source_count INT NOT NULL DEFAULT 0,
    target_count INT NOT NULL DEFAULT 0,
    matched_count INT NOT NULL DEFAULT 0,
    discrepancy_count INT NOT NULL DEFAULT 0,
    aggregate_source_total NUMERIC(18, 4) DEFAULT 0.0000,
    aggregate_target_total NUMERIC(18, 4) DEFAULT 0.0000,
    status VARCHAR(64) NOT NULL DEFAULT 'RECONCILED',
    findings TEXT,
    executed_by VARCHAR(128) NOT NULL DEFAULT 'reconciliation-engine',
    executed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mig_rec_recon_id ON support_migration_reconciliations (reconciliation_id);
CREATE INDEX IF NOT EXISTS idx_mig_rec_recon_mig_id ON support_migration_reconciliations (migration_id);
CREATE INDEX IF NOT EXISTS idx_mig_rec_recon_status ON support_migration_reconciliations (status);

-- 6. Support Migration Cutovers Table
CREATE TABLE IF NOT EXISTS support_migration_cutovers (
    id BIGSERIAL PRIMARY KEY,
    cutover_id VARCHAR(64) NOT NULL UNIQUE,
    migration_id VARCHAR(64) NOT NULL,
    readiness_status VARCHAR(32) NOT NULL DEFAULT 'READY',
    approved_by VARCHAR(128),
    approved_at TIMESTAMP WITH TIME ZONE,
    two_person_approver VARCHAR(128),
    cutover_notes VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_mig_cut_id ON support_migration_cutovers (cutover_id);
CREATE INDEX IF NOT EXISTS idx_mig_cut_mig_id ON support_migration_cutovers (migration_id);

-- 7. Seed Initial Migration Definitions
INSERT INTO support_migration_definitions (
    migration_id, name, source_type, source_identifier, target_domain,
    mapping_version, transformation_version, batch_size, status, total_records_expected, created_by
) VALUES
(
    'MIG-LEGACY-TICKETS-001',
    'Legacy Zendesk Support Tickets Migration',
    'JSON_STREAM',
    'data/fixtures/legacy_support_tickets_v1.json',
    'SUPPORT_TICKETS',
    '1.0.0',
    '1.0.0',
    100,
    'COMPLETED',
    250,
    'lead-architect'
),
(
    'MIG-CUSTOMER-ACCOUNTS-002',
    'Legacy Enterprise Customer Accounts Migration',
    'CSV_STREAM',
    'data/fixtures/legacy_customer_accounts_v1.csv',
    'COMPANY_ONBOARDING',
    '1.0.0',
    '1.0.0',
    50,
    'READY',
    120,
    'lead-architect'
)
ON CONFLICT (migration_id) DO NOTHING;

-- 8. Seed Initial Migration Batches
INSERT INTO support_migration_batches (
    batch_id, migration_id, batch_sequence, status, records_processed, records_failed, duration_ms
) VALUES
(
    'BATCH-MIG-TICKETS-001',
    'MIG-LEGACY-TICKETS-001',
    1,
    'COMPLETED',
    100,
    0,
    240
),
(
    'BATCH-MIG-TICKETS-002',
    'MIG-LEGACY-TICKETS-001',
    2,
    'COMPLETED',
    100,
    0,
    215
),
(
    'BATCH-MIG-TICKETS-003',
    'MIG-LEGACY-TICKETS-001',
    3,
    'COMPLETED',
    50,
    0,
    110
)
ON CONFLICT (batch_id) DO NOTHING;

-- 9. Seed Initial Checkpoint
INSERT INTO support_migration_checkpoints (
    checkpoint_id, migration_id, cursor_position, last_committed_batch, committed_record_count, is_resumable, checkpoint_metadata
) VALUES
(
    'CHK-MIG-TICKETS-001',
    'MIG-LEGACY-TICKETS-001',
    'cursor-rec-250',
    3,
    250,
    TRUE,
    '{"lastProcessedRecordId":"LEGACY-TKT-250","timestamp":"2026-11-15T12:00:00Z"}'
)
ON CONFLICT (checkpoint_id) DO NOTHING;

-- 10. Seed Initial Records (Durable mappings)
INSERT INTO support_migration_records (
    mapping_id, migration_id, source_record_id, target_record_id, target_domain, tenant_id, status, payload_hash
) VALUES
(
    'MAP-TKT-001',
    'MIG-LEGACY-TICKETS-001',
    'LEGACY-TKT-001',
    'HYRR-TKT-9001',
    'SUPPORT_TICKETS',
    'tenant-corp-alpha',
    'MIGRATED',
    '9b71d224bd62f3785d96d46ad3ea3d73319bfbc2890caadae2dff72519673ca72'
),
(
    'MAP-TKT-002',
    'MIG-LEGACY-TICKETS-001',
    'LEGACY-TKT-002',
    'HYRR-TKT-9002',
    'SUPPORT_TICKETS',
    'tenant-corp-alpha',
    'MIGRATED',
    '2c26b46b68ffc68ff99b453c1d30413413422d706483bfa0f98a5e886266e7ae'
)
ON CONFLICT (mapping_id) DO NOTHING;

-- 11. Seed Initial Reconciliation
INSERT INTO support_migration_reconciliations (
    reconciliation_id, migration_id, source_count, target_count, matched_count, discrepancy_count,
    aggregate_source_total, aggregate_target_total, status, findings, executed_by
) VALUES
(
    'RECON-MIG-TICKETS-001',
    'MIG-LEGACY-TICKETS-001',
    250,
    250,
    250,
    0,
    250.0000,
    250.0000,
    'RECONCILED',
    'Multi-dimensional verification passed. Count, Key, and Field integrity verified across all 250 records. Zero discrepancies.',
    'lead-architect'
)
ON CONFLICT (reconciliation_id) DO NOTHING;

-- 12. Seed Initial Cutover
INSERT INTO support_migration_cutovers (
    cutover_id, migration_id, readiness_status, approved_by, two_person_approver, cutover_notes
) VALUES
(
    'CUT-MIG-TICKETS-001',
    'MIG-LEGACY-TICKETS-001',
    'APPROVED',
    'lead-architect',
    'vp-engineering',
    'Two-person approval verified. Multi-dimensional reconciliation 100% clean. Ready for authoritative cutover.'
)
ON CONFLICT (cutover_id) DO NOTHING;

