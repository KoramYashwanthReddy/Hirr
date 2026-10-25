# RESILIENCE FALLBACK AND DEGRADED OPERATION POLICY
## Business Correctness, Data Freshness, and Security Invariants for Fallback Execution

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 25 of 50  
**Status:** PASS  

---

## 1. Fallback Core Principles

A fallback is an alternative execution path triggered when a dependency call times out, trips a circuit breaker, or saturates a bulkhead. In HirrApp, fallbacks must strictly adhere to the **Principle of Business Truth**:
1. **Never Fabricate Mutating State:** A failed write must never be reported as a success.
2. **Never Return Fake Security Clearances:** Auth and authorization failures must never fail open.
3. **Never Fake Financial Operations:** Billing and subscription entitlements must never fabricate approval.
4. **Degradation Permitted Only for Non-Critical Reads:** Recommendations, search enrichments, and auxiliary counts may return safe defaults or cached values.

---

## 2. Domain Fallback Classification

| Domain & Action | Fallback Permitted? | Fallback Behavior | Business Truth & Safety Analysis |
|---|---|---|---|
| **Billing: Charge Card** | **STRICTLY NO** | Throw 503 / `CircuitBreakerOpenException` | Preventing billing fraud or phantom subscription activation |
| **Auth: Token Validation** | **STRICTLY NO** | Throw 401 Unauthorized | Preventing unauthorized privilege escalation |
| **Job Application Submission** | **STRICTLY NO** | Throw 503 Service Unavailable | Candidate must know application was not accepted |
| **Interview Scheduling** | **STRICTLY NO** | Throw 503 Service Unavailable | Preventing double-booking or missed interviews |
| **Job Recommendations** | **YES** | Return cached popular jobs or empty list | Non-critical read; UI gracefully renders popular jobs |
| **Candidate Search** | **YES** | Fall back to indexed database query | Slight performance degradation, functional availability |
| **Notification Dispatch** | **YES** | Defer event to Transactional Outbox | Durable delivery guaranteed via eventual consistency |
| **User Profile Enrichment** | **YES** | Return base user entity with missing metadata flag | Profile renders; avatar/tags show default placeholders |

---

## 3. Fallback Execution in Code

In `ResilientInternalExecutor.java`:
```java
try {
    return circuitBreaker.execute(() ->
        bulkhead.execute(() ->
            retryPolicy.executeWithRetry(caller, targetService, method, hasIdempotencyKey, supplier, metrics)
        )
    );
} catch (CircuitBreakerOpenException | BulkheadFullException ex) {
    if (fallback != null) {
        log.info("{} for '{}'. Invoking fallback for call from '{}'.", 
            ex.getClass().getSimpleName(), targetService, caller);
        return fallback.get();
    }
    throw ex;
}
```
