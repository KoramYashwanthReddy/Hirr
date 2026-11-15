-- =============================================================================
-- HIRRAPP ENTERPRISE DATABASE MIGRATION
-- Phase 16: Major Incidents & Enterprise Escalations
-- Module 80: Post-Incident Reviews, Root Cause Reports & Preventive Action Management
-- Script: V291_1__post_incident_reviews_root_cause_reports_and_preventive_action_management.sql
-- =============================================================================

-- 1. POST-INCIDENT REVIEWS TABLE
CREATE TABLE IF NOT EXISTS post_incident_reviews (
    id BIGSERIAL PRIMARY KEY,
    review_reference VARCHAR(64) NOT NULL UNIQUE,
    incident_id BIGINT NOT NULL REFERENCES major_incidents(id) ON DELETE CASCADE,
    incident_reference VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    summary TEXT,
    scope_description TEXT,
    status VARCHAR(64) NOT NULL DEFAULT 'INITIATED',
    severity_snapshot VARCHAR(32) NOT NULL DEFAULT 'SEV2',
    review_lead_user_id VARCHAR(64) NOT NULL,
    review_lead_name VARCHAR(255) NOT NULL,
    review_lead_email VARCHAR(255),
    target_completion_date TIMESTAMP WITHOUT TIME ZONE,
    actual_completion_date TIMESTAMP WITHOUT TIME ZONE,
    time_to_detect_minutes INT,
    time_to_acknowledge_minutes INT,
    time_to_mitigate_minutes INT,
    time_to_restore_minutes INT,
    time_to_resolve_minutes INT,
    what_worked_well TEXT,
    what_did_not_work_well TEXT,
    lessons_learned TEXT,
    root_cause_status VARCHAR(64) NOT NULL DEFAULT 'SUSPECTED',
    current_report_version INT NOT NULL DEFAULT 1,
    approved_report_version INT,
    approved_by_user_id VARCHAR(64),
    approved_by_name VARCHAR(255),
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    approval_notes TEXT,
    rejection_reason TEXT,
    closure_decision VARCHAR(64),
    closure_reason TEXT,
    closed_by_user_id VARCHAR(64),
    closed_by_name VARCHAR(255),
    closed_at TIMESTAMP WITHOUT TIME ZONE,
    has_outstanding_actions BOOLEAN NOT NULL DEFAULT false,
    residual_risk_assessment VARCHAR(64) DEFAULT 'LOW',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_pir_ref ON post_incident_reviews (review_reference);
CREATE INDEX IF NOT EXISTS idx_pir_incident_id ON post_incident_reviews (incident_id);
CREATE INDEX IF NOT EXISTS idx_pir_status ON post_incident_reviews (status);
CREATE INDEX IF NOT EXISTS idx_pir_lead ON post_incident_reviews (review_lead_user_id);
CREATE INDEX IF NOT EXISTS idx_pir_created_at ON post_incident_reviews (created_at DESC);

-- 2. REVIEW PARTICIPANTS TABLE
CREATE TABLE IF NOT EXISTS review_participants (
    id BIGSERIAL PRIMARY KEY,
    review_id BIGINT NOT NULL REFERENCES post_incident_reviews(id) ON DELETE CASCADE,
    review_reference VARCHAR(64) NOT NULL,
    user_id VARCHAR(64) NOT NULL,
    user_name VARCHAR(255) NOT NULL,
    user_email VARCHAR(255),
    department VARCHAR(128),
    participant_role VARCHAR(64) NOT NULL DEFAULT 'SUBJECT_MATTER_EXPERT',
    assigned_responsibilities TEXT,
    is_attended_meeting BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rp_review_id ON review_participants (review_id);
CREATE INDEX IF NOT EXISTS idx_rp_user_id ON review_participants (user_id);

-- 3. REVIEW FINDINGS TABLE (Root Cause & Contributing Factors)
CREATE TABLE IF NOT EXISTS review_findings (
    id BIGSERIAL PRIMARY KEY,
    finding_reference VARCHAR(64) NOT NULL UNIQUE,
    review_id BIGINT NOT NULL REFERENCES post_incident_reviews(id) ON DELETE CASCADE,
    review_reference VARCHAR(64) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    finding_type VARCHAR(64) NOT NULL DEFAULT 'ROOT_CAUSE',
    category VARCHAR(64) NOT NULL DEFAULT 'APPLICATION_DEFECT',
    confidence_level VARCHAR(64) NOT NULL DEFAULT 'CONFIRMED',
    verification_status VARCHAR(64) NOT NULL DEFAULT 'VERIFIED',
    identified_by_user_id VARCHAR(64) NOT NULL,
    identified_by_name VARCHAR(255) NOT NULL,
    resolution_notes TEXT,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_rf_ref ON review_findings (finding_reference);
CREATE INDEX IF NOT EXISTS idx_rf_review_id ON review_findings (review_id);
CREATE INDEX IF NOT EXISTS idx_rf_type ON review_findings (finding_type);
CREATE INDEX IF NOT EXISTS idx_rf_category ON review_findings (category);
CREATE INDEX IF NOT EXISTS idx_rf_status ON review_findings (verification_status);

-- 4. REVIEW TIMELINE ANNOTATIONS TABLE
CREATE TABLE IF NOT EXISTS review_timeline_annotations (
    id BIGSERIAL PRIMARY KEY,
    review_id BIGINT NOT NULL REFERENCES post_incident_reviews(id) ON DELETE CASCADE,
    review_reference VARCHAR(64) NOT NULL,
    event_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    source_type VARCHAR(64) NOT NULL DEFAULT 'MANUAL_ANNOTATION',
    source_reference VARCHAR(128),
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    is_reviewer_observation BOOLEAN NOT NULL DEFAULT true,
    author_user_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rta_review_id ON review_timeline_annotations (review_id);
CREATE INDEX IF NOT EXISTS idx_rta_timestamp ON review_timeline_annotations (event_timestamp ASC);
CREATE INDEX IF NOT EXISTS idx_rta_source_type ON review_timeline_annotations (source_type);

-- 5. REVIEW EVIDENCE REFERENCES TABLE
CREATE TABLE IF NOT EXISTS review_evidence_references (
    id BIGSERIAL PRIMARY KEY,
    evidence_reference VARCHAR(64) NOT NULL UNIQUE,
    review_id BIGINT NOT NULL REFERENCES post_incident_reviews(id) ON DELETE CASCADE,
    review_reference VARCHAR(64) NOT NULL,
    finding_id BIGINT REFERENCES review_findings(id) ON DELETE SET NULL,
    evidence_type VARCHAR(64) NOT NULL DEFAULT 'LOG_EXTRACT',
    source_system VARCHAR(128) NOT NULL,
    source_identifier VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    confidentiality_level VARCHAR(64) NOT NULL DEFAULT 'INTERNAL',
    verified_by_user_id VARCHAR(64),
    verified_by_name VARCHAR(255),
    is_verified BOOLEAN NOT NULL DEFAULT false,
    author_user_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_rer_ref ON review_evidence_references (evidence_reference);
CREATE INDEX IF NOT EXISTS idx_rer_review_id ON review_evidence_references (review_id);
CREATE INDEX IF NOT EXISTS idx_rer_finding_id ON review_evidence_references (finding_id);
CREATE INDEX IF NOT EXISTS idx_rer_type ON review_evidence_references (evidence_type);

-- 6. REVIEW REPORT VERSIONS TABLE
CREATE TABLE IF NOT EXISTS review_report_versions (
    id BIGSERIAL PRIMARY KEY,
    review_id BIGINT NOT NULL REFERENCES post_incident_reviews(id) ON DELETE CASCADE,
    review_reference VARCHAR(64) NOT NULL,
    version_number INT NOT NULL,
    executive_summary TEXT,
    incident_overview TEXT,
    timeline_summary TEXT,
    impact_analysis TEXT,
    detection_analysis TEXT,
    response_assessment TEXT,
    recovery_analysis TEXT,
    root_cause_summary TEXT,
    contributing_factors_summary TEXT,
    what_worked_well TEXT,
    what_did_not_work_well TEXT,
    lessons_learned TEXT,
    action_plan_summary TEXT,
    outstanding_risks TEXT,
    unresolved_questions TEXT,
    author_user_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(255) NOT NULL,
    change_summary TEXT,
    approval_status VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    approved_by_user_id VARCHAR(64),
    approved_by_name VARCHAR(255),
    approved_at TIMESTAMP WITHOUT TIME ZONE,
    rejection_reason TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rrv_review_id ON review_report_versions (review_id);
CREATE INDEX IF NOT EXISTS idx_rrv_version ON review_report_versions (review_id, version_number);

-- 7. CORRECTIVE AND PREVENTIVE ACTIONS TABLE (CAPA)
CREATE TABLE IF NOT EXISTS corrective_preventive_actions (
    id BIGSERIAL PRIMARY KEY,
    action_reference VARCHAR(64) NOT NULL UNIQUE,
    review_id BIGINT NOT NULL REFERENCES post_incident_reviews(id) ON DELETE CASCADE,
    review_reference VARCHAR(64) NOT NULL,
    finding_id BIGINT REFERENCES review_findings(id) ON DELETE SET NULL,
    finding_reference VARCHAR(64),
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    action_category VARCHAR(64) NOT NULL DEFAULT 'CORRECTIVE',
    priority VARCHAR(32) NOT NULL DEFAULT 'P2_HIGH',
    owner_user_id VARCHAR(64) NOT NULL,
    owner_name VARCHAR(255) NOT NULL,
    owner_email VARCHAR(255),
    responsible_department VARCHAR(128),
    due_date TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(64) NOT NULL DEFAULT 'OPEN',
    blocker_reason TEXT,
    completion_evidence_summary TEXT,
    is_mandatory_for_review_closure BOOLEAN NOT NULL DEFAULT true,
    verifier_user_id VARCHAR(64),
    verifier_name VARCHAR(255),
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    verification_outcome VARCHAR(64) DEFAULT 'NOT_YET_VERIFIED',
    verification_notes TEXT,
    residual_risk_level VARCHAR(32) DEFAULT 'LOW',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_cpa_ref ON corrective_preventive_actions (action_reference);
CREATE INDEX IF NOT EXISTS idx_cpa_review_id ON corrective_preventive_actions (review_id);
CREATE INDEX IF NOT EXISTS idx_cpa_finding_id ON corrective_preventive_actions (finding_id);
CREATE INDEX IF NOT EXISTS idx_cpa_owner ON corrective_preventive_actions (owner_user_id);
CREATE INDEX IF NOT EXISTS idx_cpa_status ON corrective_preventive_actions (status);
CREATE INDEX IF NOT EXISTS idx_cpa_due_date ON corrective_preventive_actions (due_date ASC);
CREATE INDEX IF NOT EXISTS idx_cpa_category ON corrective_preventive_actions (action_category);

-- 8. REVIEW AUDIT LOGS TABLE
CREATE TABLE IF NOT EXISTS review_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    review_id BIGINT REFERENCES post_incident_reviews(id) ON DELETE SET NULL,
    review_reference VARCHAR(64) NOT NULL,
    action_id BIGINT REFERENCES corrective_preventive_actions(id) ON DELETE SET NULL,
    action_reference VARCHAR(64),
    action_type VARCHAR(64) NOT NULL,
    description TEXT NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    actor_user_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    ip_address VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ral_review_id ON review_audit_logs (review_id);
CREATE INDEX IF NOT EXISTS idx_ral_action_id ON review_audit_logs (action_id);
CREATE INDEX IF NOT EXISTS idx_ral_action_type ON review_audit_logs (action_type);
CREATE INDEX IF NOT EXISTS idx_ral_created_at ON review_audit_logs (created_at DESC);

-- =============================================================================
-- BASELINE SEED DATA
-- Baseline initial seed records for INC-2026-0001
-- =============================================================================

INSERT INTO post_incident_reviews (
    id, review_reference, incident_id, incident_reference, title, summary,
    scope_description, status, severity_snapshot, review_lead_user_id,
    review_lead_name, review_lead_email, target_completion_date,
    time_to_detect_minutes, time_to_acknowledge_minutes, time_to_mitigate_minutes,
    time_to_restore_minutes, time_to_resolve_minutes, what_worked_well,
    what_did_not_work_well, lessons_learned, root_cause_status,
    current_report_version, residual_risk_assessment, has_outstanding_actions,
    version, created_at, updated_at
) VALUES (
    1, 'PIR-2026-0001', 1, 'INC-2026-0001',
    'Post-Incident Review: Payment Webhook Gateway Outage',
    'Comprehensive post-mortem examination into the Stripe payment webhook queue congestion and downstream callback timeouts.',
    'Scope includes Stripe webhook ingress rails, Redis queue processing, and payment status sync workers.',
    'INVESTIGATING', 'SEV1', '1', 'Incident Commander', 'commander@hyrrapp.com',
    CURRENT_TIMESTAMP + INTERVAL '7 days', 14, 6, 85, 120, 150,
    'Fast escalation to secondary payment provider and prompt public status advisories.',
    'Slow initial detection of silent webhook drop rate before consumer alerts fired.',
    'Need automated synthetic webhook canary health checks and decoupled circuit breakers.',
    'IDENTIFIED', 1, 'LOW', true, 0, CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP
) ON CONFLICT (review_reference) DO NOTHING;

INSERT INTO review_participants (
    id, review_id, review_reference, user_id, user_name, user_email,
    department, participant_role, assigned_responsibilities, is_attended_meeting
) VALUES
    (1, 1, 'PIR-2026-0001', '1', 'Incident Commander', 'commander@hyrrapp.com', 'Platform Engineering', 'REVIEW_LEAD', 'Lead post-mortem investigation and report drafting', true),
    (2, 1, 'PIR-2026-0001', '2', 'Billing Tech Lead', 'billing-lead@hyrrapp.com', 'Payments & Billing', 'SUBJECT_MATTER_EXPERT', 'Analyze Stripe webhook retry buffer behavior', true),
    (3, 1, 'PIR-2026-0001', '3', 'DevOps Lead', 'devops@hyrrapp.com', 'Infrastructure & SRE', 'SUBJECT_MATTER_EXPERT', 'Evaluate Redis queue capacity and consumer auto-scaling', true)
ON CONFLICT DO NOTHING;

INSERT INTO review_findings (
    id, finding_reference, review_id, review_reference, title, description,
    finding_type, category, confidence_level, verification_status,
    identified_by_user_id, identified_by_name, resolution_notes, version
) VALUES (
    1, 'FND-2026-0001', 1, 'PIR-2026-0001',
    'Redis Queue Worker Starvation under Webhook Burst',
    'Fixed thread pool of 8 workers exhausted during traffic spike due to synchronous external verification call latency.',
    'ROOT_CAUSE', 'CAPACITY_LIMITATION', 'CONFIRMED', 'VERIFIED',
    '2', 'Billing Tech Lead', 'Resolved by introducing async worker pools with backpressure shedding.', 0
) ON CONFLICT (finding_reference) DO NOTHING;

INSERT INTO review_timeline_annotations (
    id, review_id, review_reference, event_timestamp, source_type, source_reference,
    title, description, is_reviewer_observation, author_user_id, author_name
) VALUES
    (1, 1, 'PIR-2026-0001', CURRENT_TIMESTAMP - INTERVAL '3 hours', 'SYSTEM_INCIDENT', 'MITE-001', 'Incident Declared', 'Initial major incident declaration logged by monitoring sentinel.', false, '1', 'Incident Commander'),
    (2, 1, 'PIR-2026-0001', CURRENT_TIMESTAMP - INTERVAL '2 hours', 'SYSTEM_COMMUNICATION', 'COMM-2026-0001', 'Public Advisory Broadcast', 'Initial acknowledgement published to public status page.', false, '1', 'Incident Commander'),
    (3, 1, 'PIR-2026-0001', CURRENT_TIMESTAMP - INTERVAL '90 minutes', 'MANUAL_ANNOTATION', 'REVIEWER-OBS-01', 'Delayed Tier-2 Escalation Observation', 'Reviewer observed that Tier-2 billing engineer was paged 20 minutes after initial worker saturation occurred.', true, '1', 'Incident Commander')
ON CONFLICT DO NOTHING;

INSERT INTO review_evidence_references (
    id, evidence_reference, review_id, review_reference, finding_id,
    evidence_type, source_system, source_identifier, description,
    confidentiality_level, verified_by_user_id, verified_by_name, is_verified,
    author_user_id, author_name
) VALUES (
    1, 'EVD-2026-0001', 1, 'PIR-2026-0001', 1,
    'LOG_EXTRACT', 'Datadog / Redis Telemetry', 'trace-id-8829-redis-latency',
    'Telemetry trace showing Redis queue thread pool lockup and worker timeout spike to 1800ms.',
    'INTERNAL', '3', 'DevOps Lead', true, '1', 'Incident Commander'
) ON CONFLICT (evidence_reference) DO NOTHING;

INSERT INTO review_report_versions (
    id, review_id, review_reference, version_number, executive_summary,
    incident_overview, timeline_summary, impact_analysis, detection_analysis,
    response_assessment, recovery_analysis, root_cause_summary,
    contributing_factors_summary, what_worked_well, what_did_not_work_well,
    lessons_learned, action_plan_summary, outstanding_risks, unresolved_questions,
    author_user_id, author_name, change_summary, approval_status
) VALUES (
    1, 1, 'PIR-2026-0001', 1,
    'Payment gateway webhooks suffered 85 minutes of intermittent failures due to queue worker pool saturation.',
    'Major Incident INC-2026-0001 declared at 18:30 UTC and mitigated by rerouting traffic to secondary payment rail.',
    'Timeline spans 18:15 UTC (first degradation) to 20:45 UTC (complete service restoration).',
    '3,420 subscription transactions experienced delayed confirmation; zero data loss occurred.',
    'Synthetic heartbeat monitor failed to detect queue backlog until consumer timeouts exceeded threshold.',
    'Cross-department mobilization was effective once incident commander was paged.',
    'Secondary payment rail switch successfully restored checkout capabilities within SLA.',
    'Root cause identified as capacity limit on synchronous worker thread pool.',
    'Secondary factor was missing rate limiter on incoming Stripe webhook bursts.',
    'Failover procedures and internal communication channels functioned smoothly.',
    'Queue saturation alarms had suboptimal threshold configurations.',
    'Need proactive synthetic canary tests and auto-scaling queue consumer workers.',
    'Two corrective actions: worker thread pool decoupling and canary probe setup.',
    'Low residual risk during off-peak hours pending deployment of auto-scaler.',
    'None remaining; root cause fully reproduced in staging.',
    '1', 'Incident Commander', 'Initial complete draft for stakeholder review', 'DRAFT'
) ON CONFLICT DO NOTHING;

INSERT INTO corrective_preventive_actions (
    id, action_reference, review_id, review_reference, finding_id, finding_reference,
    title, description, action_category, priority, owner_user_id, owner_name,
    owner_email, responsible_department, due_date, status, is_mandatory_for_review_closure,
    verification_outcome, residual_risk_level, version
) VALUES (
    1, 'ACT-2026-0001', 1, 'PIR-2026-0001', 1, 'FND-2026-0001',
    'Decouple Webhook Processing with Reactive Redis Streams',
    'Replace blocking thread pool with reactive asynchronous Redis stream consumers and backpressure dropping.',
    'CORRECTIVE', 'P1_CRITICAL', '2', 'Billing Tech Lead', 'billing-lead@hyrrapp.com',
    'Billing Engineering', CURRENT_TIMESTAMP + INTERVAL '14 days', 'IN_PROGRESS', true,
    'NOT_YET_VERIFIED', 'MEDIUM', 0
) ON CONFLICT (action_reference) DO NOTHING;

INSERT INTO review_audit_logs (
    id, review_id, review_reference, action_id, action_reference,
    action_type, description, previous_state, new_state,
    actor_user_id, actor_name, actor_role
) VALUES (
    1, 1, 'PIR-2026-0001', NULL, NULL,
    'PIR_INITIATED', 'Post-incident review initiated for incident INC-2026-0001',
    'NOT_STARTED', 'INITIATED', '1', 'Incident Commander', 'INCIDENT_COMMANDER'
) ON CONFLICT DO NOTHING;

-- Reset sequences
SELECT setval(pg_get_serial_sequence('post_incident_reviews', 'id'), COALESCE(MAX(id), 1)) FROM post_incident_reviews;
SELECT setval(pg_get_serial_sequence('review_participants', 'id'), COALESCE(MAX(id), 1)) FROM review_participants;
SELECT setval(pg_get_serial_sequence('review_findings', 'id'), COALESCE(MAX(id), 1)) FROM review_findings;
SELECT setval(pg_get_serial_sequence('review_timeline_annotations', 'id'), COALESCE(MAX(id), 1)) FROM review_timeline_annotations;
SELECT setval(pg_get_serial_sequence('review_evidence_references', 'id'), COALESCE(MAX(id), 1)) FROM review_evidence_references;
SELECT setval(pg_get_serial_sequence('review_report_versions', 'id'), COALESCE(MAX(id), 1)) FROM review_report_versions;
SELECT setval(pg_get_serial_sequence('corrective_preventive_actions', 'id'), COALESCE(MAX(id), 1)) FROM corrective_preventive_actions;
SELECT setval(pg_get_serial_sequence('review_audit_logs', 'id'), COALESCE(MAX(id), 1)) FROM review_audit_logs;

