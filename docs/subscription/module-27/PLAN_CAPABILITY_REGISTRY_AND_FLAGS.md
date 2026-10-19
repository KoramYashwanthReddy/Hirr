# MODULE 27: PLAN CAPABILITY REGISTRY & FEATURE FLAGS

## 1. Plan Capability Registry Architecture

Plan capabilities define which features and limits are granted to a specific plan version.

### 1.1 Data Model
Mapped via `PlanCapabilityEntity` to table `billing_plan_capabilities`:
* `id` (BIGINT PRIMARY KEY)
* `plan_id` (BIGINT NOT NULL)
* `plan_version_id` (BIGINT)
* `feature_code` (VARCHAR(100) NOT NULL)
* `feature_name` (VARCHAR(150))
* `value_type` (`BOOLEAN`, `NUMERIC`, `UNLIMITED`)
* `boolean_value` (BOOLEAN)
* `numeric_limit` (BIGINT, -1 for unlimited)
* `is_included` (BOOLEAN NOT NULL DEFAULT TRUE)
* `status` (`DRAFT`, `ACTIVE`, `DEPRECATED`, `DISABLED`, `RETIRED`)
* `version` (Optimistic locking)

Unique constraint: `(plan_version_id, feature_code)`.

### 1.2 Version Immutability
To protect subscribers and financial integrity:
* When a plan version is `PUBLISHED`, its capabilities are frozen.
* Any call to `upsertPlanCapability` or `deletePlanCapability` on a published version throws `PlanVersionImmutableException`.
* To alter capabilities for future subscribers, an administrator clones or creates a new `DRAFT` plan version.

---

## 2. Feature Flags Integration

The operational feature flag engine (`com.hyrrapp.modules.featureflag`) provides:
* **Global application scope**: Default enabled/disabled flag status.
* **Environment scope**: Environment-specific overrides (development, staging, production).
* **Company scope**: Company-level flag overrides.
* **Percentage rollout**: Deterministic Murmur3/consistent hashing on entity keys.
* **Emergency kill-switch**: Immediate runtime disablement via `emergencyDisableFeature`.

---

## 3. Fail-Safe and Security Principles

1. **Entitlement Separation**: An operational flag set to `enabled=true` never confers plan entitlement to a user or company whose plan excludes that feature.
2. **Operational Shutdown**: When a feature is disabled operationally (or kill-switch is active), all tenant subscriptions are denied access regardless of plan tier.
3. **Audit History**: All changes to capabilities, dependencies, and emergency kill switches are recorded in `billing_feature_audit_events`.
