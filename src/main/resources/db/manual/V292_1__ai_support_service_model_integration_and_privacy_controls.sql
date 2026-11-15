-- =============================================================================
-- HIRRAPP ENTERPRISE DATABASE MIGRATION
-- Phase 17: AI-Assisted Support Services
-- Module 81: AI Support Service, Model Integration & Privacy Controls
-- Script: V292_1__ai_support_service_model_integration_and_privacy_controls.sql
-- =============================================================================

-- 1. AI PROVIDER CONFIGURATIONS
CREATE TABLE IF NOT EXISTS support_ai_provider_configs (
    id BIGSERIAL PRIMARY KEY,
    provider_id VARCHAR(64) NOT NULL UNIQUE,       -- e.g., 'OPENAI', 'ANTHROPIC', 'GEMINI', 'MOCK_INTERNAL'
    provider_name VARCHAR(128) NOT NULL,
    model_identifier VARCHAR(128) NOT NULL,        -- e.g., 'gpt-4o', 'claude-3-5-sonnet', 'gemini-1.5-pro'
    endpoint_url VARCHAR(512),
    is_enabled BOOLEAN NOT NULL DEFAULT TRUE,
    is_primary BOOLEAN NOT NULL DEFAULT FALSE,
    timeout_ms INT NOT NULL DEFAULT 10000,
    max_input_tokens INT NOT NULL DEFAULT 4096,
    max_output_tokens INT NOT NULL DEFAULT 1024,
    temperature NUMERIC(3, 2) NOT NULL DEFAULT 0.20,
    max_concurrent_requests INT NOT NULL DEFAULT 20,
    supports_streaming BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_saipc_is_enabled ON support_ai_provider_configs(is_enabled);
CREATE INDEX IF NOT EXISTS idx_saipc_is_primary ON support_ai_provider_configs(is_primary);

-- 2. AI PRIVACY POLICIES
CREATE TABLE IF NOT EXISTS support_ai_privacy_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL UNIQUE,      -- e.g., 'POL-TICKET-CLASSIFICATION', 'POL-INTERNAL-DEFAULT'
    operation_type VARCHAR(64) NOT NULL,          -- e.g., 'TICKET_CLASSIFICATION', 'AGENT_REPLY_ASSIST'
    data_classification VARCHAR(32) NOT NULL,     -- 'PUBLIC', 'INTERNAL', 'CONFIDENTIAL', 'RESTRICTED'
    allow_external_processing BOOLEAN NOT NULL DEFAULT FALSE,
    redaction_required BOOLEAN NOT NULL DEFAULT TRUE,
    redact_emails BOOLEAN NOT NULL DEFAULT TRUE,
    redact_phones BOOLEAN NOT NULL DEFAULT TRUE,
    redact_identifiers BOOLEAN NOT NULL DEFAULT TRUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_saipp_op_type ON support_ai_privacy_policies(operation_type);
CREATE INDEX IF NOT EXISTS idx_saipp_classification ON support_ai_privacy_policies(data_classification);
CREATE INDEX IF NOT EXISTS idx_saipp_is_active ON support_ai_privacy_policies(is_active);

-- 3. AI USAGE & EXECUTION RECORDS
CREATE TABLE IF NOT EXISTS support_ai_usage_records (
    id BIGSERIAL PRIMARY KEY,
    request_id VARCHAR(64) NOT NULL UNIQUE,
    operation_type VARCHAR(64) NOT NULL,
    provider_id VARCHAR(64) NOT NULL,
    model_identifier VARCHAR(128) NOT NULL,
    requester_user_id VARCHAR(64) NOT NULL,
    company_id VARCHAR(64),
    data_classification VARCHAR(32) NOT NULL,
    privacy_policy_applied VARCHAR(64),
    redaction_performed BOOLEAN NOT NULL DEFAULT FALSE,
    execution_status VARCHAR(32) NOT NULL,         -- 'SUCCESS', 'FALLBACK', 'REJECTED_PRIVACY', 'FAILED_TIMEOUT', 'FAILED_ERROR'
    duration_ms BIGINT NOT NULL DEFAULT 0,
    prompt_tokens INT,
    completion_tokens INT,
    total_tokens INT,
    estimated_cost_usd NUMERIC(10, 6),
    error_category VARCHAR(64),
    error_message TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_saiur_request_id ON support_ai_usage_records(request_id);
CREATE INDEX IF NOT EXISTS idx_saiur_operation_type ON support_ai_usage_records(operation_type);
CREATE INDEX IF NOT EXISTS idx_saiur_execution_status ON support_ai_usage_records(execution_status);
CREATE INDEX IF NOT EXISTS idx_saiur_requester ON support_ai_usage_records(requester_user_id);
CREATE INDEX IF NOT EXISTS idx_saiur_created_at ON support_ai_usage_records(created_at DESC);

-- 4. AI PROVIDER HEALTH & DIAGNOSTIC LOGS
CREATE TABLE IF NOT EXISTS support_ai_provider_health_logs (
    id BIGSERIAL PRIMARY KEY,
    provider_id VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,                   -- 'HEALTHY', 'DEGRADED', 'UNAVAILABLE', 'TIMEOUT'
    latency_ms BIGINT NOT NULL DEFAULT 0,
    error_category VARCHAR(64),
    diagnostic_details TEXT,
    checked_by_user_id VARCHAR(64) NOT NULL,
    checked_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_saiphl_provider_id ON support_ai_provider_health_logs(provider_id);
CREATE INDEX IF NOT EXISTS idx_saiphl_checked_at ON support_ai_provider_health_logs(checked_at DESC);

-- 5. AI CONFIGURATION AUDIT LOGS
CREATE TABLE IF NOT EXISTS support_ai_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    action_type VARCHAR(64) NOT NULL,             -- 'CONFIG_UPDATED', 'PRIVACY_POLICY_UPDATED', 'DIAGNOSTIC_TRIGGERED', 'AI_TOGGLED'
    entity_type VARCHAR(64) NOT NULL,             -- 'PROVIDER_CONFIG', 'PRIVACY_POLICY', 'SYSTEM'
    entity_id VARCHAR(64) NOT NULL,
    actor_user_id VARCHAR(64) NOT NULL,
    actor_name VARCHAR(255),
    details TEXT,
    ip_address VARCHAR(64),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_saial_action_type ON support_ai_audit_logs(action_type);
CREATE INDEX IF NOT EXISTS idx_saial_created_at ON support_ai_audit_logs(created_at DESC);

-- =============================================================================
-- SEED DATA
-- =============================================================================

INSERT INTO support_ai_provider_configs (
    provider_id, provider_name, model_identifier, endpoint_url, is_enabled, is_primary, timeout_ms, max_input_tokens, max_output_tokens, temperature
) VALUES 
('MOCK_INTERNAL', 'HirrApp Internal Mock AI', 'hirr-mock-v1', 'internal://mock', TRUE, TRUE, 5000, 4096, 1024, 0.20),
('OPENAI', 'OpenAI Cloud Provider', 'gpt-4o', 'https://api.openai.com/v1/chat/completions', FALSE, FALSE, 15000, 8192, 2048, 0.20),
('GEMINI', 'Google Gemini AI', 'gemini-1.5-pro', 'https://generativelanguage.googleapis.com/v1beta', FALSE, FALSE, 15000, 8192, 2048, 0.20),
('ANTHROPIC', 'Anthropic Claude', 'claude-3-5-sonnet', 'https://api.anthropic.com/v1/messages', FALSE, FALSE, 15000, 8192, 2048, 0.20)
ON CONFLICT (provider_id) DO NOTHING;

INSERT INTO support_ai_privacy_policies (
    policy_code, operation_type, data_classification, allow_external_processing, redaction_required, redact_emails, redact_phones, redact_identifiers, is_active
) VALUES 
('POL-TICKET-PUBLIC', 'TICKET_CLASSIFICATION', 'PUBLIC', TRUE, FALSE, FALSE, FALSE, FALSE, TRUE),
('POL-TICKET-INTERNAL', 'TICKET_CLASSIFICATION', 'INTERNAL', TRUE, TRUE, TRUE, TRUE, TRUE, TRUE),
('POL-TICKET-CONFIDENTIAL', 'TICKET_CLASSIFICATION', 'CONFIDENTIAL', FALSE, TRUE, TRUE, TRUE, TRUE, TRUE),
('POL-TICKET-RESTRICTED', 'TICKET_CLASSIFICATION', 'RESTRICTED', FALSE, TRUE, TRUE, TRUE, TRUE, TRUE),
('POL-REPLY-INTERNAL', 'AGENT_REPLY_ASSIST', 'INTERNAL', TRUE, TRUE, TRUE, TRUE, TRUE, TRUE),
('POL-REPLY-CONFIDENTIAL', 'AGENT_REPLY_ASSIST', 'CONFIDENTIAL', FALSE, TRUE, TRUE, TRUE, TRUE, TRUE)
ON CONFLICT (policy_code) DO NOTHING;

