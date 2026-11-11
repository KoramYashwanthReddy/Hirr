-- =============================================================================
-- Migration: V186_1__fraud_review_queue_and_enforcement_policies.sql
-- Module 26: Fraud Review Queue, False-Positive Resolution & Enforcement Policies
-- Phase 3 — Referral Intelligence & Fraud Prevention
-- =============================================================================

-- 1. CREATE FRAUD INVESTIGATION CASES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_investigation_cases (
    id BIGSERIAL PRIMARY KEY,
    case_reference VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    subject_type VARCHAR(64) NOT NULL DEFAULT 'REFERRAL_SUBMISSION',
    subject_id VARCHAR(128) NOT NULL,
    referral_id BIGINT REFERENCES referral_submissions(id) ON DELETE SET NULL,
    campaign_id BIGINT REFERENCES referral_campaigns(id) ON DELETE SET NULL,
    priority VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'NEW',
    assigned_to_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    assigned_at TIMESTAMP WITHOUT TIME ZONE,
    investigation_objective TEXT,
    risk_score INTEGER NOT NULL DEFAULT 0,
    risk_category VARCHAR(32) NOT NULL DEFAULT 'LOW',
    primary_signal_type VARCHAR(64),
    resolution_decision VARCHAR(64),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_by_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    case_version INTEGER NOT NULL DEFAULT 1,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fic_priority CHECK (priority IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL')),
    CONSTRAINT chk_fic_status CHECK (status IN ('NEW', 'QUEUED', 'ASSIGNED', 'INVESTIGATING', 'PENDING_DECISION', 'RESOLVED', 'REOPENED')),
    CONSTRAINT chk_fic_subject_type CHECK (subject_type IN ('REFERRAL_SUBMISSION', 'USER_ACCOUNT', 'CANDIDATE', 'FRAUD_RING_CLUSTER', 'CAMPAIGN')),
    CONSTRAINT chk_fic_risk_category CHECK (risk_category IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL', 'INSUFFICIENT_DATA'))
);

CREATE INDEX IF NOT EXISTS idx_fic_company_status ON fraud_investigation_cases(company_id, status);
CREATE INDEX IF NOT EXISTS idx_fic_company_priority ON fraud_investigation_cases(company_id, priority);
CREATE INDEX IF NOT EXISTS idx_fic_assigned_user ON fraud_investigation_cases(assigned_to_user_id);
CREATE INDEX IF NOT EXISTS idx_fic_referral ON fraud_investigation_cases(referral_id);
CREATE INDEX IF NOT EXISTS idx_fic_subject ON fraud_investigation_cases(subject_type, subject_id);
CREATE INDEX IF NOT EXISTS idx_fic_created ON fraud_investigation_cases(created_at DESC);

-- 2. CREATE FRAUD CASE ALERTS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_case_alerts (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES fraud_investigation_cases(id) ON DELETE CASCADE,
    alert_reference VARCHAR(64) NOT NULL UNIQUE,
    source_module VARCHAR(32) NOT NULL,
    alert_type VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    evidence_payload_json TEXT,
    signal_source_ref VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fca_severity CHECK (severity IN ('LOW', 'MEDIUM', 'HIGH', 'CRITICAL'))
);

CREATE INDEX IF NOT EXISTS idx_fca_case ON fraud_case_alerts(case_id);
CREATE INDEX IF NOT EXISTS idx_fca_source_module ON fraud_case_alerts(source_module);
CREATE INDEX IF NOT EXISTS idx_fca_created ON fraud_case_alerts(created_at DESC);

-- 3. CREATE FRAUD INVESTIGATION NOTES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_investigation_notes (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES fraud_investigation_cases(id) ON DELETE CASCADE,
    author_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    author_email VARCHAR(255),
    note_type VARCHAR(32) NOT NULL DEFAULT 'ANALYSIS',
    content TEXT NOT NULL,
    structured_findings_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fin_note_type CHECK (note_type IN ('ANALYSIS', 'EVIDENCE', 'COMMUNICATION', 'SYSTEM_AUDIT'))
);

CREATE INDEX IF NOT EXISTS idx_fin_case ON fraud_investigation_notes(case_id, created_at ASC);
CREATE INDEX IF NOT EXISTS idx_fin_author ON fraud_investigation_notes(author_user_id);

-- 4. CREATE FRAUD CASE DECISIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_case_decisions (
    id BIGSERIAL PRIMARY KEY,
    case_id BIGINT NOT NULL REFERENCES fraud_investigation_cases(id) ON DELETE CASCADE,
    decision_reference VARCHAR(64) NOT NULL UNIQUE,
    decision_type VARCHAR(64) NOT NULL,
    rationale TEXT NOT NULL,
    evidence_considered TEXT,
    decision_notes TEXT,
    decided_by_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    decided_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fcd_decision_type CHECK (decision_type IN (
        'FALSE_POSITIVE',
        'INSUFFICIENT_EVIDENCE',
        'INCONCLUSIVE',
        'POLICY_VIOLATION_CONFIRMED',
        'NO_ACTION_REQUIRED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_fcd_case ON fraud_case_decisions(case_id);
CREATE INDEX IF NOT EXISTS idx_fcd_decision_type ON fraud_case_decisions(decision_type);
CREATE INDEX IF NOT EXISTS idx_fcd_decided_by ON fraud_case_decisions(decided_by_user_id);

-- 5. CREATE FRAUD ENFORCEMENT ACTIONS TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_enforcement_actions (
    id BIGSERIAL PRIMARY KEY,
    action_reference VARCHAR(64) NOT NULL UNIQUE,
    case_id BIGINT NOT NULL REFERENCES fraud_investigation_cases(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    action_type VARCHAR(64) NOT NULL,
    scope VARCHAR(64) NOT NULL DEFAULT 'REFERRAL_SUBMISSION',
    target_id VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PROPOSED',
    requires_dual_control BOOLEAN NOT NULL DEFAULT TRUE,
    policy_basis VARCHAR(255) NOT NULL,
    justification TEXT NOT NULL,
    proposer_user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    proposed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    approver_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    executed_at TIMESTAMP WITHOUT TIME ZONE,
    execution_notes TEXT,
    rejection_reason TEXT,
    revocation_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT chk_fea_action_type CHECK (action_type IN (
        'WARNING_ISSUED',
        'SUSPEND_REFERRAL_PRIVILEGES',
        'REVOKE_REFERRAL_LINK',
        'REVOKE_BOUNTY_CLAIM',
        'RESTRICT_CAMPAIGN_PARTICIPATION',
        'ACCOUNT_INVESTIGATION_FLAG',
        'TERMINATE_REFERRAL_ACCOUNT'
    )),
    CONSTRAINT chk_fea_status CHECK (status IN (
        'PROPOSED',
        'PENDING_APPROVAL',
        'APPROVED',
        'EXECUTED',
        'REJECTED',
        'REVOKED',
        'REVERSED'
    )),
    CONSTRAINT chk_fea_scope CHECK (scope IN (
        'REFERRAL_SUBMISSION',
        'REFERRER_ACCOUNT',
        'CAMPAIGN',
        'PLATFORM_WIDE'
    ))
);

CREATE INDEX IF NOT EXISTS idx_fea_case ON fraud_enforcement_actions(case_id);
CREATE INDEX IF NOT EXISTS idx_fea_company_status ON fraud_enforcement_actions(company_id, status);
CREATE INDEX IF NOT EXISTS idx_fea_proposer ON fraud_enforcement_actions(proposer_user_id);
CREATE INDEX IF NOT EXISTS idx_fea_approver ON fraud_enforcement_actions(approver_user_id);
CREATE INDEX IF NOT EXISTS idx_fea_target ON fraud_enforcement_actions(scope, target_id);

-- 6. CREATE FRAUD QUEUE POLICIES TABLE
-- =============================================================================
CREATE TABLE IF NOT EXISTS fraud_queue_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL UNIQUE,
    policy_name VARCHAR(255) NOT NULL,
    description TEXT,
    min_risk_score_threshold INTEGER NOT NULL DEFAULT 65,
    require_dual_control_enforcement BOOLEAN NOT NULL DEFAULT TRUE,
    auto_case_creation_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    priority_level VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    sla_hours INTEGER NOT NULL DEFAULT 48,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 7. SEED DEFAULT QUEUE POLICIES
-- =============================================================================
INSERT INTO fraud_queue_policies (
    policy_code, policy_name, description, min_risk_score_threshold, require_dual_control_enforcement, auto_case_creation_enabled, priority_level, sla_hours, active
) VALUES
    ('POLICY_HIGH_RISK_AUTO_QUEUE', 'High Risk Automated Case Queueing', 'Automatically creates an investigation case when composite referral risk score reaches 65 or above.', 65, TRUE, TRUE, 'HIGH', 24, TRUE),
    ('POLICY_CRITICAL_CLUSTER_TRIAGE', 'Critical Fraud Cluster Triage Policy', 'Elevated urgency policy for participants identified in multi-account collusion clusters.', 80, TRUE, TRUE, 'CRITICAL', 12, TRUE),
    ('POLICY_VELOCITY_ESCALATION_QUEUE', 'Velocity Escalation Investigation Policy', 'Triages repeated rate-limit breakers and link spammers for human investigator review.', 70, TRUE, TRUE, 'MEDIUM', 48, TRUE)
ON CONFLICT (policy_code) DO NOTHING;

-- 8. REGISTER MIGRATION IN LEDGER (Rank 23)
-- =============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    23,
    'V186_1__fraud_review_queue_and_enforcement_policies.sql',
    26,
    'Fraud Review Queue, False-Positive Resolution & Enforcement Policies',
    'c3d4e5f60718293a4b5c6d7e8f90a1b2',
    'SYSTEM_BOOTSTRAP',
    92,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

