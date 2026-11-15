-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V266.1
-- DOMAIN: SUPPORT_WORKFLOW_CONFIGURATION_AND_VERSIONING
-- MODULE: 55 - Workflow Configuration, Configuration Versioning & Administrative Audit
-- PHASE: 11 - Support Administration & Team Governance
-- AUTHOR: HirrApp Enterprise Architecture & Support Operations Team
-- ==============================================================================

-- 1. SUPPORT WORKFLOW CONFIGURATIONS TABLE (Governed Configuration Roots & Working Drafts)
CREATE TABLE IF NOT EXISTS support_workflow_configurations (
    id BIGSERIAL PRIMARY KEY,
    config_id VARCHAR(64) NOT NULL UNIQUE,
    config_type VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    current_published_version INT NOT NULL DEFAULT 0,
    draft_revision INT NOT NULL DEFAULT 1,
    lifecycle_state VARCHAR(32) NOT NULL DEFAULT 'DRAFT',
    schema_version VARCHAR(32) NOT NULL DEFAULT '1.0',
    draft_payload TEXT,
    last_validated_at TIMESTAMP WITHOUT TIME ZONE,
    last_validated_by VARCHAR(128),
    validation_errors TEXT,
    created_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_swc_name_scope UNIQUE (name, scope_type, scope_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_swc_config_id ON support_workflow_configurations (config_id);
CREATE INDEX IF NOT EXISTS idx_swc_type_scope ON support_workflow_configurations (config_type, scope_type, scope_id);
CREATE INDEX IF NOT EXISTS idx_swc_lifecycle ON support_workflow_configurations (lifecycle_state);

-- 2. SUPPORT CONFIGURATION VERSIONS TABLE (Immutable Historical & Active Published Versions)
CREATE TABLE IF NOT EXISTS support_configuration_versions (
    id BIGSERIAL PRIMARY KEY,
    version_id VARCHAR(64) NOT NULL UNIQUE,
    config_id VARCHAR(64) NOT NULL REFERENCES support_workflow_configurations(config_id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    schema_version VARCHAR(32) NOT NULL DEFAULT '1.0',
    configuration_payload TEXT NOT NULL,
    lifecycle_state VARCHAR(32) NOT NULL DEFAULT 'PUBLISHED',
    change_summary TEXT,
    diff_summary TEXT,
    published_by VARCHAR(128) NOT NULL,
    published_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    previous_version_number INT,
    CONSTRAINT uk_scv_config_version UNIQUE (config_id, version_number)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_scv_version_id ON support_configuration_versions (version_id);
CREATE INDEX IF NOT EXISTS idx_scv_config_ver ON support_configuration_versions (config_id, version_number DESC);
CREATE INDEX IF NOT EXISTS idx_scv_published_at ON support_configuration_versions (published_at DESC);

-- 3. SEED CANONICAL WORKFLOW CONFIGURATIONS
INSERT INTO support_workflow_configurations (
    config_id, config_type, name, description, scope_type, scope_id,
    current_published_version, draft_revision, lifecycle_state, schema_version,
    draft_payload, last_validated_at, last_validated_by, created_by, updated_by
)
VALUES
    (
        'CFG-TICKET-LIFECYCLE-DEFAULT',
        'TICKET_LIFECYCLE_WORKFLOW',
        'Default Ticket Lifecycle & Status Transitions Workflow',
        'Standard ticket lifecycle state machine governing status transitions, required justification reasons, auto-closure durations, and customer response timers.',
        'GLOBAL', 'GLOBAL', 1, 1, 'PUBLISHED', '1.0',
        '{"allowedTransitions":{"NEW":["OPEN","CANCELLED"],"OPEN":["PENDING_CUSTOMER","PENDING_INTERNAL","RESOLVED","CANCELLED"],"PENDING_CUSTOMER":["OPEN","RESOLVED"],"PENDING_INTERNAL":["OPEN","RESOLVED"],"RESOLVED":["REOPENED","CLOSED"],"REOPENED":["OPEN","RESOLVED"],"CLOSED":[],"CANCELLED":[]},"autoClosePendingCustomerDays":5,"reopenWindowDays":14,"requireReasonOnCancellation":true}',
        CURRENT_TIMESTAMP, 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP'
    ),
    (
        'CFG-SPECIALIST-ROUTING-DEFAULT',
        'SPECIALIST_ROUTING_WORKFLOW',
        'Global Specialist Skill-Based Routing Rules',
        'Routing governance parameterizing specialist skill verification requirements, capacity threshold warnings (85%), and critical priority overrides.',
        'GLOBAL', 'GLOBAL', 1, 1, 'PUBLISHED', '1.0',
        '{"algorithm":"WEIGHTED_MULTI_CRITERIA","maxUtilizationThreshold":85,"minimumProficiency":"INTERMEDIATE","criticalUrgencyBonus":15,"defaultAgentCapacity":5,"fallbackQueueId":"QUEUE-GENERAL-INTAKE"}',
        CURRENT_TIMESTAMP, 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP'
    ),
    (
        'CFG-SLA-GOVERNANCE-DEFAULT',
        'SLA_GOVERNANCE_WORKFLOW',
        'Enterprise SLA Policy Governance Rules',
        'SLA clock management rules defining business hours alignment, weekend suspension, critical breach thresholds (75%), and automated escalation dispatching.',
        'GLOBAL', 'GLOBAL', 1, 1, 'PUBLISHED', '1.0',
        '{"businessHoursOnly":true,"pauseClocksOnCustomerWaiting":true,"warningThresholdPercentage":75,"criticalResolutionMinutes":120,"autoTriggerEscalationOnBreach":true}',
        CURRENT_TIMESTAMP, 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP'
    ),
    (
        'CFG-TEAM-GOVERNANCE-DEFAULT',
        'SUPPORT_TEAM_GOVERNANCE',
        'Support Team Organization & Tier Allocation',
        'Team governance specifying maximum queue memberships per specialist, supervisor approval limits, and multi-team cross-coverage permissions.',
        'GLOBAL', 'GLOBAL', 1, 1, 'PUBLISHED', '1.0',
        '{"maxQueuesPerSpecialist":4,"allowCrossDepartmentAssignment":false,"requireLeadApprovalForReassignment":true,"overloadWarningAlertManagers":true}',
        CURRENT_TIMESTAMP, 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP', 'SYSTEM_BOOTSTRAP'
    )
ON CONFLICT (config_id) DO NOTHING;

-- 4. SEED BASELINE IMMUTABLE PUBLISHED VERSION 1 RECORDS
INSERT INTO support_configuration_versions (
    version_id, config_id, version_number, schema_version, configuration_payload,
    lifecycle_state, change_summary, published_by, published_at
)
VALUES
    (
        'VER-TICKET-LIFECYCLE-1',
        'CFG-TICKET-LIFECYCLE-DEFAULT', 1, '1.0',
        '{"allowedTransitions":{"NEW":["OPEN","CANCELLED"],"OPEN":["PENDING_CUSTOMER","PENDING_INTERNAL","RESOLVED","CANCELLED"],"PENDING_CUSTOMER":["OPEN","RESOLVED"],"PENDING_INTERNAL":["OPEN","RESOLVED"],"RESOLVED":["REOPENED","CLOSED"],"REOPENED":["OPEN","RESOLVED"],"CLOSED":[],"CANCELLED":[]},"autoClosePendingCustomerDays":5,"reopenWindowDays":14,"requireReasonOnCancellation":true}',
        'PUBLISHED', 'Initial enterprise baseline ticket lifecycle workflow', 'SYSTEM_BOOTSTRAP', CURRENT_TIMESTAMP
    ),
    (
        'VER-SPECIALIST-ROUTING-1',
        'CFG-SPECIALIST-ROUTING-DEFAULT', 1, '1.0',
        '{"algorithm":"WEIGHTED_MULTI_CRITERIA","maxUtilizationThreshold":85,"minimumProficiency":"INTERMEDIATE","criticalUrgencyBonus":15,"defaultAgentCapacity":5,"fallbackQueueId":"QUEUE-GENERAL-INTAKE"}',
        'PUBLISHED', 'Initial enterprise baseline specialist skill routing policy', 'SYSTEM_BOOTSTRAP', CURRENT_TIMESTAMP
    ),
    (
        'VER-SLA-GOVERNANCE-1',
        'CFG-SLA-GOVERNANCE-DEFAULT', 1, '1.0',
        '{"businessHoursOnly":true,"pauseClocksOnCustomerWaiting":true,"warningThresholdPercentage":75,"criticalResolutionMinutes":120,"autoTriggerEscalationOnBreach":true}',
        'PUBLISHED', 'Initial enterprise baseline SLA clock and escalation governance rules', 'SYSTEM_BOOTSTRAP', CURRENT_TIMESTAMP
    ),
    (
        'VER-TEAM-GOVERNANCE-1',
        'CFG-TEAM-GOVERNANCE-DEFAULT', 1, '1.0',
        '{"maxQueuesPerSpecialist":4,"allowCrossDepartmentAssignment":false,"requireLeadApprovalForReassignment":true,"overloadWarningAlertManagers":true}',
        'PUBLISHED', 'Initial enterprise baseline support team and queue governance settings', 'SYSTEM_BOOTSTRAP', CURRENT_TIMESTAMP
    )
ON CONFLICT (version_id) DO NOTHING;

