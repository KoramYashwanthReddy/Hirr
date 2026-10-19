# MODULE 27: FEATURE FLAGS & PLAN CAPABILITY REGISTRY — DATABASE MIGRATION

## 1. Schema Changes (Section 67 in `src/main/resources/schema.sql`)

### 1.1 `billing_plan_capabilities`
Stores explicit capability declarations tied to plan versions:
```sql
CREATE TABLE IF NOT EXISTS billing_plan_capabilities (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    feature_code VARCHAR(100) NOT NULL,
    feature_name VARCHAR(150),
    value_type VARCHAR(30) NOT NULL DEFAULT 'BOOLEAN',
    boolean_value BOOLEAN,
    numeric_limit BIGINT,
    is_included BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_plan_cap_version_feature UNIQUE (plan_version_id, feature_code)
);
```

### 1.2 `billing_feature_dependencies`
Enforces directed prerequisite graphs:
```sql
CREATE TABLE IF NOT EXISTS billing_feature_dependencies (
    id BIGSERIAL PRIMARY KEY,
    feature_code VARCHAR(100) NOT NULL,
    depends_on_feature_code VARCHAR(100) NOT NULL,
    dependency_type VARCHAR(50) NOT NULL DEFAULT 'REQUIRED',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_feature_dep UNIQUE (feature_code, depends_on_feature_code)
);
```

### 1.3 `billing_feature_audit_events`
Immutable record of all administrative feature actions:
```sql
CREATE TABLE IF NOT EXISTS billing_feature_audit_events (
    id BIGSERIAL PRIMARY KEY,
    feature_key VARCHAR(100) NOT NULL,
    action VARCHAR(50) NOT NULL,
    target_type VARCHAR(50) NOT NULL,
    target_id VARCHAR(100),
    actor_email VARCHAR(150) NOT NULL,
    reason VARCHAR(500),
    previous_state_json TEXT,
    new_state_json TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);
```

---

## 2. Seed Data
Standard prerequisite dependencies were seeded:
* `ADVANCED_ANALYTICS` requires `JOB_POSTINGS`
* `AUTOMATION_WORKFLOWS` requires `JOB_POSTINGS`
* `AI_MATCHING` requires `CANDIDATE_SEARCH`
