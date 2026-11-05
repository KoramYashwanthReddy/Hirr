# Notification Feature Flag Model & Domain Architecture

## 1. Executive Summary

Module 43 establishes a native, resilient, multi-tenant progressive delivery and feature flag framework for HirrApp's Notification & Email microservices architecture. The system decouples software deployment from runtime feature enablement, providing deterministic progressive rollouts, tenant-isolated beta testing, emergency operational kill switches, and strict compliance audit trails without introducing external vendor lock-in or additional network hops in critical delivery paths.

---

## 2. Domain Entities & Schema Design

### 2.1 NotificationFeatureFlagEntity (`notification_feature_flags`)
Represents the global feature flag definition and canonical baseline state.

```sql
CREATE TABLE IF NOT EXISTS notification_feature_flags (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(100) NOT NULL UNIQUE,
    name VARCHAR(200) NOT NULL,
    description TEXT,
    category VARCHAR(50) NOT NULL,       -- RELEASE, OPERATIONAL_KILL_SWITCH, TENANT_TARGETED, PERCENTAGE_ROLLOUT
    status VARCHAR(50) NOT NULL,         -- DRAFT, ACTIVE, DISABLED, EXPIRED, ARCHIVED
    enabled_by_default BOOLEAN NOT NULL DEFAULT FALSE,
    rollout_percentage INT NOT NULL DEFAULT 0,
    emergency_disabled BOOLEAN NOT NULL DEFAULT FALSE,
    expires_at TIMESTAMP WITH TIME ZONE,
    created_by VARCHAR(100) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    version BIGINT NOT NULL DEFAULT 0
);
```

### 2.2 NotificationTenantOverrideEntity (`notification_tenant_flag_overrides`)
Captures targeted per-tenant overrides to enable or suppress specific features independently of global status or percentage buckets.

```sql
CREATE TABLE IF NOT EXISTS notification_tenant_flag_overrides (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(100) NOT NULL,
    tenant_id VARCHAR(100) NOT NULL,
    enabled BOOLEAN NOT NULL,
    reason TEXT,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_tenant_flag_override UNIQUE (flag_key, tenant_id)
);
```

### 2.3 NotificationFeatureFlagAuditEntity (`notification_feature_flag_audits`)
Stores immutable records of all flag lifecycle transitions, percentage adjustments, and emergency interventions.

```sql
CREATE TABLE IF NOT EXISTS notification_feature_flag_audits (
    id BIGSERIAL PRIMARY KEY,
    flag_key VARCHAR(100) NOT NULL,
    action VARCHAR(50) NOT NULL,         -- CREATE, UPDATE, EMERGENCY_DISABLE, RESTORE, TENANT_OVERRIDE_SET, etc.
    changed_by VARCHAR(100) NOT NULL,
    reason TEXT,
    old_state TEXT,
    new_state TEXT,
    timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);
```

---

## 3. Flag Classification & Taxonomy

| Category | Primary Purpose | Evaluation Mechanism | Risk Profile |
| :--- | :--- | :--- | :--- |
| `RELEASE` | Gating unreleased notification enhancements during dark launches | Global boolean with optional expiry | Low |
| `OPERATIONAL_KILL_SWITCH` | Instant shed of high-load notification channels (e.g., Webhook, WebSocket) | Bypasses all overrides when active | Critical / High |
| `TENANT_TARGETED` | Early access, VIP tiers, or tenant-specific policy opt-in/opt-out | Tenant override map resolution | Medium |
| `PERCENTAGE_ROLLOUT` | Canary progression across enterprise tenant populations | Deterministic SHA-256 cohort hashing (0-99) | Low / Medium |

---

## 4. Evaluation Precedence Engine

The evaluation engine adheres to a non-negotiable precedence hierarchy:

```
                  ┌─────────────────────────────────────┐
                  │ Request: evaluate(flagKey, tenantId) │
                  └──────────────────┬──────────────────┘
                                     │
                                     ▼
                    ┌─────────────────────────────────┐
                    │  Flag exists in Cache/Database? │──[No]──► Fallback Default (Disabled)
                    └────────────────┬────────────────┘
                                     │ [Yes]
                                     ▼
                    ┌─────────────────────────────────┐
                    │  Status == ACTIVE?              │──[No]──► Disabled (INACTIVE_STATUS)
                    └────────────────┬────────────────┘
                                     │ [Yes]
                                     ▼
                    ┌─────────────────────────────────┐
                    │  Is Flag Expired? (now > expiry) │──[Yes]─► Disabled (FLAG_EXPIRED)
                    └────────────────┬────────────────┘
                                     │ [No]
                                     ▼
                    ┌─────────────────────────────────┐
                    │ Emergency Kill Switch Active?   │──[Yes]─► Disabled (EMERGENCY_KILL_SWITCH)
                    └────────────────┬────────────────┘
                                     │ [No]
                                     ▼
                    ┌─────────────────────────────────┐
                    │ Tenant Override Exists?          │──[Yes]─► Returns Override Value
                    └────────────────┬────────────────┘
                                     │ [No]
                                     ▼
                    ┌─────────────────────────────────┐
                    │ Category == PERCENTAGE_ROLLOUT? │──[Yes]─► SHA-256 Hash Cohort Bucket < Rollout %
                    └────────────────┬────────────────┘
                                     │ [No]
                                     ▼
                    ┌─────────────────────────────────┐
                    │ Return Global enabledByDefault  │
                    └─────────────────────────────────┘
```

---

## 5. Caching & Performance SLA

1. **Read Path (< 1 ms latency)**:
   - Evaluated flags are served from an in-memory thread-safe `ConcurrentHashMap`.
   - Tenant overrides are pre-loaded in memory for ultra-fast multi-tenant dispatch.
2. **Invalidation Policy**:
   - Write operations (update, percentage change, emergency kill switch, tenant override) invalidate the cache instantly.
   - Background re-population occurs lazily or immediately upon mutation.
3. **Optimistic Locking**:
   - Concurrency conflicts during simultaneous admin mutations are prevented via `@Version` on `NotificationFeatureFlagEntity`.

