-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V239.1
-- DOMAIN: TICKET_PRIORITY_SEVERITY_URGENCY_AND_IMPACT_CLASSIFICATION
-- MODULE: 23 - Ticket Priority, Severity, Urgency & Customer Impact Classification
-- AUTHOR: HirrApp Enterprise Architecture & Application Security Team
-- ==============================================================================

-- 1. SUPPORT TICKET PRIORITIES TABLE
CREATE TABLE IF NOT EXISTS support_ticket_priorities (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description TEXT,
    rank_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_color VARCHAR(32) NOT NULL DEFAULT '#64748b',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stp_code ON support_ticket_priorities (code);
CREATE INDEX IF NOT EXISTS idx_stp_rank ON support_ticket_priorities (rank_order ASC);
CREATE INDEX IF NOT EXISTS idx_stp_active ON support_ticket_priorities (is_active);

-- 2. SUPPORT TICKET SEVERITIES TABLE
CREATE TABLE IF NOT EXISTS support_ticket_severities (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description TEXT,
    rank_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    display_color VARCHAR(32) NOT NULL DEFAULT '#64748b',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stsev_code ON support_ticket_severities (code);
CREATE INDEX IF NOT EXISTS idx_stsev_rank ON support_ticket_severities (rank_order ASC);
CREATE INDEX IF NOT EXISTS idx_stsev_active ON support_ticket_severities (is_active);

-- 3. SUPPORT TICKET URGENCIES TABLE
CREATE TABLE IF NOT EXISTS support_ticket_urgencies (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description TEXT,
    rank_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_sturg_code ON support_ticket_urgencies (code);
CREATE INDEX IF NOT EXISTS idx_sturg_rank ON support_ticket_urgencies (rank_order ASC);
CREATE INDEX IF NOT EXISTS idx_sturg_active ON support_ticket_urgencies (is_active);

-- 4. SUPPORT TICKET IMPACTS TABLE
CREATE TABLE IF NOT EXISTS support_ticket_impacts (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(32) NOT NULL UNIQUE,
    name VARCHAR(64) NOT NULL,
    description TEXT,
    scope_level VARCHAR(32) NOT NULL,
    rank_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    requires_admin_override BOOLEAN NOT NULL DEFAULT FALSE,
    customer_selectable BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_stimp_code ON support_ticket_impacts (code);
CREATE INDEX IF NOT EXISTS idx_stimp_rank ON support_ticket_impacts (rank_order ASC);
CREATE INDEX IF NOT EXISTS idx_stimp_active ON support_ticket_impacts (is_active);

-- 5. SUPPORT PRIORITY MATRIX RULES TABLE
CREATE TABLE IF NOT EXISTS support_priority_matrix_rules (
    id BIGSERIAL PRIMARY KEY,
    rule_key VARCHAR(64) NOT NULL UNIQUE,
    severity_code VARCHAR(32) NOT NULL,
    urgency_code VARCHAR(32) NOT NULL,
    impact_code VARCHAR(32),
    recommended_priority_code VARCHAR(32) NOT NULL,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_spmr_rule_key ON support_priority_matrix_rules (rule_key);

-- 6. ALTER SUPPORT_TICKETS TO ADD CLASSIFICATION COLUMNS
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS severity VARCHAR(32) NOT NULL DEFAULT 'SEV_3';
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS urgency VARCHAR(32) NOT NULL DEFAULT 'MEDIUM';
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_impact VARCHAR(32) NOT NULL DEFAULT 'INDIVIDUAL_USER';
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_reported_urgency VARCHAR(32);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS customer_reported_impact VARCHAR(32);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS recommended_priority VARCHAR(32);
ALTER TABLE support_tickets ADD COLUMN IF NOT EXISTS priority_override_reason TEXT;

CREATE INDEX IF NOT EXISTS idx_st_priority ON support_tickets (priority);
CREATE INDEX IF NOT EXISTS idx_st_severity ON support_tickets (severity);
CREATE INDEX IF NOT EXISTS idx_st_urgency ON support_tickets (urgency);
CREATE INDEX IF NOT EXISTS idx_st_impact ON support_tickets (customer_impact);

-- 7. SEED BASELINE PRIORITIES
INSERT INTO support_ticket_priorities (id, code, name, description, rank_order, is_active, display_color)
VALUES
    (1, 'CRITICAL', 'Critical Priority', 'Catastrophic platform or security failure requiring immediate emergency triage', 1, TRUE, '#ef4444'),
    (2, 'URGENT', 'Urgent Priority', 'Severe degradation or business-critical blocker requiring accelerated handling', 2, TRUE, '#f97316'),
    (3, 'HIGH', 'High Priority', 'Major feature impaired with significant operational friction', 3, TRUE, '#eab308'),
    (4, 'NORMAL', 'Normal Priority', 'Standard defect or inquiry with acceptable turnaround', 4, TRUE, '#3b82f6'),
    (5, 'LOW', 'Low Priority', 'Minor inconvenience, cosmetic defect, or general question', 5, TRUE, '#64748b')
ON CONFLICT (code) DO NOTHING;

-- 8. SEED BASELINE SEVERITIES
INSERT INTO support_ticket_severities (id, code, name, description, rank_order, is_active, display_color)
VALUES
    (1, 'SEV_1', 'Catastrophic (SEV-1)', 'System outage, critical data loss, or active security exploit', 1, TRUE, '#ef4444'),
    (2, 'SEV_2', 'Major (SEV-2)', 'Core business functionality severely degraded with no viable workaround', 2, TRUE, '#f97316'),
    (3, 'SEV_3', 'Moderate (SEV-3)', 'Non-critical function impaired or temporary workaround is available', 3, TRUE, '#eab308'),
    (4, 'SEV_4', 'Minor (SEV-4)', 'Superficial defect, cosmetic bug, or documentation clarification', 4, TRUE, '#64748b')
ON CONFLICT (code) DO NOTHING;

-- 9. SEED BASELINE URGENCIES
INSERT INTO support_ticket_urgencies (id, code, name, description, rank_order, is_active)
VALUES
    (1, 'CRITICAL', 'Critical / Immediate', 'Immediate action required to avert severe operational shutdown or contractual breach', 1, TRUE),
    (2, 'HIGH', 'High Urgency', 'Expedited action needed within current working hours to prevent cascading issues', 2, TRUE),
    (3, 'MEDIUM', 'Medium Urgency', 'Action needed within standard business resolution cycles', 3, TRUE),
    (4, 'LOW', 'Low Urgency', 'Can safely wait for next scheduled maintenance or regular cycle', 4, TRUE)
ON CONFLICT (code) DO NOTHING;

-- 10. SEED BASELINE IMPACTS
INSERT INTO support_ticket_impacts (id, code, name, description, scope_level, rank_order, is_active, requires_admin_override, customer_selectable)
VALUES
    (1, 'PLATFORM_WIDE', 'Platform Wide', 'Systemic platform infrastructure or multi-tenant services impaired', 'PLATFORM', 1, TRUE, TRUE, FALSE),
    (2, 'MULTIPLE_COMPANIES', 'Multiple Companies', 'Cross-organizational business impact spanning multiple distinct tenant accounts', 'COMPANY', 2, TRUE, TRUE, FALSE),
    (3, 'SINGLE_COMPANY', 'Entire Company', 'All users and operations within an entire organization or company tenant', 'COMPANY', 3, TRUE, FALSE, TRUE),
    (4, 'MULTIPLE_USERS', 'Multiple Users', 'Multiple team members or users within an organization experiencing disruption', 'USER', 4, TRUE, FALSE, TRUE),
    (5, 'INDIVIDUAL_USER', 'Individual User', 'Single isolated user encountering a problem with localized impact', 'USER', 5, TRUE, FALSE, TRUE)
ON CONFLICT (code) DO NOTHING;

-- 11. SEED BASELINE MATRIX RULES (Deterministic recommendation engine)
INSERT INTO support_priority_matrix_rules (id, rule_key, severity_code, urgency_code, impact_code, recommended_priority_code, description, is_active)
VALUES
    (1, 'R_SEV1_CRIT', 'SEV_1', 'CRITICAL', NULL, 'CRITICAL', 'Catastrophic severity with critical urgency recommends CRITICAL priority', TRUE),
    (2, 'R_SEV1_HIGH', 'SEV_1', 'HIGH', NULL, 'CRITICAL', 'Catastrophic severity with high urgency recommends CRITICAL priority', TRUE),
    (3, 'R_SEV1_MED', 'SEV_1', 'MEDIUM', NULL, 'URGENT', 'Catastrophic severity with medium urgency recommends URGENT priority', TRUE),
    (4, 'R_SEV1_LOW', 'SEV_1', 'LOW', NULL, 'URGENT', 'Catastrophic severity with low urgency recommends URGENT priority', TRUE),
    (5, 'R_SEV2_CRIT', 'SEV_2', 'CRITICAL', NULL, 'CRITICAL', 'Major severity with critical urgency recommends CRITICAL priority', TRUE),
    (6, 'R_SEV2_HIGH', 'SEV_2', 'HIGH', NULL, 'URGENT', 'Major severity with high urgency recommends URGENT priority', TRUE),
    (7, 'R_SEV2_MED', 'SEV_2', 'MEDIUM', NULL, 'HIGH', 'Major severity with medium urgency recommends HIGH priority', TRUE),
    (8, 'R_SEV2_LOW', 'SEV_2', 'LOW', NULL, 'HIGH', 'Major severity with low urgency recommends HIGH priority', TRUE),
    (9, 'R_SEV3_CRIT', 'SEV_3', 'CRITICAL', NULL, 'HIGH', 'Moderate severity with critical urgency recommends HIGH priority', TRUE),
    (10, 'R_SEV3_HIGH', 'SEV_3', 'HIGH', NULL, 'NORMAL', 'Moderate severity with high urgency recommends NORMAL priority', TRUE),
    (11, 'R_SEV3_MED', 'SEV_3', 'MEDIUM', NULL, 'NORMAL', 'Moderate severity with medium urgency recommends NORMAL priority', TRUE),
    (12, 'R_SEV3_LOW', 'SEV_3', 'LOW', NULL, 'LOW', 'Moderate severity with low urgency recommends LOW priority', TRUE),
    (13, 'R_SEV4_CRIT', 'SEV_4', 'CRITICAL', NULL, 'NORMAL', 'Minor severity with critical urgency recommends NORMAL priority', TRUE),
    (14, 'R_SEV4_HIGH', 'SEV_4', 'HIGH', NULL, 'LOW', 'Minor severity with high urgency recommends LOW priority', TRUE),
    (15, 'R_SEV4_MED', 'SEV_4', 'MEDIUM', NULL, 'LOW', 'Minor severity with medium urgency recommends LOW priority', TRUE),
    (16, 'R_SEV4_LOW', 'SEV_4', 'LOW', NULL, 'LOW', 'Minor severity with low urgency recommends LOW priority', TRUE)
ON CONFLICT (rule_key) DO NOTHING;

