-- ============================================================================
-- V274_1__support_diagnostic_evidence_bug_reproduction_and_engineering_handoffs.sql
-- Module 63: Diagnostic Evidence, Bug Reproduction & Engineering Handoffs
-- Phase 13: Technical Support & Problem Management
-- ============================================================================

-- 1. Extend support_diagnostic_evidence_references with rich metadata
ALTER TABLE support_diagnostic_evidence_references
    ADD COLUMN IF NOT EXISTS report_id VARCHAR(64),
    ADD COLUMN IF NOT EXISTS file_name VARCHAR(255),
    ADD COLUMN IF NOT EXISTS file_size BIGINT,
    ADD COLUMN IF NOT EXISTS media_type VARCHAR(128),
    ADD COLUMN IF NOT EXISTS checksum VARCHAR(128),
    ADD COLUMN IF NOT EXISTS storage_path VARCHAR(512),
    ADD COLUMN IF NOT EXISTS sanitization_status VARCHAR(32) NOT NULL DEFAULT 'CLEAN',
    ADD COLUMN IF NOT EXISTS verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    ADD COLUMN IF NOT EXISTS lifecycle_status VARCHAR(32) NOT NULL DEFAULT 'VALIDATED',
    ADD COLUMN IF NOT EXISTS reviewed_by VARCHAR(128),
    ADD COLUMN IF NOT EXISTS reviewed_at TIMESTAMP,
    ADD COLUMN IF NOT EXISTS updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;

CREATE INDEX IF NOT EXISTS idx_sder_report_id ON support_diagnostic_evidence_references(report_id);
CREATE INDEX IF NOT EXISTS idx_sder_lifecycle ON support_diagnostic_evidence_references(lifecycle_status);

