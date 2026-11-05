# Module 33 — Database Schema & Migration Specifications

## 1. Migration Overview
Database changes are defined in Flyway migration script:
`src/main/resources/db/manual/V131_1__workflow_automation_and_emergency_controls.sql`

## 2. Table Definitions & Modifications

### 2.1 Table: `automation_rules` (Extended)
Added enterprise lifecycle and approval governance fields:
```sql
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS lifecycle_status VARCHAR(32) DEFAULT 'DRAFT';
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approved_by VARCHAR(100);
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approved_at TIMESTAMP;
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS published_at TIMESTAMP;
ALTER TABLE automation_rules ADD COLUMN IF NOT EXISTS approval_notes TEXT;

CREATE INDEX IF NOT EXISTS idx_automation_rules_lifecycle ON automation_rules (lifecycle_status);
```

### 2.2 Table: `workflow_kill_switches` (New)
Persists active emergency kill switches across global, action type, and workflow scopes:
```sql
CREATE TABLE IF NOT EXISTS workflow_kill_switches (
    id BIGSERIAL PRIMARY KEY,
    control_type VARCHAR(32) NOT NULL,
    target_identifier VARCHAR(128) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT FALSE,
    reason TEXT NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_workflow_kill_switches_type_active ON workflow_kill_switches (control_type, active);
CREATE INDEX IF NOT EXISTS idx_workflow_kill_switches_target ON workflow_kill_switches (control_type, target_identifier);
```

### 2.3 Table: `workflow_emergency_audits` (New)
Append-only immutable audit trail for every emergency kill switch change:
```sql
CREATE TABLE IF NOT EXISTS workflow_emergency_audits (
    id BIGSERIAL PRIMARY KEY,
    action VARCHAR(64) NOT NULL,
    target_identifier VARCHAR(128) NOT NULL,
    performed_by VARCHAR(100) NOT NULL,
    reason TEXT NOT NULL,
    timestamp TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_workflow_emergency_audits_time ON workflow_emergency_audits (timestamp DESC);
```

