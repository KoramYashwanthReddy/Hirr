# Module 37: Cache & Analytics Read-Model Integration Report

## 1. Analytics & Caching Architecture Overview

Recruitment dashboards and reporting endpoints are read-heavy and computationally intensive. HirrApp employs a dual-optimization architecture:
1. **Pre-aggregated Read Models (Module 35):** `recruitment_analytics_daily_metrics` table asynchronously populated by `RecruitmentAnalyticsProjectionConsumer`.
2. **Cache-Aside Caching Layer (Module 36):** `RecruitmentCacheService` backed by Redis / in-memory cache with deterministic TTLs and automated event-driven invalidation.

```
[ Inbound Dashboard Request ] ──> `GET /api/recruiter/analytics?period=30d`
            │
            ▼
[ RecruitmentCacheService ]
            │
            ├── Cache HIT: Return cached `RecruitmentAnalyticsSummaryDto` (< 10ms)
            │
            └── Cache MISS:
                    │
                    ├── 1. Query Pre-Aggregated Read-Models & Canonical Tables
                    ├── 2. Compute Summary & Funnel Metrics
                    ├── 3. Write-Back to Cache with Jittered TTL (15m - 60m)
                    └── 4. Return DTO
```

---

## 2. Event-Driven Cache Invalidation Matrix

When core recruitment business entities change, stale analytics entries are proactively evicted:

| Triggering Domain Event | Invalidation Scope | Eviction Key Pattern | Verification Status |
|-------------------------|--------------------|----------------------|---------------------|
| `APPLICATION_STATUS_CHANGED` | Tenant Funnel & Summary | `hirr:recruitment:v1:tenant:{id}:summary:*` | **VERIFIED** |
| `INTERVIEW_SCHEDULED` | Tenant Interview Metrics | `hirr:recruitment:v1:tenant:{id}:interviews:*` | **VERIFIED** |
| `INTERVIEW_EVALUATION_SUBMITTED` | Turnaround Times | `hirr:recruitment:v1:tenant:{id}:durations:*` | **VERIFIED** |
| `OFFER_EXTENDED` / `ACCEPTED` | Offer Analytics | `hirr:recruitment:v1:tenant:{id}:offers:*` | **VERIFIED** |
| `RECRUITMENT_RECONCILE_REQUESTED` | All Tenant Metrics | `hirr:recruitment:v1:tenant:{id}:*` | **VERIFIED** |