-- 2. Table: support_bug_reproduction_reports
CREATE TABLE IF NOT EXISTS support_bug_reproduction_reports (
    id BIGSERIAL PRIMARY KEY,
    report_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    problem_summary TEXT NOT NULL,
    preconditions TEXT,
    reproduction_outcome VARCHAR(64) NOT NULL DEFAULT 'NOT_ATTEMPTED',
    frequency VARCHAR(32) NOT NULL DEFAULT 'ALWAYS',
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    environment VARCHAR(64) NOT NULL DEFAULT 'PRODUCTION',
    app_version VARCHAR(64),
    suspected_component VARCHAR(128),
    reporter_id VARCHAR(128) NOT NULL,
    reporter_name VARCHAR(128) NOT NULL,
    assigned_investigator_id VARCHAR(128),
    assigned_investigator_name VARCHAR(128),
    verification_notes TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    attempt_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_sbrr_report_id ON support_bug_reproduction_reports(report_id);
CREATE INDEX IF NOT EXISTS idx_sbrr_case_id ON support_bug_reproduction_reports(case_id);
CREATE INDEX IF NOT EXISTS idx_sbrr_outcome ON support_bug_reproduction_reports(reproduction_outcome);
CREATE INDEX IF NOT EXISTS idx_sbrr_status ON support_bug_reproduction_reports(status);
CREATE INDEX IF NOT EXISTS idx_sbrr_assigned ON support_bug_reproduction_reports(assigned_investigator_id);
CREATE INDEX IF NOT EXISTS idx_sbrr_created_at ON support_bug_reproduction_reports(created_at DESC);

-- 3. Table: support_bug_reproduction_steps
CREATE TABLE IF NOT EXISTS support_bug_reproduction_steps (
    id BIGSERIAL PRIMARY KEY,
    step_id VARCHAR(64) NOT NULL UNIQUE,
    report_id VARCHAR(64) NOT NULL,
    step_order INT NOT NULL,
    action_performed TEXT NOT NULL,
    input_precondition TEXT,
    expected_behavior TEXT NOT NULL,
    observed_behavior TEXT NOT NULL,
    evidence_reference_id VARCHAR(64),
    notes TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sbrs_report_order UNIQUE (report_id, step_order)
);

CREATE INDEX IF NOT EXISTS idx_sbrs_step_id ON support_bug_reproduction_steps(step_id);
CREATE INDEX IF NOT EXISTS idx_sbrs_report_id ON support_bug_reproduction_steps(report_id);
CREATE INDEX IF NOT EXISTS idx_sbrs_order ON support_bug_reproduction_steps(step_order ASC);

-- 4. Table: support_bug_reproduction_attempts
CREATE TABLE IF NOT EXISTS support_bug_reproduction_attempts (
    id BIGSERIAL PRIMARY KEY,
    attempt_id VARCHAR(64) NOT NULL UNIQUE,
    report_id VARCHAR(64) NOT NULL,
    investigator_id VARCHAR(128) NOT NULL,
    investigator_name VARCHAR(128) NOT NULL,
    environment VARCHAR(64) NOT NULL DEFAULT 'PRODUCTION',
    app_version VARCHAR(64),
    outcome VARCHAR(64) NOT NULL,
    attempt_notes TEXT,
    blockers TEXT,
    attempted_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sbra_attempt_id ON support_bug_reproduction_attempts(attempt_id);
CREATE INDEX IF NOT EXISTS idx_sbra_report_id ON support_bug_reproduction_attempts(report_id);
CREATE INDEX IF NOT EXISTS idx_sbra_outcome ON support_bug_reproduction_attempts(outcome);
CREATE INDEX IF NOT EXISTS idx_sbra_attempted_at ON support_bug_reproduction_attempts(attempted_at DESC);

-- 5. Table: support_engineering_handoffs
CREATE TABLE IF NOT EXISTS support_engineering_handoffs (
    id BIGSERIAL PRIMARY KEY,
    handoff_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    report_id VARCHAR(64),
    title VARCHAR(255) NOT NULL,
    problem_summary TEXT NOT NULL,
    user_business_impact TEXT NOT NULL,
    observed_behavior TEXT NOT NULL,
    expected_behavior TEXT NOT NULL,
    reproduction_status VARCHAR(64) NOT NULL DEFAULT 'NOT_ATTEMPTED',
    reproduction_instructions TEXT,
    app_version VARCHAR(64),
    environment VARCHAR(64) NOT NULL DEFAULT 'PRODUCTION',
    suspected_component VARCHAR(128),
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    priority VARCHAR(32) NOT NULL DEFAULT 'P3',
    target_engineering_team VARCHAR(128) NOT NULL,
    target_assignee_id VARCHAR(128),
    target_assignee_name VARCHAR(128),
    creator_id VARCHAR(128) NOT NULL,
    creator_name VARCHAR(128) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    readiness_score INT NOT NULL DEFAULT 0,
    readiness_blockers TEXT,
    resolution_reference VARCHAR(255),
    engineering_response_notes TEXT,
    rejection_reason TEXT,
    submitted_at TIMESTAMP,
    accepted_at TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_seh_handoff_id ON support_engineering_handoffs(handoff_id);
CREATE INDEX IF NOT EXISTS idx_seh_case_id ON support_engineering_handoffs(case_id);
CREATE INDEX IF NOT EXISTS idx_seh_report_id ON support_engineering_handoffs(report_id);
CREATE INDEX IF NOT EXISTS idx_seh_team ON support_engineering_handoffs(target_engineering_team);
CREATE INDEX IF NOT EXISTS idx_seh_status ON support_engineering_handoffs(status);
CREATE INDEX IF NOT EXISTS idx_seh_created_at ON support_engineering_handoffs(created_at DESC);

-- 6. Table: support_engineering_handoff_clarifications
CREATE TABLE IF NOT EXISTS support_engineering_handoff_clarifications (
    id BIGSERIAL PRIMARY KEY,
    clarification_id VARCHAR(64) NOT NULL UNIQUE,
    handoff_id VARCHAR(64) NOT NULL,
    question TEXT NOT NULL,
    requested_by_id VARCHAR(128) NOT NULL,
    requested_by_name VARCHAR(128) NOT NULL,
    requested_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    response TEXT,
    responded_by_id VARCHAR(128),
    responded_by_name VARCHAR(128),
    responded_at TIMESTAMP,
    attached_evidence_id VARCHAR(64),
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING'
);

CREATE INDEX IF NOT EXISTS idx_sehc_clarif_id ON support_engineering_handoff_clarifications(clarification_id);
CREATE INDEX IF NOT EXISTS idx_sehc_handoff_id ON support_engineering_handoff_clarifications(handoff_id);
CREATE INDEX IF NOT EXISTS idx_sehc_status ON support_engineering_handoff_clarifications(status);

-- ============================================================================
-- SEED DATA: Reproduction Reports, Steps, Attempts & Engineering Handoffs
-- ============================================================================

-- Seed Reproduction Report for CASE-TECH-1001
INSERT INTO support_bug_reproduction_reports (
    report_id, case_id, title, problem_summary, preconditions,
    reproduction_outcome, frequency, severity, environment, app_version,
    suspected_component, reporter_id, reporter_name, assigned_investigator_id,
    assigned_investigator_name, verification_notes, status, attempt_count
) VALUES (
    'REP-2026-0001', 'CASE-TECH-1001',
    'TLS Handshake Timeout During Burst Webhook Delivery',
    'NGINX upstream SSL handshake fails when concurrent inbound webhooks exceed 40 req/sec.',
    'Test client configured with RSA-2048 key exchange against staging gateway under TLS 1.3.',
    'REPRODUCED', 'ALWAYS', 'HIGH', 'PRODUCTION', 'v2.14.0',
    'gateway-webhook-receiver', 'eng-john-doe', 'John Doe (Lead Tech Support)',
    'eng-john-doe', 'John Doe (Lead Tech Support)',
    'Verified with JMeter 50 threads over 5 minute sustained window.',
    'VERIFIED', 1
) ON CONFLICT (report_id) DO NOTHING;

-- Seed Steps for REP-2026-0001
INSERT INTO support_bug_reproduction_steps (
    step_id, report_id, step_order, action_performed, input_precondition,
    expected_behavior, observed_behavior, evidence_reference_id, notes
) VALUES
(
    'RSTEP-2026-0001-01', 'REP-2026-0001', 1,
    'Initialize 50 concurrent TLS sessions against /api/v1/integrations/webhook/dispatch',
    'Target host configured with keepalive=off',
    'Handshakes complete within 200ms without drop',
    'Handshake attempts hang and timeout after 30000ms',
    'EVID-TECH-1001', 'Observed SSL alert internal error in edge gateway log'
),
(
    'RSTEP-2026-0001-02', 'REP-2026-0001', 2,
    'Inspect session cache eviction metrics on edge gateway node-03',
    'Prometheus exporter node-exporter scraping gateway socket metrics',
    'Session cache utilization should remain below 80%',
    'Session cache utilization pegged at 100% with high eviction rate',
    NULL, 'Confirmed TLS session cache size insufficient for peak burst'
)
ON CONFLICT (step_id) DO NOTHING;

-- Seed Attempt for REP-2026-0001
INSERT INTO support_bug_reproduction_attempts (
    attempt_id, report_id, investigator_id, investigator_name,
    environment, app_version, outcome, attempt_notes, attempted_at
) VALUES (
    'RATTEMPT-2026-0001', 'REP-2026-0001', 'eng-john-doe', 'John Doe (Lead Tech Support)',
    'PRODUCTION', 'v2.14.0', 'REPRODUCED',
    'Reproduced 100% of the time with 50 concurrent TLS handshakes on production gateway node-03.',
    CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (attempt_id) DO NOTHING;

-- Seed Engineering Handoff for CASE-TECH-1001
INSERT INTO support_engineering_handoffs (
    handoff_id, case_id, report_id, title, problem_summary, user_business_impact,
    observed_behavior, expected_behavior, reproduction_status, reproduction_instructions,
    app_version, environment, suspected_component, severity, priority,
    target_engineering_team, target_assignee_id, target_assignee_name,
    creator_id, creator_name, status, readiness_score,
    submitted_at, accepted_at, created_at, updated_at
) VALUES (
    'ENG-HO-2026-0001', 'CASE-TECH-1001', 'REP-2026-0001',
    'TLS Session Cache Saturation Causing Webhook Ingestion Drops',
    'Edge gateway TLS session cache saturates during traffic spikes, rejecting new partner connections with 504 Gateway Timeout.',
    'Partners experience failed webhook deliveries and delayed invoice notifications affecting billing operations.',
    'Connections drop after 30s timeout with SSL handshake internal error.',
    'Gateways gracefully handle bursts up to 200 handshakes/sec using distributed session cache.',
    'REPRODUCED', 'Run JMeter TLS burst test suite against edge gateway cluster.',
    'v2.14.0', 'PRODUCTION', 'gateway-nginx-ingress', 'HIGH', 'P2',
    'TEAM-PLATFORM-INFRA', 'eng-lead-bob', 'Bob Vance (Infrastructure Lead)',
    'eng-john-doe', 'John Doe (Lead Tech Support)', 'ACCEPTED', 95,
    CURRENT_TIMESTAMP - INTERVAL '18 hours', CURRENT_TIMESTAMP - INTERVAL '12 hours',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '12 hours'
) ON CONFLICT (handoff_id) DO NOTHING;

-- Seed Clarification for ENG-HO-2026-0001
INSERT INTO support_engineering_handoff_clarifications (
    clarification_id, handoff_id, question, requested_by_id, requested_by_name,
    requested_at, response, responded_by_id, responded_by_name, responded_at, status
) VALUES (
    'CLARIF-2026-0001', 'ENG-HO-2026-0001',
    'Which TLS ciphers were active during the 50-thread benchmark?',
    'eng-lead-bob', 'Bob Vance (Infrastructure Lead)', CURRENT_TIMESTAMP - INTERVAL '16 hours',
    'ECDHE-RSA-AES256-GCM-SHA384 and TLS_AES_256_GCM_SHA384.',
    'eng-john-doe', 'John Doe (Lead Tech Support)', CURRENT_TIMESTAMP - INTERVAL '14 hours',
    'ANSWERED'
) ON CONFLICT (clarification_id) DO NOTHING;

