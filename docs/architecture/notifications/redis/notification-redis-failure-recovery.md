# Module 37: Notification Redis Failure Handling & Recovery Runbook

## 1. Failure Mode Taxonomy & Policies

| Failure Mode | Root Cause | Operation Affected | System Behavior & Mitigation | Recovery Action |
|---|---|---|---|---|
| **Connection Refused** | Redis daemon down or network unreachable | Cache Read (`GET`) | Treated as Cache Miss; queries PostgreSQL directly | Auto-reconnects when Redis starts; populates cache |
| **Command Timeout** | Slow queries, Redis saturation, GC pause | Cache Write (`SET`) | Non-blocking catch in `NotificationCacheService`; logs throttled warning | Next write succeeds; TTL expires stale entries |
| **Connection Pool Exhausted** | Traffic surge exceeding max connections | Rate Limit (`INCRBY`) | Falls back to `BoundedNotificationLocalRateLimiter` | Releases connections; pool drains automatically |
| **Cluster Node Failover** | Master switchover in Redis Sentinel/Cluster | Distributed Lock | `acquireLock` fails closed (returns not acquired); skips tick | Lock re-acquired on new master on next tick |
| **Key Eviction Pressure** | Maxmemory reached with LRU policy | Preference Cache | Keys evicted; next read transparently refreshes from DB | Increase Redis memory or tune eviction policy |

---

## 2. Warning Log Throttling & Anti-Log-Flooding
Previously, intermittent Redis connectivity issues caused log flooding on every HTTP request.
To protect logging infrastructure and disk I/O, warning throttling is active on:
- `NotificationRateLimiter`
- `NotificationCacheService`
- `NotificationDistributedLockService`

```java
long now = System.currentTimeMillis();
long last = lastWarnEpochMs.get();
if (now - last > 30_000 && lastWarnEpochMs.compareAndSet(last, now)) {
    log.warn("Redis operation [{}] failed for key [{}]: {}. (Throttled for 30s)", op, key, ex.getMessage());
}
```
**Outcome**: Operators receive one clear warning every 30 seconds rather than thousands of duplicate lines per second.

---

## 3. Post-Outage Recovery Verification
When Redis connectivity is restored after an outage:
1. Lettuce's `autoReconnect: true` re-establishes the TCP socket connection without restarting the Spring Boot JVM.
2. `NotificationDeliveryHealthIndicator` probes Redis ping and transitions `redisConnectivity` from `DEGRADED` to `UP`.
3. Subsequent `getCachedPreferences` and `getCachedUnreadCount` calls repopulate Redis cache keys from PostgreSQL.
4. Distributed scheduler locks resume normal cluster-wide mutual exclusion.
5. Rate limiting automatically switches back from local bounded in-memory limiters to centralized Redis Lua scripts.

