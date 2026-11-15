-- =============================================================================
-- HIRRAPP MODULE 134: ENTERPRISE AUDIT INTEGRITY, EVIDENCE RETENTION & COMPLIANCE REPORTING
-- Database Migration: V295_48__enterprise_audit_integrity_evidence_retention_compliance_reporting.sql
-- Phase 30: Enterprise Audit Integrity, Evidence Retention & Compliance Reporting (Module 134 of 135)
-- =============================================================================

-- 1. app_audit_chain_partitions: Partition sequencing and atomic concurrency control
CREATE TABLE IF NOT EXISTS app_audit_chain_partitions (
    id BIGSERIAL PRIMARY KEY,
    partition_key VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT,
    current_sequence BIGINT NOT NULL DEFAULT 0,
    latest_hash VARCHAR(64) NOT NULL DEFAULT '0000000000000000000000000000000000000000000000000000000000000000',
    last_event_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_part_company ON app_audit_chain_partitions(company_id);

-- 2. app_audit_platform_events: Unified protected enterprise audit event ledger
CREATE TABLE IF NOT EXISTS app_audit_platform_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    event_category VARCHAR(64) NOT NULL,
    schema_version VARCHAR(20) NOT NULL DEFAULT '1.0.0',
    actor_type VARCHAR(32) NOT NULL DEFAULT 'USER',
    actor_id VARCHAR(64),
    actor_email VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    company_id BIGINT,
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    target_resource_type VARCHAR(64) NOT NULL,
    target_resource_id VARCHAR(255) NOT NULL,
    action VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    reason TEXT,
    correlation_id VARCHAR(128),
    source_component VARCHAR(100) NOT NULL DEFAULT 'HIRRAPP_CORE',
    metadata_json TEXT,
    retention_category VARCHAR(64) NOT NULL DEFAULT 'GENERAL_AUDIT',
    chain_partition_key VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    chain_sequence BIGINT NOT NULL DEFAULT 1,
    previous_record_hash VARCHAR(64) NOT NULL,
    integrity_hash VARCHAR(64) NOT NULL,
    event_timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_audit_partition_sequence UNIQUE (chain_partition_key, chain_sequence)
);

