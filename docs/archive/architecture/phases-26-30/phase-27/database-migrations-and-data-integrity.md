# HirrApp Module 27 — Database Migrations & Data Integrity

## 1. Relational Schema & Table Definitions

Module 27 maintains strict data integrity across PostgreSQL port 5432. All tables feature foreign key constraints, unique indexes, and optimistic locking fields.

```sql
-- 1. Canonical Feature Catalog
CREATE TABLE IF NOT EXISTS billing_feature_catalog (
    id BIGSERIAL PRIMARY KEY,
    feature_key VARCHAR(100) NOT NULL,
    display_name VARCHAR(150) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL,
    classification VARCHAR(50) NOT NULL DEFAULT 'SUBSCRIPTION_CONTROLLED',
    entitlement_type VARCHAR(50) NOT NULL DEFAULT 'BOOLEAN',
    audience VARCHAR(30) NOT NULL DEFAULT 'COMPANY',
    config_schema_json TEXT,
    default_config_json TEXT,
    supported_plans_json TEXT,
    dependencies_json TEXT,
    incompatibilities_json TEXT,
    usage_metric_key VARCHAR(100),
    usage_metric_unit VARCHAR(50),
    is_mandatory BOOLEAN NOT NULL DEFAULT FALSE,
    schema_version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_feature_catalog_key UNIQUE (feature_key)
);

CREATE INDEX IF NOT EXISTS idx_feature_catalog_category ON billing_feature_catalog(category);
CREATE INDEX IF NOT EXISTS idx_feature_catalog_audience ON billing_feature_catalog(audience);
CREATE INDEX IF NOT EXISTS idx_feature_catalog_status ON billing_feature_catalog(status);

-- 2. Plan Version Governance
CREATE TABLE IF NOT EXISTS billing_plan_versions (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES billing_subscription_plans(id) ON DELETE CASCADE,
    version_number INT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    effective_from TIMESTAMP,
    published_by VARCHAR(100),
    change_notes TEXT,
    version_diff_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_plan_version_number UNIQUE (plan_id, version_number)
);

-- 3. Plan Capabilities (Entitlements assigned to a plan or plan version)
CREATE TABLE IF NOT EXISTS billing_plan_capabilities (
    id BIGSERIAL PRIMARY KEY,
    plan_id BIGINT NOT NULL REFERENCES billing_subscription_plans(id) ON DELETE CASCADE,
    plan_version_id BIGINT REFERENCES billing_plan_versions(id) ON DELETE SET NULL,
    feature_code VARCHAR(100) NOT NULL,
    feature_name VARCHAR(150),
    value_type VARCHAR(30) NOT NULL DEFAULT 'BOOLEAN',
    boolean_value BOOLEAN,
    numeric_limit BIGINT,
    is_unlimited BOOLEAN NOT NULL DEFAULT FALSE,
    config_json TEXT,
    is_included BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(30) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_plan_cap_version_feature UNIQUE (plan_version_id, feature_code)
);

CREATE INDEX IF NOT EXISTS idx_plan_cap_plan_version ON billing_plan_capabilities(plan_version_id, status);
CREATE INDEX IF NOT EXISTS idx_plan_cap_plan ON billing_plan_capabilities(plan_id, status);
CREATE INDEX IF NOT EXISTS idx_plan_cap_feature_code ON billing_plan_capabilities(feature_code);
```

---

## 2. Seed Data & Initialization Strategy

Module 27 includes `RecruitmentFeatureCatalogInitializer` which executes on application startup via `ApplicationRunner`. It scans `billing_feature_catalog` and seeds the 8 canonical recruitment features (`APPLICATION_PIPELINE`, `ADVANCED_SCREENING`, `INTERVIEW_SCHEDULING`, `INTERVIEW_EVALUATION_SCORECARDS`, `HIRING_DECISION_WORKFLOW`, `OFFER_MANAGEMENT`, `CANDIDATE_RECRUITER_MESSAGING`, `RECRUITMENT_ANALYTICS`) idempotently using `registerOrUpdateFeature`.

---

## 3. Optimistic Concurrency & Data Integrity Controls

1. **Optimistic Locking:** Both `billing_plan_versions` and `billing_plan_capabilities` incorporate `@Version private Long version = 0L;`. Concurrent administrative modifications trigger Spring Data JPA `OptimisticLockingFailureException`, preventing lost update anomalies.
2. **Transactional Boundaries:** All configuration save and publishing operations execute under `@Transactional(rollbackFor = Exception.class)`, ensuring atomicity across capability inserts, diff generation, audit records, and version status updates.

