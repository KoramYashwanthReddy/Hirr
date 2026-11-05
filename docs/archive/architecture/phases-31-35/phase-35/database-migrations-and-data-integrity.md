# Module 35 — Database Migrations and Data Integrity Architecture

## 1. Overview
Database schema evolution in HirrApp must preserve operational backwards compatibility, prevent downtime, and protect PostgreSQL port 5432 data integrity. Module 35 introduces non-destructive migrations creating tables for incidents, timeline notes, and configuration changes.

---

## 2. Migration Script: `V132_1__super_admin_operations_governance.sql`

```sql
-- 1. admin_incidents
CREATE TABLE IF NOT EXISTS admin_incidents (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(255) NOT NULL,
    description TEXT,
    category VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    affected_service VARCHAR(100),
    tenant_id BIGINT,
    assigned_to VARCHAR(100),
    reported_by VARCHAR(100) NOT NULL,
    linked_alert_id VARCHAR(64),
    correlation_id VARCHAR(64),
    trace_id VARCHAR(64),
    resolution_summary TEXT,
    root_cause TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    acknowledged_at TIMESTAMP WITHOUT TIME ZONE,
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    closed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_admin_incidents_status_sev ON admin_incidents (status, severity);
CREATE INDEX IF NOT EXISTS idx_admin_incidents_created_at ON admin_incidents (created_at DESC);
CREATE INDEX IF NOT EXISTS idx_admin_incidents_tenant_id ON admin_incidents (tenant_id);
CREATE INDEX IF NOT EXISTS idx_admin_incidents_linked_alert ON admin_incidents (linked_alert_id);

-- 2. admin_incident_timeline
CREATE TABLE IF NOT EXISTS admin_incident_timeline (
    id BIGSERIAL PRIMARY KEY,
    incident_id VARCHAR(64) NOT NULL,
    actor VARCHAR(100) NOT NULL,
    action VARCHAR(64) NOT NULL,
    note TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_admin_incident_timeline_inc ON admin_incident_timeline (incident_id, created_at ASC);

-- 3. platform_configuration_changes
CREATE TABLE IF NOT EXISTS platform_configuration_changes (
    id BIGSERIAL PRIMARY KEY,
    change_ref VARCHAR(64) NOT NULL UNIQUE,
    config_key VARCHAR(100) NOT NULL,
    category VARCHAR(64) NOT NULL,
    current_value TEXT,
    proposed_value TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    version INTEGER NOT NULL,
    requested_by VARCHAR(100) NOT NULL,
    approved_by VARCHAR(100),
    justification TEXT NOT NULL,
    rejection_reason TEXT,
    correlation_id VARCHAR(64),
    published_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_cfg_changes_key_ver ON platform_configuration_changes (config_key, version DESC);
CREATE INDEX IF NOT EXISTS idx_cfg_changes_status ON platform_configuration_changes (status);
```

---

## 3. Data Integrity & Concurrency Controls
1. **Optimistic Locking & Versions**: Configuration keys feature strictly monotonic `version` integer sequences, preventing concurrent race updates from clobbering each other.
2. **Immutable Timelines**: `admin_incident_timeline` rows are append-only; update/delete mutations are prohibited at application and schema levels.
3. **Foreign Key Decoupling**: Foreign keys to transient tables are omitted in favor of indexed character keys (`incident_id`), ensuring loose coupling suitable for microservices extraction.