CREATE INDEX IF NOT EXISTS idx_audit_evt_category ON app_audit_platform_events(event_category, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_evt_actor ON app_audit_platform_events(actor_email, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_evt_company ON app_audit_platform_events(company_id, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_evt_resource ON app_audit_platform_events(target_resource_type, target_resource_id);
CREATE INDEX IF NOT EXISTS idx_audit_evt_correlation ON app_audit_platform_events(correlation_id);
CREATE INDEX IF NOT EXISTS idx_audit_evt_chain ON app_audit_platform_events(chain_partition_key, chain_sequence);

-- 3. app_audit_integrity_checkpoints: Point-in-time independent verification checkpoints
CREATE TABLE IF NOT EXISTS app_audit_integrity_checkpoints (
    id BIGSERIAL PRIMARY KEY,
    checkpoint_id VARCHAR(64) NOT NULL UNIQUE,
    partition_key VARCHAR(64) NOT NULL,
    highest_sequence BIGINT NOT NULL,
    integrity_hash VARCHAR(64) NOT NULL,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED',
    algorithm_version VARCHAR(32) NOT NULL DEFAULT 'SHA256_V1',
    checkpoint_type VARCHAR(32) NOT NULL DEFAULT 'INTERNAL',
    created_by VARCHAR(255) NOT NULL,
    notes TEXT,
    checkpoint_timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_chk_partition ON app_audit_integrity_checkpoints(partition_key, highest_sequence DESC);
CREATE INDEX IF NOT EXISTS idx_audit_chk_status ON app_audit_integrity_checkpoints(verification_status);

-- 4. app_audit_evidence_registry: Cryptographic evidence artifacts & lifecycle registry
CREATE TABLE IF NOT EXISTS app_audit_evidence_registry (
    id BIGSERIAL PRIMARY KEY,
    evidence_id VARCHAR(64) NOT NULL UNIQUE,
    evidence_type VARCHAR(64) NOT NULL,
    title VARCHAR(200) NOT NULL,
    description TEXT,
    company_id BIGINT,
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    originating_system VARCHAR(100) NOT NULL,
    creator_email VARCHAR(255) NOT NULL,
    content_hash VARCHAR(64) NOT NULL,
    evidence_format VARCHAR(32) NOT NULL DEFAULT 'JSON',
    content_payload TEXT,
    lifecycle_status VARCHAR(40) NOT NULL DEFAULT 'CREATED',
    retention_policy_id VARCHAR(64),
    has_legal_hold BOOLEAN NOT NULL DEFAULT FALSE,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    verified_at TIMESTAMP WITH TIME ZONE,
    expires_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_evi_type ON app_audit_evidence_registry(evidence_type);
CREATE INDEX IF NOT EXISTS idx_audit_evi_company ON app_audit_evidence_registry(company_id);
CREATE INDEX IF NOT EXISTS idx_audit_evi_status ON app_audit_evidence_registry(lifecycle_status);
CREATE INDEX IF NOT EXISTS idx_audit_evi_hash ON app_audit_evidence_registry(content_hash);

-- 5. app_audit_retention_policies: Configurable lifecycle & retention rules
CREATE TABLE IF NOT EXISTS app_audit_retention_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    policy_name VARCHAR(150) NOT NULL,
    record_category VARCHAR(64) NOT NULL,
    retention_duration_days INTEGER NOT NULL DEFAULT 365,
    effective_date TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version INTEGER NOT NULL DEFAULT 1,
    approval_status VARCHAR(32) NOT NULL DEFAULT 'PROPOSED',
    policy_owner VARCHAR(255) NOT NULL,
    company_id BIGINT,
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    legal_basis VARCHAR(200),
    post_retention_action VARCHAR(32) NOT NULL DEFAULT 'ARCHIVE',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_ret_cat ON app_audit_retention_policies(record_category);
CREATE INDEX IF NOT EXISTS idx_audit_ret_status ON app_audit_retention_policies(approval_status);
CREATE INDEX IF NOT EXISTS idx_audit_ret_company ON app_audit_retention_policies(company_id);

-- 6. app_audit_legal_holds: Active legal & investigation preservation holds
CREATE TABLE IF NOT EXISTS app_audit_legal_holds (
    id BIGSERIAL PRIMARY KEY,
    hold_id VARCHAR(64) NOT NULL UNIQUE,
    hold_name VARCHAR(150) NOT NULL,
    target_scope_type VARCHAR(64) NOT NULL,
    target_scope_id VARCHAR(255) NOT NULL,
    company_id BIGINT,
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    reason TEXT NOT NULL,
    initiator_email VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    released_at TIMESTAMP WITH TIME ZONE,
    released_by VARCHAR(255),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_hold_status ON app_audit_legal_holds(status);
CREATE INDEX IF NOT EXISTS idx_audit_hold_scope ON app_audit_legal_holds(target_scope_type, target_scope_id);
CREATE INDEX IF NOT EXISTS idx_audit_hold_company ON app_audit_legal_holds(company_id);

-- 7. app_audit_compliance_reports: Generated audit & compliance report registry
CREATE TABLE IF NOT EXISTS app_audit_compliance_reports (
    id BIGSERIAL PRIMARY KEY,
    report_id VARCHAR(64) NOT NULL UNIQUE,
    report_type VARCHAR(64) NOT NULL,
    title VARCHAR(200) NOT NULL,
    reporting_period_start TIMESTAMP WITH TIME ZONE NOT NULL,
    reporting_period_end TIMESTAMP WITH TIME ZONE NOT NULL,
    generated_by VARCHAR(255) NOT NULL,
    company_id BIGINT,
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    filters_json TEXT,
    completeness_status VARCHAR(40) NOT NULL DEFAULT 'COMPLETE',
    verification_status VARCHAR(32) NOT NULL DEFAULT 'VERIFIED',
    total_events_analyzed INTEGER NOT NULL DEFAULT 0,
    content_hash VARCHAR(64) NOT NULL,
    summary_json TEXT,
    report_format VARCHAR(32) NOT NULL DEFAULT 'JSON',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_rep_type ON app_audit_compliance_reports(report_type);
CREATE INDEX IF NOT EXISTS idx_audit_rep_company ON app_audit_compliance_reports(company_id);
CREATE INDEX IF NOT EXISTS idx_audit_rep_created ON app_audit_compliance_reports(created_at DESC);

-- 8. app_audit_retention_runs: Execution history of retention evaluations and dry-runs
CREATE TABLE IF NOT EXISTS app_audit_retention_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL UNIQUE,
    policy_id VARCHAR(64) NOT NULL,
    is_dry_run BOOLEAN NOT NULL DEFAULT TRUE,
    evaluated_count INTEGER NOT NULL DEFAULT 0,
    eligible_count INTEGER NOT NULL DEFAULT 0,
    held_count INTEGER NOT NULL DEFAULT 0,
    processed_count INTEGER NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    executed_by VARCHAR(255) NOT NULL,
    execution_summary TEXT,
    executed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_run_policy ON app_audit_retention_runs(policy_id);
CREATE INDEX IF NOT EXISTS idx_audit_run_status ON app_audit_retention_runs(status);

-- =============================================================================
-- BASELINE SEED DATA
-- =============================================================================

-- Seed default GLOBAL partition
INSERT INTO app_audit_chain_partitions (partition_key, company_id, current_sequence, latest_hash, last_event_at)
VALUES
('GLOBAL', NULL, 1, '8f434346648f6b96df89dda901c5176b10f60766ab9e5c9b46ec60b0d3e5883d', CURRENT_TIMESTAMP)
ON CONFLICT (partition_key) DO NOTHING;

-- Seed Genesis Audit Event
INSERT INTO app_audit_platform_events (
    event_id, event_type, event_category, schema_version, actor_type, actor_id, actor_email, actor_role,
    company_id, company_scope, target_resource_type, target_resource_id, action, outcome, reason,
    correlation_id, source_component, metadata_json, retention_category, chain_partition_key, chain_sequence,
    previous_record_hash, integrity_hash, event_timestamp, recorded_at
) VALUES (
    'EVT-GENESIS-001',
    'PLATFORM_INITIALIZATION',
    'CONFIGURATION_CHANGE',
    '1.0.0',
    'SYSTEM',
    'SYS-CORE',
    'system@hyrrapp.internal',
    'ROLE_SYSTEM',
    NULL,
    'GLOBAL',
    'AUDIT_LEDGER',
    'GLOBAL',
    'INITIALIZE_LEDGER',
    'SUCCESS',
    'Genesis event initializing HirrApp Enterprise Audit Ledger',
    'CORR-GENESIS-001',
    'HIRRAPP_SECURITY_CORE',
    '{"genesis": true, "version": "1.0.0"}',
    'SYSTEM_AUDIT',
    'GLOBAL',
    1,
    '0000000000000000000000000000000000000000000000000000000000000000',
    '8f434346648f6b96df89dda901c5176b10f60766ab9e5c9b46ec60b0d3e5883d',
    CURRENT_TIMESTAMP,
    CURRENT_TIMESTAMP
) ON CONFLICT (event_id) DO NOTHING;

-- Seed Genesis Checkpoint
INSERT INTO app_audit_integrity_checkpoints (
    checkpoint_id, partition_key, highest_sequence, integrity_hash, verification_status,
    algorithm_version, checkpoint_type, created_by, notes
) VALUES (
    'CHK-GENESIS-001',
    'GLOBAL',
    1,
    '8f434346648f6b96df89dda901c5176b10f60766ab9e5c9b46ec60b0d3e5883d',
    'VERIFIED',
    'SHA256_V1',
    'INTERNAL',
    'system@hyrrapp.internal',
    'Genesis baseline checkpoint anchoring sequence 1'
) ON CONFLICT (checkpoint_id) DO NOTHING;

-- Seed Standard Retention Policies
INSERT INTO app_audit_retention_policies (
    policy_id, policy_name, record_category, retention_duration_days, version, approval_status,
    policy_owner, company_id, company_scope, legal_basis, post_retention_action, is_active
) VALUES
('POL-RET-AUTH-7Y', 'Authentication & Access Events Retention (7 Years)', 'AUTHENTICATION', 2555, 1, 'APPROVED', 'compliance-officer@hyrrapp.com', NULL, 'GLOBAL', 'SOC 2 Type II CC6.1 / ISO 27001 A.12.4', 'ARCHIVE', TRUE),
('POL-RET-SEC-5Y', 'Security Incidents & Breach Investigations (5 Years)', 'SECURITY_INCIDENT', 1825, 1, 'APPROVED', 'ciso@hyrrapp.com', NULL, 'GLOBAL', 'NIST SP 800-61 / GDPR Art 33', 'ARCHIVE', TRUE),
('POL-RET-FIN-7Y', 'Financial & Payment Audit Records (7 Years)', 'BUSINESS_TRANSACTION', 2555, 1, 'APPROVED', 'finance-controller@hyrrapp.com', NULL, 'GLOBAL', 'Statutory Financial Books & Records', 'ARCHIVE', TRUE),
('POL-RET-DATA-3Y', 'General User Data Access & Export (3 Years)', 'DATA_ACCESS', 1095, 1, 'APPROVED', 'dpo@hyrrapp.com', NULL, 'GLOBAL', 'EU GDPR Article 30 Records of Processing', 'ANONYMIZE', TRUE),
('POL-RET-PROPOSED', 'Proposed Candidate Interview Audit Retention (1 Year)', 'COMPANY_MEMBERSHIP', 365, 1, 'PROPOSED', 'hr-operations@hyrrapp.com', NULL, 'GLOBAL', 'Internal HR Governance', 'DELETE', TRUE)
ON CONFLICT (policy_id) DO NOTHING;

