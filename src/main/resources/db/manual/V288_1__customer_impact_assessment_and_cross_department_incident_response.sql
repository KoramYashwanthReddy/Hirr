-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V288.1
-- DOMAIN: MAJOR_INCIDENT_IMPACT_AND_CROSS_DEPARTMENT_RESPONSE
-- MODULE: 77 - Customer Impact Assessment & Cross-Department Incident Response
-- PHASE: 16 - Major Incidents & Enterprise Escalations
-- AUTHOR: HirrApp Enterprise Architecture & Security Team
-- ==============================================================================

-- 1. INCIDENT IMPACT ASSESSMENTS TABLE
CREATE TABLE IF NOT EXISTS incident_impact_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_reference VARCHAR(64) NOT NULL UNIQUE,
    incident_id BIGINT NOT NULL REFERENCES major_incidents(id) ON DELETE CASCADE,
    incident_reference VARCHAR(64) NOT NULL,
    status VARCHAR(64) NOT NULL DEFAULT 'PRELIMINARY',
    confidence_level VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    confirmed_user_count BIGINT DEFAULT 0,
    estimated_user_count BIGINT DEFAULT 0,
    count_estimation_method VARCHAR(128),
    is_user_count_unknown BOOLEAN NOT NULL DEFAULT false,
    assessment_summary TEXT NOT NULL,
    limitations_notes TEXT,
    reassessment_reason TEXT,
    assessor_id VARCHAR(64) NOT NULL,
    assessor_name VARCHAR(255) NOT NULL,
    assessor_email VARCHAR(255),
    assessor_role VARCHAR(64),
    verified_by_id VARCHAR(64),
    verified_by_name VARCHAR(255),
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_iia_incident_id UNIQUE (incident_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_iia_ref ON incident_impact_assessments (assessment_reference);
CREATE INDEX IF NOT EXISTS idx_iia_incident ON incident_impact_assessments (incident_id);
CREATE INDEX IF NOT EXISTS idx_iia_status ON incident_impact_assessments (status);
CREATE INDEX IF NOT EXISTS idx_iia_confidence ON incident_impact_assessments (confidence_level);

-- 2. INCIDENT IMPACT DIMENSIONS TABLE
CREATE TABLE IF NOT EXISTS incident_impact_dimensions (
    id BIGSERIAL PRIMARY KEY,
    assessment_id BIGINT NOT NULL REFERENCES incident_impact_assessments(id) ON DELETE CASCADE,
    dimension_type VARCHAR(64) NOT NULL,
    scope_name VARCHAR(255) NOT NULL,
    impact_level VARCHAR(32) NOT NULL DEFAULT 'PROBABLE',
    description TEXT,
    severity_impact VARCHAR(32) NOT NULL DEFAULT 'MODERATE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_iid_assessment_id ON incident_impact_dimensions (assessment_id);
CREATE INDEX IF NOT EXISTS idx_iid_type ON incident_impact_dimensions (dimension_type);
CREATE INDEX IF NOT EXISTS idx_iid_impact_level ON incident_impact_dimensions (impact_level);

-- 3. INCIDENT AFFECTED COMPANIES TABLE
CREATE TABLE IF NOT EXISTS incident_affected_companies (
    id BIGSERIAL PRIMARY KEY,
    assessment_id BIGINT NOT NULL REFERENCES incident_impact_assessments(id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL,
    company_name VARCHAR(255) NOT NULL,
    association_status VARCHAR(32) NOT NULL DEFAULT 'PROVISIONAL',
    inclusion_basis TEXT NOT NULL,
    assessment_source VARCHAR(128) NOT NULL DEFAULT 'INTERNAL_TELEMETRY',
    is_removed BOOLEAN NOT NULL DEFAULT false,
    removal_reason TEXT,
    removed_by_id VARCHAR(64),
    removed_by_name VARCHAR(255),
    removed_at TIMESTAMP WITHOUT TIME ZONE,
    created_by_id VARCHAR(64) NOT NULL,
    created_by_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_iac_assessment_id ON incident_affected_companies (assessment_id);
CREATE INDEX IF NOT EXISTS idx_iac_company_id ON incident_affected_companies (company_id);
CREATE INDEX IF NOT EXISTS idx_iac_association_status ON incident_affected_companies (association_status);
CREATE INDEX IF NOT EXISTS idx_iac_is_removed ON incident_affected_companies (is_removed);

-- 4. INCIDENT IMPACT EVIDENCE TABLE
CREATE TABLE IF NOT EXISTS incident_impact_evidence (
    id BIGSERIAL PRIMARY KEY,
    assessment_id BIGINT NOT NULL REFERENCES incident_impact_assessments(id) ON DELETE CASCADE,
    evidence_type VARCHAR(64) NOT NULL,
    evidence_reference VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    verification_status VARCHAR(32) NOT NULL DEFAULT 'UNVERIFIED',
    verified_by_id VARCHAR(64),
    verified_at TIMESTAMP WITHOUT TIME ZONE,
    created_by_id VARCHAR(64) NOT NULL,
    created_by_name VARCHAR(255) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_iie_assessment_id ON incident_impact_evidence (assessment_id);
CREATE INDEX IF NOT EXISTS idx_iie_type ON incident_impact_evidence (evidence_type);

-- 5. INCIDENT ASSESSMENT HISTORY TABLE
CREATE TABLE IF NOT EXISTS incident_assessment_history (
    id BIGSERIAL PRIMARY KEY,
    assessment_id BIGINT NOT NULL REFERENCES incident_impact_assessments(id) ON DELETE CASCADE,
    action_type VARCHAR(64) NOT NULL,
    previous_status VARCHAR(64),
    new_status VARCHAR(64),
    change_summary TEXT NOT NULL,
    actor_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_iah_assessment_id ON incident_assessment_history (assessment_id);
CREATE INDEX IF NOT EXISTS idx_iah_created_at ON incident_assessment_history (created_at DESC);

-- 6. INCIDENT DEPARTMENT PARTICIPATIONS TABLE
CREATE TABLE IF NOT EXISTS incident_department_participations (
    id BIGSERIAL PRIMARY KEY,
    incident_id BIGINT NOT NULL REFERENCES major_incidents(id) ON DELETE CASCADE,
    incident_reference VARCHAR(64) NOT NULL,
    department_id VARCHAR(64),
    department_name VARCHAR(128) NOT NULL,
    coordinator_id VARCHAR(64),
    coordinator_name VARCHAR(255),
    coordinator_email VARCHAR(255),
    status VARCHAR(32) NOT NULL DEFAULT 'REQUESTED',
    assigned_responsibilities TEXT NOT NULL,
    requested_contribution TEXT,
    requested_by_id VARCHAR(64) NOT NULL,
    requested_by_name VARCHAR(255) NOT NULL,
    internal_notes TEXT,
    requested_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    acknowledged_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_idp_incident_dept UNIQUE (incident_id, department_name)
);

CREATE INDEX IF NOT EXISTS idx_idp_incident_id ON incident_department_participations (incident_id);
CREATE INDEX IF NOT EXISTS idx_idp_status ON incident_department_participations (status);
CREATE INDEX IF NOT EXISTS idx_idp_dept_name ON incident_department_participations (department_name);

-- 7. INCIDENT RESPONSE REQUESTS TABLE
CREATE TABLE IF NOT EXISTS incident_response_requests (
    id BIGSERIAL PRIMARY KEY,
    request_reference VARCHAR(64) NOT NULL UNIQUE,
    incident_id BIGINT NOT NULL REFERENCES major_incidents(id) ON DELETE CASCADE,
    incident_reference VARCHAR(64) NOT NULL,
    department_participation_id BIGINT REFERENCES incident_department_participations(id) ON DELETE SET NULL,
    department_name VARCHAR(128) NOT NULL,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    priority VARCHAR(32) NOT NULL DEFAULT 'P2_HIGH',
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    requesting_user_id VARCHAR(64) NOT NULL,
    requesting_user_name VARCHAR(255) NOT NULL,
    assigned_to_id VARCHAR(64),
    assigned_to_name VARCHAR(255),
    assigned_to_email VARCHAR(255),
    blocker_reason TEXT,
    response_summary TEXT,
    due_at TIMESTAMP WITHOUT TIME ZONE,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_irr_reference ON incident_response_requests (request_reference);
CREATE INDEX IF NOT EXISTS idx_irr_incident_id ON incident_response_requests (incident_id);
CREATE INDEX IF NOT EXISTS idx_irr_dept_part_id ON incident_response_requests (department_participation_id);
CREATE INDEX IF NOT EXISTS idx_irr_status ON incident_response_requests (status);
CREATE INDEX IF NOT EXISTS idx_irr_priority ON incident_response_requests (priority);

-- 8. INCIDENT RESPONSE DEPENDENCIES TABLE
CREATE TABLE IF NOT EXISTS incident_response_dependencies (
    id BIGSERIAL PRIMARY KEY,
    request_id BIGINT NOT NULL REFERENCES incident_response_requests(id) ON DELETE CASCADE,
    depends_on_request_id BIGINT NOT NULL REFERENCES incident_response_requests(id) ON DELETE CASCADE,
    created_by_id VARCHAR(64) NOT NULL,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ird_dep UNIQUE (request_id, depends_on_request_id),
    CONSTRAINT chk_ird_no_self_dep CHECK (request_id <> depends_on_request_id)
);

CREATE INDEX IF NOT EXISTS idx_ird_request_id ON incident_response_dependencies (request_id);
CREATE INDEX IF NOT EXISTS idx_ird_depends_on ON incident_response_dependencies (depends_on_request_id);

-- 9. SEED CANONICAL INCIDENT IMPACT ASSESSMENT & PARTICIPATION
INSERT INTO incident_impact_assessments (
    assessment_reference, incident_id, incident_reference, status, confidence_level,
    confirmed_user_count, estimated_user_count, count_estimation_method, is_user_count_unknown,
    assessment_summary, limitations_notes, assessor_id, assessor_name, assessor_role
)
SELECT 
    'IMP-2026-0001', id, incident_reference, 'PRELIMINARY', 'MEDIUM',
    150, 4500, 'API_GATEWAY_TELEMETRY', false,
    'Preliminary customer impact assessment for payment and checkout degradation during peak traffic window.',
    'Telemetry is currently derived from edge cluster gateway metrics while database query latency is still being evaluated.',
    '1', 'System Administrator', 'ROLE_SUPPORT_MANAGER'
FROM major_incidents
WHERE incident_reference = 'INC-2026-0001'
ON CONFLICT (incident_id) DO NOTHING;

-- Seed Dimensions for Assessment 1
INSERT INTO incident_impact_dimensions (
    assessment_id, dimension_type, scope_name, impact_level, description, severity_impact
)
SELECT 
    iia.id, 'PLATFORM_CAPABILITY', 'Recruiter Checkout & Payment Processing', 'CONFIRMED',
    'Payment gateway 504 gateway timeout errors preventing job posting upgrades.', 'HIGH'
FROM incident_impact_assessments iia
WHERE iia.assessment_reference = 'IMP-2026-0001'
ON CONFLICT DO NOTHING;

INSERT INTO incident_impact_dimensions (
    assessment_id, dimension_type, scope_name, impact_level, description, severity_impact
)
SELECT 
    iia.id, 'CUSTOMER_SEGMENT', 'Enterprise Tier-1 Companies', 'PROBABLE',
    'High transaction failure rate during corporate quarterly billing renewals.', 'HIGH'
FROM incident_impact_assessments iia
WHERE iia.assessment_reference = 'IMP-2026-0001'
ON CONFLICT DO NOTHING;

-- Seed Affected Company for Assessment 1
INSERT INTO incident_affected_companies (
    assessment_id, company_id, company_name, association_status, inclusion_basis, assessment_source, created_by_id, created_by_name
)
SELECT 
    iia.id, 1, 'Acme Enterprise Technologies', 'CONFIRMED',
    'Multiple failed invoice checkout attempts and 3 escalations raised.', 'GATEWAY_TELEMETRY', '1', 'System Administrator'
FROM incident_impact_assessments iia
WHERE iia.assessment_reference = 'IMP-2026-0001'
ON CONFLICT DO NOTHING;

-- Seed Department Participations
INSERT INTO incident_department_participations (
    incident_id, incident_reference, department_id, department_name, coordinator_id, coordinator_name, coordinator_email,
    status, assigned_responsibilities, requested_contribution, requested_by_id, requested_by_name, requested_at, acknowledged_at
)
SELECT 
    mi.id, mi.incident_reference, 'DEPT-TECHNICAL-OPERATIONS', 'Technical Operations & Engineering Escalations',
    'specialist.tech@hyrrapp.com', 'Alex Chen (Tech Specialist)', 'specialist.tech@hyrrapp.com',
    'ACKNOWLEDGED', 'Diagnostic inspection of payment gateway circuit breaker trips and redis connection pools.',
    'Provide trace diagnostic logs and recommend gateway timeout adjustments.',
    '1', 'System Administrator', CURRENT_TIMESTAMP - INTERVAL '1 hour', CURRENT_TIMESTAMP - INTERVAL '50 minutes'
FROM major_incidents mi
WHERE mi.incident_reference = 'INC-2026-0001'
ON CONFLICT (incident_id, department_name) DO NOTHING;

INSERT INTO incident_department_participations (
    incident_id, incident_reference, department_id, department_name, coordinator_id, coordinator_name, coordinator_email,
    status, assigned_responsibilities, requested_contribution, requested_by_id, requested_by_name, requested_at, acknowledged_at
)
SELECT 
    mi.id, mi.incident_reference, 'DEPT-BILLING-OPERATIONS', 'Billing & Financial Operations',
    'specialist.billing@hyrrapp.com', 'Sarah Jenkins (Billing Lead)', 'specialist.billing@hyrrapp.com',
    'IN_PROGRESS', 'Verify idempotent retry outcomes for failed invoice transactions and evaluate customer refund risk.',
    'Validate if any duplicate authorizations occurred and compile affected invoice list.',
    '1', 'System Administrator', CURRENT_TIMESTAMP - INTERVAL '1 hour', CURRENT_TIMESTAMP - INTERVAL '45 minutes'
FROM major_incidents mi
WHERE mi.incident_reference = 'INC-2026-0001'
ON CONFLICT (incident_id, department_name) DO NOTHING;

-- Seed Response Request
INSERT INTO incident_response_requests (
    request_reference, incident_id, incident_reference, department_participation_id, department_name,
    title, description, priority, status, requesting_user_id, requesting_user_name, assigned_to_id, assigned_to_name,
    assigned_to_email, due_at
)
SELECT 
    'REQ-2026-0001', mi.id, mi.incident_reference, idp.id, idp.department_name,
    'Analyze Gateway Timeout Logs & Connection Leaks',
    'Inspect application gateway logs for connection pool starvation between 14:00 and 15:30 UTC.',
    'P1_CRITICAL', 'IN_PROGRESS', '1', 'System Administrator', 'specialist.tech@hyrrapp.com', 'Alex Chen (Tech Specialist)',
    'specialist.tech@hyrrapp.com', CURRENT_TIMESTAMP + INTERVAL '2 hours'
FROM major_incidents mi
JOIN incident_department_participations idp ON idp.incident_id = mi.id AND idp.department_name = 'Technical Operations & Engineering Escalations'
WHERE mi.incident_reference = 'INC-2026-0001'
ON CONFLICT (request_reference) DO NOTHING;

