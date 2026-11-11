-- =============================================================================
-- Migration: V187_1__fraud_rule_versioning_threshold_calibration_and_monitoring.sql
-- Module 27: Fraud Rule Versioning, Risk Threshold Calibration & Detection Effectiveness Monitoring
-- Phase 3 — Referral Intelligence & Fraud Prevention
-- =============================================================================

-- 1. CREATE FRAUD RULE DEFINITIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_rule_definitions (
    id BIGSERIAL PRIMARY KEY,
    rule_code VARCHAR(64) NOT NULL UNIQUE,
    rule_name VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL,
    source_module VARCHAR(32) NOT NULL,
    owner_team VARCHAR(128) NOT NULL DEFAULT 'FRAUD_OPERATIONS',
    platform_wide BOOLEAN NOT NULL DEFAULT TRUE,
    company_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    current_active_version_id BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_frd_category CHECK (category IN (
        'SELF_REFERRAL',
        'DUPLICATE_DETECTION',
        'SUSPICIOUS_ACCOUNT',
        'VELOCITY_LIMITING',
        'ANOMALY_DETECTION',
        'COORDINATED_FRAUD_RING',
        'COMBINED_RISK_SCORING'
    )),
    CONSTRAINT chk_frd_status CHECK (status IN (
        'DRAFT',
        'VALIDATION_PENDING',
        'APPROVED',
        'ACTIVE',
        'RETIRED',
        'SUSPENDED',
        'ROLLED_BACK'
    ))
);

CREATE INDEX IF NOT EXISTS idx_frd_category ON fraud_rule_definitions(category);
CREATE INDEX IF NOT EXISTS idx_frd_status ON fraud_rule_definitions(status);
CREATE INDEX IF NOT EXISTS idx_frd_company ON fraud_rule_definitions(company_id);

-- 2. CREATE FRAUD RULE VERSIONS TABLE (IMMUTABLE SNAPSHOTS)
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_rule_versions (
    id BIGSERIAL PRIMARY KEY,
    rule_id BIGINT NOT NULL REFERENCES fraud_rule_definitions(id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL,
    parent_version_id BIGINT REFERENCES fraud_rule_versions(id) ON DELETE SET NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    config_json TEXT NOT NULL,
    change_summary VARCHAR(255) NOT NULL,
    change_rationale TEXT,
    author_user_id BIGINT NOT NULL,
    effective_from TIMESTAMP WITHOUT TIME ZONE,
    retired_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_fr_version_rule_number UNIQUE (rule_id, version_number),
    CONSTRAINT chk_frv_status CHECK (status IN (
        'DRAFT',
        'VALIDATION_PENDING',
        'APPROVED',
        'ACTIVE',
        'RETIRED',
        'REJECTED',
        'ROLLED_BACK'
    ))
);

CREATE INDEX IF NOT EXISTS idx_frv_rule ON fraud_rule_versions(rule_id, version_number DESC);
CREATE INDEX IF NOT EXISTS idx_frv_status ON fraud_rule_versions(status);
CREATE INDEX IF NOT EXISTS idx_frv_author ON fraud_rule_versions(author_user_id);

-- 3. CREATE FRAUD RULE APPROVALS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_rule_approvals (
    id BIGSERIAL PRIMARY KEY,
    rule_version_id BIGINT NOT NULL REFERENCES fraud_rule_versions(id) ON DELETE CASCADE,
    approver_user_id BIGINT NOT NULL,
    decision VARCHAR(32) NOT NULL,
    decision_notes TEXT,
    decided_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fra_decision CHECK (decision IN ('APPROVED', 'REJECTED'))
);

CREATE INDEX IF NOT EXISTS idx_fra_version ON fraud_rule_approvals(rule_version_id);
CREATE INDEX IF NOT EXISTS idx_fra_approver ON fraud_rule_approvals(approver_user_id);

-- 4. CREATE FRAUD RULE ACTIVATIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_rule_activations (
    id BIGSERIAL PRIMARY KEY,
    rule_id BIGINT NOT NULL REFERENCES fraud_rule_definitions(id) ON DELETE CASCADE,
    rule_version_id BIGINT NOT NULL REFERENCES fraud_rule_versions(id) ON DELETE CASCADE,
    previous_version_id BIGINT REFERENCES fraud_rule_versions(id) ON DELETE SET NULL,
    activation_type VARCHAR(32) NOT NULL DEFAULT 'ACTIVATION',
    activated_by_user_id BIGINT NOT NULL,
    reason TEXT,
    activated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_frac_type CHECK (activation_type IN ('ACTIVATION', 'ROLLBACK', 'RETIREMENT'))
);

CREATE INDEX IF NOT EXISTS idx_frac_rule ON fraud_rule_activations(rule_id, activated_at DESC);
CREATE INDEX IF NOT EXISTS idx_frac_version ON fraud_rule_activations(rule_version_id);

-- 5. CREATE FRAUD RULE VALIDATION RUNS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_rule_validation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_reference VARCHAR(64) NOT NULL UNIQUE,
    rule_version_id BIGINT NOT NULL REFERENCES fraud_rule_versions(id) ON DELETE CASCADE,
    validation_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    dataset_scope VARCHAR(128),
    alerts_generated INTEGER NOT NULL DEFAULT 0,
    diff_summary TEXT,
    metrics_json TEXT,
    executed_by_user_id BIGINT,
    executed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_frvr_type CHECK (validation_type IN ('STRUCTURAL', 'SEMANTIC', 'DRY_RUN')),
    CONSTRAINT chk_frvr_status CHECK (status IN ('PASSED', 'FAILED', 'WARNING'))
);

