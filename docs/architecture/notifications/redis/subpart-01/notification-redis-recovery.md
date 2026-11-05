# Redis Architecture & Post-Disaster Cache Recovery

## 1. Overview & Recovery Context

When the primary database is restored to a prior point-in-time $T_{restore}$, ephemeral and cached state in Redis can become inconsistent with PostgreSQL truth:
1. User unread notification counts in Redis may include notifications that no longer exist in the restored database.
2. User preferences in cache may reflect updates made between $T_{restore}$ and failure time.
3. Stale distributed locks may prevent scheduled jobs or workers from claiming work.
4. Rate-limiting token buckets may enforce stale throttling on resumed tenants.

```mermaid
graph TD
    A[PostgreSQL Restored to Point-in-Time T] --> B(Notification Cache Reconstruction Service)
    B -->|Strictly Scoped Key Eviction<br/>Zero FLUSHALL / FLUSHDB| C[(Redis Cluster)]
    C -.->|Deleted| D[notif:unread:*]
    C -.->|Deleted| E[notif:pref:*]
    C -.->|Deleted| F[notif:lock:*]
    B -->|Requery Authoritative DB| A
    B -->|Warm Badges| C
```

---

## 2. The Strict Zero-FLUSHALL / Zero-FLUSHDB Invariant

In shared enterprise Redis deployments hosting multiple microservices (e.g., authentication tokens, billing caches, identity sessions):
- Issuing `FLUSHALL` or `FLUSHDB` causes system-wide cascading cache avalanches, drops active user JWT sessions, and invalidates other microservices' coordination state.
- **Strict Mandate**: HirrApp microservices **never** execute `FLUSHALL` or `FLUSHDB`.
- Key invalidation is strictly scoped to the notification microservice key prefix pattern (`notif:*` / `hirr:notification:*`).

---

## 3. Cache Invalidation & Reconstruction Workflows

The `NotificationCacheReconstructionService` provides automated, non-destructive cache sanitization:

### 3.1 Scoped Key Deletion Patterns
1. `notif:unread:*` / `hirr:notification:unread:*`: Cleared to prevent displaying phantom unread badges.
2. `notif:pref:*` / `hirr:notification:pref:*`: Cleared to force fresh reads of user consent and delivery channel preferences from PostgreSQL.
3. `notif:lock:*` / `hirr:notification:lock:*`: Cleared to release lingering distributed locks held by crashed worker instances.

### 3.2 Selective Authoritative Cache Warming
For designated critical user IDs (e.g. admins, active session holders):
1. Service reads authoritative unread counts directly from PostgreSQL:
   ```java
   long unreadCount = notificationRepository.countByUserIdAndStatus(userId, NotificationStatus.UNREAD);
   ```
2. Re-populates Redis cache with authoritative count and 60-second TTL.
3. Broadcasts updated inbox badge count via SSE/WebSocket so user browsers synchronize automatically.

### 3.3 Lazy Self-Healing for Remaining Users
For non-warmed users, `NotificationCacheService` relies on cache-aside semantics:
- Short TTLs (60s for badges, 300s for preferences) guarantee that even without proactive warming, stale cache state naturally expires within minutes.
- On cache miss, authoritative PostgreSQL truth is fetched and cached automatically.

---

## 4. Administrative REST Endpoint for Cache Reconstruction

SREs trigger cache reconstruction via the administrative endpoint:
- **Endpoint**: `POST /api/admin/observability/recovery/cache-reconstruct`
- **Security**: Requires role `SUPER_ADMIN` or `ADMIN`.
- **Payload** (optional target user list):
  ```json
  [101, 102, 105, 502]
  ```
- **Response**:
  ```json
  {
    "success": true,
    "message": "Cache sanitization and reconstruction completed",
    "data": {
      "success": true,
      "evictedKeysCount": 42,
      "reconstructedUsersCount": 4,
      "flushAllAttempted": false,
      "safetyMessage": "SAFETY COMPLIANCE: Zero FLUSHALL or FLUSHDB commands executed. Scoped key eviction only.",
      "actionsTaken": [
        "Safely deleted 42 scoped notification keys (patterns: notif:unread:*, notif:pref:*, notif:lock:*)",
        "Reconstructed unread badge count (2) for user 101 from authoritative PostgreSQL"
      ]
    }
  }
  ```

