# Module 30 — Observability and Audit

## 1. Overview

Observability in Module 30 encompasses structured logging, Micrometer metrics, distributed tracing tags, and non-repudiable audit logging for policy decisions and override mutations.

---

## 2. Structured Metrics (Micrometer / Prometheus)

The policy subsystem registers the following metrics under the `hyrrapp.billing.policy` namespace:

| Metric Name | Type | Tags | Description |
| :--- | :--- | :--- | :--- |
| `policy.evaluation.requests` | Counter | `category`, `outcome`, `tenant_tier` | Total count of policy evaluations executed. |
| `policy.evaluation.latency` | Timer | `category`, `cache_hit` | Latency distribution of policy decisions. |
| `policy.overrides.active` | Gauge | `company_id`, `category` | Current count of active company policy overrides. |
| `policy.cache.hits` | Counter | `cache_name` | Number of policy evaluations resolved via Redis cache. |
| `policy.cache.misses` | Counter | `cache_name` | Number of evaluations requiring database evaluation. |
| `policy.cache.evictions` | Counter | `event_type` | Number of cache invalidation operations triggered by domain events. |

### Prometheus Alerting Thresholds
- **Policy Latency Degradation**: `histogram_quantile(0.99, rate(policy_evaluation_latency_seconds_bucket[5m])) > 0.05` (99th percentile exceeds 50ms).
- **High Dependency Failure Rate**: `rate(policy_evaluation_requests_total{outcome="DENIED_DEPENDENCY_FAILURE"}[5m]) > 1` (indicates upstream database or entitlement service outage).
- **Cache Eviction Spike**: Sudden unexpected volume of invalidation events indicating subscription flailing or webhook flooding.

---

## 3. Structured Logging Conventions

All logs emit machine-parseable JSON logs containing tenant and request context (MDC):

```json
{
  "timestamp": "2026-10-31T16:40:15.123Z",
  "level": "INFO",
  "logger": "com.hyrrapp.modules.billing.policy.service.impl.SubscriptionAwarePolicyServiceImpl",
  "message": "Policy evaluation completed",
  "companyId": "c8b3e648-52b8-4d55-8cb1-85db9a3528b1",
  "userId": "d748f3e2-8921-4f10-908a-2c49b6a12401",
  "policyCategory": "NOTIFICATION_ELIGIBILITY",
  "featureKey": "APPLICATION_PIPELINE",
  "outcome": "PERMITTED",
  "essentialBypass": false,
  "executionTimeMs": 1.2
}
```

When an evaluation is denied, the log level remains `INFO` (expected operational behavior), but includes the detailed `outcome` and `reason`. When an unexpected dependency error occurs, the logger logs `ERROR` with the full stack trace and increments the failure counter.

---

## 4. Audit Trail Integrity

### Audit Schema
```sql
CREATE TABLE IF NOT EXISTS company_policy_override_audits (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    override_id UUID NOT NULL,
    company_id UUID NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    feature_key VARCHAR(100) NOT NULL,
    policy_category VARCHAR(50) NOT NULL,
    action VARCHAR(20) NOT NULL, -- CREATED, UPDATED, DELETED
    previous_value JSONB,
    new_value JSONB,
    performed_by VARCHAR(100) NOT NULL,
    performed_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    reason TEXT
);
```

### Audit Invariants
1. **Atomic Insertion**: Every override change writes to `company_policy_override_audits` in the same database transaction as the entity mutation. If the audit fails to write, the mutation rolls back completely.
2. **Snapshot Captures**: Both previous and new states are stored as JSONB snapshots, allowing operators to see exact historical states over time.
3. **Immutability**: No API or application code exists to update or delete rows from the audit table.

