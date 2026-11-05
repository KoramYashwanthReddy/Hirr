# Module 37 — Super Admin Cache Operations

## 1. Overview

Super Administrators require real-time visibility into cache performance, the ability to inspect registered policies, and safe mechanisms to execute targeted cache evictions and retry failed invalidations.

This document describes the administrative REST API and UI operational workflows.

---

## 2. Super Admin REST API Specification

All endpoints are mapped to both `/api/v1/admin/cache/distributed` and `/api/super-admin/cache/distributed` and require `ROLE_SUPER_ADMIN`.

| HTTP Method | Endpoint | Description | Request Body / Params | Response |
|:---|:---|:---|:---|:---|
| `GET` | `/metrics` | Comprehensive Redis and cache cluster telemetry | None | `DistributedCacheMetricsDto` |
| `GET` | `/policies` | List all registered cache policies | None | `List<DistributedCachePolicyDto>` |
| `POST` | `/evict` | Execute targeted cache eviction | `TargetedEvictionRequest` | Operation summary JSON |
| `GET` | `/invalidations/failures` | Retrieve unresolved failed invalidation events | None | `List<CacheInvalidationEventDto>` |
| `GET` | `/invalidations/recent` | Retrieve 100 most recent invalidation events | None | `List<CacheInvalidationEventDto>` |
| `POST` | `/invalidations/{id}/retry` | Retry a specific failed invalidation | Path variable `id` | `CacheInvalidationEventDto` |
| `POST` | `/invalidations/retry-all` | Bulk retry eligible failed invalidations | Param `maxRetries` (default 3) | `{"status": "SUCCESS", "retriedCount": N}` |
| `POST` | `/policies/{ns}/status` | Enable or disable a cache namespace | Param `status` (`ACTIVE`/`DISABLED`) | `DistributedCachePolicyDto` |
| `GET` | `/outage-policies` | Retrieve deterministic outage fallback matrix | None | `Map<String, String>` |

---

## 3. Targeted Eviction Safeguards

Administrative evictions require strict guardrails to prevent accidental operational outages:

```mermaid
flowchart TD
    Admin[Super Admin Request] --> CheckReason{Justification Reason >= 5 chars?}
    CheckReason -- NO --> RejectReason[400 Bad Request: Reason required]
    CheckReason -- YES --> CheckNS{Namespace in Policy Registry?}
    CheckNS -- NO --> RejectNS[400 Bad Request: Unknown namespace]
    CheckNS -- YES --> CheckEligible{Policy is Eviction Eligible?}
    CheckEligible -- NO --> RejectEligible[409 Conflict: Namespace protected]
    CheckEligible -- YES --> CheckPattern{Contains Global Wildcard * or hirr:* ?}
    CheckPattern -- YES --> RewritePattern[Safely rewrite pattern to namespace prefix]
    CheckPattern -- NO --> CheckDryRun{Is Dry Run Mode?}
    RewritePattern --> CheckDryRun
    CheckDryRun -- YES --> LogDryRun[Log audit record & return without deleting]
    CheckDryRun -- NO --> ExecuteEviction[Execute non-blocking deletePattern in Redis]
```

---

## 4. Super Admin UI Dashboard

Located at `frontend/app/superadmin/cache/`:
- **KPI Bar**: Real-time Redis connectivity, hit ratio, total requests, stale-writes suppressed, PostgreSQL fallbacks, and invalidation operations.
- **Policies Registry**: Authoritative policies table showing namespace, service, domain, canonical table, TTLs, jitter, negative caching, tenant isolation, and quick-action buttons.
- **Eviction Modal**: Dialog with mandatory justification input, tenant ID filter, pattern input, and dry-run toggle.
- **Failures Explorer**: Interactive table of failed invalidation events with one-click individual retry and bulk retry.