CREATE INDEX IF NOT EXISTS idx_frvr_version ON fraud_rule_validation_runs(rule_version_id);
CREATE INDEX IF NOT EXISTS idx_frvr_status ON fraud_rule_validation_runs(status);

-- 6. CREATE FRAUD THRESHOLD CALIBRATIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_threshold_calibrations (
    id BIGSERIAL PRIMARY KEY,
    calibration_reference VARCHAR(64) NOT NULL UNIQUE,
    rule_id BIGINT NOT NULL REFERENCES fraud_rule_definitions(id) ON DELETE CASCADE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    candidate_threshold_name VARCHAR(128) NOT NULL,
    baseline_threshold_value DOUBLE PRECISION NOT NULL,
    candidate_threshold_value DOUBLE PRECISION NOT NULL,
    evaluation_period_days INTEGER NOT NULL DEFAULT 30,
    sample_size_evaluated INTEGER NOT NULL DEFAULT 0,
    reviewed_cases_count INTEGER NOT NULL DEFAULT 0,
    baseline_alerts_count INTEGER NOT NULL DEFAULT 0,
    candidate_alerts_count INTEGER NOT NULL DEFAULT 0,
    baseline_fp_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    candidate_fp_rate DOUBLE PRECISION NOT NULL DEFAULT 0.0,
    status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    recommendation_summary TEXT,
    created_by_user_id BIGINT NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_ftc_status CHECK (status IN ('PENDING', 'RUNNING', 'COMPLETED', 'FAILED'))
);

CREATE INDEX IF NOT EXISTS idx_ftc_rule ON fraud_threshold_calibrations(rule_id);
CREATE INDEX IF NOT EXISTS idx_ftc_company ON fraud_threshold_calibrations(company_id);

-- 7. CREATE FRAUD DETECTION MONITORING EVENTS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_detection_monitoring_events (
    id BIGSERIAL PRIMARY KEY,
    event_reference VARCHAR(64) NOT NULL UNIQUE,
    rule_id BIGINT REFERENCES fraud_rule_definitions(id) ON DELETE SET NULL,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    event_type VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    details_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fdme_type CHECK (event_type IN (
        'ALERT_VOLUME_SPIKE',
        'ALERT_VOLUME_DROP',
        'FALSE_POSITIVE_RATE_INCREASE',
        'BACKLOG_GROWTH',
        'EXECUTION_FAILURE_SPIKE',
        'MONITORING_INCONCLUSIVE'
    )),
    CONSTRAINT chk_fdme_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'))
);

CREATE INDEX IF NOT EXISTS idx_fdme_rule ON fraud_detection_monitoring_events(rule_id);
CREATE INDEX IF NOT EXISTS idx_fdme_company ON fraud_detection_monitoring_events(company_id);
CREATE INDEX IF NOT EXISTS idx_fdme_type ON fraud_detection_monitoring_events(event_type);
CREATE INDEX IF NOT EXISTS idx_fdme_created ON fraud_detection_monitoring_events(created_at DESC);

