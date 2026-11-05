# Module 30 — Cache Consistency and Invalidation

## 1. Objectives & Performance Requirements

Evaluating a policy decision across five tiers involves multiple database lookups (companies, subscriptions, plans, plan versions, feature sets, company overrides, user consent preferences, and quiet hour schedules). Performing these queries synchronously on every single notification dispatch or candidate list render would introduce unacceptable database load.

Module 30 leverages Redis caching to achieve:
- **Sub-millisecond Policy Decisions**: Cached lookups resolve in `< 1.5ms`.
- **Cache Invalidation Correctness**: Zero tolerance for stale permissions when an administrator modifies an override or a subscription lapses.
- **Fail-Safe Degraded Operation**: When Redis is unavailable, the system safely falls back to direct database evaluation without dropping requests.

---

## 2. Key Space Architecture & Namespacing

Cache keys are strictly namespaced by tenant (`companyId`) to support atomic tenant-level eviction:

```
policy:eligibility:{companyId}
policy:eval:{companyId}:{category}:{featureKey}:{userId}
policy:eval:{companyId}:{category}:{featureKey}:anonymous
```

### Key Specifications

| Key Pattern | Data Stored | TTL | Invalidation Trigger |
| :--- | :--- | :--- | :--- |
| `policy:eligibility:{companyId}` | Serialized `CompanyEligibilitySummaryDto` (JSON) | 10 minutes | Subscription state change event, plan upgrade/downgrade, or company override update. |
| `policy:eval:{companyId}:{category}:{featureKey}:{userId}` | Serialized `PolicyEvaluationResult` (JSON) | 10 minutes | Subscription state change event, override change, or user preference update. |
| `policy:overrides:{companyId}` | List of `CompanyPolicyOverrideDto` | 15 minutes | Create, update, or delete of an override record for that company. |

---

## 3. Invalidation Patterns & Trigger Matrix

```mermaid
flowchart TD
    subgraph Triggers ["Mutation Triggers"]
        T1["Subscription State Event (M26/M29)"]
        T2["Admin Sets Company Override (M30 API)"]
        T3["Admin Deletes Override (M30 API)"]
        T4["User Updates Quiet Hours (M23 API)"]
    end

    subgraph InvalidationEngine ["Cache Invalidation Engine"]
        INV_TENANT["Evict policy:eligibility:{companyId}"]
        INV_EVALS["Evict policy:eval:{companyId}:*"]
        INV_USER["Evict policy:eval:{companyId}:*:*:{userId}"]
    end

    subgraph Storage ["Redis Cluster"]
        CACHE[("Redis Key Space")]
    end

    T1 --> INV_TENANT & INV_EVALS
    T2 --> INV_TENANT & INV_EVALS
    T3 --> INV_TENANT & INV_EVALS
    T4 --> INV_USER

    INV_TENANT --> CACHE
    INV_EVALS --> CACHE
    INV_USER --> CACHE
```

---

## 4. Cache Mutation & Atomic Eviction

Whenever a company override is created, updated, or removed via `SubscriptionPolicyController`, eviction occurs immediately after the database transaction commits:

```java
@Transactional
public CompanyPolicyOverrideDto setCompanyOverride(UUID companyId, CompanyPolicyOverrideRequest request) {
    // 1. Verify entitlement & persist entity
    CompanyPolicyOverrideEntity entity = persistOverride(companyId, request);

    // 2. Persist audit log
    auditRepository.save(buildAuditRecord(entity, "CREATED_OR_UPDATED"));

    // 3. Invalidate Redis Cache synchronously
    evictCompanyPolicyCache(companyId);

    return mapToDto(entity);
}

private void evictCompanyPolicyCache(UUID companyId) {
    try {
        redisTemplate.delete("policy:eligibility:" + companyId);
        Set<String> keys = redisTemplate.keys("policy:eval:" + companyId + ":*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }
    } catch (Exception ex) {
        log.warn("Failed to evict Redis cache for company {}: {}", companyId, ex.getMessage());
    }
}
```

---

## 5. Drift Prevention & TTL Bounds

To guard against missed events or distributed race conditions:
1. **Explicit 10-Minute TTL**: No policy result is cached longer than 600 seconds. Even if an outbox event is delayed during extreme network partitioning, drift is bounded to 10 minutes.
2. **Read-Through Refresh**: If a key expires, the subsequent evaluation re-queries PostgreSQL, executes the 5-tier evaluation ladder, and stores the fresh result in Redis.
3. **Database Precedence**: Direct API queries for override administration bypass the cache entirely, querying PostgreSQL with read-committed isolation.

