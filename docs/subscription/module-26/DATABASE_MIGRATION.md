# Module 26: Database Migration & Schema Changes

## 1. Schema Extensions (Section 66)

The migration is defined in Section 66 of `src/main/resources/schema.sql`.

### 1.1 `billing_entitlement_definitions`
```sql
CREATE TABLE IF NOT EXISTS billing_entitlement_definitions (
    id BIGSERIAL PRIMARY KEY,
    feature_code VARCHAR(100) NOT NULL UNIQUE,
    feature_name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    category VARCHAR(50) NOT NULL,
    value_type VARCHAR(30) NOT NULL,
    default_boolean BOOLEAN,
    default_numeric BIGINT,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ent_def_code ON billing_entitlement_definitions (feature_code);
CREATE INDEX IF NOT EXISTS idx_ent_def_cat_active ON billing_entitlement_definitions (category, is_active);
```

### 1.2 `billing_entitlement_evaluations`
```sql
CREATE TABLE IF NOT EXISTS billing_entitlement_evaluations (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    subscription_id BIGINT,
    feature_code VARCHAR(100) NOT NULL,
    actor_id BIGINT,
    decision VARCHAR(20) NOT NULL,
    reason_code VARCHAR(50) NOT NULL,
    effective_value VARCHAR(100),
    current_usage BIGINT,
    evaluated_limit BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ent_eval_account_feature ON billing_entitlement_evaluations (billing_account_id, feature_code, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ent_eval_created_at ON billing_entitlement_evaluations (created_at DESC);
```

### 1.3 Baseline Catalog Seeding
Includes standard definition seeding for:
- `JOB_POSTINGS`
- `RECRUITER_SEATS`
- `RESUME_EXPORTS`
- `CANDIDATE_SEARCH`
- `AI_MATCHING`
- `ADVANCED_ANALYTICS`
- `CUSTOM_BRANDING`
- `API_ACCESS`
- `DEDICATED_SUPPORT`
- `AUTOMATION_WORKFLOWS`
- `RESUME_PARSING`
