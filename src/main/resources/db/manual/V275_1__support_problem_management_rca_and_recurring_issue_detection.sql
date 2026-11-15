-- ============================================================================
-- V275_1__support_problem_management_rca_and_recurring_issue_detection.sql
-- Module 64: Problem Management, Root Cause Analysis & Recurring Issue Detection
-- Phase 13: Technical Support & Problem Management
-- ============================================================================

-- 1. Table: support_problems
CREATE TABLE IF NOT EXISTS support_problems (
    problem_id BIGSERIAL PRIMARY KEY,
    problem_reference VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    summary VARCHAR(1000),
    description TEXT NOT NULL,
    category VARCHAR(64) NOT NULL DEFAULT 'API_FAILURE',
    classification VARCHAR(64) NOT NULL DEFAULT 'RECURRING_INCIDENT',
    severity VARCHAR(32) NOT NULL DEFAULT 'SEV2',
    priority VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    status VARCHAR(64) NOT NULL DEFAULT 'IDENTIFIED',
    detection_source VARCHAR(64) NOT NULL DEFAULT 'MANUAL',
    affected_component VARCHAR(128),
    affected_service VARCHAR(128),
    affected_environment VARCHAR(64) DEFAULT 'PRODUCTION',
    affected_version VARCHAR(64),
    assigned_investigator_id VARCHAR(128),
    assigned_investigator_name VARCHAR(128),
    owning_team_id VARCHAR(128),
    owning_team_name VARCHAR(128),
    suspected_root_cause TEXT,
    confirmed_root_cause TEXT,
    confirmed_at TIMESTAMP,
    confirmed_by VARCHAR(128),
    resolution_summary TEXT,
    linked_case_count INT NOT NULL DEFAULT 0,
    observed_failure_count INT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_sp_reference ON support_problems(problem_reference);
CREATE INDEX IF NOT EXISTS idx_sp_status ON support_problems(status);
CREATE INDEX IF NOT EXISTS idx_sp_severity ON support_problems(severity);
CREATE INDEX IF NOT EXISTS idx_sp_category ON support_problems(category);
CREATE INDEX IF NOT EXISTS idx_sp_assigned ON support_problems(assigned_investigator_id);
CREATE INDEX IF NOT EXISTS idx_sp_created_at ON support_problems(created_at DESC);

-- 2. Table: support_problem_case_associations
CREATE TABLE IF NOT EXISTS support_problem_case_associations (
    id BIGSERIAL PRIMARY KEY,
    association_id VARCHAR(64) NOT NULL UNIQUE,
    problem_id BIGINT NOT NULL REFERENCES support_problems(problem_id) ON DELETE CASCADE,
    case_id VARCHAR(64) NOT NULL,
    case_reference VARCHAR(64),
    case_title VARCHAR(255),
    relationship_type VARCHAR(64) NOT NULL DEFAULT 'SYMPTOM_OF',
    rationale TEXT,
    associated_by_id VARCHAR(128),
    associated_by_name VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_spca_problem_case UNIQUE (problem_id, case_id)
);

CREATE INDEX IF NOT EXISTS idx_spca_problem_id ON support_problem_case_associations(problem_id);
CREATE INDEX IF NOT EXISTS idx_spca_case_id ON support_problem_case_associations(case_id);

-- 3. Table: support_problem_detection_candidates
CREATE TABLE IF NOT EXISTS support_problem_detection_candidates (
    candidate_id BIGSERIAL PRIMARY KEY,
    detection_reference VARCHAR(64) NOT NULL UNIQUE,
    detection_signature VARCHAR(255) NOT NULL,
    detection_key VARCHAR(255) NOT NULL UNIQUE,
    error_category VARCHAR(64) NOT NULL,
    service_component VARCHAR(128) NOT NULL,
    endpoint_template VARCHAR(255),
    http_status INT,
    occurrence_count INT NOT NULL DEFAULT 1,
    observation_window_hours INT NOT NULL DEFAULT 24,
    first_observed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_observed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(64) NOT NULL DEFAULT 'NEW_CANDIDATE',
    review_notes TEXT,
    linked_problem_id BIGINT REFERENCES support_problems(problem_id) ON DELETE SET NULL,
    reviewed_by VARCHAR(128),
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_spdc_signature ON support_problem_detection_candidates(detection_signature);
CREATE INDEX IF NOT EXISTS idx_spdc_status ON support_problem_detection_candidates(status);
CREATE INDEX IF NOT EXISTS idx_spdc_key ON support_problem_detection_candidates(detection_key);

-- 4. Table: support_problem_hypotheses
CREATE TABLE IF NOT EXISTS support_problem_hypotheses (
    hypothesis_id BIGSERIAL PRIMARY KEY,
    hypothesis_reference VARCHAR(64) NOT NULL UNIQUE,
    problem_id BIGINT NOT NULL REFERENCES support_problems(problem_id) ON DELETE CASCADE,
    hypothesis_order INT NOT NULL DEFAULT 1,
    summary VARCHAR(255) NOT NULL,
    detailed_explanation TEXT NOT NULL,
    suspected_component VARCHAR(128),
    proposed_failure_mechanism TEXT,
    supporting_evidence TEXT,
    contradicting_evidence TEXT,
    status VARCHAR(64) NOT NULL DEFAULT 'PROPOSED',
    investigator_id VARCHAR(128),
    investigator_name VARCHAR(128),
    decision_rationale TEXT,
    confirmed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sph_problem_id ON support_problem_hypotheses(problem_id);
CREATE INDEX IF NOT EXISTS idx_sph_status ON support_problem_hypotheses(status);

-- 5. Table: support_problem_five_whys
CREATE TABLE IF NOT EXISTS support_problem_five_whys (
    id BIGSERIAL PRIMARY KEY,
    step_id VARCHAR(64) NOT NULL UNIQUE,
    problem_id BIGINT NOT NULL REFERENCES support_problems(problem_id) ON DELETE CASCADE,
    why_order INT NOT NULL,
    question VARCHAR(500) NOT NULL,
    answer TEXT NOT NULL,
    evidence_reference_id VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_spfw_problem_order UNIQUE (problem_id, why_order)
);

CREATE INDEX IF NOT EXISTS idx_spfw_problem_id ON support_problem_five_whys(problem_id);

-- 6. Table: support_problem_workarounds
CREATE TABLE IF NOT EXISTS support_problem_workarounds (
    workaround_id BIGSERIAL PRIMARY KEY,
    workaround_reference VARCHAR(64) NOT NULL UNIQUE,
    problem_id BIGINT NOT NULL REFERENCES support_problems(problem_id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    applicability_conditions TEXT,
    implementation_instructions TEXT NOT NULL,
    known_limitations TEXT,
    safety_considerations TEXT,
    status VARCHAR(64) NOT NULL DEFAULT 'DRAFT',
    created_by_id VARCHAR(128),
    created_by_name VARCHAR(128),
    reviewed_by_id VARCHAR(128),
    reviewed_by_name VARCHAR(128),
    reviewed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_spw_problem_id ON support_problem_workarounds(problem_id);
CREATE INDEX IF NOT EXISTS idx_spw_status ON support_problem_workarounds(status);

-- 7. Table: support_problem_corrective_actions
CREATE TABLE IF NOT EXISTS support_problem_corrective_actions (
    action_id BIGSERIAL PRIMARY KEY,
    action_reference VARCHAR(64) NOT NULL UNIQUE,
    problem_id BIGINT NOT NULL REFERENCES support_problems(problem_id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    category VARCHAR(64) NOT NULL DEFAULT 'CODE_CHANGE',
    owner_id VARCHAR(128),
    owner_name VARCHAR(128),
    responsible_team VARCHAR(128),
    priority VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    status VARCHAR(64) NOT NULL DEFAULT 'PROPOSED',
    target_date DATE,
    related_handoff_id VARCHAR(64),
    blockers TEXT,
    completion_notes TEXT,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_spca_problem_id_ca ON support_problem_corrective_actions(problem_id);
CREATE INDEX IF NOT EXISTS idx_spca_status ON support_problem_corrective_actions(status);
CREATE INDEX IF NOT EXISTS idx_spca_handoff ON support_problem_corrective_actions(related_handoff_id);

-- 8. Table: support_problem_events
CREATE TABLE IF NOT EXISTS support_problem_events (
    event_id BIGSERIAL PRIMARY KEY,
    problem_id BIGINT NOT NULL REFERENCES support_problems(problem_id) ON DELETE CASCADE,
    event_type VARCHAR(64) NOT NULL,
    actor_id VARCHAR(128),
    actor_name VARCHAR(128),
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_spe_problem_id ON support_problem_events(problem_id);
CREATE INDEX IF NOT EXISTS idx_spe_created_at ON support_problem_events(created_at DESC);

-- ============================================================================
-- Seed Realistic Problem Management Data
-- ============================================================================

-- Seed Problem PRB-2026-0001
INSERT INTO support_problems (
    problem_reference, title, summary, description,
    category, classification, severity, priority, status,
    detection_source, affected_component, affected_service,
    affected_environment, affected_version,
    assigned_investigator_id, assigned_investigator_name,
    owning_team_id, owning_team_name,
    suspected_root_cause, confirmed_root_cause,
    confirmed_at, confirmed_by, resolution_summary,
    linked_case_count, observed_failure_count
) VALUES (
    'PRB-2026-0001',
    'Edge Gateway TLS Session Saturation Under Heavy Inbound Webhook Concurrency',
    'Under burst traffic exceeding 100 req/sec, edge gateway ingress nodes exhaust TLS session cache memory, leading to OpenSSL lock contention and 504 Gateway Timeouts.',
    'Investigation into multiple support cases and webhook ingestion drops revealed that Nginx ingress controller SSL session cache is undersized for current production webhook partner traffic.',
    'RESOURCE_EXHAUSTION', 'RECURRING_INCIDENT', 'SEV2', 'HIGH', 'ROOT_CAUSE_CONFIRMED',
    'CASE_AGGREGATION', 'gateway-nginx-ingress', 'gateway-webhook-receiver',
    'PRODUCTION', 'v2.14.0',
    'eng-john-doe', 'John Doe (Lead Tech Support)',
    'TEAM-PLATFORM-INFRA', 'Platform Infrastructure Team',
    'Nginx ingress controller TLS session cache bounded at 10MB with mutex lock contention.',
    'Ingress controller shared memory ssl_session_cache was bounded at 10MB. High volume handshake bursts caused OpenSSL mutex spinlocks and eventual 30s connection timeout.',
    CURRENT_TIMESTAMP - INTERVAL '10 hours', 'eng-john-doe',
    'Workaround deployed: Scaled ingress replicas and enabled session tickets. Permanent corrective action in progress.',
    1, 42
) ON CONFLICT (problem_reference) DO NOTHING;

-- Link PRB-2026-0001 to CASE-TECH-1001
INSERT INTO support_problem_case_associations (
    association_id, problem_id, case_id, case_reference, case_title,
    relationship_type, rationale, associated_by_id, associated_by_name
) VALUES (
    'SPCA-2026-0001', 1, 'CASE-TECH-1001', 'CASE-TECH-1001',
    'Partner Webhook Ingestion Failures & 504 Gateway Timeouts',
    'SYMPTOM_OF', 'Initial incident where client partner reported dropped invoice webhook requests during peak burst.',
    'eng-john-doe', 'John Doe (Lead Tech Support)'
) ON CONFLICT (association_id) DO NOTHING;

-- Seed Detection Candidate DET-2026-0001
INSERT INTO support_problem_detection_candidates (
    detection_reference, detection_signature, detection_key,
    error_category, service_component, endpoint_template, http_status,
    occurrence_count, observation_window_hours, status,
    review_notes, linked_problem_id, reviewed_by, reviewed_at
) VALUES (
    'DET-2026-0001',
    'TLS session cache saturation 504 Gateway Timeout on /api/v1/integrations/webhook/dispatch',
    'KEY-TLS-TIMEOUT-GATEWAY-WEBHOOK-DISPATCH',
    'GATEWAY_TIMEOUT', 'gateway-nginx-ingress', '/api/v1/integrations/webhook/dispatch', 504,
    42, 24, 'CONVERTED_TO_PROBLEM',
    'Confirmed recurring issue during partner billing sync window. Converted into PRB-2026-0001.',
    1, 'eng-john-doe', CURRENT_TIMESTAMP - INTERVAL '12 hours'
) ON CONFLICT (detection_reference) DO NOTHING;

-- Seed Hypotheses for PRB-2026-0001
INSERT INTO support_problem_hypotheses (
    hypothesis_reference, problem_id, hypothesis_order, summary, detailed_explanation,
    suspected_component, proposed_failure_mechanism,
    supporting_evidence, contradicting_evidence,
    status, investigator_id, investigator_name, decision_rationale, confirmed_at
) VALUES
(
    'HYP-2026-0001-01', 1, 1,
    'Upstream webhook backend receiver database connection exhaustion',
    'Hypothesis that downstream microservice database pool was exhausted causing connection backpressure to gateway.',
    'webhook-service-backend', 'Database connection pool starvation',
    'High error rate observed at edge ingress',
    'Backend HikariCP pool metrics showed 85% idle connections and 12ms query execution time.',
    'REJECTED', 'eng-john-doe', 'John Doe (Lead Tech Support)',
    'Rejected after telemetry metrics proved backend pods were fully healthy and idling.',
    NULL
),
(
    'HYP-2026-0001-02', 1, 2,
    'Ingress controller SSL session cache shared memory saturation and mutex contention',
    'Shared memory block for TLS session resumption saturated at 10MB limit, causing Nginx event loop workers to lock up during concurrent SSL_do_handshake calls.',
    'gateway-nginx-ingress', 'Shared memory pool saturation & lock contention',
    'Prometheus metric nginx_ingress_controller_ssl_session_cache_utilization was 100% with high evictions. Thread dumps showed worker lockup in OpenSSL crypto routine.',
    'None found. Perfectly explains reproducible benchmark findings.',
    'CONFIRMED', 'eng-john-doe', 'John Doe (Lead Tech Support)',
    'Confirmed via JMeter benchmark in REP-2026-0001 and memory inspection.',
    CURRENT_TIMESTAMP - INTERVAL '10 hours'
) ON CONFLICT (hypothesis_reference) DO NOTHING;

-- Seed Five Whys for PRB-2026-0001
INSERT INTO support_problem_five_whys (
    step_id, problem_id, why_order, question, answer, evidence_reference_id
) VALUES
(
    'WHY-2026-0001-01', 1, 1,
    'Why did webhook callers receive 504 Gateway Timeouts?',
    'The edge gateway ingress nodes dropped inbound TLS handshake connections after 30 seconds.',
    'EVID-TECH-1001'
),
(
    'WHY-2026-0001-02', 1, 2,
    'Why were TLS handshake connections dropped after 30 seconds?',
    'The Nginx worker processes were blocked waiting for OpenSSL session allocation locks.',
    'EVID-TECH-1001'
),
(
    'WHY-2026-0001-03', 1, 3,
    'Why were worker processes waiting for session allocation locks?',
    'The shared memory session cache (ssl_session_cache shared:SSL:10m) was completely exhausted.',
    'REP-2026-0001'
),
(
    'WHY-2026-0001-04', 1, 4,
    'Why was the 10MB session cache exhausted?',
    'Webhook burst traffic increased from 10 req/s to 250 req/s without TLS session tickets enabled.',
    'REP-2026-0001'
),
(
    'WHY-2026-0001-05', 1, 5,
    'Why were TLS session tickets disabled and cache size left at default?',
    'The ingress helm chart was deployed with baseline default values without concurrency-tuned capacity profiles.',
    'ENG-HO-2026-0001'
) ON CONFLICT (step_id) DO NOTHING;

-- Seed Workaround for PRB-2026-0001
INSERT INTO support_problem_workarounds (
    workaround_reference, problem_id, title, description,
    applicability_conditions, implementation_instructions,
    known_limitations, safety_considerations, status,
    created_by_id, created_by_name,
    reviewed_by_id, reviewed_by_name, reviewed_at
) VALUES (
    'WRK-2026-0001', 1,
    'Scale edge ingress replicas to 8 and enable stateless session tickets',
    'Distributes handshake volume across more worker nodes and bypasses shared cache memory bottleneck using stateless session tickets.',
    'Applicable when inbound webhook burst traffic exceeds 100 req/sec on production ingress.',
    '1. Run kubectl scale deployment ingress-nginx-controller --replicas=8 in ingress-nginx namespace.\n2. Apply configmap patch: ssl-session-tickets: true.\n3. Gracefully reload ingress controllers.',
    'Session tickets must be rotated periodically; slight increase in ticket encryption key distribution overhead.',
    'Verified zero packet drop during rolling restart.',
    'ACTIVE',
    'eng-john-doe', 'John Doe (Lead Tech Support)',
    'eng-lead-bob', 'Bob Vance (Infrastructure Lead)',
    CURRENT_TIMESTAMP - INTERVAL '8 hours'
) ON CONFLICT (workaround_reference) DO NOTHING;

-- Seed Corrective Action for PRB-2026-0001
INSERT INTO support_problem_corrective_actions (
    action_reference, problem_id, title, description, category,
    owner_id, owner_name, responsible_team, priority, status,
    target_date, related_handoff_id, blockers, completion_notes
) VALUES (
    'ACT-2026-0001', 1,
    'Tune Nginx Ingress Controller SSL session cache to 100MB and enable Redis-backed distributed session ticketing',
    'Update Terraform infrastructure definition for ingress controller to allocate 100MB shared session memory and establish cluster-wide TLS ticket rotation keys.',
    'INFRASTRUCTURE',
    'eng-lead-bob', 'Bob Vance (Infrastructure Lead)', 'TEAM-PLATFORM-INFRA',
    'HIGH', 'IN_PROGRESS',
    CURRENT_DATE + INTERVAL '5 days',
    'ENG-HO-2026-0001',
    'Awaiting maintenance window approval from change advisory board.',
    NULL
) ON CONFLICT (action_reference) DO NOTHING;

-- Seed Initial Problem Events for PRB-2026-0001
INSERT INTO support_problem_events (
    problem_id, event_type, actor_id, actor_name,
    previous_state, new_state, details
) VALUES
(
    1, 'PROBLEM_CREATED', 'eng-john-doe', 'John Doe (Lead Tech Support)',
    NULL, 'IDENTIFIED', 'Problem record created from recurring webhook 504 timeouts.'
),
(
    1, 'CASE_LINKED', 'eng-john-doe', 'John Doe (Lead Tech Support)',
    'IDENTIFIED', 'UNDER_ASSESSMENT', 'Linked diagnostic case CASE-TECH-1001.'
),
(
    1, 'HYPOTHESIS_CONFIRMED', 'eng-john-doe', 'John Doe (Lead Tech Support)',
    'UNDER_ASSESSMENT', 'ROOT_CAUSE_CONFIRMED', 'Confirmed hypothesis HYP-2026-0001-02 via reproduction benchmark.'
),
(
    1, 'WORKAROUND_ACTIVATED', 'eng-lead-bob', 'Bob Vance (Infrastructure Lead)',
    'ROOT_CAUSE_CONFIRMED', 'WORKAROUND_AVAILABLE', 'Approved and activated workaround WRK-2026-0001.'
) ON CONFLICT DO NOTHING;
