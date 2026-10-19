# DATABASE MIGRATION

## Module 16 — HirrApp Subscription Platform

---

## 1. Schema Changes (Section 56 in `src/main/resources/schema.sql`)

### 1.1 `billing_subscription_entitlements` Table
Persists active and historical plan entitlement assignments derived for subscriptions.

```sql
CREATE TABLE IF NOT EXISTS billing_subscription_entitlements (
    id BIGSERIAL PRIMARY KEY,
    subscription_id BIGINT NOT NULL REFERENCES subscriptions(id) ON DELETE CASCADE,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    plan_id BIGINT NOT NULL,
    plan_version_id BIGINT,
    feature_code VARCHAR(100) NOT NULL,
    feature_name VARCHAR(255) NOT NULL,
    value_type VARCHAR(32) NOT NULL DEFAULT 'BOOLEAN',
    boolean_value BOOLEAN,
    numeric_value BIGINT,
    source VARCHAR(32) NOT NULL DEFAULT 'PLAN',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    provisioned_operation_ref VARCHAR(255),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_sub_entitlement_feature UNIQUE (subscription_id, feature_code, source)
);

CREATE INDEX IF NOT EXISTS idx_sub_entitlement_account ON billing_subscription_entitlements(billing_account_id, status);
CREATE INDEX IF NOT EXISTS idx_sub_entitlement_lookup ON billing_subscription_entitlements(billing_account_id, feature_code, status);
CREATE INDEX IF NOT EXISTS idx_sub_entitlement_sub_id ON billing_subscription_entitlements(subscription_id);
CREATE INDEX IF NOT EXISTS idx_sub_entitlement_effective ON billing_subscription_entitlements(effective_to);
```

### 1.2 `billing_entitlement_overrides` Table
Persists manual administrative overrides and exceptions with separate audit metadata.

```sql
CREATE TABLE IF NOT EXISTS billing_entitlement_overrides (
    id BIGSERIAL PRIMARY KEY,
    billing_account_id BIGINT NOT NULL REFERENCES billing_accounts(id) ON DELETE CASCADE,
    feature_code VARCHAR(100) NOT NULL,
    feature_name VARCHAR(255) NOT NULL,
    value_type VARCHAR(32) NOT NULL DEFAULT 'BOOLEAN',
    boolean_value BOOLEAN,
    numeric_value BIGINT,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    reason VARCHAR(500) NOT NULL,
    created_by VARCHAR(255) NOT NULL,
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    effective_to TIMESTAMP WITHOUT TIME ZONE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_entitlement_override_lookup ON billing_entitlement_overrides(billing_account_id, feature_code, status);
CREATE INDEX IF NOT EXISTS idx_entitlement_override_account ON billing_entitlement_overrides(billing_account_id, status);
CREATE INDEX IF NOT EXISTS idx_entitlement_override_created ON billing_entitlement_overrides(created_at);
```

---

## 2. Integrity & Uniqueness Guarantees
- The unique constraint `uq_sub_entitlement_feature (subscription_id, feature_code, source)` guarantees that retried provisioning calls cannot create duplicate entitlement rows for the same subscription and feature.
- Foreign keys with `ON DELETE CASCADE` guarantee that deleting test subscriptions or billing accounts cleans up associated entitlement records cleanly.
- Optimistic locking via `@Version` (`version` column) prevents concurrent race conditions during entitlement updates.
