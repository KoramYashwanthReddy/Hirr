-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V230.1
-- DOMAIN: DATABASE_MIGRATION_MANAGEMENT_AND_SCHEMA_EVOLUTION_GOVERNANCE
-- MODULE: 14 - Database Migration Management, Schema Evolution & Data Compatibility
-- AUTHOR: HirrApp Enterprise Architecture & Data Platform Team
-- ==============================================================================

-- 1. SUPPORT MIGRATION HISTORY TABLE
CREATE TABLE IF NOT EXISTS support_migration_history (
    id BIGSERIAL PRIMARY KEY,
    migration_id VARCHAR(128) NOT NULL UNIQUE,
    version_tag VARCHAR(32) NOT NULL,
    description VARCHAR(255) NOT NULL,
    owning_domain VARCHAR(64) NOT NULL,
    script_name VARCHAR(255) NOT NULL,
    checksum_sha256 VARCHAR(64) NOT NULL,
    phase VARCHAR(32) NOT NULL DEFAULT 'EXPAND',
    risk_level VARCHAR(32) NOT NULL DEFAULT 'LOW',
    status VARCHAR(32) NOT NULL DEFAULT 'APPLIED',
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    min_app_version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    target_schema VARCHAR(64) NOT NULL DEFAULT 'public',
    destructive_operations_detected BOOLEAN NOT NULL DEFAULT FALSE,
    rollback_strategy VARCHAR(64) NOT NULL DEFAULT 'FORWARD_FIX_ONLY',
    applied_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_DEPLOYMENT',
    applied_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    notes TEXT
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_smh_migration_id ON support_migration_history (migration_id);
CREATE INDEX IF NOT EXISTS idx_smh_version_tag ON support_migration_history (version_tag);
CREATE INDEX IF NOT EXISTS idx_smh_owning_domain ON support_migration_history (owning_domain);
CREATE INDEX IF NOT EXISTS idx_smh_status ON support_migration_history (status);
CREATE INDEX IF NOT EXISTS idx_smh_phase ON support_migration_history (phase);

-- 2. SCHEMA COMPATIBILITY MATRIX TABLE
CREATE TABLE IF NOT EXISTS schema_compatibility_matrix (
    id BIGSERIAL PRIMARY KEY,
    app_version VARCHAR(32) NOT NULL UNIQUE,
    min_schema_version VARCHAR(32) NOT NULL,
    max_schema_version VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    breaking_changes BOOLEAN NOT NULL DEFAULT FALSE,
    expand_contract_stage VARCHAR(32) NOT NULL DEFAULT 'EXPAND',
    deprecated_features TEXT,
    sunset_date TIMESTAMP WITHOUT TIME ZONE,
    recommendations TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_scm_app_version ON schema_compatibility_matrix (app_version);
CREATE INDEX IF NOT EXISTS idx_scm_status ON schema_compatibility_matrix (status);

-- 3. SCHEMA VALIDATION AUDIT LOG
CREATE TABLE IF NOT EXISTS schema_validation_audit_log (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    execution_source VARCHAR(64) NOT NULL DEFAULT 'SCHEDULED_VERIFICATION',
    overall_status VARCHAR(32) NOT NULL DEFAULT 'PASSED',
    total_tables_checked INTEGER NOT NULL DEFAULT 0,
    total_entities_checked INTEGER NOT NULL DEFAULT 0,
    missing_tables_count INTEGER NOT NULL DEFAULT 0,
    column_mismatches_count INTEGER NOT NULL DEFAULT 0,
    constraint_mismatches_count INTEGER NOT NULL DEFAULT 0,
    drift_detected BOOLEAN NOT NULL DEFAULT FALSE,
    audit_summary TEXT NOT NULL,
    remediation_guidance TEXT,
    executed_by VARCHAR(128) NOT NULL DEFAULT 'GOVERNANCE_ENGINE',
    executed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sval_audit_id ON schema_validation_audit_log (audit_id);
CREATE INDEX IF NOT EXISTS idx_sval_status ON schema_validation_audit_log (overall_status);
CREATE INDEX IF NOT EXISTS idx_sval_executed_at ON schema_validation_audit_log (executed_at DESC);

-- 4. SEED INITIAL BASELINE COMPATIBILITY RECORDS
INSERT INTO schema_compatibility_matrix (
    app_version, min_schema_version, max_schema_version, status, breaking_changes, expand_contract_stage, recommendations
) VALUES 
('1.0.0', 'V1_1', 'V220_24', 'DEPRECATED', FALSE, 'CONTRACT', 'Legacy release; migrate to version 1.1.0+'),
('1.1.0', 'V220_1', 'V227_1', 'ACTIVE', FALSE, 'TRANSITION', 'Supports referral and job transparency baseline'),
('1.2.0', 'V228_1', 'V230_1', 'ACTIVE', FALSE, 'EXPAND', 'Enterprise Support System architecture and schema governance baseline')
ON CONFLICT (app_version) DO NOTHING;

