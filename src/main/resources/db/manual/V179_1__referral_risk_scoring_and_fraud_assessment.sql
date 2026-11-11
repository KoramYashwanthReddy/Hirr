-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 19: Referral Risk Scoring & Explainable Fraud Assessment Engine
-- Script: V179_1__referral_risk_scoring_and_fraud_assessment.sql
-- =============================================================================

-- =============================================================================
-- 1. REFERRAL RISK RULES TABLE
-- Configurable, typed risk indicators with weights, severities, and evidence types.
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_risk_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_code VARCHAR(64) NOT NULL,
    rule_name VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL,
    weight INTEGER NOT NULL DEFAULT 10,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    evidence_type VARCHAR(64) NOT NULL,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    rule_version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_ref_risk_rule_code UNIQUE (rule_code),
    CONSTRAINT chk_ref_risk_rule_weight CHECK (weight >= 1 AND weight <= 100),
    CONSTRAINT chk_ref_risk_rule_severity CHECK (severity IN ('INFO', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_ref_risk_rule_category CHECK (category IN ('ATTRIBUTION_INTEGRITY', 'CAMPAIGN_COMPLIANCE', 'ACTIVITY_PATTERN', 'IDENTITY_BASELINE', 'APPLICATION_INTEGRITY', 'CONTENT_SIMILARITY', 'EMAIL_INTEGRITY'))
);

CREATE INDEX IF NOT EXISTS idx_ref_risk_rule_category ON referral_risk_rules (category);
CREATE INDEX IF NOT EXISTS idx_ref_risk_rule_enabled ON referral_risk_rules (enabled);

-- =============================================================================
-- 2. REFERRAL RISK POLICY VERSIONS TABLE
-- Immutable versioned scoring thresholds, bounds, and evaluation algorithms.
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_risk_policy_versions (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL,
    version_number INTEGER NOT NULL DEFAULT 1,
    max_permitted_score INTEGER NOT NULL DEFAULT 100,
    low_threshold INTEGER NOT NULL DEFAULT 24,
    medium_threshold INTEGER NOT NULL DEFAULT 49,
    high_threshold INTEGER NOT NULL DEFAULT 74,
    critical_threshold INTEGER NOT NULL DEFAULT 100,
    human_review_threshold INTEGER NOT NULL DEFAULT 50,
    algorithm_version VARCHAR(64) NOT NULL DEFAULT 'DETERMINISTIC_WEIGHTED_CLAMP_V1',
    status VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED',
    policy_checksum VARCHAR(64),
    effective_from TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_ref_risk_policy_code_version UNIQUE (policy_code, version_number),
    CONSTRAINT chk_ref_risk_policy_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),
    CONSTRAINT chk_ref_risk_policy_score_bounds CHECK (max_permitted_score > 0 AND low_threshold >= 0 AND low_threshold < medium_threshold AND medium_threshold < high_threshold AND high_threshold <= critical_threshold)
);

CREATE INDEX IF NOT EXISTS idx_ref_risk_policy_status ON referral_risk_policy_versions (status);

-- =============================================================================
-- 3. REFERRAL RISK ASSESSMENTS TABLE
-- Authoritative, explainable evaluations of referral activity per company tenant.
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_risk_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_reference VARCHAR(64) NOT NULL,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    referral_id BIGINT NOT NULL REFERENCES referral_submissions(id) ON DELETE CASCADE,
    campaign_id BIGINT REFERENCES referral_campaigns(id) ON DELETE SET NULL,
    activity_type VARCHAR(64) NOT NULL DEFAULT 'REFERRAL_SUBMISSION',
    activity_reference VARCHAR(128),
    assessment_status VARCHAR(32) NOT NULL DEFAULT 'COMPLETED',
    risk_score INTEGER NOT NULL DEFAULT 0,
    risk_category VARCHAR(32) NOT NULL DEFAULT 'LOW',
    recommended_action VARCHAR(32) NOT NULL DEFAULT 'ALLOW',
    requires_human_review BOOLEAN NOT NULL DEFAULT FALSE,
    rule_set_version VARCHAR(32) NOT NULL DEFAULT 'v1.0',
    scoring_policy_version VARCHAR(32) NOT NULL DEFAULT 'RISK-POL-V1',
    algorithm_version VARCHAR(64) NOT NULL DEFAULT 'DETERMINISTIC_WEIGHTED_CLAMP_V1',
    explanation_summary TEXT,
    idempotency_key VARCHAR(128),
    assessed_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    assessed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT uk_ref_risk_assessment_ref UNIQUE (assessment_reference),
    CONSTRAINT chk_ref_risk_assessment_status CHECK (assessment_status IN ('PENDING', 'COMPLETED', 'FAILED')),
    CONSTRAINT chk_ref_risk_assessment_score CHECK (risk_score >= 0 AND risk_score <= 100),
    CONSTRAINT chk_ref_risk_assessment_category CHECK (risk_category IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL', 'INSUFFICIENT_DATA')),
    CONSTRAINT chk_ref_risk_assessment_action CHECK (recommended_action IN ('ALLOW', 'MONITOR', 'REQUIRE_REVIEW', 'TEMPORARILY_RESTRICT'))
);

CREATE INDEX IF NOT EXISTS idx_ref_risk_ass_company_referral ON referral_risk_assessments (company_id, referral_id);
CREATE INDEX IF NOT EXISTS idx_ref_risk_ass_referral_date ON referral_risk_assessments (referral_id, assessed_at DESC);
CREATE INDEX IF NOT EXISTS idx_ref_risk_ass_company_cat ON referral_risk_assessments (company_id, risk_category);
CREATE INDEX IF NOT EXISTS idx_ref_risk_ass_company_review ON referral_risk_assessments (company_id, requires_human_review);
CREATE INDEX IF NOT EXISTS idx_ref_risk_ass_idempotency ON referral_risk_assessments (company_id, idempotency_key);

