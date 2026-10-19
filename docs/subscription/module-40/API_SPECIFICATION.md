# Super Admin Cache API Specification — Module 40

### Base Path: `/api/v1/admin/cache`
**Security**: `@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'ADMIN')")`

---

### 1. Retrieve Live Cache Telemetry
- **Endpoint**: `GET /api/v1/admin/cache/metrics`
- **Response**: `200 OK`
```json
{
  "redisAvailable": true,
  "cacheHitCount": 1420,
  "cacheMissCount": 85,
  "hitRatio": 94.35,
  "cacheFallbackCount": 0,
  "invalidationCount": 14,
  "staleWritesSuppressedCount": 2,
  "redisErrorCount": 0,
  "currentGenerations": {
    "PLAN_CATALOG": 4,
    "PLAN_PRICING": 2,
    "SUBSCRIPTION_SUMMARY": 8,
    "ENTITLEMENTS": 12,
    "USAGE_SUMMARY": 1,
    "ORGANIZATION_BILLING": 3,
    "SUPER_ADMIN_SETTINGS": 1
  },
  "pendingInvalidationsCount": 0,
  "sampledAt": "2026-10-18T14:30:00"
}
```

---

### 2. Retrieve Cache Policy Catalog
- **Endpoint**: `GET /api/v1/admin/cache/policies`
- **Response**: `200 OK`
```json
[
  {
    "category": "PLAN_CATALOG",
    "keyPrefix": "hirr:billing:plans:v1",
    "ttlSeconds": 300,
    "staleWriteProtected": true,
    "failoverToAuthoritative": true,
    "tenantScoped": false,
    "invalidationTrigger": "Plan version publication, retirement, or commercial term update",
    "consistencyRequirement": "Bounded staleness with generation token invalidation",
    "purpose": "Public plan catalog and comparison pricing display"
  }
]
```

---

### 3. Evict & Refresh Public Plan Catalog
- **Endpoint**: `POST /api/v1/admin/cache/refresh/plans`
- **Response**: `200 OK`
```json
{
  "status": "SUCCESS",
  "message": "Published plan catalog cache invalidated and refreshed across all instances",
  "newGeneration": 5,
  "timestamp": "2026-10-18T14:30:15"
}
```

---

### 4. Invalidate Specific Cache Category
- **Endpoint**: `POST /api/v1/admin/cache/invalidate/{category}`
- **Path Parameter**: `category` (`PLAN_CATALOG`, `PLAN_PRICING`, `SUBSCRIPTION_SUMMARY`, `ENTITLEMENTS`, `ORGANIZATION_BILLING`)
- **Query Parameter**: `reason` (Optional description)
- **Response**: `200 OK`

---

### 5. Diagnostics & Audit Trail
- **Endpoint**: `GET /api/v1/admin/cache/diagnostics`
- **Response**: `200 OK` (includes Redis status, current generations, and top 20 invalidation audit events)

---

### 6. Reset Telemetry Counters
- **Endpoint**: `POST /api/v1/admin/cache/metrics/reset`
- **Response**: `200 OK`