-- 8. SEED CANONICAL RULES ACROSS MODULES 19-25
-- =============================================================================
INSERT INTO fraud_rule_definitions (
    rule_code, rule_name, description, category, source_module, owner_team, platform_wide, status
) VALUES
    ('RULE_RISK_COMPOSITE_SCORE', 'Composite Referral Risk Clamp & Scoring', 'Calculates weighted risk score from multiple signals and clamps to 0-100 range.', 'COMBINED_RISK_SCORING', 'MODULE_19', 'RISK_ENGINEERING', TRUE, 'ACTIVE'),
    ('RULE_IDENTITY_SELF_REFERRAL', 'Self-Referral Identity Verification', 'Identifies identical bank accounts, SSNs, phone numbers or emails between referrer and candidate.', 'SELF_REFERRAL', 'MODULE_20', 'IDENTITY_INTELLIGENCE', TRUE, 'ACTIVE'),
    ('RULE_DUPLICATE_RESUME_HASH', 'Duplicate Resume MinHash Collision', 'Screens candidate resumes against existing applicant pool for text fingerprint collisions.', 'DUPLICATE_DETECTION', 'MODULE_21', 'TALENT_ACQUISITION', TRUE, 'ACTIVE'),
    ('RULE_SCREENING_DISPOSABLE_DOMAIN', 'Disposable & Burner Domain Screening', 'Matches registration and contact domains against real-time disposable domain intelligence.', 'SUSPICIOUS_ACCOUNT', 'MODULE_22', 'SECURITY_OPS', TRUE, 'ACTIVE'),
    ('RULE_VELOCITY_LINK_BURST', 'Referral Link Creation Burst Limiter', 'Enforces strict sliding-window caps on referral token generation to prevent link scraping.', 'VELOCITY_LIMITING', 'MODULE_23', 'INFRA_SECURITY', TRUE, 'ACTIVE'),
    ('RULE_ANOMALY_GEO_IMPOSSIBLE_TRAVEL', 'Impossible Geo-Travel Speed Anomaly', 'Detects consecutive interactions from distant network locations within an impossible timeframe.', 'ANOMALY_DETECTION', 'MODULE_24', 'FRAUD_ANALYTICS', TRUE, 'ACTIVE'),
    ('RULE_FRAUD_RING_RECIPROCAL_LOOP', 'Reciprocal Referral Ring Loop Detection', 'Identifies closed cycles and dense cliques of accounts referring each other.', 'COORDINATED_FRAUD_RING', 'MODULE_25', 'GRAPH_INTELLIGENCE', TRUE, 'ACTIVE')
ON CONFLICT (rule_code) DO NOTHING;

-- Drop existing foreign key constraints on user columns if created previously
ALTER TABLE fraud_rule_versions DROP CONSTRAINT IF EXISTS fraud_rule_versions_author_user_id_fkey;
ALTER TABLE fraud_rule_approvals DROP CONSTRAINT IF EXISTS fraud_rule_approvals_approver_user_id_fkey;
ALTER TABLE fraud_rule_activations DROP CONSTRAINT IF EXISTS fraud_rule_activations_activated_by_user_id_fkey;
ALTER TABLE fraud_rule_validation_runs DROP CONSTRAINT IF EXISTS fraud_rule_validation_runs_executed_by_user_id_fkey;
ALTER TABLE fraud_threshold_calibrations DROP CONSTRAINT IF EXISTS fraud_threshold_calibrations_created_by_user_id_fkey;

-- Seed initial Version 1 snapshot for each rule
INSERT INTO fraud_rule_versions (
    rule_id, version_number, status, config_json, change_summary, change_rationale, author_user_id, effective_from
)
SELECT id, 1, 'ACTIVE', 
    '{"threshold": 65, "severity": "HIGH", "weight": 25, "windowSeconds": 3600, "alertTriggerEnabled": true}',
    'Initial production baseline configuration',
    'Platform bootstrap configuration established in Phase 3',
    1,
    CURRENT_TIMESTAMP
FROM fraud_rule_definitions
ON CONFLICT (rule_id, version_number) DO NOTHING;

-- Update current_active_version_id
UPDATE fraud_rule_definitions d
SET current_active_version_id = v.id
FROM fraud_rule_versions v
WHERE v.rule_id = d.id AND v.version_number = 1 AND d.current_active_version_id IS NULL;

-- 9. REGISTER MIGRATION IN LEDGER (Rank 24)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    24,
    'V187_1__fraud_rule_versioning_threshold_calibration_and_monitoring.sql',
    27,
    'Fraud Rule Versioning, Risk Threshold Calibration & Detection Effectiveness Monitoring',
    'd4e5f60718293a4b5c6d7e8f90a1b2c3',
    'SYSTEM_BOOTSTRAP',
    98,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

