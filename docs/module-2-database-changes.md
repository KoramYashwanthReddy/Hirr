# Module 2 — Database Schema Changes

## 1. Overview
The database schema additions introduce persistent workflow definitions, version governance, stage metadata, and case version linking while preserving all existing tables and data.

All changes are reflected in:
- [schema.sql](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/schema.sql)
- [SuperAdminInitializer.java](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/SuperAdminInitializer.java) (auto-migration safety layer)

## 2. New Database Tables

### 2.1. `verification_workflow_definitions`
Stores root workflow identity and metadata.
```sql
CREATE TABLE IF NOT EXISTS verification_workflow_definitions (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(60) NOT NULL UNIQUE,
    name VARCHAR(120) NOT NULL,
    description TEXT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX IF NOT EXISTS idx_vwd_code ON verification_workflow_definitions(code);
```

### 2.2. `verification_workflow_versions`
Stores versioned releases and publication metadata.
```sql
CREATE TABLE IF NOT EXISTS verification_workflow_versions (
    id BIGSERIAL PRIMARY KEY,
    workflow_definition_id BIGINT NOT NULL REFERENCES verification_workflow_definitions(id) ON DELETE CASCADE,
    version_number INTEGER NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    is_current_active BOOLEAN NOT NULL DEFAULT FALSE,
    change_summary TEXT,
    published_at TIMESTAMP WITH TIME ZONE,
    published_by VARCHAR(100),
    effective_from TIMESTAMP WITH TIME ZONE,
    effective_until TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_workflow_version UNIQUE(workflow_definition_id, version_number)
);
CREATE INDEX IF NOT EXISTS idx_vwv_status ON verification_workflow_versions(status);
CREATE INDEX IF NOT EXISTS idx_vwv_active ON verification_workflow_versions(is_current_active);
```

### 2.3. `verification_workflow_stage_definitions`
Stores individual stage blueprints for a workflow version.
```sql
CREATE TABLE IF NOT EXISTS verification_workflow_stage_definitions (
    id BIGSERIAL PRIMARY KEY,
    workflow_version_id BIGINT NOT NULL REFERENCES verification_workflow_versions(id) ON DELETE CASCADE,
    stage_key VARCHAR(60) NOT NULL,
    stage_name VARCHAR(120) NOT NULL,
    stage_type VARCHAR(60) NOT NULL,
    display_order INTEGER NOT NULL,
    description TEXT,
    is_mandatory BOOLEAN NOT NULL DEFAULT TRUE,
    applicability_condition VARCHAR(100) DEFAULT 'DEFAULT',
    prerequisite_stage_keys TEXT, -- Comma-separated list of stage_keys
    required_fields TEXT,         -- Comma-separated list of field names
    required_evidence_types TEXT, -- Comma-separated list of document types
    created_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_version_stage_key UNIQUE(workflow_version_id, stage_key)
);
CREATE INDEX IF NOT EXISTS idx_vwsd_version ON verification_workflow_stage_definitions(workflow_version_id);
CREATE INDEX IF NOT EXISTS idx_vwsd_order ON verification_workflow_stage_definitions(workflow_version_id, display_order);
```

## 3. Alterations to Existing Tables

### 3.1. `company_verification_cases`
Added version governance foreign key:
```sql
ALTER TABLE company_verification_cases ADD COLUMN IF NOT EXISTS workflow_version_id BIGINT REFERENCES verification_workflow_versions(id);
CREATE INDEX IF NOT EXISTS idx_cvc_workflow_version ON company_verification_cases(workflow_version_id);
```

### 3.2. `verification_stages`
Extended execution tracking with key, applicability, and persistent stage data payload:
```sql
ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS stage_key VARCHAR(60);
ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS stage_name VARCHAR(120);
ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS is_mandatory BOOLEAN DEFAULT TRUE;
ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS is_applicable BOOLEAN DEFAULT TRUE;
ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS applicability_reason VARCHAR(255);
ALTER TABLE verification_stages ADD COLUMN IF NOT EXISTS stage_data TEXT;
CREATE INDEX IF NOT EXISTS idx_vs_case_key ON verification_stages(verification_case_id, stage_key);
```
