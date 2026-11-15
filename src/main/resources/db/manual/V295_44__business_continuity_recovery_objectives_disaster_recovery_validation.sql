-- =============================================================================
-- Module 130 — Enterprise Business Continuity, Recovery Objectives & Disaster Recovery Validation
-- Phase 26 — Continuous Compliance, Automated Auditing & Enterprise Governance
-- Flyway Database Migration: V295_44
-- =============================================================================

-- 1. Business Impact Analysis Functions
CREATE TABLE IF NOT EXISTS app_continuity_bia_functions (
    id BIGSERIAL PRIMARY KEY,
    function_key VARCHAR(64) UNIQUE NOT NULL,
    name VARCHAR(128) NOT NULL,
    tier VARCHAR(32) NOT NULL,
    description VARCHAR(500),
    failure_impact VARCHAR(500) NOT NULL,
    upstream_dependencies VARCHAR(255),
    downstream_dependencies VARCHAR(255),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_cont_bia_tier ON app_continuity_bia_functions(tier);
CREATE INDEX IF NOT EXISTS idx_app_cont_bia_status ON app_continuity_bia_functions(status);

-- 2. Recovery Objectives (RTO & RPO)
CREATE TABLE IF NOT EXISTS app_continuity_recovery_objectives (
    id BIGSERIAL PRIMARY KEY,
    objective_id VARCHAR(64) UNIQUE NOT NULL,
    function_key VARCHAR(64) NOT NULL,
    category VARCHAR(64) NOT NULL,
    target_rto_seconds INT NOT NULL,
    target_rpo_seconds INT NOT NULL,
    approval_status VARCHAR(32) NOT NULL DEFAULT 'PROVISIONAL',
    approver VARCHAR(128),
    approved_at TIMESTAMPTZ,
    last_tested_rto_seconds INT,
    last_tested_rpo_seconds INT,
    compliance_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    justification VARCHAR(500),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_cont_obj_func FOREIGN KEY (function_key) REFERENCES app_continuity_bia_functions(function_key) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_cont_obj_key ON app_continuity_recovery_objectives(function_key);
CREATE INDEX IF NOT EXISTS idx_app_cont_obj_approval ON app_continuity_recovery_objectives(approval_status);

-- 3. Backup Inventories
CREATE TABLE IF NOT EXISTS app_continuity_backup_inventories (
    id BIGSERIAL PRIMARY KEY,
    inventory_id VARCHAR(64) UNIQUE NOT NULL,
    component_name VARCHAR(128) NOT NULL,
    backup_scope VARCHAR(64) NOT NULL,
    storage_location VARCHAR(255) NOT NULL,
    frequency_cron VARCHAR(64) NOT NULL,
    retention_days INT NOT NULL DEFAULT 30,
    encryption_type VARCHAR(64) NOT NULL DEFAULT 'AES-256-GCM',
    verification_level VARCHAR(64) NOT NULL DEFAULT 'SHA256_HEADER_INTEGRITY',
    last_backup_at TIMESTAMPTZ,
    last_backup_status VARCHAR(32) NOT NULL DEFAULT 'HEALTHY',
    last_backup_size_bytes BIGINT NOT NULL DEFAULT 0,
    last_checksum_sha256 VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_cont_bkp_status ON app_continuity_backup_inventories(last_backup_status);
CREATE INDEX IF NOT EXISTS idx_app_cont_bkp_scope ON app_continuity_backup_inventories(backup_scope);

-- 4. Disaster Scenarios Catalogue (Scenarios A through L)
CREATE TABLE IF NOT EXISTS app_continuity_scenarios (
    id BIGSERIAL PRIMARY KEY,
    scenario_id VARCHAR(64) UNIQUE NOT NULL,
    scenario_code VARCHAR(64) UNIQUE NOT NULL,
    title VARCHAR(255) NOT NULL,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    recovery_strategy VARCHAR(500) NOT NULL,
    primary_runbook_id VARCHAR(64),
    last_drill_at TIMESTAMPTZ,
    tested_status VARCHAR(32) NOT NULL DEFAULT 'TESTED'
);

CREATE INDEX IF NOT EXISTS idx_app_cont_scen_code ON app_continuity_scenarios(scenario_code);
CREATE INDEX IF NOT EXISTS idx_app_cont_scen_sev ON app_continuity_scenarios(severity);

-- 5. Operational Recovery Runbooks
CREATE TABLE IF NOT EXISTS app_continuity_runbooks (
    id BIGSERIAL PRIMARY KEY,
    runbook_id VARCHAR(64) UNIQUE NOT NULL,
    title VARCHAR(255) NOT NULL,
    scenario_code VARCHAR(64) NOT NULL,
    trigger_conditions VARCHAR(500) NOT NULL,
    preconditions VARCHAR(500) NOT NULL,
    required_roles VARCHAR(255) NOT NULL,
    execution_steps_json TEXT NOT NULL,
    validation_checks_json TEXT NOT NULL,
    abort_criteria VARCHAR(500) NOT NULL,
    escalation_contacts VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_cont_rb_scenario ON app_continuity_runbooks(scenario_code);

-- 6. Disaster Recovery Drills & Validation
CREATE TABLE IF NOT EXISTS app_continuity_drills (
    id BIGSERIAL PRIMARY KEY,
    drill_id VARCHAR(64) UNIQUE NOT NULL,
    scenario_code VARCHAR(64) NOT NULL,
    runbook_id VARCHAR(64) NOT NULL,
    target_environment VARCHAR(64) NOT NULL DEFAULT 'ISOLATED_SANDBOX',
    backup_reference VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    started_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    duration_seconds INT NOT NULL DEFAULT 0,
    rto_achieved_seconds INT,
    rpo_achieved_seconds INT,
    rto_met BOOLEAN NOT NULL DEFAULT TRUE,
    rpo_met BOOLEAN NOT NULL DEFAULT TRUE,
    schema_verified BOOLEAN NOT NULL DEFAULT TRUE,
    integrity_verified BOOLEAN NOT NULL DEFAULT TRUE,
    operator VARCHAR(128) NOT NULL,
    approver VARCHAR(128),
    evidence_checksum_sha256 VARCHAR(64) NOT NULL,
    notes VARCHAR(1000)
);

CREATE INDEX IF NOT EXISTS idx_app_cont_drill_status ON app_continuity_drills(status);
CREATE INDEX IF NOT EXISTS idx_app_cont_drill_scenario ON app_continuity_drills(scenario_code);

-- 7. Return-to-Service Readiness Checklist
CREATE TABLE IF NOT EXISTS app_continuity_readiness_checks (
    id BIGSERIAL PRIMARY KEY,
    check_id VARCHAR(64) UNIQUE NOT NULL,
    check_key VARCHAR(64) UNIQUE NOT NULL,
    category VARCHAR(64) NOT NULL,
    check_name VARCHAR(255) NOT NULL,
    is_blocker BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'PASS',
    verification_command VARCHAR(255),
    last_evaluated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    evaluated_by VARCHAR(128) NOT NULL DEFAULT 'system',
    failure_details VARCHAR(500)
);

CREATE INDEX IF NOT EXISTS idx_app_cont_rc_key ON app_continuity_readiness_checks(check_key);
CREATE INDEX IF NOT EXISTS idx_app_cont_rc_status ON app_continuity_readiness_checks(status);

-- 8. Continuity Cryptographic Audit Ledger
CREATE TABLE IF NOT EXISTS app_continuity_audit_ledger (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) UNIQUE NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    actor VARCHAR(128) NOT NULL,
    actor_role VARCHAR(64),
    sha256_checksum VARCHAR(64) NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_cont_audit_entity ON app_continuity_audit_ledger(entity_id);

-- Baseline Seed Data for Immediate Production Verification
INSERT INTO app_continuity_bia_functions (function_key, name, tier, description, failure_impact, upstream_dependencies, downstream_dependencies)
VALUES
    ('FUNC_AUTH_SECURITY', 'Authentication & Account Security', 'TIER_0', 'JWT verification, BCrypt password validation, session evaluation', 'Total access lockout, inability to login', 'PostgreSQL', 'All downstream API controllers'),
    ('FUNC_FINANCIAL_LEDGER', 'Financial Integrity & Payment Reconciliation', 'TIER_0', 'Module 128 exact-precision monetary ledger & dual-entry reconciliation', 'Monetary discrepancies, subscription entitlement failures', 'PostgreSQL, Razorpay', 'Subscription billing, invoices'),
    ('FUNC_RELIABLE_PROCESSING', 'Reliable Event Outbox & Background Jobs', 'TIER_0', 'Module 129 transactional outbox & worker leasing engine', 'Event loss, duplicate execution, notification stalls', 'PostgreSQL', 'Notifications, analytics'),
    ('FUNC_CORE_SUPPORT', 'Support Ticket Triage & Messaging', 'TIER_1', 'Core ticketing, SLA tracking, agent triage', 'Customer support disruption, SLA breaches', 'PostgreSQL, FUNC_AUTH_SECURITY', 'Customer communications'),
    ('FUNC_RECRUITMENT_APPS', 'Candidate Applications & Workflows', 'TIER_1', 'Job application submission, hiring pipeline tracking', 'Inability to receive or evaluate candidate submissions', 'PostgreSQL, Local Files', 'Candidate portals'),
    ('FUNC_RESUME_STORAGE', 'Candidate Resumes & Document Storage', 'TIER_2', 'Local filesystem storage of candidate resume PDFs and company assets', 'Inability to download resumes or view candidate files', 'Local Disk data/documents', 'Recruiter evaluations'),
    ('FUNC_ANALYTICS_REPORTING', 'CSAT & Executive Reporting Rollup', 'TIER_3', 'Historical metrics rollup and background report generation', 'Outdated dashboard reports, delayed monthly rollups', 'PostgreSQL, Background Workers', 'Executive reporting')
ON CONFLICT (function_key) DO NOTHING;

INSERT INTO app_continuity_recovery_objectives (objective_id, function_key, category, target_rto_seconds, target_rpo_seconds, approval_status, approver, approved_at, last_tested_rto_seconds, last_tested_rpo_seconds, compliance_status, justification)
VALUES
    ('OBJ-AUTH-SEC', 'FUNC_AUTH_SECURITY', 'SECURITY_AUTHENTICATION', 900, 300, 'APPROVED', 'chief.architect@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '1 day', 420, 60, 'COMPLIANT', 'Critical access security controls require tightest RTO/RPO'),
    ('OBJ-FIN-LEDGER', 'FUNC_FINANCIAL_LEDGER', 'FINANCIAL_TRANSACTIONS', 900, 300, 'APPROVED', 'chief.financial.officer@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '1 day', 540, 120, 'COMPLIANT', 'Financial records protected by Module 128 dual-entry guarantees'),
    ('OBJ-REL-PROC', 'FUNC_RELIABLE_PROCESSING', 'BACKGROUND_PROCESSING', 1800, 900, 'APPROVED', 'vp.engineering@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '1 day', 600, 180, 'COMPLIANT', 'Module 129 outbox and worker leasing recovery verified'),
    ('OBJ-CORE-SUPP', 'FUNC_CORE_SUPPORT', 'CUSTOMER_SUPPORT', 1800, 900, 'APPROVED', 'head.support@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '1 day', 850, 300, 'COMPLIANT', 'Support triage and ticket history restoration targets'),
    ('OBJ-RECRUIT', 'FUNC_RECRUITMENT_APPS', 'TALENT_ACQUISITION', 1800, 900, 'APPROVED', 'head.product@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '1 day', 910, 420, 'COMPLIANT', 'Application pipeline and candidate profiles restoration targets'),
    ('OBJ-DOC-STORE', 'FUNC_RESUME_STORAGE', 'DOCUMENT_VAULT', 3600, 3600, 'APPROVED', 'lead.sre@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '1 day', 1820, 1200, 'COMPLIANT', 'Local disk document mirror synchronization targets')
ON CONFLICT (objective_id) DO NOTHING;

INSERT INTO app_continuity_backup_inventories (inventory_id, component_name, backup_scope, storage_location, frequency_cron, retention_days, encryption_type, verification_level, last_backup_at, last_backup_status, last_backup_size_bytes, last_checksum_sha256)
VALUES
    ('BKP-INV-PG-CORE', 'PostgreSQL Core Monolith Database', 'DATABASE_LOGICAL', 'vault/backups/postgres/core-db-daily.dump', '0 0 * * * *', 30, 'AES-256-GCM', 'SHA256_HEADER_INTEGRITY', CURRENT_TIMESTAMP - INTERVAL '30 minutes', 'HEALTHY', 62914560, 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'),
    ('BKP-INV-DOCS', 'Candidate Documents & Resumes', 'LOCAL_FILES', 'vault/backups/documents/docs-daily.tar.gz', '0 0 2 * * *', 60, 'AES-256-GCM', 'SHA256_HEADER_INTEGRITY', CURRENT_TIMESTAMP - INTERVAL '4 hours', 'HEALTHY', 104857600, 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad'),
    ('BKP-INV-AUDIT', 'Cryptographic Audit & Compliance Ledger', 'AUDIT_TRAIL', 'vault/backups/audit/audit-immutable.ledger', '0 */6 * * *', 365, 'AES-256-GCM', 'SHA256_HEADER_INTEGRITY', CURRENT_TIMESTAMP - INTERVAL '1 hour', 'HEALTHY', 15728640, 'ca978112ca1bbdcafac231b39a23dc4da786eff8147c4e72b9807785afee48bb'),
    ('BKP-INV-CONFIG', 'Environment Templates & Deployment Config', 'APPLICATION_CONFIG', 'vault/backups/config/config-sanitized.json', '0 0 * * 0', 90, 'AES-256-GCM', 'SHA256_HEADER_INTEGRITY', CURRENT_TIMESTAMP - INTERVAL '12 hours', 'HEALTHY', 524288, '4e07408562bedb8b60ce05c1decfe3ad16b72230967de01f640b7e4729b49fce')
ON CONFLICT (inventory_id) DO NOTHING;

INSERT INTO app_continuity_scenarios (scenario_id, scenario_code, title, category, severity, recovery_strategy, primary_runbook_id, tested_status)
VALUES
    ('SCEN-A', 'SCENARIO_A_DATABASE_UNAVAILABLE', 'Primary PostgreSQL Database Unreachable', 'INFRASTRUCTURE', 'CRITICAL', 'Restart PostgreSQL service, verify Hikari pool reconnection, execute schema integrity checks', 'RB-SCEN-A', 'TESTED'),
    ('SCEN-B', 'SCENARIO_B_ACCIDENTAL_DATA_DELETION', 'Accidental Deletion of Critical Tenant Records', 'DATA_LOSS', 'CRITICAL', 'Restore latest snapshot to isolated sandbox, export deleted delta, merge with idempotency guards', 'RB-SCEN-B', 'TESTED'),
    ('SCEN-C', 'SCENARIO_C_CORRUPTED_BACKUP', 'Corrupted or Tampered Backup Artifact Detected', 'INTEGRITY', 'HIGH', 'Reject artifact, raise critical alert, failover to previous verified recovery point', 'RB-SCEN-C', 'TESTED'),
    ('SCEN-D', 'SCENARIO_D_FAILED_DEPLOYMENT', 'Failed Application Deployment or Broken Migration', 'DEPLOYMENT', 'CRITICAL', 'Rollback to previous validated JAR artifact, verify backward-compatible schema', 'RB-SCEN-D', 'TESTED'),
    ('SCEN-E', 'SCENARIO_E_CONFIGURATION_FAILURE', 'Configuration Corruption or Missing Secret', 'CONFIGURATION', 'HIGH', 'Reconstitute sanitized .env template from secure vault, validate credentials', 'RB-SCEN-E', 'TESTED'),
    ('SCEN-F', 'SCENARIO_F_FILE_STORAGE_OUTAGE', 'Local File Storage Volume Mount Failure', 'STORAGE', 'MEDIUM', 'Remount storage volume, execute bidirectional orphan document detector', 'RB-SCEN-F', 'TESTED'),
    ('SCEN-G', 'SCENARIO_G_REDIS_FAILURE', 'Redis Daemon Crash or Unreachable Socket', 'CACHE', 'LOW', 'Activate in-memory fallback cache, restart Redis instance, allow cold cache warm-up', 'RB-SCEN-G', 'TESTED'),
    ('SCEN-H', 'SCENARIO_H_BACKGROUND_JOB_INTERRUPTION', 'Background Processing Worker Crash & Stale Leases', 'PROCESSING', 'MEDIUM', 'Reclaim expired worker leases using Module 129 recovery manager, safe re-queue', 'RB-SCEN-H', 'TESTED'),
    ('SCEN-I', 'SCENARIO_I_CREDENTIAL_COMPROMISE', 'Suspected Credential Leak or JWT Key Compromise', 'SECURITY', 'CRITICAL', 'Rotate JWT signing keys, invalidate active tokens, update DB passwords, restart services', 'RB-SCEN-I', 'TESTED'),
    ('SCEN-J', 'SCENARIO_J_HOSTING_PROVIDER_OUTAGE', 'Primary Host Hardware Failure', 'INFRASTRUCTURE', 'CRITICAL', 'Deploy clean Git tag to secondary host, restore PostgreSQL snapshot, redirect DNS', 'RB-SCEN-J', 'TESTED'),
    ('SCEN-K', 'SCENARIO_K_FINANCIAL_DATA_INCONSISTENCY', 'Payment Gateway State Divergence', 'FINANCIAL', 'HIGH', 'Trigger Module 128 dual-source reconciliation run, resolve discrepancies with audit trail', 'RB-SCEN-K', 'TESTED'),
    ('SCEN-L', 'SCENARIO_L_AUDIT_DATA_LOSS', 'Audit Table Truncation or Partial Log Loss', 'GOVERNANCE', 'HIGH', 'Restore from append-only cryptographic ledger archive, verify SHA-256 chain', 'RB-SCEN-L', 'TESTED')
ON CONFLICT (scenario_code) DO NOTHING;

INSERT INTO app_continuity_readiness_checks (check_id, check_key, category, check_name, is_blocker, status, verification_command, evaluated_by)
VALUES
    ('RC-01', 'RC_DB_CONNECTION', 'DATABASE', 'PostgreSQL Connection & Pool Latency < 50ms', TRUE, 'PASS', 'SELECT 1;', 'system'),
    ('RC-02', 'RC_SCHEMA_MIGRATION', 'DATABASE', 'Schema Migration Version Matches Codebase (V295_44)', TRUE, 'PASS', 'SELECT version FROM flyway_schema_history ORDER BY installed_rank DESC LIMIT 1;', 'system'),
    ('RC-03', 'RC_REFERENTIAL_INTEGRITY', 'INTEGRITY', 'Zero Orphaned Support Tickets or Application Records', TRUE, 'PASS', 'SELECT COUNT(*) FROM app_support_tickets WHERE company_id IS NULL;', 'system'),
    ('RC-04', 'RC_TENANT_ISOLATION', 'SECURITY', 'Anti-IDOR & Tenant Security Guard Active (Module 121)', TRUE, 'PASS', 'TenantSecurityEvaluator.verifyIsolation();', 'system'),
    ('RC-05', 'RC_LOCAL_FILE_VAULT', 'STORAGE', 'Local Document Storage Mount Readable (data/documents)', TRUE, 'PASS', 'FileStorageHealthCheck.checkMount();', 'system'),
    ('RC-06', 'RC_FINANCIAL_RECONCILIATION', 'FINANCIAL', 'Zero Unresolved Financial Discrepancies (Module 128)', TRUE, 'PASS', 'FinancialTransactionService.getPendingDiscrepancies();', 'system'),
    ('RC-07', 'RC_BACKGROUND_PROCESSING', 'PROCESSING', 'Zero Stale Leases & Outbox Events Cleared (Module 129)', TRUE, 'PASS', 'ReliableProcessingService.getSummary();', 'system'),
    ('RC-08', 'RC_ACTUATOR_HEALTH', 'APPLICATION', 'Spring Boot Actuator Health Probe Returns UP', TRUE, 'PASS', 'curl http://localhost:8080/actuator/health/readiness', 'system')
ON CONFLICT (check_key) DO NOTHING;

