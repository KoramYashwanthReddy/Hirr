# Module 40 — Feature Flag System & Controlled Rollouts

## 1. Overview
The HirrApp feature flag system allows product and engineering teams to safely roll out, A/B test, and emergency-kill features without requiring code deployments or service restarts.

---

## 2. Feature Flag Model & Attributes

| Field | Type | Description |
|---|---|---|
| `flagKey` | String | Unique slug (e.g., `features.ai-matching-v2`) |
| `name` | String | Human readable display name |
| `category` | String | Functional domain (`Search & AI`, `Billing`, `Social`) |
| `owner` | String | Engineering or product owner email |
| `enabled` | boolean | Master activation toggle |
| `status` | String | Lifecycle state: `DISABLED`, `PILOT`, `ACTIVE`, `ARCHIVED` |
| `rolloutPercentage`| int | 0 to 100 percentage |
| `targetingScope` | String | `All Tenants`, `Specific Tenant`, `Beta Testers` |
| `version` | Long | Optimistic locking version number |

---

## 3. Deterministic Evaluation Algorithm

```java
if (status.equals("ARCHIVED")) return disabled("FLAG_ARCHIVED");
if (!enabled) return disabled("FLAG_DISABLED");

if (rolloutPercentage > 0 && rolloutPercentage < 100) {
    String seed = userId != null ? userId : (tenantId != null ? tenantId : "ANONYMOUS");
    int bucket = Math.abs((seed + ":" + flagKey).hashCode()) % 100;
    if (bucket < rolloutPercentage) {
        return enabled("ROLLOUT_MATCH");
    } else {
        return disabled("ROLLOUT_MISMATCH");
    }
}

return enabled("GLOBAL_ENABLED");
```

### Guarantees
- **Consistent User Experience:** An identical user ID will always map to the exact same bucket regardless of instance or request time.
- **Fail-Safe Defaults:** If a flag is not found, the service responds with `enabled = false` and reason `FLAG_NOT_FOUND`.
- **Zero RBAC Bypass:** Feature flags cannot be used to circumvent Spring Security authorization. Backend API endpoints remain strictly guarded by JWT roles.

---

## 4. API Endpoints

| Method | Path | Access | Description |
|---|---|---|---|
| `GET` | `/api/v1/admin/feature-flags` | `ADMIN`, `SUPER_ADMIN` | List all flags with filters and pagination |
| `GET` | `/api/v1/admin/feature-flags/{key}`| `ADMIN`, `SUPER_ADMIN` | Get flag metadata |
| `POST` | `/api/v1/admin/feature-flags` | `ADMIN`, `SUPER_ADMIN` | Create new flag |
| `PUT` | `/api/v1/admin/feature-flags/{key}`| `ADMIN`, `SUPER_ADMIN` | Update flag metadata |
| `PATCH`| `/api/v1/admin/feature-flags/{key}/toggle` | `ADMIN`, `SUPER_ADMIN` | Toggle enabled/disabled |
| `PATCH`| `/api/v1/admin/feature-flags/{key}/rollout`| `ADMIN`, `SUPER_ADMIN` | Update percentage (0-100) |
| `DELETE`| `/api/v1/admin/feature-flags/{key}`| `ADMIN`, `SUPER_ADMIN` | Archive flag |
| `POST` | `/api/v1/features/evaluate` | Public / Authenticated | Evaluate flag key for caller context |
