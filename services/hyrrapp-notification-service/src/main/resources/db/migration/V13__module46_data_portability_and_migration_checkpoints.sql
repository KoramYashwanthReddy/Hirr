-- =========================================================================
-- Module 46: Notification Data Portability, Schema Evolution & Migration Coordination
-- =========================================================================

CREATE TABLE IF NOT EXISTS notification_migration_checkpoints (
    id BIGSERIAL PRIMARY KEY,
    migration_version VARCHAR(50) NOT NULL,
    description VARCHAR(255) NOT NULL,
    applied_by VARCHAR(100),
    execution_time_ms BIGINT NOT NULL DEFAULT 0,
    integrity_status VARCHAR(50) NOT NULL DEFAULT 'PASSED',
    checksum VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_mig_chk_version ON notification_migration_checkpoints (migration_version);
CREATE INDEX IF NOT EXISTS idx_notif_mig_chk_created ON notification_migration_checkpoints (created_at);

CREATE TABLE IF NOT EXISTS notification_data_portability_audits (
    id BIGSERIAL PRIMARY KEY,
    package_type VARCHAR(50) NOT NULL,
    action VARCHAR(50) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    tenant_id BIGINT,
    user_id BIGINT,
    record_count INT NOT NULL DEFAULT 0,
    checksum VARCHAR(100),
    format_version VARCHAR(20) NOT NULL DEFAULT '1.0',
    status VARCHAR(50) NOT NULL,
    error_message VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_notif_port_audit_tenant ON notification_data_portability_audits (tenant_id);
CREATE INDEX IF NOT EXISTS idx_notif_port_audit_user ON notification_data_portability_audits (user_id);
CREATE INDEX IF NOT EXISTS idx_notif_port_audit_created ON notification_data_portability_audits (created_at);

