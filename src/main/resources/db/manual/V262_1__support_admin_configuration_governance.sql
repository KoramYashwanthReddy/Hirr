-- =========================================================================
-- MODULE 51: SUPPORT ADMINISTRATION SERVICE & CENTRALIZED CONFIGURATION GOVERNANCE
-- Migration: V262_1__support_admin_configuration_governance.sql
-- =========================================================================

-- 1. Support Admin Domain Registry
CREATE TABLE IF NOT EXISTS support_admin_domain_registry (
    domain_code VARCHAR(64) PRIMARY KEY,
    display_name VARCHAR(255) NOT NULL,
    description TEXT,
    owning_service VARCHAR(128) NOT NULL,
    owner_module VARCHAR(64) NOT NULL,
    required_permission VARCHAR(128) NOT NULL,
    supported_scopes VARCHAR(128) NOT NULL, -- e.g. "GLOBAL,COMPANY"
    supported_operations VARCHAR(255) NOT NULL, -- e.g. "LIST,VIEW,CREATE,UPDATE,VALIDATE,ACTIVATE,DEACTIVATE"
    admin_route VARCHAR(255) NOT NULL,
    api_endpoint VARCHAR(255) NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL,
    version BIGINT NOT NULL DEFAULT 0
);

-- 2. Support Admin Audit Logs (Append-Only Audit Trail)
CREATE TABLE IF NOT EXISTS support_admin_audit_logs (
    id VARCHAR(64) PRIMARY KEY,
    domain_code VARCHAR(64) NOT NULL REFERENCES support_admin_domain_registry (domain_code) ON DELETE CASCADE,
    action VARCHAR(64) NOT NULL,
    config_identifier VARCHAR(128),
    scope_type VARCHAR(32) NOT NULL,
    scope_id VARCHAR(64),
    actor_id BIGINT,
    actor_name VARCHAR(255),
    actor_role VARCHAR(64),
    summary TEXT NOT NULL,
    diff_summary TEXT,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_adm_audit_domain ON support_admin_audit_logs (domain_code);
CREATE INDEX IF NOT EXISTS idx_adm_audit_actor ON support_admin_audit_logs (actor_id);
CREATE INDEX IF NOT EXISTS idx_adm_audit_scope ON support_admin_audit_logs (scope_type, scope_id);
CREATE INDEX IF NOT EXISTS idx_adm_audit_recorded_at ON support_admin_audit_logs (recorded_at);

-- 3. Seed Standard Configuration Domains into Registry
INSERT INTO support_admin_domain_registry (
    domain_code, display_name, description, owning_service, owner_module,
    required_permission, supported_scopes, supported_operations,
    admin_route, api_endpoint, is_active, created_at, updated_at, version
) VALUES
('SLA_POLICIES', 'SLA Policies & Target Commitments', 'Configurable service-level agreement policies, commitments, and target durations', 'SlaPolicyService', 'Module 46', 'support.sla.manage', 'GLOBAL,COMPANY', 'LIST,VIEW,CREATE,UPDATE,VALIDATE,ACTIVATE,DEACTIVATE', '/support-agent/dashboard.html#sla-policies', '/api/v1/support/sla/policies', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('BUSINESS_HOURS', 'Business Hours & Operating Schedules', 'Operating hours, split shifts, timezones, and weekly recurring coverage schedules', 'BusinessScheduleService', 'Module 47', 'support.sla.manage', 'GLOBAL,COMPANY', 'LIST,VIEW,CREATE,UPDATE,ACTIVATE,DEACTIVATE', '/support-agent/dashboard.html#business-hours', '/api/v1/support/business-hours/schedules', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('HOLIDAY_CALENDARS', 'Holiday Calendars & Non-Working Days', 'Jurisdiction holiday calendars, recurring holidays, and SLA exception dates', 'HolidayCalendarService', 'Module 47', 'support.sla.manage', 'GLOBAL,COMPANY', 'LIST,VIEW,CREATE,UPDATE', '/support-agent/dashboard.html#holiday-calendars', '/api/v1/support/business-hours/calendars', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('ESCALATION_POLICIES', 'Escalation Routing & Multi-Level Policies', 'Ordered escalation levels, automated triggers, and controlled support ownership transfers', 'EscalationPolicyService', 'Module 49', 'support.escalation.manage', 'GLOBAL,COMPANY', 'LIST,VIEW,CREATE,UPDATE,VALIDATE,ACTIVATE,DEACTIVATE', '/support-agent/dashboard.html#escalations', '/api/v1/support/escalations/policies', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('TICKET_CATEGORIES', 'Ticket Categories & Custom Fields', 'Hierarchical ticket categories, subcategories, tags, and classification taxonomy', 'TicketClassificationService', 'Module 22', 'support.classification.manage', 'GLOBAL,COMPANY', 'LIST,VIEW,CREATE,UPDATE', '/support-agent/dashboard.html#categories', '/api/v1/support/tickets/classification', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('PRIORITY_SEVERITY', 'Priority, Severity & Impact Matrix', 'Urgency-to-severity mapping, customer impact assessment, and priority override rules', 'TicketPriorityService', 'Module 23', 'support.classification.manage', 'GLOBAL', 'LIST,VIEW', '/support-agent/dashboard.html#priority-matrix', '/api/v1/support/tickets/priority', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('SUPPORT_QUEUES', 'Support Queues & Routing Rules', 'Configured support queues, capacity thresholds, default queues, and intake routing', 'SupportQueueService', 'Module 32', 'support.queue.manage', 'GLOBAL,COMPANY', 'LIST,VIEW,UPDATE', '/support-agent/dashboard.html#queues', '/api/v1/support/queues', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('SUPPORT_TEAMS', 'Support Teams & Organizational Scope', 'Specialist support teams, lead assignments, skill requirements, and organizational tiers', 'SupportTeamService', 'Module 33', 'support.team.manage', 'GLOBAL,COMPANY', 'LIST,VIEW,UPDATE', '/support-agent/dashboard.html#teams', '/api/v1/support/teams', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('IDENTITY_RESOLUTION', 'Cross-Channel Identity & Continuity', 'Multi-channel identity linking, verification rules, conflict resolution, and channel merge', 'IdentityResolutionService', 'Module 44', 'support.identity.manage', 'GLOBAL,COMPANY', 'LIST,VIEW,VALIDATE', '/support-agent/dashboard.html#identity-resolution', '/api/v1/support/identity-resolution', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0),
('DELIVERY_POLICIES', 'Communication Delivery & Retry Policies', 'Exponential backoff policies, dead letter queue retention, and delivery recovery rules', 'DeliveryTrackingService', 'Module 45', 'support.delivery.manage', 'GLOBAL', 'LIST,VIEW,VALIDATE', '/support-agent/dashboard.html#delivery-tracking', '/api/v1/support/delivery/policies', TRUE, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0)
ON CONFLICT (domain_code) DO NOTHING;

-- 4. Seed Demonstration Initial Audit Log
INSERT INTO support_admin_audit_logs (
    id, domain_code, action, config_identifier, scope_type, scope_id, actor_id, actor_name, actor_role, summary, diff_summary, recorded_at
) VALUES (
    'ADM-AUD-001', 'SLA_POLICIES', 'ACTIVATED', 'SLA-POL-GLOBAL-DEFAULT', 'GLOBAL', NULL, 101, 'System Administrator', 'ROLE_SUPPORT_ADMIN',
    'Activated global default SLA policy with 60m first response and 480m resolution targets',
    '{"status": {"from": "DRAFT", "to": "ACTIVE"}}', CURRENT_TIMESTAMP
) ON CONFLICT (id) DO NOTHING;

