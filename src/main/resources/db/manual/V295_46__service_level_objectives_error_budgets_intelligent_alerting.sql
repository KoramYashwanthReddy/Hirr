-- =============================================================================
-- Module 132 — Service-Level Objectives, Error Budgets & Intelligent Alerting
-- Phase 28 — Site Reliability Engineering, Observability & Error Budget Governance
-- Flyway Database Migration: V295_46
-- =============================================================================

-- 1. Service-Level Indicators (SLIs)
CREATE TABLE IF NOT EXISTS app_slo_indicators (
    id BIGSERIAL PRIMARY KEY,
    sli_id VARCHAR(64) UNIQUE NOT NULL,
    name VARCHAR(128) NOT NULL,
    workflow VARCHAR(64) NOT NULL,
    measurement_type VARCHAR(32) NOT NULL DEFAULT 'AVAILABILITY',
    numerator_source VARCHAR(255) NOT NULL,
    denominator_source VARCHAR(255) NOT NULL,
    success_criteria VARCHAR(500) NOT NULL,
    target_unit VARCHAR(32) NOT NULL DEFAULT 'PERCENTAGE',
    aggregation_interval_seconds INT NOT NULL DEFAULT 300,
    owner_team VARCHAR(128) NOT NULL DEFAULT 'SRE_PLATFORM',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    provenance VARCHAR(255) NOT NULL DEFAULT 'SYSTEM_CORE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_app_slo_ind_wf ON app_slo_indicators(workflow);
CREATE INDEX IF NOT EXISTS idx_app_slo_ind_type ON app_slo_indicators(measurement_type);
CREATE INDEX IF NOT EXISTS idx_app_slo_ind_active ON app_slo_indicators(is_active);

-- 2. Service-Level Objectives (SLOs)
CREATE TABLE IF NOT EXISTS app_slo_objectives (
    id BIGSERIAL PRIMARY KEY,
    slo_id VARCHAR(64) UNIQUE NOT NULL,
    name VARCHAR(128) NOT NULL,
    description VARCHAR(500),
    sli_id VARCHAR(64) NOT NULL,
    target_percentage NUMERIC(5,2) NOT NULL DEFAULT 99.90,
    latency_threshold_ms INT,
    measurement_window_days INT NOT NULL DEFAULT 30,
    evaluation_frequency_seconds INT NOT NULL DEFAULT 60,
    criticality VARCHAR(32) NOT NULL DEFAULT 'TIER_1_CORE',
    approval_status VARCHAR(32) NOT NULL DEFAULT 'PROVISIONAL',
    approver VARCHAR(128),
    approved_at TIMESTAMPTZ,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    version INT NOT NULL DEFAULT 1,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_slo_obj_sli FOREIGN KEY (sli_id) REFERENCES app_slo_indicators(sli_id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_app_slo_obj_sli_id ON app_slo_objectives(sli_id);
CREATE INDEX IF NOT EXISTS idx_app_slo_obj_approval ON app_slo_objectives(approval_status);
CREATE INDEX IF NOT EXISTS idx_app_slo_obj_crit ON app_slo_objectives(criticality);
CREATE INDEX IF NOT EXISTS idx_app_slo_obj_status ON app_slo_objectives(status);

-- 3. SLO Evaluations & Error Budget Snapshots
CREATE TABLE IF NOT EXISTS app_slo_evaluations (
    id BIGSERIAL PRIMARY KEY,
    evaluation_id VARCHAR(64) UNIQUE NOT NULL,
    slo_id VARCHAR(64) NOT NULL,
    evaluation_window_minutes INT NOT NULL DEFAULT 60,
    total_eligible_events BIGINT NOT NULL DEFAULT 0,
    successful_events BIGINT NOT NULL DEFAULT 0,
    bad_events BIGINT NOT NULL DEFAULT 0,
    observed_sli_percentage NUMERIC(6,3),
    target_slo_percentage NUMERIC(6,3) NOT NULL,
    allowed_bad_events BIGINT NOT NULL DEFAULT 0,
    budget_consumed_percentage NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    remaining_budget_percentage NUMERIC(6,2) NOT NULL DEFAULT 100.00,
    burn_rate NUMERIC(6,2) NOT NULL DEFAULT 0.00,
    reliability_state VARCHAR(32) NOT NULL DEFAULT 'HEALTHY',
    evidence_checksum_sha256 VARCHAR(64) NOT NULL,
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_slo_eval_slo FOREIGN KEY (slo_id) REFERENCES app_slo_objectives(slo_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_slo_eval_slo_id ON app_slo_evaluations(slo_id);
CREATE INDEX IF NOT EXISTS idx_app_slo_eval_state ON app_slo_evaluations(reliability_state);
CREATE INDEX IF NOT EXISTS idx_app_slo_eval_date ON app_slo_evaluations(evaluated_at);

-- 4. Alert Rules (Burn Rate & Thresholds)
CREATE TABLE IF NOT EXISTS app_slo_alert_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_id VARCHAR(64) UNIQUE NOT NULL,
    slo_id VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    alert_type VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    window_minutes INT NOT NULL DEFAULT 60,
    burn_rate_threshold NUMERIC(5,2) NOT NULL DEFAULT 1.00,
    cooldown_minutes INT NOT NULL DEFAULT 30,
    runbook_url VARCHAR(255),
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_app_slo_rule_slo FOREIGN KEY (slo_id) REFERENCES app_slo_objectives(slo_id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_app_slo_rule_slo_id ON app_slo_alert_rules(slo_id);
CREATE INDEX IF NOT EXISTS idx_app_slo_rule_sev ON app_slo_alert_rules(severity);
CREATE INDEX IF NOT EXISTS idx_app_slo_rule_type ON app_slo_alert_rules(alert_type);

-- 5. Intelligent Operational Alerts
CREATE TABLE IF NOT EXISTS app_slo_alerts (
    id BIGSERIAL PRIMARY KEY,
    alert_id VARCHAR(64) UNIQUE NOT NULL,
    rule_id VARCHAR(64) NOT NULL,
    slo_id VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    component_name VARCHAR(128) NOT NULL,
    state VARCHAR(32) NOT NULL DEFAULT 'FIRING',
    dedup_fingerprint VARCHAR(64) NOT NULL,
    observed_value NUMERIC(10,2),
    threshold_value NUMERIC(10,2),
    occurrence_count INT NOT NULL DEFAULT 1,
    fired_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acknowledged_at TIMESTAMPTZ,
    resolved_at TIMESTAMPTZ,
    acknowledged_by VARCHAR(128),
    resolved_by VARCHAR(128),
    acknowledgment_notes VARCHAR(500),
    evidence_checksum_sha256 VARCHAR(64) NOT NULL,
    CONSTRAINT fk_app_slo_alert_rule FOREIGN KEY (rule_id) REFERENCES app_slo_alert_rules(rule_id) ON DELETE RESTRICT
);

CREATE INDEX IF NOT EXISTS idx_app_slo_alt_state ON app_slo_alerts(state);
CREATE INDEX IF NOT EXISTS idx_app_slo_alt_fp ON app_slo_alerts(dedup_fingerprint);
CREATE INDEX IF NOT EXISTS idx_app_slo_alt_rule ON app_slo_alerts(rule_id);
CREATE INDEX IF NOT EXISTS idx_app_slo_alt_sev ON app_slo_alerts(severity);

-- 6. Cryptographic Audit Ledger
CREATE TABLE IF NOT EXISTS app_slo_audit_ledger (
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

CREATE INDEX IF NOT EXISTS idx_app_slo_audit_entity ON app_slo_audit_ledger(entity_id);
CREATE INDEX IF NOT EXISTS idx_app_slo_audit_action ON app_slo_audit_ledger(action);

-- Baseline Seed Data: SLIs for Critical Verified Workflows
INSERT INTO app_slo_indicators (sli_id, name, workflow, measurement_type, numerator_source, denominator_source, success_criteria, target_unit, owner_team)
VALUES
    ('SLI-AUTH-AVAIL', 'Authentication API Availability', 'AUTH_LOGIN', 'AVAILABILITY', 'http_auth_success_count', 'http_auth_eligible_total', 'HTTP 200/201 response on /api/v1/identity/login. 401 client auth errors excluded from failure.', 'PERCENTAGE', 'SECURITY_IAM'),
    ('SLI-AUTH-LATENCY', 'Authentication API P95 Latency', 'AUTH_LOGIN', 'LATENCY_P95', 'http_auth_duration_under_p95', 'http_auth_requests_total', 'Response time <= 350ms for login execution and JWT creation.', 'MILLISECONDS', 'SECURITY_IAM'),
    ('SLI-SEARCH-AVAIL', 'Candidate Job Search Availability', 'JOB_SEARCH', 'AVAILABILITY', 'http_search_success_count', 'http_search_eligible_total', 'HTTP 200 response on /api/v1/search/jobs with valid result payload.', 'PERCENTAGE', 'PRODUCT_SEARCH'),
    ('SLI-APPLY-CORRECT', 'Job Application Submission Pipeline', 'CANDIDATE_APPLY', 'CORRECTNESS', 'app_submissions_successful', 'app_submissions_attempted', 'Application persisted to database with zero foreign key failure.', 'PERCENTAGE', 'RECRUITMENT_OPS'),
    ('SLI-RESUME-AVAIL', 'Resume Document Storage Availability', 'RESUME_VAULT', 'AVAILABILITY', 'resume_uploads_stored_successfully', 'resume_uploads_attempted', 'Document successfully written to data/documents with valid SHA-256.', 'PERCENTAGE', 'STORAGE_PLATFORM'),
    ('SLI-PAY-CORRECT', 'Subscription Checkout Reconciliation', 'PAYMENT_RECON', 'CORRECTNESS', 'payments_reconciled_cleanly', 'payments_captured_total', 'Module 128 exact-balance matching with zero unresolved discrepancy.', 'PERCENTAGE', 'FINANCE_PLATFORM'),
    ('SLI-TICKET-AVAIL', 'Support Ticket Intake Availability', 'TICKET_LIFECYCLE', 'AVAILABILITY', 'ticket_creations_successful', 'ticket_creations_attempted', 'Support ticket persisted and initial SLA deadline calculated successfully.', 'PERCENTAGE', 'SUPPORT_CORE'),
    ('SLI-OUTBOX-FRESH', 'Event Outbox Processing Freshness', 'BACKGROUND_OUTBOX', 'FRESHNESS_BACKLOG', 'outbox_events_delivered_timely', 'outbox_events_published_total', 'Module 129 outbox event delivered to consumer within <= 60s of creation.', 'PERCENTAGE', 'DATA_PLATFORM')
ON CONFLICT (sli_id) DO NOTHING;

-- Baseline Seed Data: Configured SLOs (Distinguishing APPROVED vs PROVISIONAL)
INSERT INTO app_slo_objectives (slo_id, name, description, sli_id, target_percentage, latency_threshold_ms, measurement_window_days, evaluation_frequency_seconds, criticality, approval_status, approver, approved_at, status)
VALUES
    ('SLO-AUTH-AVAIL', 'Core Authentication Availability Objective', '99.95% availability for user logins and JWT token creation over 30 days', 'SLI-AUTH-AVAIL', 99.95, NULL, 30, 60, 'TIER_0_CRITICAL', 'APPROVED', 'chief.architect@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '7 days', 'ACTIVE'),
    ('SLO-AUTH-LATENCY', 'Authentication P95 Latency Objective', '95% of authentication requests respond within <= 350ms', 'SLI-AUTH-LATENCY', 95.00, 350, 30, 60, 'TIER_0_CRITICAL', 'APPROVED', 'sre.lead@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '7 days', 'ACTIVE'),
    ('SLO-SEARCH-AVAIL', 'Candidate Job Search Availability Objective', '99.90% availability for job discovery and search filtering', 'SLI-SEARCH-AVAIL', 99.90, NULL, 30, 60, 'TIER_1_CORE', 'APPROVED', 'product.lead@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '5 days', 'ACTIVE'),
    ('SLO-APPLY-CORRECT', 'Candidate Application Pipeline Correctness', '99.90% success rate for candidate application submissions', 'SLI-APPLY-CORRECT', 99.90, NULL, 30, 60, 'TIER_1_CORE', 'APPROVED', 'head.recruitment@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '5 days', 'ACTIVE'),
    ('SLO-RESUME-VAULT', 'Resume Upload & File Vault Availability', '99.50% availability for resume uploads to local storage', 'SLI-RESUME-AVAIL', 99.50, NULL, 30, 60, 'TIER_2_OPERATIONAL', 'APPROVED', 'storage.admin@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '3 days', 'ACTIVE'),
    ('SLO-PAYMENT-RECON', 'Financial Transaction Integrity Objective', '99.95% payment reconciliation accuracy with zero monetary leakage', 'SLI-PAY-CORRECT', 99.95, NULL, 30, 60, 'TIER_0_CRITICAL', 'APPROVED', 'cfo.office@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '10 days', 'ACTIVE'),
    ('SLO-TICKET-AVAIL', 'Support Ticket Intake Service Objective', '99.90% availability for support ticket creation and tracking', 'SLI-TICKET-AVAIL', 99.90, NULL, 30, 60, 'TIER_1_CORE', 'APPROVED', 'support.manager@hyrrapp.io', CURRENT_TIMESTAMP - INTERVAL '4 days', 'ACTIVE'),
    ('SLO-OUTBOX-FRESH', 'Provisional Outbox Freshness Objective', 'Proposed 99.95% delivery freshness for Module 129 outbox events (Awaiting Approval)', 'SLI-OUTBOX-FRESH', 99.95, NULL, 30, 60, 'TIER_0_CRITICAL', 'PROVISIONAL', NULL, NULL, 'ACTIVE')
ON CONFLICT (slo_id) DO NOTHING;

-- Baseline Seed Data: Alert Rules
INSERT INTO app_slo_alert_rules (rule_id, slo_id, name, alert_type, severity, window_minutes, burn_rate_threshold, cooldown_minutes, runbook_url)
VALUES
    ('RULE-AUTH-FAST-BURN', 'SLO-AUTH-AVAIL', 'Auth Fast Burn Rate Alert (14.4x / 1h)', 'ERROR_BUDGET_FAST_BURN', 'CRITICAL', 60, 14.40, 30, '/docs/runbooks/slo-auth-fast-burn.md'),
    ('RULE-AUTH-SLOW-BURN', 'SLO-AUTH-AVAIL', 'Auth Slow Burn Rate Alert (6.0x / 6h)', 'ERROR_BUDGET_SLOW_BURN', 'HIGH', 360, 6.00, 60, '/docs/runbooks/slo-auth-slow-burn.md'),
    ('RULE-SEARCH-FAST-BURN', 'SLO-SEARCH-AVAIL', 'Job Search Fast Burn Alert (14.4x / 1h)', 'ERROR_BUDGET_FAST_BURN', 'HIGH', 60, 14.40, 30, '/docs/runbooks/slo-search-fast-burn.md'),
    ('RULE-APPLY-BUDGET-EXH', 'SLO-APPLY-CORRECT', 'Application Pipeline Error Budget Exhausted', 'BUDGET_EXHAUSTED', 'CRITICAL', 1440, 1.00, 120, '/docs/runbooks/slo-apply-exhaustion.md'),
    ('RULE-PAY-DISCREPANCY', 'SLO-PAYMENT-RECON', 'Payment Reconciliation Error Rate Spike', 'ERROR_BUDGET_FAST_BURN', 'CRITICAL', 60, 14.40, 15, '/docs/runbooks/slo-payment-discrepancy.md')
ON CONFLICT (rule_id) DO NOTHING;

-- Baseline Seed Data: Evaluations & Error Budget Snapshots
INSERT INTO app_slo_evaluations (evaluation_id, slo_id, evaluation_window_minutes, total_eligible_events, successful_events, bad_events, observed_sli_percentage, target_slo_percentage, allowed_bad_events, budget_consumed_percentage, remaining_budget_percentage, burn_rate, reliability_state, evidence_checksum_sha256)
VALUES
    ('EVAL-AUTH-001', 'SLO-AUTH-AVAIL', 60, 10000, 9998, 2, 99.980, 99.950, 5, 40.00, 60.00, 0.40, 'HEALTHY', 'a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2'),
    ('EVAL-SEARCH-001', 'SLO-SEARCH-AVAIL', 60, 25000, 24980, 20, 99.920, 99.900, 25, 80.00, 20.00, 0.80, 'AT_RISK', 'b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3'),
    ('EVAL-APPLY-001', 'SLO-APPLY-CORRECT', 60, 5000, 4997, 3, 99.940, 99.900, 5, 60.00, 40.00, 0.60, 'HEALTHY', 'c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4'),
    ('EVAL-OUTBOX-001', 'SLO-OUTBOX-FRESH', 60, 50, 50, 0, 100.000, 99.950, 1, 0.00, 100.00, 0.00, 'INSUFFICIENT_DATA', 'd4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5')
ON CONFLICT (evaluation_id) DO NOTHING;

-- Baseline Seed Data: Tracked Operational Alerts
INSERT INTO app_slo_alerts (alert_id, rule_id, slo_id, title, description, severity, component_name, state, dedup_fingerprint, observed_value, threshold_value, occurrence_count, fired_at, evidence_checksum_sha256)
VALUES
    ('ALT-SLO-101', 'RULE-SEARCH-FAST-BURN', 'SLO-SEARCH-AVAIL', 'Elevated Job Search Error Budget Consumption (80% Consumed)', 'Job search failure rate increased over the last 60 minutes. Error budget remaining is 20%.', 'HIGH', 'JobSearchService', 'FIRING', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 80.00, 70.00, 2, CURRENT_TIMESTAMP - INTERVAL '15 minutes', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'),
    ('ALT-SLO-102', 'RULE-AUTH-FAST-BURN', 'SLO-AUTH-AVAIL', 'Transient Authentication Spike (Recovered)', 'Authentication latency spiked during database vacuum; returned to normal within 5 minutes.', 'CRITICAL', 'AuthenticationService', 'RESOLVED', '4e07408562bedb8b60ce05c1decfe3ad16b72230967de01f640b7e4729b49fce', 15.20, 14.40, 1, CURRENT_TIMESTAMP - INTERVAL '3 hours', '4e07408562bedb8b60ce05c1decfe3ad16b72230967de01f640b7e4729b49fce')
ON CONFLICT (alert_id) DO NOTHING;

-- Baseline Seed Data: Audit Ledger
INSERT INTO app_slo_audit_ledger (event_id, entity_id, action, previous_state, new_state, actor, actor_role, sha256_checksum, metadata_json)
VALUES
    ('LEDGER-SLO-001', 'SLO-AUTH-AVAIL', 'SLO_APPROVED', 'PROVISIONAL', 'APPROVED', 'chief.architect@hyrrapp.io', 'ROLE_ADMIN', 'f1e2d3c4b5a6f1e2d3c4b5a6f1e2d3c4b5a6f1e2d3c4b5a6f1e2d3c4b5a6f1e2', '{"targetPercentage":99.95,"windowDays":30}'),
    ('LEDGER-SLO-002', 'ALT-SLO-101', 'ALERT_FIRED', NULL, 'FIRING', 'system-slo-monitor', 'ROLE_SYSTEM', 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', '{"budgetConsumed":80.0,"component":"JobSearchService"}')
ON CONFLICT (event_id) DO NOTHING;

