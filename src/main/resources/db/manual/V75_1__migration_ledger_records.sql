-- ============================================================
-- V75_1: Module 48 Migration Ledger Records
-- ============================================================

CREATE TABLE IF NOT EXISTS migration_ledger_records (
    id BIGSERIAL PRIMARY KEY,
    migration_id VARCHAR(128) NOT NULL,
    migration_version VARCHAR(32) NOT NULL,
    source_domain VARCHAR(64) NOT NULL,
    target_domain VARCHAR(64) NOT NULL,
    table_name VARCHAR(128) NOT NULL,
    phase VARCHAR(32) NOT NULL DEFAULT 'EXPAND',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    last_processed_id BIGINT,
    checkpoint_cursor VARCHAR(1000),
    total_expected_records BIGINT NOT NULL DEFAULT 0,
    records_processed BIGINT NOT NULL DEFAULT 0,
    records_rejected BIGINT NOT NULL DEFAULT 0,
    retry_count INT NOT NULL DEFAULT 0,
    max_retries INT NOT NULL DEFAULT 3,
    failure_category VARCHAR(64) NOT NULL DEFAULT 'NONE',
    error_message VARCHAR(1000),
    recovery_instructions VARCHAR(2000),
    reconciliation_status VARCHAR(32),
    correlation_id VARCHAR(128),
    started_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    last_checkpoint_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_migration_ledger_id UNIQUE (migration_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_migration_ledger_id ON migration_ledger_records (migration_id);
CREATE INDEX IF NOT EXISTS idx_migration_ledger_status ON migration_ledger_records (status);
CREATE INDEX IF NOT EXISTS idx_migration_ledger_source_target ON migration_ledger_records (source_domain, target_domain);
CREATE INDEX IF NOT EXISTS idx_migration_ledger_table ON migration_ledger_records (table_name);