-- =============================================================================
-- 4. REFERRAL RISK FINDINGS TABLE
-- Specific matched risk indicators contributing to an assessment with evidence.
-- =============================================================================
CREATE TABLE IF NOT EXISTS referral_risk_findings (
    id BIGSERIAL PRIMARY KEY,
    assessment_id BIGINT NOT NULL REFERENCES referral_risk_assessments(id) ON DELETE CASCADE,
    rule_code VARCHAR(64) NOT NULL,
    rule_version INTEGER NOT NULL DEFAULT 1,
    finding_severity VARCHAR(32) NOT NULL,
    score_contribution INTEGER NOT NULL DEFAULT 0,
    reason_code VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    explanation TEXT NOT NULL,
    evidence_reference VARCHAR(255),
    evidence_metadata TEXT,
    evidence_timestamp TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_ref_risk_finding_sev CHECK (finding_severity IN ('INFO', 'LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_ref_risk_finding_score CHECK (score_contribution >= 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_risk_finding_ass_id ON referral_risk_findings (assessment_id);
CREATE INDEX IF NOT EXISTS idx_ref_risk_finding_rule_code ON referral_risk_findings (rule_code);

-- =============================================================================
-- 5. ROW-LEVEL SECURITY (RLS) FOR MULTI-TENANCY
-- =============================================================================
ALTER TABLE referral_risk_assessments ENABLE ROW LEVEL SECURITY;
ALTER TABLE referral_risk_assessments FORCE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS p_referral_risk_assessments_tenant ON referral_risk_assessments;
CREATE POLICY p_referral_risk_assessments_tenant ON referral_risk_assessments
    FOR ALL
    USING (
        company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
        OR NULLIF(current_setting('app.bypass_rls', true), '') = 'true'
    )
    WITH CHECK (
        company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
        OR NULLIF(current_setting('app.bypass_rls', true), '') = 'true'
    );

-- =============================================================================
-- 6. SEED CANONICAL RISK RULES
-- =============================================================================
INSERT INTO referral_risk_rules (
    rule_code, rule_name, description, category, weight, severity, evidence_type, enabled, rule_version
) VALUES
    ('ATTR_CONFLICT_UNRESOLVED', 'Unresolved Attribution Conflict', 'Referral has competing attribution claims currently open or under active investigation.', 'ATTRIBUTION_INTEGRITY', 30, 'HIGH', 'ATTRIBUTION_CONFLICT', TRUE, 1),
    ('ATTR_CONFLICT_OVERRULED', 'Overruled / Disputed Prior Claim', 'Candidate or job referral has prior attribution claims resolved as overruled or invalid.', 'ATTRIBUTION_INTEGRITY', 20, 'MEDIUM', 'ATTRIBUTION_CONFLICT', TRUE, 1),
    ('CAMPAIGN_NOT_APPROVED_ACTIVITY', 'Unapproved Campaign Operation', 'Referral originated from a campaign that is not in approved or active state under governing policy.', 'CAMPAIGN_COMPLIANCE', 25, 'HIGH', 'CAMPAIGN_STATUS', TRUE, 1),
    ('UNLINKED_ATTRIBUTION_LINEAGE', 'Missing Attribution Lineage', 'Referral submission lacks an authoritative referral token link or first-touch attribution lineage record.', 'ATTRIBUTION_INTEGRITY', 15, 'LOW', 'SUBMISSION_DATA', TRUE, 1),
    ('COOLING_OFF_SUSPICION', 'Cooling-Off Window Proximity', 'Candidate was referred for this company within the cooling-off window or duplicate claim interval.', 'ACTIVITY_PATTERN', 20, 'MEDIUM', 'COOLING_OFF_WINDOW', TRUE, 1),
    ('MULTI_CHANNEL_BURST_CLAIMS', 'Rapid Multi-Channel Claims', 'Unusual concentration of competing share link clicks or multi-channel touchpoints detected.', 'ACTIVITY_PATTERN', 15, 'LOW', 'INTERACTION_PATTERN', TRUE, 1)
ON CONFLICT (rule_code) DO NOTHING;

-- =============================================================================
-- 7. SEED CANONICAL SCORING POLICY
-- =============================================================================
INSERT INTO referral_risk_policy_versions (
    policy_code, version_number, max_permitted_score, low_threshold, medium_threshold,
    high_threshold, critical_threshold, human_review_threshold, algorithm_version,
    status, policy_checksum, effective_from
) VALUES (
    'RISK-POL-V1', 1, 100, 24, 49,
    74, 100, 50, 'DETERMINISTIC_WEIGHTED_CLAMP_V1',
    'PUBLISHED', 'c7d8e9f0a1b2c3d4e5f60718293a4b5c6d7e8f90a1b2c3d4e5f60718293a4b5c', CURRENT_TIMESTAMP
) ON CONFLICT (policy_code, version_number) DO NOTHING;

-- =============================================================================
-- 8. REGISTER MIGRATION IN LEDGER (Rank 16)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    16,
    'V179_1__referral_risk_scoring_and_fraud_assessment.sql',
    19,
    'Referral Risk Scoring & Explainable Fraud Assessment Engine',
    'b8c9d0e1f2a3b4c5d6e7f8a9b0c1d2e3',
    'SYSTEM_BOOTSTRAP',
    75,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

