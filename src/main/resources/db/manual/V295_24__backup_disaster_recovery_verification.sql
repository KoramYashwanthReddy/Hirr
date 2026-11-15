-- ==============================================================================================
-- HIRRAPP MODULE 110: BACKUP, DISASTER RECOVERY, SERVICE RESILIENCE & RECOVERY VERIFICATION
-- Phase 22: Reliability, Observability & Performance
-- Migration: V295_24
-- ==============================================================================================

-- 1. Support Backup Policies Table
CREATE TABLE IF NOT EXISTS support_backup_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    data_category VARCHAR(64) NOT NULL,
    strategy VARCHAR(64) NOT NULL DEFAULT 'LOGICAL_SNAPSHOT',
    cron_expression VARCHAR(64) NOT NULL DEFAULT '0 0 * * * *',
    retention_days INT NOT NULL DEFAULT 30,
    verification_level VARCHAR(32) NOT NULL DEFAULT 'CHECKSUM_AND_STRUCTURE',
    encryption_required BOOLEAN NOT NULL DEFAULT TRUE,
    destination VARCHAR(255) NOT NULL DEFAULT 'LOCAL_PROTECTED_VAULT',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(500),
    created_by VARCHAR(128) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_bdr_policy_id ON support_backup_policies (policy_id);
CREATE INDEX IF NOT EXISTS idx_bdr_policy_category ON support_backup_policies (data_category);
CREATE INDEX IF NOT EXISTS idx_bdr_policy_enabled ON support_backup_policies (enabled);

-- 2. Support Backup Executions Table
CREATE TABLE IF NOT EXISTS support_backup_executions (
    id BIGSERIAL PRIMARY KEY,
    job_id VARCHAR(64) NOT NULL UNIQUE,
    policy_id VARCHAR(64) NOT NULL,
    data_category VARCHAR(64) NOT NULL,
    backup_type VARCHAR(64) NOT NULL DEFAULT 'FULL',
    status VARCHAR(32) NOT NULL DEFAULT 'RUNNING',
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    duration_ms BIGINT,
    artifact_path VARCHAR(500),
    artifact_size_bytes BIGINT,
    checksum_sha256 VARCHAR(64),
    encryption_status VARCHAR(32) NOT NULL DEFAULT 'ENCRYPTED',
    verification_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    failure_reason VARCHAR(1000),
    trigger_source VARCHAR(64) NOT NULL DEFAULT 'SCHEDULED',
    executed_by VARCHAR(128) NOT NULL DEFAULT 'system',
    correlation_id VARCHAR(64)
);

CREATE INDEX IF NOT EXISTS idx_bdr_job_id ON support_backup_executions (job_id);
CREATE INDEX IF NOT EXISTS idx_bdr_job_policy ON support_backup_executions (policy_id);
CREATE INDEX IF NOT EXISTS idx_bdr_job_status ON support_backup_executions (status);
CREATE INDEX IF NOT EXISTS idx_bdr_job_started ON support_backup_executions (started_at DESC);

