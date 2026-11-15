-- =============================================================================
-- HirrApp Enterprise Support Microservices System
-- Module 65: Technical Resolution Verification, Regression Evidence & Corrective Actions
-- Database Migration: V276_1
-- =============================================================================

-- Table 1: Technical Resolutions
CREATE TABLE IF NOT EXISTS support_technical_resolutions (
    id BIGSERIAL PRIMARY KEY,
    resolution_reference VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64),
    problem_id BIGINT,
    handoff_id VARCHAR(64),
    corrective_action_id BIGINT,
    company_id VARCHAR(64) DEFAULT 'COMPANY_DEFAULT',
    title VARCHAR(255) NOT NULL,
    technical_summary TEXT,
    proposed_fix_description TEXT NOT NULL,
    root_cause_reference VARCHAR(128),
    affected_component VARCHAR(128),
    affected_environment VARCHAR(64) DEFAULT 'PRODUCTION',
    affected_version VARCHAR(64),
    fix_version VARCHAR(64),
    implementation_reference VARCHAR(255),
    author_id VARCHAR(64) NOT NULL,
    author_name VARCHAR(128) NOT NULL,
    responsible_team VARCHAR(128),
    status VARCHAR(64) NOT NULL DEFAULT 'DRAFT',
    verification_outcome VARCHAR(64) NOT NULL DEFAULT 'NOT_STARTED',
    mandatory_criteria_count INT DEFAULT 0,
    passed_criteria_count INT DEFAULT 0,
    failed_criteria_count INT DEFAULT 0,
    blocked_criteria_count INT DEFAULT 0,
    reopen_count INT DEFAULT 0,
    rejection_reason TEXT,
    reopen_reason TEXT,
    submitted_at TIMESTAMP,
    verified_at TIMESTAMP,
    approved_at TIMESTAMP,
    rejected_at TIMESTAMP,
    reopened_at TIMESTAMP,
    approved_by_id VARCHAR(64),
    approved_by_name VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_str_reference ON support_technical_resolutions(resolution_reference);
CREATE INDEX IF NOT EXISTS idx_str_case_id ON support_technical_resolutions(case_id);
CREATE INDEX IF NOT EXISTS idx_str_problem_id ON support_technical_resolutions(problem_id);
CREATE INDEX IF NOT EXISTS idx_str_handoff_id ON support_technical_resolutions(handoff_id);
CREATE INDEX IF NOT EXISTS idx_str_status ON support_technical_resolutions(status);
CREATE INDEX IF NOT EXISTS idx_str_company_id ON support_technical_resolutions(company_id);
CREATE INDEX IF NOT EXISTS idx_str_created_at ON support_technical_resolutions(created_at DESC);

