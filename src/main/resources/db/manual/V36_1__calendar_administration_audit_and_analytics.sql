-- =========================================================================
-- HIRRAPP CALENDAR — MODULE 14: ADMINISTRATION, AUDIT LOGS & ANALYTICS
-- =========================================================================

CREATE TABLE IF NOT EXISTS calendar_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    actor_email VARCHAR(150) NOT NULL,
    actor_role VARCHAR(50),
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(50) NOT NULL,
    resource_id VARCHAR(255),
    company_id BIGINT,
    company_name VARCHAR(150),
    outcome VARCHAR(20) NOT NULL DEFAULT 'ALLOWED',
    severity VARCHAR(20) NOT NULL DEFAULT 'LOW',
    message VARCHAR(1000),
    change_summary VARCHAR(2000),
    error_code VARCHAR(100),
    ip_address VARCHAR(50),
    correlation_id VARCHAR(64),
    timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cal_audit_timestamp ON calendar_audit_logs (timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_cal_audit_company_ts ON calendar_audit_logs (company_id, timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_cal_audit_action_ts ON calendar_audit_logs (action, timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_cal_audit_actor_ts ON calendar_audit_logs (actor_email, timestamp DESC);
CREATE INDEX IF NOT EXISTS idx_cal_audit_resource ON calendar_audit_logs (resource_type, resource_id);
CREATE INDEX IF NOT EXISTS idx_cal_audit_outcome ON calendar_audit_logs (outcome);
CREATE INDEX IF NOT EXISTS idx_cal_audit_severity ON calendar_audit_logs (severity);
