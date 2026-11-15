-- ============================================================================
-- V273_1__support_application_errors_and_api_failure_troubleshooting.sql
-- Module 62: Application Errors, API Failures & Authentication Troubleshooting
-- Phase 13: Technical Support & Problem Management
-- ============================================================================

-- 1. Table: support_diagnostic_error_observations
CREATE TABLE IF NOT EXISTS support_diagnostic_error_observations (
    id BIGSERIAL PRIMARY KEY,
    error_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64),
    category VARCHAR(64) NOT NULL,
    http_status INT,
    http_method VARCHAR(16),
    endpoint_template VARCHAR(255),
    correlation_id VARCHAR(128) NOT NULL,
    service_component VARCHAR(128) NOT NULL,
    error_summary VARCHAR(255) NOT NULL,
    sanitized_details TEXT,
    environment VARCHAR(64) NOT NULL DEFAULT 'PRODUCTION',
    severity VARCHAR(32) NOT NULL DEFAULT 'MEDIUM',
    status VARCHAR(32) NOT NULL DEFAULT 'UNRESOLVED',
    occurrence_count INT NOT NULL DEFAULT 1,
    first_seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_seen_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_sdeo_error_id ON support_diagnostic_error_observations(error_id);
CREATE INDEX IF NOT EXISTS idx_sdeo_case_id ON support_diagnostic_error_observations(case_id);
CREATE INDEX IF NOT EXISTS idx_sdeo_category ON support_diagnostic_error_observations(category);
CREATE INDEX IF NOT EXISTS idx_sdeo_http_status ON support_diagnostic_error_observations(http_status);
CREATE INDEX IF NOT EXISTS idx_sdeo_correlation_id ON support_diagnostic_error_observations(correlation_id);
CREATE INDEX IF NOT EXISTS idx_sdeo_service_comp ON support_diagnostic_error_observations(service_component);
CREATE INDEX IF NOT EXISTS idx_sdeo_severity ON support_diagnostic_error_observations(severity);
CREATE INDEX IF NOT EXISTS idx_sdeo_status ON support_diagnostic_error_observations(status);
CREATE INDEX IF NOT EXISTS idx_sdeo_created_at ON support_diagnostic_error_observations(created_at DESC);

