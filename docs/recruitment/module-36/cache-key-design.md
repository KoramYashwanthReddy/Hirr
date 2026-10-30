# Cache Key Design and Tenant Isolation

## 1. Key Naming Convention

All recruitment cache keys conform to a strict versioned, tenant-isolated schema:

```
hirr:recruitment:v1:tenant:{tenantId}:{resource}:{parameters}
```

### Component Breakdown
1. **Namespace**: `hirr:recruitment:v1` — Ensures unambiguous routing and smooth representation versioning.
2. **Tenant Boundary**: `:tenant:{tenantId}:` — Guarantees tenant data cannot bleed into another tenant's cache.
3. **Resource Domain**: `:summary`, `:funnel`, `:operations`, `:durations`, `:job`.
4. **Dimensions**: Explicit query dimensions (period, jobId, date range).

## 2. Standard Key Formats

- **Recruiter Quick Summary**:
  `hirr:recruitment:v1:tenant:100:summary:30d`
- **Funnel Analytics**:
  `hirr:recruitment:v1:tenant:100:funnel:all_jobs:2026-01-01:2026-01-31`
- **Requisition-Specific Funnel**:
  `hirr:recruitment:v1:tenant:100:funnel:job:55:2026-01-01:2026-01-31`
- **Operational Metrics**:
  `hirr:recruitment:v1:tenant:100:operations`
- **Duration Milestones**:
  `hirr:recruitment:v1:tenant:100:durations:2026-01-01:2026-01-31`

## 3. Security Invariant
`RecruitmentCacheKeyService` strictly rejects `null` or non-positive tenant IDs (`tenantId <= 0`) with `IllegalArgumentException`, preventing accidental creation of global keys for tenant-scoped operations.

