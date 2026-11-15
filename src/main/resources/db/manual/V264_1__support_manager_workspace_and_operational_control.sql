-- ==============================================================================
-- HIRRAPP DATABASE MIGRATION V264.1
-- DOMAIN: SUPPORT_MANAGER_WORKSPACE_AND_OPERATIONAL_CONTROL
-- MODULE: 53 - Support Manager Workspace & Operational Control Dashboard
-- PHASE: 11 - Support Administration & Team Governance
-- AUTHOR: HirrApp Enterprise Architecture & Support Operations Team
-- ==============================================================================

-- 1. SUPPORT MANAGER ALERT THRESHOLDS TABLE
CREATE TABLE IF NOT EXISTS support_manager_alert_thresholds (
    id BIGSERIAL PRIMARY KEY,
    threshold_id VARCHAR(64) NOT NULL UNIQUE,
    scope_type VARCHAR(32) NOT NULL DEFAULT 'GLOBAL',
    scope_id VARCHAR(128),
    max_unassigned_minutes INT NOT NULL DEFAULT 30,
    breach_warning_percentage INT NOT NULL DEFAULT 75,
    backlog_warning_threshold INT NOT NULL DEFAULT 25,
    critical_resolution_minutes INT NOT NULL DEFAULT 120,
    created_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'SYSTEM_BOOTSTRAP',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_smat_scope UNIQUE (scope_type, scope_id)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_smat_threshold_id ON support_manager_alert_thresholds (threshold_id);
CREATE INDEX IF NOT EXISTS idx_smat_scope ON support_manager_alert_thresholds (scope_type, scope_id);

-- 2. SUPPORT MANAGER SAVED VIEWS TABLE
CREATE TABLE IF NOT EXISTS support_manager_saved_views (
    id BIGSERIAL PRIMARY KEY,
    view_id VARCHAR(64) NOT NULL UNIQUE,
    manager_user_id BIGINT NOT NULL,
    view_name VARCHAR(128) NOT NULL,
    department_filter VARCHAR(64),
    queue_filter VARCHAR(64),
    priority_filter VARCHAR(32),
    is_default BOOLEAN NOT NULL DEFAULT false,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uk_smsv_user_name UNIQUE (manager_user_id, view_name)
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_smsv_view_id ON support_manager_saved_views (view_id);
CREATE INDEX IF NOT EXISTS idx_smsv_user ON support_manager_saved_views (manager_user_id);

-- 3. SEED DEFAULT GLOBAL ALERT THRESHOLDS
INSERT INTO support_manager_alert_thresholds (
    threshold_id,
    scope_type,
    scope_id,
    max_unassigned_minutes,
    breach_warning_percentage,
    backlog_warning_threshold,
    critical_resolution_minutes,
    created_by
)
VALUES (
    'THRESH-GLOBAL-DEFAULT',
    'GLOBAL',
    'GLOBAL',
    30,
    75,
    25,
    120,
    'SYSTEM_BOOTSTRAP'
)
ON CONFLICT (threshold_id) DO NOTHING;