-- Table 2: Resolution Verification Plans
CREATE TABLE IF NOT EXISTS support_resolution_verification_plans (
    id BIGSERIAL PRIMARY KEY,
    plan_reference VARCHAR(64) NOT NULL UNIQUE,
    resolution_id BIGINT NOT NULL REFERENCES support_technical_resolutions(id) ON DELETE CASCADE,
    title VARCHAR(255) NOT NULL,
    objective TEXT,
    scope TEXT,
    verification_method VARCHAR(64) NOT NULL DEFAULT 'AUTOMATED_TEST',
    environment VARCHAR(64) DEFAULT 'STAGING',
    target_version VARCHAR(64),
    preconditions TEXT,
    responsible_verifier_id VARCHAR(64),
    responsible_verifier_name VARCHAR(128),
    status VARCHAR(64) NOT NULL DEFAULT 'DRAFT',
    mandatory_criteria_count INT DEFAULT 0,
    passed_criteria_count INT DEFAULT 0,
    failed_criteria_count INT DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_srvp_plan_ref ON support_resolution_verification_plans(plan_reference);
CREATE INDEX IF NOT EXISTS idx_srvp_resolution_id ON support_resolution_verification_plans(resolution_id);
CREATE INDEX IF NOT EXISTS idx_srvp_status ON support_resolution_verification_plans(status);

-- Table 3: Verification Criteria
CREATE TABLE IF NOT EXISTS support_verification_criteria (
    id BIGSERIAL PRIMARY KEY,
    criterion_reference VARCHAR(64) NOT NULL UNIQUE,
    plan_id BIGINT NOT NULL REFERENCES support_resolution_verification_plans(id) ON DELETE CASCADE,
    criterion_order INT NOT NULL DEFAULT 1,
    category VARCHAR(64) NOT NULL DEFAULT 'FUNCTIONAL_CORRECTNESS',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    procedure_steps TEXT NOT NULL,
    expected_outcome TEXT NOT NULL,
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    requires_evidence BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(64) NOT NULL DEFAULT 'PENDING',
    actual_outcome TEXT,
    execution_notes TEXT,
    last_executed_at TIMESTAMP,
    last_executed_by_id VARCHAR(64),
    last_executed_by_name VARCHAR(128),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_svc_crit_ref ON support_verification_criteria(criterion_reference);
CREATE INDEX IF NOT EXISTS idx_svc_plan_id ON support_verification_criteria(plan_id);
CREATE INDEX IF NOT EXISTS idx_svc_status ON support_verification_criteria(status);

-- Table 4: Verification Executions
CREATE TABLE IF NOT EXISTS support_verification_executions (
    id BIGSERIAL PRIMARY KEY,
    execution_reference VARCHAR(64) NOT NULL UNIQUE,
    plan_id BIGINT NOT NULL REFERENCES support_resolution_verification_plans(id) ON DELETE CASCADE,
    criterion_id BIGINT NOT NULL REFERENCES support_verification_criteria(id) ON DELETE CASCADE,
    resolution_id BIGINT NOT NULL REFERENCES support_technical_resolutions(id) ON DELETE CASCADE,
    attempt_number INT NOT NULL DEFAULT 1,
    executed_by_id VARCHAR(64) NOT NULL,
    executed_by_name VARCHAR(128) NOT NULL,
    executed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    environment VARCHAR(64) DEFAULT 'STAGING',
    target_version VARCHAR(64),
    outcome VARCHAR(64) NOT NULL,
    actual_result TEXT NOT NULL,
    notes TEXT,
    blocker_details TEXT,
    justification TEXT,
    evidence_references TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sve_exec_ref ON support_verification_executions(execution_reference);
CREATE INDEX IF NOT EXISTS idx_sve_criterion_id ON support_verification_executions(criterion_id);
CREATE INDEX IF NOT EXISTS idx_sve_plan_id ON support_verification_executions(plan_id);
CREATE INDEX IF NOT EXISTS idx_sve_resolution_id ON support_verification_executions(resolution_id);

-- Table 5: Regression Evidence Records
CREATE TABLE IF NOT EXISTS support_regression_evidence_records (
    id BIGSERIAL PRIMARY KEY,
    evidence_reference VARCHAR(64) NOT NULL UNIQUE,
    resolution_id BIGINT NOT NULL REFERENCES support_technical_resolutions(id) ON DELETE CASCADE,
    plan_id BIGINT REFERENCES support_resolution_verification_plans(id) ON DELETE SET NULL,
    criterion_id BIGINT REFERENCES support_verification_criteria(id) ON DELETE SET NULL,
    evidence_id VARCHAR(64),
    evidence_category VARCHAR(64) NOT NULL DEFAULT 'FUNCTIONAL_TEST_LOG',
    title VARCHAR(255) NOT NULL,
    description TEXT,
    evidence_source VARCHAR(64) NOT NULL DEFAULT 'AUTOMATED_CI',
    test_or_build_reference VARCHAR(128),
    app_version VARCHAR(64),
    environment VARCHAR(64) DEFAULT 'STAGING',
    test_outcome VARCHAR(64) NOT NULL DEFAULT 'PASSED',
    payload_or_url TEXT,
    review_status VARCHAR(64) NOT NULL DEFAULT 'PENDING_REVIEW',
    review_notes TEXT,
    reviewed_by_id VARCHAR(64),
    reviewed_by_name VARCHAR(128),
    reviewed_at TIMESTAMP,
    submitted_by_id VARCHAR(64) NOT NULL,
    submitted_by_name VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_srer_ref ON support_regression_evidence_records(evidence_reference);
CREATE INDEX IF NOT EXISTS idx_srer_resolution_id ON support_regression_evidence_records(resolution_id);
CREATE INDEX IF NOT EXISTS idx_srer_criterion_id ON support_regression_evidence_records(criterion_id);
CREATE INDEX IF NOT EXISTS idx_srer_review_status ON support_regression_evidence_records(review_status);

-- Table 6: Resolution Reviews
CREATE TABLE IF NOT EXISTS support_resolution_reviews (
    id BIGSERIAL PRIMARY KEY,
    review_reference VARCHAR(64) NOT NULL UNIQUE,
    resolution_id BIGINT NOT NULL REFERENCES support_technical_resolutions(id) ON DELETE CASCADE,
    decision VARCHAR(64) NOT NULL,
    reviewer_id VARCHAR(64) NOT NULL,
    reviewer_name VARCHAR(128) NOT NULL,
    rationale TEXT NOT NULL,
    conditions_or_limitations TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_srr_ref ON support_resolution_reviews(review_reference);
CREATE INDEX IF NOT EXISTS idx_srr_resolution_id ON support_resolution_reviews(resolution_id);

-- Table 7: Resolution Reopens
CREATE TABLE IF NOT EXISTS support_resolution_reopens (
    id BIGSERIAL PRIMARY KEY,
    reopen_reference VARCHAR(64) NOT NULL UNIQUE,
    resolution_id BIGINT NOT NULL REFERENCES support_technical_resolutions(id) ON DELETE CASCADE,
    trigger_type VARCHAR(64) NOT NULL,
    reason TEXT NOT NULL,
    failed_criteria_summary TEXT,
    reopened_by_id VARCHAR(64) NOT NULL,
    reopened_by_name VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_srro_ref ON support_resolution_reopens(reopen_reference);
CREATE INDEX IF NOT EXISTS idx_srro_resolution_id ON support_resolution_reopens(resolution_id);

-- Table 8: Resolution Events Audit Stream
CREATE TABLE IF NOT EXISTS support_resolution_events (
    id BIGSERIAL PRIMARY KEY,
    resolution_id BIGINT NOT NULL REFERENCES support_technical_resolutions(id) ON DELETE CASCADE,
    event_type VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    description TEXT,
    actor_id VARCHAR(64) NOT NULL,
    actor_username VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sre_resolution_id ON support_resolution_events(resolution_id);
CREATE INDEX IF NOT EXISTS idx_sre_created_at ON support_resolution_events(created_at DESC);

-- =============================================================================
-- SEED DATA (Enterprise Reference Implementation for Module 65)
-- =============================================================================

INSERT INTO support_technical_resolutions (
    id, resolution_reference, case_id, problem_id, handoff_id, corrective_action_id,
    company_id, title, technical_summary, proposed_fix_description, root_cause_reference,
    affected_component, affected_environment, affected_version, fix_version, implementation_reference,
    author_id, author_name, responsible_team, status, verification_outcome,
    mandatory_criteria_count, passed_criteria_count, failed_criteria_count, blocked_criteria_count,
    reopen_count, submitted_at, verified_at, approved_at, approved_by_id, approved_by_name, created_at, updated_at
) VALUES (
    1, 'RES-2026-0001', 'CASE-TECH-1001', 1, 'ENG-HO-2026-0001', 1,
    'COMPANY_DEFAULT', 'Ingress Gateway Concurrency Scaling & TLS Cache Hotfix',
    'Scaled Nginx worker processes and allocated 100MB shared memory SSL session cache to prevent 504 timeouts.',
    'Updated ingress Helm chart values: set worker-connections to 16384, ssl-session-cache-size to 100m, and tuned upstream keepalive pool to 128.',
    'HYP-2026-0001-02', 'gateway-nginx-ingress', 'PRODUCTION', 'v2.14.0', 'v2.14.1',
    'PR #482 (commit a7f91c2)', 'EMP-902', 'Alice Engineer', 'Infrastructure Engineering',
    'APPROVED', 'PASSED', 2, 2, 0, 0, 0,
    CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '1 day',
    CURRENT_TIMESTAMP - INTERVAL '12 hours', 'EMP-101', 'Bob Vance (Tech Lead)',
    CURRENT_TIMESTAMP - INTERVAL '3 days', CURRENT_TIMESTAMP - INTERVAL '12 hours'
) ON CONFLICT (resolution_reference) DO NOTHING;

INSERT INTO support_resolution_verification_plans (
    id, plan_reference, resolution_id, title, objective, scope,
    verification_method, environment, target_version, preconditions,
    responsible_verifier_id, responsible_verifier_name, status,
    mandatory_criteria_count, passed_criteria_count, failed_criteria_count,
    created_at, updated_at
) VALUES (
    1, 'VPLAN-2026-0001', 1, 'Production Ingress Throughput & Memory Saturation Verification',
    'Verify that TLS session handshake cache does not exhaust under 5,000 concurrent connections.',
    'Ingress gateway routing, SSL handshake latencies, 504 gateway timeout elimination, and memory footprint.',
    'HYBRID', 'STAGING', 'v2.14.1',
    'Deploy staging cluster with identical Nginx configurations and synthetic load generator access.',
    'EMP-304', 'Carol Quality Specialist', 'COMPLETED',
    2, 2, 0,
    CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (plan_reference) DO NOTHING;

INSERT INTO support_verification_criteria (
    id, criterion_reference, plan_id, criterion_order, category, title, description,
    procedure_steps, expected_outcome, is_mandatory, requires_evidence, status,
    actual_outcome, execution_notes, last_executed_at, last_executed_by_id, last_executed_by_name,
    created_at, updated_at
) VALUES (
    1, 'CRIT-2026-0001-01', 1, 1, 'FUNCTIONAL_CORRECTNESS',
    'SSL Handshake and Webhook Dispatch Latency Check',
    'Verify all incoming SSL connections negotiate TLSv1.3 with session resumption enabled.',
    '1. Send 1,000 synthetic webhook POST requests.\n2. Verify HTTP 200 response.\n3. Check TLS session reuse count.',
    '100% of requests succeed with session reuse > 80% and latency < 15ms.',
    TRUE, FALSE, 'PASSED',
    '1,000/1,000 requests succeeded with mean latency 11.4ms and session reuse 87.2%.',
    'Tested against staging cluster pod ingress-nginx-controller-7d9f8.',
    CURRENT_TIMESTAMP - INTERVAL '1 day', 'EMP-304', 'Carol Quality Specialist',
    CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '1 day'
),
(
    2, 'CRIT-2026-0001-02', 1, 2, 'PERFORMANCE_REGRESSION',
    'Concurrency Stress Benchmark (5,000 req/s for 10 minutes)',
    'Simulate peak traffic burst to confirm zero HTTP 504 gateway timeouts.',
    '1. Execute k6 load test script.\n2. Ramp up to 5,000 virtual users.\n3. Monitor Nginx error logs for memory overflow.',
    'Zero HTTP 504 errors; Nginx SSL memory usage remains below 70MB.',
    TRUE, TRUE, 'PASSED',
    'k6 benchmark completed with 0 errors across 3.2M requests. Max SSL cache usage was 48MB.',
    'Benchmarked with synthetic traffic generator running on k8s-bench-01.',
    CURRENT_TIMESTAMP - INTERVAL '1 day', 'EMP-304', 'Carol Quality Specialist',
    CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '1 day'
),
(
    3, 'CRIT-2026-0001-03', 1, 3, 'ERROR_HANDLING',
    'Upstream Service Degradation Graceful Fallback',
    'Ensure ingress returns structured HTTP 502 with Retry-After when upstream is unavailable.',
    '1. Scale backend webhook service to 0 replicas.\n2. Send request.\n3. Inspect JSON error body.',
    'Returns RFC 7807 JSON error body with code SERVICE_UNAVAILABLE instead of hanging or dropping sockets.',
    FALSE, FALSE, 'PASSED',
    'Returned immediate HTTP 502 with valid Retry-After: 30 header in 2ms.',
    'Verified graceful circuit breaking behavior.',
    CURRENT_TIMESTAMP - INTERVAL '1 day', 'EMP-304', 'Carol Quality Specialist',
    CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (criterion_reference) DO NOTHING;

INSERT INTO support_verification_executions (
    id, execution_reference, plan_id, criterion_id, resolution_id, attempt_number,
    executed_by_id, executed_by_name, executed_at, environment, target_version,
    outcome, actual_result, notes, created_at
) VALUES (
    1, 'EXEC-2026-0001-01', 1, 1, 1, 1,
    'EMP-304', 'Carol Quality Specialist', CURRENT_TIMESTAMP - INTERVAL '1 day',
    'STAGING', 'v2.14.1', 'PASSED',
    '1,000/1,000 requests succeeded with mean latency 11.4ms and session reuse 87.2%.',
    'All curl and openssl s_client handshake checks passed without errors.',
    CURRENT_TIMESTAMP - INTERVAL '1 day'
),
(
    2, 'EXEC-2026-0001-02', 1, 2, 1, 1,
    'EMP-304', 'Carol Quality Specialist', CURRENT_TIMESTAMP - INTERVAL '1 day',
    'STAGING', 'v2.14.1', 'PASSED',
    'k6 benchmark completed with 0 errors across 3.2M requests. Max SSL cache usage was 48MB.',
    'Load test executed for full 10 minute duration.',
    CURRENT_TIMESTAMP - INTERVAL '1 day'
) ON CONFLICT (execution_reference) DO NOTHING;

INSERT INTO support_regression_evidence_records (
    id, evidence_reference, resolution_id, plan_id, criterion_id, evidence_category,
    title, description, evidence_source, test_or_build_reference, app_version,
    environment, test_outcome, payload_or_url, review_status, review_notes,
    reviewed_by_id, reviewed_by_name, reviewed_at, submitted_by_id, submitted_by_name,
    created_at, updated_at
) VALUES (
    1, 'REVID-2026-0001', 1, 1, 2, 'BENCHMARK_METRIC',
    'k6 Concurrency Test Report - 5,000 VUs Zero Drop',
    'Full HTML and JSON summary metrics demonstrating zero 504 errors at 5,000 concurrent sessions.',
    'AUTOMATED_CI', 'BUILD-2026.11.14-01', 'v2.14.1',
    'STAGING', 'PASSED',
    'https://artifacts.internal.hyrrapp.com/benchmarks/k6-ingress-v2.14.1.json',
    'ACCEPTED', 'Verified metric stability and zero packet drops under load.',
    'EMP-101', 'Bob Vance (Tech Lead)', CURRENT_TIMESTAMP - INTERVAL '14 hours',
    'EMP-304', 'Carol Quality Specialist',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '14 hours'
) ON CONFLICT (evidence_reference) DO NOTHING;

INSERT INTO support_resolution_reviews (
    id, review_reference, resolution_id, decision, reviewer_id, reviewer_name,
    rationale, conditions_or_limitations, created_at
) VALUES (
    1, 'REV-2026-0001', 1, 'APPROVED', 'EMP-101', 'Bob Vance (Tech Lead)',
    'All mandatory criteria passed with verified k6 benchmark evidence. Separation of duties satisfied: verified by Carol and approved by Bob.',
    'Monitor production ingress memory metrics during the upcoming Monday peak traffic window.',
    CURRENT_TIMESTAMP - INTERVAL '12 hours'
) ON CONFLICT (review_reference) DO NOTHING;

INSERT INTO support_resolution_events (
    id, resolution_id, event_type, previous_state, new_state, description,
    actor_id, actor_username, created_at
) VALUES
(1, 1, 'RESOLUTION_CREATED', NULL, 'DRAFT', 'Resolution record created for Nginx concurrency timeout issue.', 'EMP-902', 'alice.engineer', CURRENT_TIMESTAMP - INTERVAL '3 days'),
(2, 1, 'PLAN_CREATED', NULL, NULL, 'Verification plan VPLAN-2026-0001 created with 3 criteria.', 'EMP-902', 'alice.engineer', CURRENT_TIMESTAMP - INTERVAL '2 days'),
(3, 1, 'SUBMITTED_FOR_VERIFICATION', 'DRAFT', 'SUBMITTED', 'Resolution submitted for quality and regression verification.', 'EMP-902', 'alice.engineer', CURRENT_TIMESTAMP - INTERVAL '2 days'),
(4, 1, 'VERIFICATION_STARTED', 'SUBMITTED', 'VERIFICATION_IN_PROGRESS', 'Carol started verification on staging cluster.', 'EMP-304', 'carol.quality', CURRENT_TIMESTAMP - INTERVAL '1 day'),
(5, 1, 'CRITERION_PASSED', NULL, NULL, 'Criterion CRIT-2026-0001-01 passed.', 'EMP-304', 'carol.quality', CURRENT_TIMESTAMP - INTERVAL '1 day'),
(6, 1, 'CRITERION_PASSED', NULL, NULL, 'Criterion CRIT-2026-0001-02 passed with benchmark evidence.', 'EMP-304', 'carol.quality', CURRENT_TIMESTAMP - INTERVAL '1 day'),
(7, 1, 'VERIFICATION_PASSED', 'VERIFICATION_IN_PROGRESS', 'AWAITING_APPROVAL', 'All mandatory verification criteria passed. Awaiting technical lead approval.', 'EMP-304', 'carol.quality', CURRENT_TIMESTAMP - INTERVAL '1 day'),
(8, 1, 'RESOLUTION_APPROVED', 'AWAITING_APPROVAL', 'APPROVED', 'Technical resolution formally approved by Bob Vance.', 'EMP-101', 'bob.vance', CURRENT_TIMESTAMP - INTERVAL '12 hours')
ON CONFLICT (id) DO NOTHING;

