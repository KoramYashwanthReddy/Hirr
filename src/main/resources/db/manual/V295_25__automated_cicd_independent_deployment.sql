-- ==============================================================================================
-- HIRRAPP MODULE 111: AUTOMATED CI/CD PIPELINES & INDEPENDENT SERVICE DEPLOYMENT
-- Phase 23: Delivery, Integration & Migration
-- Migration: V295_25
-- ==============================================================================================

-- 1. Support Delivery Pipelines Table
CREATE TABLE IF NOT EXISTS support_delivery_pipelines (
    id BIGSERIAL PRIMARY KEY,
    pipeline_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    branch_pattern VARCHAR(128) NOT NULL DEFAULT 'main',
    target_environment VARCHAR(64) NOT NULL DEFAULT 'STAGING',
    auto_deploy BOOLEAN NOT NULL DEFAULT FALSE,
    quality_gate_profile VARCHAR(64) NOT NULL DEFAULT 'STRICT',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(500),
    created_by VARCHAR(128) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_deliv_pipe_id ON support_delivery_pipelines (pipeline_id);
CREATE INDEX IF NOT EXISTS idx_deliv_pipe_env ON support_delivery_pipelines (target_environment);
CREATE INDEX IF NOT EXISTS idx_deliv_pipe_enabled ON support_delivery_pipelines (enabled);

-- 2. Support Build Artifacts Table (Immutable Artifact Provenance)
CREATE TABLE IF NOT EXISTS support_build_artifacts (
    id BIGSERIAL PRIMARY KEY,
    artifact_id VARCHAR(64) NOT NULL UNIQUE,
    version_tag VARCHAR(64) NOT NULL,
    commit_sha VARCHAR(64) NOT NULL,
    branch VARCHAR(128) NOT NULL DEFAULT 'main',
    artifact_path VARCHAR(500) NOT NULL,
    artifact_size_bytes BIGINT NOT NULL,
    checksum_sha256 VARCHAR(64) NOT NULL,
    sbom_digest VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'VALIDATED',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_deliv_art_id ON support_build_artifacts (artifact_id);
CREATE INDEX IF NOT EXISTS idx_deliv_art_ver ON support_build_artifacts (version_tag);
CREATE INDEX IF NOT EXISTS idx_deliv_art_sha ON support_build_artifacts (commit_sha);
CREATE INDEX IF NOT EXISTS idx_deliv_art_status ON support_build_artifacts (status);

-- 3. Support Deployment Executions Table
CREATE TABLE IF NOT EXISTS support_deployment_executions (
    id BIGSERIAL PRIMARY KEY,
    deployment_id VARCHAR(64) NOT NULL UNIQUE,
    pipeline_id VARCHAR(64) NOT NULL,
    artifact_id VARCHAR(64) NOT NULL,
    target_environment VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'QUEUED',
    initiated_by VARCHAR(128) NOT NULL,
    approved_by VARCHAR(128),
    approved_at TIMESTAMP WITH TIME ZONE,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    duration_ms BIGINT,
    rollback_target_artifact_id VARCHAR(64),
    failure_reason VARCHAR(1000),
    correlation_id VARCHAR(64),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_deliv_dep_id ON support_deployment_executions (deployment_id);
CREATE INDEX IF NOT EXISTS idx_deliv_dep_pipe ON support_deployment_executions (pipeline_id);
CREATE INDEX IF NOT EXISTS idx_deliv_dep_env ON support_deployment_executions (target_environment);
CREATE INDEX IF NOT EXISTS idx_deliv_dep_status ON support_deployment_executions (status);
CREATE INDEX IF NOT EXISTS idx_deliv_dep_created ON support_deployment_executions (created_at DESC);

-- 4. Support Deployment Verifications Table
CREATE TABLE IF NOT EXISTS support_deployment_verifications (
    id BIGSERIAL PRIMARY KEY,
    verification_id VARCHAR(64) NOT NULL UNIQUE,
    deployment_id VARCHAR(64) NOT NULL,
    health_check_passed BOOLEAN NOT NULL DEFAULT TRUE,
    database_connectivity_passed BOOLEAN NOT NULL DEFAULT TRUE,
    smoke_tests_passed BOOLEAN NOT NULL DEFAULT TRUE,
    latency_p95_ms DOUBLE PRECISION NOT NULL DEFAULT 45.0,
    error_rate_percent DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    verified_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    diagnostic_log VARCHAR(2000)
);

CREATE INDEX IF NOT EXISTS idx_deliv_ver_id ON support_deployment_verifications (verification_id);
CREATE INDEX IF NOT EXISTS idx_deliv_ver_dep ON support_deployment_verifications (deployment_id);

-- 5. Seed Baseline Delivery Pipelines
INSERT INTO support_delivery_pipelines (pipeline_id, name, branch_pattern, target_environment, auto_deploy, quality_gate_profile, enabled, description)
VALUES
    ('PIPE-SANDBOX-CD', 'Sandbox Continuous Delivery Pipeline', 'develop', 'SANDBOX', TRUE, 'STANDARD', TRUE, 'Automated build and deploy to isolated sandbox on develop merges'),
    ('PIPE-STAGING-CI', 'Staging Quality Gate & Deployment', 'main', 'STAGING', TRUE, 'STRICT', TRUE, 'Full regression validation, SBOM generation, and deployment to Staging'),
    ('PIPE-PROD-RELEASE', 'Production Controlled Release Pipeline', 'release/*', 'PRODUCTION', FALSE, 'STRICT', TRUE, 'Two-person approval gated release pipeline for live production traffic')
ON CONFLICT (pipeline_id) DO NOTHING;

-- 6. Seed Baseline Validated Release Artifacts
INSERT INTO support_build_artifacts (artifact_id, version_tag, commit_sha, branch, artifact_path, artifact_size_bytes, checksum_sha256, sbom_digest, status)
VALUES
    ('ART-v1.10.0', 'v1.10.0', 'c4a8f901b234567890abcdef1234567890abcdef', 'main', 'target/hyrrapp-1.10.0.jar', 134217728, 'a1b2c3d4e5f67890123456789abcdef0123456789abcdef0123456789abcdef0', 'sbom-cdx-1.10.0-sha256', 'DEPLOYED'),
    ('ART-v1.11.0-RC1', 'v1.11.0-RC1', 'e8f7a6b5c4d3210987fedcba0987654321fedcba', 'main', 'target/hyrrapp-1.11.0-RC1.jar', 136314880, 'f0e1d2c3b4a59687786950413221100ffeeddccbbaa99887766554433221100f', 'sbom-cdx-1.11.0-sha256', 'VALIDATED')
ON CONFLICT (artifact_id) DO NOTHING;

-- 7. Seed Baseline Deployment Executions
INSERT INTO support_deployment_executions (deployment_id, pipeline_id, artifact_id, target_environment, status, initiated_by, approved_by, approved_at, started_at, completed_at, duration_ms, rollback_target_artifact_id, correlation_id)
VALUES
    ('DEP-STAGING-001', 'PIPE-STAGING-CI', 'ART-v1.10.0', 'STAGING', 'SUCCESSFUL', 'devops-lead@hyrrapp.com', 'release-manager@hyrrapp.com', CURRENT_TIMESTAMP - INTERVAL '2 hours', CURRENT_TIMESTAMP - INTERVAL '2 hours', CURRENT_TIMESTAMP - INTERVAL '115 minutes', 300000, NULL, 'CORR-DEP-001')
ON CONFLICT (deployment_id) DO NOTHING;