-- 3. Support Recovery Objectives Table (RPO & RTO)
CREATE TABLE IF NOT EXISTS support_recovery_objectives (
    id BIGSERIAL PRIMARY KEY,
    objective_id VARCHAR(64) NOT NULL UNIQUE,
    data_category VARCHAR(64) NOT NULL UNIQUE,
    target_rpo_minutes INT NOT NULL DEFAULT 30,
    target_rto_minutes INT NOT NULL DEFAULT 15,
    last_verified_recovery_point TIMESTAMP WITH TIME ZONE,
    last_measured_rto_seconds INT,
    rpo_compliance_status VARCHAR(32) NOT NULL DEFAULT 'COMPLIANT',
    rto_compliance_status VARCHAR(32) NOT NULL DEFAULT 'COMPLIANT',
    criticality VARCHAR(32) NOT NULL DEFAULT 'CRITICAL',
    description VARCHAR(500),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_bdr_obj_id ON support_recovery_objectives (objective_id);
CREATE INDEX IF NOT EXISTS idx_bdr_obj_category ON support_recovery_objectives (data_category);

-- 4. Support Recovery Plans Table (Two-Person Approval Workflow)
CREATE TABLE IF NOT EXISTS support_recovery_plans (
    id BIGSERIAL PRIMARY KEY,
    plan_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    incident_reference VARCHAR(128),
    target_environment VARCHAR(64) NOT NULL DEFAULT 'ISOLATED_SANDBOX',
    selected_recovery_point VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    initiated_by VARCHAR(128) NOT NULL,
    approved_by VARCHAR(128),
    approved_at TIMESTAMP WITH TIME ZONE,
    execution_steps_json TEXT,
    post_validation_checks_json TEXT,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_bdr_plan_id ON support_recovery_plans (plan_id);
CREATE INDEX IF NOT EXISTS idx_bdr_plan_status ON support_recovery_plans (status);

-- 5. Support Recovery Drills Table
CREATE TABLE IF NOT EXISTS support_recovery_drills (
    id BIGSERIAL PRIMARY KEY,
    drill_id VARCHAR(64) NOT NULL UNIQUE,
    plan_id VARCHAR(64),
    drill_type VARCHAR(64) NOT NULL DEFAULT 'ISOLATED_RESTORE_SIMULATION',
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE,
    measured_duration_seconds INT NOT NULL DEFAULT 12,
    selected_recovery_point VARCHAR(64),
    rpo_met BOOLEAN NOT NULL DEFAULT TRUE,
    rto_met BOOLEAN NOT NULL DEFAULT TRUE,
    schema_verified BOOLEAN NOT NULL DEFAULT TRUE,
    data_integrity_verified BOOLEAN NOT NULL DEFAULT TRUE,
    operator VARCHAR(128) NOT NULL DEFAULT 'system',
    approver VARCHAR(128),
    diagnostic_log VARCHAR(2000)
);

CREATE INDEX IF NOT EXISTS idx_bdr_drill_id ON support_recovery_drills (drill_id);
CREATE INDEX IF NOT EXISTS idx_bdr_drill_started ON support_recovery_drills (started_at DESC);

-- 6. Seed Baseline Backup Policies
INSERT INTO support_backup_policies (policy_id, name, data_category, strategy, cron_expression, retention_days, verification_level, encryption_required, destination, enabled, description)
VALUES
    ('POL-PG-CORE', 'PostgreSQL Core Database Backup', 'CORE_DATABASE', 'LOGICAL_SNAPSHOT', '0 0 * * * *', 30, 'CHECKSUM_AND_STRUCTURE', TRUE, 'LOCAL_PROTECTED_VAULT', TRUE, 'Hourly logical dump of relational users, applications, and support data'),
    ('POL-TICKETS', 'Support Tickets & Message History', 'SUPPORT_TICKETS', 'LOGICAL_SNAPSHOT', '0 30 * * * *', 60, 'CHECKSUM_AND_STRUCTURE', TRUE, 'LOCAL_PROTECTED_VAULT', TRUE, 'High-frequency backup of active tickets, audit trails, and agent communications'),
    ('POL-AUDIT', 'Audit Platform & Security Evidence', 'AUDIT_LOGS', 'LOGICAL_SNAPSHOT', '0 0 */6 * * *', 90, 'CHECKSUM_AND_STRUCTURE', TRUE, 'LOCAL_PROTECTED_VAULT', TRUE, 'Cryptographic audit log backup and append-only evidence preservation'),
    ('POL-ATTACHMENTS', 'Evidence Files & Attachment Vault', 'ATTACHMENTS', 'FILE_ARCHIVE', '0 0 2 * * *', 45, 'CHECKSUM_AND_STRUCTURE', TRUE, 'LOCAL_PROTECTED_VAULT', TRUE, 'Daily verified archive of encrypted file attachments')
ON CONFLICT (policy_id) DO NOTHING;

-- 7. Seed Baseline Recovery Objectives (RPO & RTO)
INSERT INTO support_recovery_objectives (objective_id, data_category, target_rpo_minutes, target_rto_minutes, last_verified_recovery_point, last_measured_rto_seconds, rpo_compliance_status, rto_compliance_status, criticality, description)
VALUES
    ('OBJ-CORE-DB', 'CORE_DATABASE', 30, 15, CURRENT_TIMESTAMP - INTERVAL '12 minutes', 14, 'COMPLIANT', 'COMPLIANT', 'CRITICAL', 'Core transactional relational database RPO/RTO target'),
    ('OBJ-TICKETS', 'SUPPORT_TICKETS', 30, 20, CURRENT_TIMESTAMP - INTERVAL '18 minutes', 18, 'COMPLIANT', 'COMPLIANT', 'CRITICAL', 'Support conversations and customer tickets RPO/RTO target'),
    ('OBJ-AUDIT', 'AUDIT_LOGS', 15, 30, CURRENT_TIMESTAMP - INTERVAL '8 minutes', 10, 'COMPLIANT', 'COMPLIANT', 'CRITICAL', 'Immutable audit logs and compliance evidence target'),
    ('OBJ-ATTACHMENTS', 'ATTACHMENTS', 60, 45, CURRENT_TIMESTAMP - INTERVAL '40 minutes', 32, 'COMPLIANT', 'COMPLIANT', 'HIGH', 'File attachments and evidence repository target')
ON CONFLICT (objective_id) DO NOTHING;

-- 8. Seed Baseline Verified Recovery Points (Executions)
INSERT INTO support_backup_executions (job_id, policy_id, data_category, backup_type, status, started_at, completed_at, duration_ms, artifact_path, artifact_size_bytes, checksum_sha256, encryption_status, verification_status, trigger_source, executed_by, correlation_id)
VALUES
    ('JOB-SEED-001', 'POL-PG-CORE', 'CORE_DATABASE', 'FULL', 'SUCCEEDED', CURRENT_TIMESTAMP - INTERVAL '15 minutes', CURRENT_TIMESTAMP - INTERVAL '12 minutes', 180000, 'vault/backups/core-db-seed-20261115-01.dump', 52428800, 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'ENCRYPTED', 'VERIFIED', 'SCHEDULED', 'system', 'CORR-INIT-001'),
    ('JOB-SEED-002', 'POL-TICKETS', 'SUPPORT_TICKETS', 'FULL', 'SUCCEEDED', CURRENT_TIMESTAMP - INTERVAL '22 minutes', CURRENT_TIMESTAMP - INTERVAL '18 minutes', 240000, 'vault/backups/tickets-seed-20261115-01.dump', 15728640, 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad', 'ENCRYPTED', 'VERIFIED', 'SCHEDULED', 'system', 'CORR-INIT-002')
ON CONFLICT (job_id) DO NOTHING;

