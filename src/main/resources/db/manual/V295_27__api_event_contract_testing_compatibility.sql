-- ==============================================================================================
-- HIRRAPP MODULE 113: API AND EVENT CONTRACT TESTING & BACKWARD COMPATIBILITY VERIFICATION
-- Phase 23: Delivery, Integration & Migration
-- Migration: V295_27
-- ==============================================================================================

-- 1. Support API Contracts Table
CREATE TABLE IF NOT EXISTS support_api_contracts (
    id BIGSERIAL PRIMARY KEY,
    contract_id VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(128) NOT NULL,
    api_path VARCHAR(255) NOT NULL,
    http_method VARCHAR(16) NOT NULL DEFAULT 'GET',
    contract_version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    provider_service VARCHAR(128) NOT NULL DEFAULT 'hyrrapp-modular-monolith',
    consumer_services TEXT DEFAULT 'frontend-sre-console,api-gateway',
    classification VARCHAR(64) NOT NULL DEFAULT 'REST_JSON',
    schema_definition TEXT NOT NULL,
    request_schema TEXT,
    response_schema TEXT,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    auth_requirement VARCHAR(64) NOT NULL DEFAULT 'AUTHENTICATED',
    required_roles VARCHAR(255) DEFAULT 'ROLE_ADMIN,ROLE_SUPPORT_ADMIN,ROLE_SRE',
    tenant_isolation_required BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_api_contract_id ON support_api_contracts (contract_id);
CREATE INDEX IF NOT EXISTS idx_api_contract_path ON support_api_contracts (api_path);
CREATE INDEX IF NOT EXISTS idx_api_contract_status ON support_api_contracts (status);

-- 2. Support Event Contracts Table
CREATE TABLE IF NOT EXISTS support_event_contracts (
    id BIGSERIAL PRIMARY KEY,
    contract_id VARCHAR(64) NOT NULL UNIQUE,
    event_code VARCHAR(64) NOT NULL,
    event_name VARCHAR(128) NOT NULL,
    event_type VARCHAR(128) NOT NULL,
    contract_version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    producer_service VARCHAR(128) NOT NULL DEFAULT 'hyrrapp-modular-monolith',
    consumer_services TEXT DEFAULT 'support-analytics,audit-logging-service',
    topic_channel VARCHAR(128) NOT NULL DEFAULT 'in-process-domain-events',
    idempotency_key_field VARCHAR(64) NOT NULL DEFAULT 'idempotencyKey',
    envelope_standard VARCHAR(64) NOT NULL DEFAULT 'CLOUDEVENTS_1_0',
    schema_definition TEXT NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    compatibility_mode VARCHAR(64) NOT NULL DEFAULT 'BACKWARD_ADDITIVE',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_evt_contract_id ON support_event_contracts (contract_id);
CREATE INDEX IF NOT EXISTS idx_evt_contract_type ON support_event_contracts (event_type);
CREATE INDEX IF NOT EXISTS idx_evt_contract_status ON support_event_contracts (status);

-- 3. Support Contract Verifications Table
CREATE TABLE IF NOT EXISTS support_contract_verifications (
    id BIGSERIAL PRIMARY KEY,
    verification_id VARCHAR(64) NOT NULL UNIQUE,
    contract_id VARCHAR(64) NOT NULL,
    contract_type VARCHAR(32) NOT NULL DEFAULT 'API',
    verification_type VARCHAR(32) NOT NULL DEFAULT 'PROVIDER',
    status VARCHAR(32) NOT NULL DEFAULT 'PASSED',
    executed_by VARCHAR(128) NOT NULL DEFAULT 'system-ci',
    findings TEXT,
    schema_diff TEXT,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    executed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_verif_id ON support_contract_verifications (verification_id);
CREATE INDEX IF NOT EXISTS idx_verif_contract_id ON support_contract_verifications (contract_id);
CREATE INDEX IF NOT EXISTS idx_verif_status ON support_contract_verifications (status);

-- 4. Support Contract Baselines Table
CREATE TABLE IF NOT EXISTS support_contract_baselines (
    id BIGSERIAL PRIMARY KEY,
    baseline_id VARCHAR(64) NOT NULL UNIQUE,
    contract_id VARCHAR(64) NOT NULL,
    contract_type VARCHAR(32) NOT NULL DEFAULT 'API',
    contract_version VARCHAR(32) NOT NULL DEFAULT '1.0.0',
    baseline_hash VARCHAR(128) NOT NULL,
    schema_content TEXT NOT NULL,
    approved_by VARCHAR(128) NOT NULL DEFAULT 'lead-architect',
    approved_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    review_notes VARCHAR(500) DEFAULT 'Initial approved baseline'
);

CREATE INDEX IF NOT EXISTS idx_baseline_id ON support_contract_baselines (baseline_id);
CREATE INDEX IF NOT EXISTS idx_baseline_contract_id ON support_contract_baselines (contract_id);
CREATE INDEX IF NOT EXISTS idx_baseline_active ON support_contract_baselines (is_active);

-- 5. Seed Initial API Contracts
INSERT INTO support_api_contracts (
    contract_id, name, api_path, http_method, contract_version, provider_service, consumer_services,
    classification, schema_definition, request_schema, response_schema, status, auth_requirement, required_roles, tenant_isolation_required
) VALUES
(
    'CTR-SUP-TICKETS-V1',
    'Support Tickets Core REST API',
    '/api/v1/support/tickets',
    'POST',
    '1.0.0',
    'hyrrapp-modular-monolith',
    'frontend-sre-console,customer-portal',
    'REST_JSON',
    '{"type":"object","properties":{"title":{"type":"string"},"description":{"type":"string"},"priority":{"type":"string","enum":["LOW","MEDIUM","HIGH","URGENT"]}},"required":["title","priority"]}',
    '{"type":"object","properties":{"title":{"type":"string"},"description":{"type":"string"},"priority":{"type":"string","enum":["LOW","MEDIUM","HIGH","URGENT"]}},"required":["title","priority"]}',
    '{"type":"object","properties":{"ticketId":{"type":"string"},"status":{"type":"string"},"createdAt":{"type":"string","format":"date-time"}},"required":["ticketId","status"]}',
    'ACTIVE',
    'AUTHENTICATED',
    'ROLE_ADMIN,ROLE_SUPPORT_ADMIN,ROLE_SUPPORT_AGENT',
    TRUE
),
(
    'CTR-SUP-METRICS-V1',
    'Support Health & Metrics API',
    '/api/v1/support/metrics/live',
    'GET',
    '1.0.0',
    'hyrrapp-modular-monolith',
    'frontend-sre-console,datadog-collector',
    'REST_JSON',
    '{"type":"object","properties":{"timestamp":{"type":"string","format":"date-time"},"healthyServices":{"type":"integer"},"cpuUsagePercent":{"type":"number"}},"required":["timestamp","healthyServices"]}',
    '{}',
    '{"type":"object","properties":{"timestamp":{"type":"string","format":"date-time"},"healthyServices":{"type":"integer"},"cpuUsagePercent":{"type":"number"}},"required":["timestamp","healthyServices"]}',
    'ACTIVE',
    'AUTHENTICATED',
    'ROLE_ADMIN,ROLE_SUPPORT_ADMIN,ROLE_SRE',
    FALSE
),
(
    'CTR-SUP-DELIVERY-V1',
    'Support CI/CD Delivery Pipeline API',
    '/api/v1/support/delivery/pipelines',
    'GET',
    '1.0.0',
    'hyrrapp-modular-monolith',
    'frontend-sre-console,release-bot',
    'REST_JSON',
    '{"type":"object","properties":{"pipelines":{"type":"array","items":{"type":"object","properties":{"pipelineId":{"type":"string"},"status":{"type":"string"}}}}},"required":["pipelines"]}',
    '{}',
    '{"type":"object","properties":{"pipelines":{"type":"array","items":{"type":"object","properties":{"pipelineId":{"type":"string"},"status":{"type":"string"}}}}},"required":["pipelines"]}',
    'ACTIVE',
    'AUTHENTICATED',
    'ROLE_ADMIN,ROLE_SUPPORT_ADMIN,ROLE_RELEASE_ENGINEER',
    TRUE
)
ON CONFLICT (contract_id) DO NOTHING;

-- 6. Seed Initial Event Contracts
INSERT INTO support_event_contracts (
    contract_id, event_code, event_name, event_type, contract_version, producer_service, consumer_services,
    topic_channel, idempotency_key_field, envelope_standard, schema_definition, status, compatibility_mode
) VALUES
(
    'EVT-SUP-TICKET-CREATED-V1',
    'EVT-TICKET-001',
    'TicketCreatedEvent',
    'com.hyrrapp.support.ticket.created',
    '1.0.0',
    'hyrrapp-modular-monolith',
    'support-analytics,sla-monitor',
    'in-process-domain-events',
    'idempotencyKey',
    'CLOUDEVENTS_1_0',
    '{"type":"object","properties":{"idempotencyKey":{"type":"string"},"ticketId":{"type":"string"},"priority":{"type":"string"},"companyId":{"type":"string"},"createdAt":{"type":"string","format":"date-time"}},"required":["idempotencyKey","ticketId","companyId"]}',
    'ACTIVE',
    'BACKWARD_ADDITIVE'
),
(
    'EVT-SUP-DEPLOY-COMPLETED-V1',
    'EVT-DEPLOY-001',
    'DeploymentCompletedEvent',
    'com.hyrrapp.support.delivery.deployment.completed',
    '1.0.0',
    'hyrrapp-modular-monolith',
    'orchestration-engine,audit-service',
    'in-process-domain-events',
    'idempotencyKey',
    'CLOUDEVENTS_1_0',
    '{"type":"object","properties":{"idempotencyKey":{"type":"string"},"deploymentId":{"type":"string"},"environment":{"type":"string"},"commitSha":{"type":"string"},"completedAt":{"type":"string","format":"date-time"}},"required":["idempotencyKey","deploymentId","environment"]}',
    'ACTIVE',
    'BACKWARD_ADDITIVE'
)
ON CONFLICT (contract_id) DO NOTHING;

-- 7. Seed Initial Baselines
INSERT INTO support_contract_baselines (
    baseline_id, contract_id, contract_type, contract_version, baseline_hash, schema_content, approved_by, is_active, review_notes
) VALUES
(
    'BASE-API-CTR-SUP-TICKETS-V1',
    'CTR-SUP-TICKETS-V1',
    'API',
    '1.0.0',
    'b4e5a974b9e289c89283fbd628d052a6540b6183917d84879283f5127634f19b',
    '{"type":"object","properties":{"title":{"type":"string"},"description":{"type":"string"},"priority":{"type":"string","enum":["LOW","MEDIUM","HIGH","URGENT"]}},"required":["title","priority"]}',
    'lead-architect',
    TRUE,
    'Approved initial baseline for Ticket creation API'
),
(
    'BASE-EVT-SUP-TICKET-CREATED-V1',
    'EVT-SUP-TICKET-CREATED-V1',
    'EVENT',
    '1.0.0',
    '6a8e52fc87d3a0e14a1a62d35272a8597397c8d9370868f0cbe113e1f0e4b86e',
    '{"type":"object","properties":{"idempotencyKey":{"type":"string"},"ticketId":{"type":"string"},"priority":{"type":"string"},"companyId":{"type":"string"},"createdAt":{"type":"string","format":"date-time"}},"required":["idempotencyKey","ticketId","companyId"]}',
    'lead-architect',
    TRUE,
    'Approved initial baseline for TicketCreated domain event'
)
ON CONFLICT (baseline_id) DO NOTHING;

-- 8. Seed Initial Verifications
INSERT INTO support_contract_verifications (
    verification_id, contract_id, contract_type, verification_type, status, executed_by, findings, schema_diff, duration_ms
) VALUES
(
    'VERIF-CTR-SUP-TICKETS-001',
    'CTR-SUP-TICKETS-V1',
    'API',
    'PROVIDER',
    'PASSED',
    'ci-cd-runner',
    'All controller endpoints and response models match schema specification exactly.',
    'No differences detected.',
    24
),
(
    'VERIF-EVT-SUP-TICKET-CREATED-001',
    'EVT-SUP-TICKET-CREATED-V1',
    'EVENT',
    'COMPATIBILITY',
    'PASSED',
    'ci-cd-runner',
    'Event payload satisfies idempotencyKey requirement and CloudEvents 1.0 envelope rules.',
    'Fully backward compatible.',
    18
)
ON CONFLICT (verification_id) DO NOTHING;

