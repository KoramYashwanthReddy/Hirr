# Module 37: Notification Redis Capacity, Operations & Monitoring

## 1. Connection Pool & Sizing Architecture
The notification service utilizes a pooled Lettuce configuration managed via Apache Commons Pool 2:

```yaml
spring:
  data:
    redis:
      lettuce:
        pool:
          max-active: ${REDIS_POOL_MAX_ACTIVE:16}
          max-idle: ${REDIS_POOL_MAX_IDLE:8}
          min-idle: ${REDIS_POOL_MIN_IDLE:2}
          max-wait: ${REDIS_POOL_MAX_WAIT_MS:2000ms}
        shutdown-timeout: 2000ms
```

### Sizing Calculation per Instance:
- **Baseline Idle Connections**: 2–8 connections per service replica.
- **Peak Burst Active**: 16 connections per replica.
- **Cluster Aggregate**: For 5 notification service pods, aggregate maximum pool footprint is $5 \times 16 = 80$ connections, well below typical Redis server `maxclients 10000` limits.
- **Command Timeout**: 2000ms. Prevents threads from hanging on sluggish network routes.

---

## 2. Memory & Eviction Policy Recommendations
- **Recommended Eviction Policy**: `volatile-lru`
  - Ensures keys with explicit TTLs (preferences, unread counts, dedup tokens) are evicted first under memory pressure.
  - Keys without TTL (if any coordination keys exist) are safeguarded against premature eviction.
- **Destructive Command Restrictions**:
  - `FLUSHALL`, `FLUSHDB`, and `KEYS *` are strictly prohibited in production runbooks.
  - Pattern matching for targeted invalidations uses Redis `SCAN` or precise namespace keys.

---

## 3. Observability & Operational Endpoints

### Actuator & Micrometer Metrics:
- `hyrrapp_notification_cache_hits_total{cache="PREFERENCES|UNREAD_COUNT"}`
- `hyrrapp_notification_cache_misses_total{cache="PREFERENCES|UNREAD_COUNT"}`
- `hyrrapp_notification_cache_errors_total{cache="...", operation="GET|SET|DELETE"}`
- `hyrrapp_notification_lock_acquisitions_total{domain="SCHEDULER|WORKFLOW", result="SUCCESS|FAILED"}`

### Admin REST Management Endpoints:
- `GET /api/admin/observability/cache/stats`: Returns JSON summary containing cache hits, misses, hit ratio percentage, evictions, errors, and Redis connectivity.
- `POST /api/admin/observability/cache/evict?userId=101&tenantId=2001&target=ALL`: On-demand administrative cache eviction.
- `GET /api/admin/observability/cache/lock-status?domain=scheduler&resourceId=sweep`: Real-time inspection of distributed lock lease status.

