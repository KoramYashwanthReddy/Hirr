-- =============================================================================
-- Migration: V184_1__device_network_and_behavioral_anomaly_detection.sql
-- Module 24: Device, Network & Behavioral Anomaly Detection
-- Phase 2 — Advanced Referral Campaigns & Attribution Engine
-- =============================================================================

-- 1. CREATE REFERRAL ANOMALY RULES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_anomaly_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_code VARCHAR(100) NOT NULL UNIQUE,
    rule_name VARCHAR(255) NOT NULL,
    description TEXT,
    anomaly_category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    applicable_activity VARCHAR(64) DEFAULT 'ALL',
    window_seconds INTEGER NOT NULL DEFAULT 3600,
    threshold_value DOUBLE PRECISION NOT NULL DEFAULT 1.0,
    min_observation_count INTEGER NOT NULL DEFAULT 1,
    rule_version INTEGER NOT NULL DEFAULT 1,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_anomaly_rule_severity CHECK (severity IN ('INFORMATIONAL', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_anomaly_rule_window CHECK (window_seconds > 0),
    CONSTRAINT chk_anomaly_rule_threshold CHECK (threshold_value >= 0.0),
    CONSTRAINT chk_anomaly_rule_min_obs CHECK (min_observation_count >= 1)
);

CREATE INDEX IF NOT EXISTS idx_ref_anom_rule_cat ON referral_anomaly_rules(anomaly_category);
CREATE INDEX IF NOT EXISTS idx_ref_anom_rule_enabled ON referral_anomaly_rules(enabled);
CREATE INDEX IF NOT EXISTS idx_ref_anom_rule_code ON referral_anomaly_rules(rule_code);

-- 2. CREATE REFERRAL CONTEXT OBSERVATIONS TABLE (MINIMIZED PSEUDONYMOUS METADATA)
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_context_observations (
    id BIGSERIAL PRIMARY KEY,
    observation_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    subject_type VARCHAR(50) NOT NULL DEFAULT 'ACCOUNT',
    subject_id VARCHAR(100) NOT NULL,
    session_id VARCHAR(100),
    client_id_hmac VARCHAR(128),
    browser_family VARCHAR(50),
    os_family VARCHAR(50),
    device_category VARCHAR(50) NOT NULL DEFAULT 'UNKNOWN',
    network_prefix VARCHAR(100),
    network_hmac VARCHAR(128) NOT NULL,
    hmac_key_version VARCHAR(16) NOT NULL DEFAULT 'v1',
    context_classification VARCHAR(50) NOT NULL DEFAULT 'NEW_CONTEXT',
    activity_type VARCHAR(64) NOT NULL,
    observed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    retention_until TIMESTAMP WITHOUT TIME ZONE NOT NULL,

    CONSTRAINT chk_obs_device_category CHECK (device_category IN ('DESKTOP', 'MOBILE', 'TABLET', 'BOT', 'UNKNOWN')),
    CONSTRAINT chk_obs_context_class CHECK (context_classification IN ('KNOWN_CONTEXT', 'NEW_CONTEXT', 'CHANGED_CONTEXT', 'SHARED_CONTEXT', 'INSUFFICIENT_DATA'))
);

CREATE INDEX IF NOT EXISTS idx_ref_ctx_obs_subject ON referral_context_observations(subject_id);
CREATE INDEX IF NOT EXISTS idx_ref_ctx_obs_company ON referral_context_observations(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ctx_obs_net_hmac ON referral_context_observations(network_hmac);
CREATE INDEX IF NOT EXISTS idx_ref_ctx_obs_cli_hmac ON referral_context_observations(client_id_hmac);
CREATE INDEX IF NOT EXISTS idx_ref_ctx_obs_observed ON referral_context_observations(observed_at);
CREATE INDEX IF NOT EXISTS idx_ref_ctx_obs_retention ON referral_context_observations(retention_until);

-- 3. CREATE REFERRAL ANOMALY FINDINGS TABLE (EXPLAINABLE FINDINGS)
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_anomaly_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT REFERENCES companies(id) ON DELETE SET NULL,
    subject_type VARCHAR(50) NOT NULL DEFAULT 'ACCOUNT',
    subject_id VARCHAR(100) NOT NULL,
    rule_code VARCHAR(100) NOT NULL,
    rule_version INTEGER NOT NULL DEFAULT 1,
    anomaly_category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    title VARCHAR(255) NOT NULL,
    explanation TEXT NOT NULL,
    evidence_summary TEXT NOT NULL,
    data_sufficiency VARCHAR(32) NOT NULL DEFAULT 'COMPLETE',
    observation_window_seconds INTEGER NOT NULL DEFAULT 3600,
    correlation_id VARCHAR(100),
    detected_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    reviewed BOOLEAN NOT NULL DEFAULT FALSE,

    CONSTRAINT chk_anom_finding_severity CHECK (severity IN ('INFORMATIONAL', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_anom_finding_sufficiency CHECK (data_sufficiency IN ('COMPLETE', 'PARTIAL', 'INSUFFICIENT'))
);

CREATE INDEX IF NOT EXISTS idx_ref_anom_fnd_subject ON referral_anomaly_findings(subject_id);
CREATE INDEX IF NOT EXISTS idx_ref_anom_fnd_company ON referral_anomaly_findings(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_anom_fnd_rule ON referral_anomaly_findings(rule_code);
CREATE INDEX IF NOT EXISTS idx_ref_anom_fnd_cat ON referral_anomaly_findings(anomaly_category);
CREATE INDEX IF NOT EXISTS idx_ref_anom_fnd_severity ON referral_anomaly_findings(severity);
CREATE INDEX IF NOT EXISTS idx_ref_anom_fnd_detected ON referral_anomaly_findings(detected_at);

-- 4. SEED INITIAL DEFAULT ANOMALY RULES
-- =============================================================================
INSERT INTO referral_anomaly_rules (
    rule_code, rule_name, description, anomaly_category, severity, applicable_activity, window_seconds, threshold_value, min_observation_count, rule_version, enabled
) VALUES
    ('RULE_DEVICE_CONTEXT_SHIFT', 'Device Context Shift During Referral Workflow', 'Detects sudden changes in device category or browser family during active referral transactions.', 'DEVICE_CONTEXT_CHANGE', 'LOW', 'REFERRAL_SUBMISSION', 3600, 1.0, 2, 1, TRUE),
    ('RULE_SHARED_DEVICE_CONTEXT', 'Shared Device Context Across Distinct Referral Accounts', 'Identifies identical device client contexts shared across multiple distinct participant accounts.', 'SHARED_DEVICE_CONTEXT', 'HIGH', 'ALL', 86400, 3.0, 3, 1, TRUE),
    ('RULE_NETWORK_CONTEXT_REUSE', 'Concentrated Network Context Reuse Across Accounts', 'Flags abnormally high concentration of distinct referral submissions originating from a single coarse network prefix.', 'NETWORK_CONTEXT_REUSE', 'MEDIUM', 'REFERRAL_SUBMISSION', 86400, 5.0, 5, 1, TRUE),
    ('RULE_NETWORK_CONTEXT_HOPPING', 'Rapid Network Context Switching During Referral', 'Identifies rapid switching across multiple disjoint network prefixes in short operational windows.', 'NETWORK_CONTEXT_CHANGE', 'MEDIUM', 'ALL', 1800, 3.0, 3, 1, TRUE),
    ('RULE_REFERRAL_SEQUENCE_ANOMALY', 'Abnormal Referral Claim-to-Submission Sequence', 'Detects anomalous sub-second or machine-speed referral link claiming immediately followed by candidate submission.', 'REFERRAL_SEQUENCE_ANOMALY', 'MEDIUM', 'REFERRAL_SUBMISSION', 300, 1.0, 1, 1, TRUE),
    ('RULE_ACTIVITY_DEVIATION', 'Account Referral Baseline Activity Deviation', 'Flags referral activity volume exceeding 2.5x of the account historical baseline average.', 'ACTIVITY_PATTERN_DEVIATION', 'LOW', 'ALL', 86400, 2.5, 5, 1, TRUE),
    ('RULE_MULTI_SIGNAL_CORRELATION', 'Multi-Signal Technical Anomaly Correlation', 'Correlates multiple concurrent weak technical anomaly signals into an elevated concern finding.', 'MULTI_SIGNAL_ANOMALY', 'HIGH', 'ALL', 3600, 2.0, 2, 1, TRUE)
ON CONFLICT (rule_code) DO NOTHING;

-- 5. SEED MODULE 24 RISK RULES INTO REFERRAL RISK RULES
-- =============================================================================
INSERT INTO referral_risk_rules (
    rule_code, rule_name, description, category, weight, severity, evidence_type, enabled, rule_version
) VALUES
    ('DEVICE_NETWORK_ANOMALY_DETECTED', 'Device or Network Anomaly Detected', 'Technical anomaly detected indicating rapid context switching or abnormal technical footprint.', 'ACTIVITY_PATTERN', 20, 'MEDIUM', 'ANOMALY_TELEMETRY', TRUE, 1),
    ('RAPID_CONTEXT_SWITCHING', 'Rapid Network or Device Context Hopping', 'Participant switched network prefixes or client devices rapidly across consecutive operations.', 'ACTIVITY_PATTERN', 15, 'LOW', 'ANOMALY_TELEMETRY', TRUE, 1),
    ('SHARED_DEVICE_SUSPICION', 'Multiple Accounts Sharing Same Device Context', 'Shared purpose-limited client context detected linking competing referrers or candidate accounts.', 'IDENTITY_BASELINE', 25, 'HIGH', 'ANOMALY_TELEMETRY', TRUE, 1)
ON CONFLICT (rule_code) DO NOTHING;

-- 6. REGISTER MIGRATION IN LEDGER (Rank 21)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    21,
    'V184_1__device_network_and_behavioral_anomaly_detection.sql',
    24,
    'Device, Network & Behavioral Anomaly Detection',
    'a1b2c3d4e5f60718293a4b5c6d7e8f90',
    'SYSTEM_BOOTSTRAP',
    80,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

