-- ==============================================================================================
-- HIRRAPP MODULE 115: DEPLOYMENT SAFETY, ROLLBACK PROCEDURES & RELEASE GOVERNANCE
-- Phase 24: Production Deployment, Release Governance & Operational Readiness
-- Migration: V295_29
-- ==============================================================================================

-- 1. Support Release Definitions Table
CREATE TABLE IF NOT EXISTS support_release_definitions (
    id BIGSERIAL PRIMARY KEY,
    release_id VARCHAR(64) NOT NULL UNIQUE,
    release_version VARCHAR(32) NOT NULL,
    name VARCHAR(128) NOT NULL,
    target_environment VARCHAR(64) NOT NULL DEFAULT 'STAGING',
    artifact_id VARCHAR(64) NOT NULL,
    artifact_digest VARCHAR(128) NOT NULL,
    commit_sha VARCHAR(64) NOT NULL,
    branch VARCHAR(128) NOT NULL DEFAULT 'main',
    status VARCHAR(32) NOT NULL DEFAULT 'READY_FOR_APPROVAL',
    approval_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    approved_by VARCHAR(128),
    two_person_approver VARCHAR(128),
    database_migration_required BOOLEAN NOT NULL DEFAULT FALSE,
    database_compatibility_status VARCHAR(64) NOT NULL DEFAULT 'COMPATIBLE',
    deployment_strategy VARCHAR(64) NOT NULL DEFAULT 'ROLLING',
    change_summary TEXT,
    health_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    automated_tests_passed BOOLEAN NOT NULL DEFAULT TRUE,
    contract_compatible BOOLEAN NOT NULL DEFAULT TRUE,
    rollback_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    previous_release_id VARCHAR(64),
    deployed_at TIMESTAMP WITH TIME ZONE,
    approved_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(128) NOT NULL DEFAULT 'release-engineer',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rel_def_id ON support_release_definitions (release_id);
CREATE INDEX IF NOT EXISTS idx_rel_def_env ON support_release_definitions (target_environment);
CREATE INDEX IF NOT EXISTS idx_rel_def_status ON support_release_definitions (status);

-- 2. Support Release Deployments Table
CREATE TABLE IF NOT EXISTS support_release_deployments (
    id BIGSERIAL PRIMARY KEY,
    deployment_id VARCHAR(64) NOT NULL UNIQUE,
    release_id VARCHAR(64) NOT NULL,
    target_environment VARCHAR(64) NOT NULL,
    strategy VARCHAR(64) NOT NULL DEFAULT 'ROLLING',
    status VARCHAR(32) NOT NULL DEFAULT 'SUCCEEDED',
    health_check_status VARCHAR(32) NOT NULL DEFAULT 'HEALTHY',
    smoke_test_status VARCHAR(32) NOT NULL DEFAULT 'PASSED',
    duration_ms BIGINT NOT NULL DEFAULT 0,
    deployed_by VARCHAR(128) NOT NULL DEFAULT 'sre-runner',
    started_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    execution_logs TEXT
);

CREATE INDEX IF NOT EXISTS idx_rel_dep_id ON support_release_deployments (deployment_id);
CREATE INDEX IF NOT EXISTS idx_rel_dep_rel_id ON support_release_deployments (release_id);
CREATE INDEX IF NOT EXISTS idx_rel_dep_status ON support_release_deployments (status);

-- 3. Support Release Rollbacks Table
CREATE TABLE IF NOT EXISTS support_release_rollbacks (
    id BIGSERIAL PRIMARY KEY,
    rollback_id VARCHAR(64) NOT NULL UNIQUE,
    source_release_id VARCHAR(64) NOT NULL,
    target_release_id VARCHAR(64) NOT NULL,
    target_environment VARCHAR(64) NOT NULL,
    rollback_reason VARCHAR(500) NOT NULL,
    eligibility_status VARCHAR(64) NOT NULL DEFAULT 'ELIGIBLE',
    execution_status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    authorized_by VARCHAR(128) NOT NULL,
    two_person_authorizer VARCHAR(128),
    duration_ms BIGINT NOT NULL DEFAULT 0,
    health_post_rollback VARCHAR(32) NOT NULL DEFAULT 'HEALTHY',
    executed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    notes TEXT
);

CREATE INDEX IF NOT EXISTS idx_rel_rb_id ON support_release_rollbacks (rollback_id);
CREATE INDEX IF NOT EXISTS idx_rel_rb_src ON support_release_rollbacks (source_release_id);
CREATE INDEX IF NOT EXISTS idx_rel_rb_tgt ON support_release_rollbacks (target_release_id);

-- 4. Support Release Audit Events Table
CREATE TABLE IF NOT EXISTS support_release_audit_events (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(64) NOT NULL UNIQUE,
    release_id VARCHAR(64) NOT NULL,
    event_type VARCHAR(64) NOT NULL,
    actor VARCHAR(128) NOT NULL,
    details TEXT NOT NULL,
    timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rel_audit_id ON support_release_audit_events (audit_id);
CREATE INDEX IF NOT EXISTS idx_rel_audit_rel_id ON support_release_audit_events (release_id);
CREATE INDEX IF NOT EXISTS idx_rel_audit_time ON support_release_audit_events (timestamp);

-- 5. Seed Initial Release Definitions
INSERT INTO support_release_definitions (
    release_id, release_version, name, target_environment, artifact_id,
    artifact_digest, commit_sha, branch, status, approval_status, approved_by,
    two_person_approver, database_migration_required, database_compatibility_status, previous_release_id, created_by
) VALUES
(
    'REL-PROD-2026-v2.0.0',
    '2.0.0',
    'HirrApp Enterprise Support Baseline Release',
    'PRODUCTION',
    'ART-BUILD-9001',
    'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855',
    'a1b2c3d4e5f60011223344556677889900aabbcc',
    'main',
    'VERIFIED_HEALTHY',
    'APPROVED',
    'release-lead',
    'vp-engineering',
    FALSE,
    'COMPATIBLE',
    NULL,
    'lead-architect'
),
(
    'REL-STAGING-2026-v2.1.0',
    '2.1.0',
    'HirrApp Delivery & Migration Feature Release',
    'STAGING',
    'ART-BUILD-9002',
    'f2ca1bb6c7e907d06dafe4687e579fce76b37e4e93b7605022da52e6ccc26fd2',
    'b2c3d4e5f6a111223344556677889900aabbccdd',
    'main',
    'READY_FOR_APPROVAL',
    'PENDING',
    NULL,
    NULL,
    TRUE,
    'COMPATIBLE',
    'REL-PROD-2026-v2.0.0',
    'release-lead'
)
ON CONFLICT (release_id) DO NOTHING;

-- 6. Seed Initial Deployment Execution
INSERT INTO support_release_deployments (
    deployment_id, release_id, target_environment, strategy, status,
    health_check_status, smoke_test_status, duration_ms, deployed_by, execution_logs
) VALUES
(
    'DEP-REL-PROD-001',
    'REL-PROD-2026-v2.0.0',
    'PRODUCTION',
    'ROLLING',
    'SUCCEEDED',
    'HEALTHY',
    'PASSED',
    4200,
    'release-bot',
    'Rolling deployment completed successfully. Actuator readiness probe HTTP 200 OK. Smoke test suite passed.'
)
ON CONFLICT (deployment_id) DO NOTHING;

-- 7. Seed Initial Audit Events
INSERT INTO support_release_audit_events (
    audit_id, release_id, event_type, actor, details
) VALUES
(
    'AUD-REL-001',
    'REL-PROD-2026-v2.0.0',
    'RELEASE_CREATED',
    'lead-architect',
    'Authoritative release record created for version 2.0.0 with SHA-256 artifact digest.'
),
(
    'AUD-REL-002',
    'REL-PROD-2026-v2.0.0',
    'RELEASE_APPROVED',
    'release-lead,vp-engineering',
    'Two-person approval recorded for production release.'
),
(
    'AUD-REL-003',
    'REL-PROD-2026-v2.0.0',
    'HEALTH_VERIFIED',
    'sre-runner',
    'Post-deployment health verification confirmed healthy status across all probes.'
)
ON CONFLICT (audit_id) DO NOTHING;