-- 2. Table: support_troubleshooting_playbooks
CREATE TABLE IF NOT EXISTS support_troubleshooting_playbooks (
    id BIGSERIAL PRIMARY KEY,
    playbook_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    description TEXT NOT NULL,
    category VARCHAR(64) NOT NULL,
    applicable_status VARCHAR(64),
    version INT NOT NULL DEFAULT 1,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_stp_playbook_id ON support_troubleshooting_playbooks(playbook_id);
CREATE INDEX IF NOT EXISTS idx_stp_category ON support_troubleshooting_playbooks(category);
CREATE INDEX IF NOT EXISTS idx_stp_is_active ON support_troubleshooting_playbooks(is_active);

-- 3. Table: support_troubleshooting_playbook_steps
CREATE TABLE IF NOT EXISTS support_troubleshooting_playbook_steps (
    id BIGSERIAL PRIMARY KEY,
    step_id VARCHAR(64) NOT NULL UNIQUE,
    playbook_id VARCHAR(64) NOT NULL,
    step_order INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    instruction TEXT NOT NULL,
    expected_observation TEXT NOT NULL,
    verification_type VARCHAR(64) NOT NULL DEFAULT 'INSPECTION',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_stps_playbook_order UNIQUE (playbook_id, step_order)
);

CREATE INDEX IF NOT EXISTS idx_stps_step_id ON support_troubleshooting_playbook_steps(step_id);
CREATE INDEX IF NOT EXISTS idx_stps_playbook_id ON support_troubleshooting_playbook_steps(playbook_id);
CREATE INDEX IF NOT EXISTS idx_stps_order ON support_troubleshooting_playbook_steps(step_order ASC);

-- 4. Table: support_troubleshooting_attempts
CREATE TABLE IF NOT EXISTS support_troubleshooting_attempts (
    id BIGSERIAL PRIMARY KEY,
    attempt_id VARCHAR(64) NOT NULL UNIQUE,
    case_id VARCHAR(64) NOT NULL,
    playbook_id VARCHAR(64) NOT NULL,
    playbook_version INT NOT NULL DEFAULT 1,
    category VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'IN_PROGRESS',
    final_outcome VARCHAR(64),
    outcome_notes TEXT,
    initiating_engineer_id VARCHAR(128) NOT NULL,
    initiating_engineer_name VARCHAR(128) NOT NULL,
    started_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
);

CREATE INDEX IF NOT EXISTS idx_sta_attempt_id ON support_troubleshooting_attempts(attempt_id);
CREATE INDEX IF NOT EXISTS idx_sta_case_id ON support_troubleshooting_attempts(case_id);
CREATE INDEX IF NOT EXISTS idx_sta_playbook_id ON support_troubleshooting_attempts(playbook_id);
CREATE INDEX IF NOT EXISTS idx_sta_status ON support_troubleshooting_attempts(status);
CREATE INDEX IF NOT EXISTS idx_sta_eng_id ON support_troubleshooting_attempts(initiating_engineer_id);
CREATE INDEX IF NOT EXISTS idx_sta_created_at ON support_troubleshooting_attempts(created_at DESC);

-- 5. Table: support_troubleshooting_step_results
CREATE TABLE IF NOT EXISTS support_troubleshooting_step_results (
    id BIGSERIAL PRIMARY KEY,
    result_id VARCHAR(64) NOT NULL UNIQUE,
    attempt_id VARCHAR(64) NOT NULL,
    step_id VARCHAR(64) NOT NULL,
    step_order INT NOT NULL,
    outcome VARCHAR(32) NOT NULL,
    engineer_notes TEXT,
    recorded_by VARCHAR(128) NOT NULL,
    recorded_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_stsr_attempt_step UNIQUE (attempt_id, step_id)
);

CREATE INDEX IF NOT EXISTS idx_stsr_result_id ON support_troubleshooting_step_results(result_id);
CREATE INDEX IF NOT EXISTS idx_stsr_attempt_id ON support_troubleshooting_step_results(attempt_id);
CREATE INDEX IF NOT EXISTS idx_stsr_step_id ON support_troubleshooting_step_results(step_id);

-- ============================================================================
-- SEED DATA: Diagnostic Error Observations
-- ============================================================================
INSERT INTO support_diagnostic_error_observations (
    error_id, case_id, category, http_status, http_method, endpoint_template,
    correlation_id, service_component, error_summary, sanitized_details,
    environment, severity, status, occurrence_count, first_seen_at, last_seen_at, created_by
) VALUES
(
    'ERR-OBS-1001', 'CASE-TECH-1001', 'INTEGRATION_FAILURE', 504, 'POST', '/api/v1/integrations/webhook/dispatch',
    'corr-hook-9812-77a1', 'gateway', 'Third-party webhook partner connection timed out after 30000ms',
    'Connection to downstream host partner-api.example.com timed out during handshake. Header Authorization: Bearer [REDACTED_JWT].',
    'PRODUCTION', 'HIGH', 'ASSOCIATED', 14, CURRENT_TIMESTAMP - INTERVAL '2 days', CURRENT_TIMESTAMP - INTERVAL '1 hour', 'tech-admin'
),
(
    'ERR-OBS-1002', NULL, 'AUTHENTICATION_FAILURE', 401, 'POST', '/api/v1/auth/refresh',
    'corr-auth-4411-92b3', 'auth-service', 'Expired refresh token rejected during token rotation',
    'Invalid or expired refresh token presented for user usr_4920. Authorization token: Bearer [REDACTED_JWT]. Cookie: [REDACTED_COOKIE].',
    'PRODUCTION', 'MEDIUM', 'UNRESOLVED', 6, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '2 hours', 'tech-admin'
),
(
    'ERR-OBS-1003', NULL, 'AUTHORIZATION_FAILURE', 403, 'PUT', '/api/v1/company/settings',
    'corr-authz-3312-55c8', 'company-service', 'Access denied for user lacking ROLE_COMPANY_OWNER',
    'User usr_7712 attempted company settings update without required authority ROLE_COMPANY_OWNER. Scope mismatch on companyId: COMP-DELTA-09.',
    'PRODUCTION', 'MEDIUM', 'UNRESOLVED', 3, CURRENT_TIMESTAMP - INTERVAL '18 hours', CURRENT_TIMESTAMP - INTERVAL '3 hours', 'tech-admin'
),
(
    'ERR-OBS-1004', 'CASE-TECH-1002', 'DATABASE_OPERATION_FAILURE', 500, 'POST', '/api/v1/billing/invoices/generate-batch',
    'corr-db-8821-11d4', 'billing-engine', 'Deadlock detected: serialization failure (SQLState 40P01)',
    'PostgreSQL deadlock detected during concurrent batch invoice locking. Transaction rollback initiated. Sanitized payload parameters: companyId: COMP-BETA-02, batchMonth: 2026-11.',
    'PRODUCTION', 'CRITICAL', 'ASSOCIATED', 8, CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '4 hours', 'tech-admin'
),
(
    'ERR-OBS-1005', NULL, 'REQUEST_VALIDATION_FAILURE', 400, 'POST', '/api/v1/candidate/applications',
    'corr-val-1029-66e2', 'application-service', 'Missing required request attribute candidateId in JSON payload',
    'Validation failed on DTO ApplyJobRequest: field [candidateId] must not be blank. Content-Type: application/json.',
    'PRODUCTION', 'LOW', 'UNRESOLVED', 2, CURRENT_TIMESTAMP - INTERVAL '6 hours', CURRENT_TIMESTAMP - INTERVAL '5 hours', 'tech-admin'
)
ON CONFLICT (error_id) DO NOTHING;

-- ============================================================================
-- SEED DATA: Diagnostic Troubleshooting Playbooks & Steps
-- ============================================================================

-- Playbook 1: Authentication & Token Validation
INSERT INTO support_troubleshooting_playbooks (
    playbook_id, title, description, category, applicable_status, version, is_active, created_by
) VALUES (
    'PB-AUTH-401', 'Authentication & Token Validation Playbook',
    'Diagnostic checklist for resolving 401 Unauthorized errors, token signature errors, and session revocation.',
    'AUTHENTICATION_FAILURE', '401', 1, TRUE, 'SYSTEM'
) ON CONFLICT (playbook_id) DO NOTHING;

INSERT INTO support_troubleshooting_playbook_steps (
    step_id, playbook_id, step_order, title, instruction, expected_observation, verification_type
) VALUES
(
    'STEP-AUTH-1', 'PB-AUTH-401', 1, 'Inspect Authorization Header Format',
    'Verify that the Authorization header starts with Bearer prefix followed by a non-empty JWT structure.',
    'Header contains "Bearer <redacted>" format without trailing whitespace or malformed scheme.',
    'HEADER_CHECK'
),
(
    'STEP-AUTH-2', 'PB-AUTH-401', 2, 'Inspect Token Expiration Claim (exp)',
    'Decode JWT claims in safe diagnostic mode (without logging secret key) and verify current timestamp vs "exp".',
    'Token exp claim should be in the future relative to server UTC clock. If expired, check refresh flow.',
    'TOKEN_CLAIM_CHECK'
),
(
    'STEP-AUTH-3', 'PB-AUTH-401', 3, 'Verify Account Status and Session Revocation',
    'Check if the user account is active, not locked, and that user session was not globally invalidated.',
    'Account status is ACTIVE, locked=false, and session version matches current database state.',
    'DATABASE_STATE_CHECK'
)
ON CONFLICT (step_id) DO NOTHING;

-- Playbook 2: Authorization & Permission Failure
INSERT INTO support_troubleshooting_playbooks (
    playbook_id, title, description, category, applicable_status, version, is_active, created_by
) VALUES (
    'PB-AUTHZ-403', 'Authorization & Permission Denied Playbook',
    'Procedure for diagnosing 403 Forbidden responses, RBAC role mismatches, and multi-tenant isolation rejections.',
    'AUTHORIZATION_FAILURE', '403', 1, TRUE, 'SYSTEM'
) ON CONFLICT (playbook_id) DO NOTHING;

INSERT INTO support_troubleshooting_playbook_steps (
    step_id, playbook_id, step_order, title, instruction, expected_observation, verification_type
) VALUES
(
    'STEP-AUTHZ-1', 'PB-AUTHZ-403', 1, 'Verify Principal Roles Against Endpoint Requirements',
    'Compare the user principal granted authorities with the @PreAuthorize annotation on the target controller.',
    'User possesses at least one matching authority or permission required for target endpoint.',
    'INSPECTION'
),
(
    'STEP-AUTHZ-2', 'PB-AUTHZ-403', 2, 'Inspect Tenant / Company Scope Match',
    'For company-scoped resources, confirm that the resource companyId matches the principal assigned companyId or GLOBAL.',
    'Resource companyId strictly equals principal companyId or user holds GLOBAL administrator role.',
    'INSPECTION'
),
(
    'STEP-AUTHZ-3', 'PB-AUTHZ-403', 3, 'Check Auditor Zero-Mutation Enforcement',
    'If the user holds SUPPORT_AUDITOR or SUPPORT_QUALITY_AUDITOR, confirm if they attempted a write/mutation action.',
    'Auditor roles are strictly read-only; mutation requests are expected to receive 403 Forbidden.',
    'CONFIG_VERIFICATION'
)
ON CONFLICT (step_id) DO NOTHING;

-- Playbook 3: Internal Server Error & Application Exception
INSERT INTO support_troubleshooting_playbooks (
    playbook_id, title, description, category, applicable_status, version, is_active, created_by
) VALUES (
    'PB-API-500', 'Internal Server Error & Exception Playbook',
    'Root cause diagnosis for 500-level HTTP responses, unhandled runtime exceptions, and database errors.',
    'APPLICATION_EXCEPTION', '500', 1, TRUE, 'SYSTEM'
) ON CONFLICT (playbook_id) DO NOTHING;

INSERT INTO support_troubleshooting_playbook_steps (
    step_id, playbook_id, step_order, title, instruction, expected_observation, verification_type
) VALUES
(
    'STEP-API500-1', 'PB-API-500', 1, 'Query Centralized Logs with Correlation ID',
    'Locate log events matching the correlation_id from the gateway or client error response.',
    'Complete error log entry found containing root exception class, message, and origin service stack trace.',
    'LOG_QUERY'
),
(
    'STEP-API500-2', 'PB-API-500', 2, 'Verify Database Connection Pool Health',
    'Check HikariCP active connection metrics, connection timeouts, and deadlock indicators around the error timestamp.',
    'Connection pool has active available connections and no threads are blocked awaiting connection checkout.',
    'DATABASE_STATE_CHECK'
),
(
    'STEP-API500-3', 'PB-API-500', 3, 'Inspect Input Boundary Conditions',
    'Examine request parameters and payload structure to determine if unanticipated boundary values triggered the fault.',
    'Input boundaries identified; determine if defensive validation or defect fix is required.',
    'INSPECTION'
)
ON CONFLICT (step_id) DO NOTHING;

-- Playbook 4: Request Validation Failure
INSERT INTO support_troubleshooting_playbooks (
    playbook_id, title, description, category, applicable_status, version, is_active, created_by
) VALUES (
    'PB-VAL-400', 'Request Validation & Bad Payload Playbook',
    'Troubleshooting steps for 400 Bad Request responses, deserialization errors, and missing schema attributes.',
    'REQUEST_VALIDATION_FAILURE', '400', 1, TRUE, 'SYSTEM'
) ON CONFLICT (playbook_id) DO NOTHING;

INSERT INTO support_troubleshooting_playbook_steps (
    step_id, playbook_id, step_order, title, instruction, expected_observation, verification_type
) VALUES
(
    'STEP-VAL-1', 'PB-VAL-400', 1, 'Inspect Request Content-Type Header',
    'Verify that the request headers specify Content-Type: application/json for JSON payloads.',
    'Header matches application/json without unsupported charset suffixes.',
    'HEADER_CHECK'
),
(
    'STEP-VAL-2', 'PB-VAL-400', 2, 'Compare Payload Against API Contract Schema',
    'Review client payload against the target request DTO annotations (@NotNull, @NotBlank, @Size, @Pattern).',
    'All required fields are present with correct data types matching the specification.',
    'INSPECTION'
)
ON CONFLICT (step_id) DO NOTHING;

-- Playbook 5: Third-Party Integration & Gateway Timeout
INSERT INTO support_troubleshooting_playbooks (
    playbook_id, title, description, category, applicable_status, version, is_active, created_by
) VALUES (
    'PB-INT-504', 'Third-Party Integration & Timeout Playbook',
    'Diagnostics for 502/504 gateway responses, webhook dispatch failures, and third-party partner service degradation.',
    'INTEGRATION_FAILURE', '504', 1, TRUE, 'SYSTEM'
) ON CONFLICT (playbook_id) DO NOTHING;

INSERT INTO support_troubleshooting_playbook_steps (
    step_id, playbook_id, step_order, title, instruction, expected_observation, verification_type
) VALUES
(
    'STEP-INT-1', 'PB-INT-504', 1, 'Check Gateway Upstream Circuit Breaker State',
    'Inspect circuit breaker health metrics for downstream third-party adapter.',
    'Circuit breaker is in CLOSED state; if OPEN, evaluate downstream partner outage status.',
    'INSPECTION'
),
(
    'STEP-INT-2', 'PB-INT-504', 2, 'Inspect Downstream Response Latency & Status',
    'Review outbound HTTP client logs for target partner URL to check response time and error status.',
    'Downstream partner returned HTTP 200 within configured timeout (e.g. 10000ms).',
    'LOG_QUERY'
)
ON CONFLICT (step_id) DO NOTHING;

-- ============================================================================
-- SEED DATA: Sample Troubleshooting Attempt for CASE-TECH-1001
-- ============================================================================
INSERT INTO support_troubleshooting_attempts (
    attempt_id, case_id, playbook_id, playbook_version, category,
    status, final_outcome, outcome_notes, initiating_engineer_id, initiating_engineer_name,
    started_at, completed_at, created_at, updated_at
) VALUES (
    'ATTEMPT-2026-0001', 'CASE-TECH-1001', 'PB-INT-504', 1, 'INTEGRATION_FAILURE',
    'COMPLETED', 'CONFIRMED',
    'Confirmed downstream partner webhook endpoint experienced 35s latency spikes causing gateway timeouts.',
    'eng-john-doe', 'John Doe (Lead Tech Support)',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '23 hours',
    CURRENT_TIMESTAMP - INTERVAL '1 day', CURRENT_TIMESTAMP - INTERVAL '23 hours'
) ON CONFLICT (attempt_id) DO NOTHING;

INSERT INTO support_troubleshooting_step_results (
    result_id, attempt_id, step_id, step_order, outcome, engineer_notes, recorded_by, recorded_at
) VALUES
(
    'RES-2026-0001-01', 'ATTEMPT-2026-0001', 'STEP-INT-1', 1, 'PASS',
    'Gateway circuit breaker was in CLOSED state; gateway itself is healthy.',
    'eng-john-doe', CURRENT_TIMESTAMP - INTERVAL '1 day'
),
(
    'RES-2026-0001-02', 'ATTEMPT-2026-0001', 'STEP-INT-2', 2, 'FAIL',
    'Downstream partner response latency exceeded 30000ms threshold during peak batch window.',
    'eng-john-doe', CURRENT_TIMESTAMP - INTERVAL '23 hours'
)
ON CONFLICT (result_id) DO NOTHING;

