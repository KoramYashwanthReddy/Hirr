# Module 37: Notification Cache Consistency & Invalidation Model

## 1. Authoritative Source of Truth
In accordance with HirrApp's microservices data contracts, **PostgreSQL is the sole authoritative system of record** for all durable business data:
- `notifications`: Authoritative notification lifecycle state and read receipts.
- `notification_preferences`: Authoritative user channel delivery preferences.
- `company_subscription_projections`: Authoritative entitlement and tier quotas.

Redis is used exclusively for ephemeral, read-optimized caching (Category A) and transient coordination (Category B/C).

---

## 2. Cache-Aside Lifecycle & Read Path

```
                  +----------------------------------+
                  |  Read Request (e.g. Unread Count)|
                  +-----------------+----------------+
                                    |
                                    v
                     +--------------+---------------+
                     | Check Redis Cache Service    |
                     +--------------+---------------+
                                    |
                    +---------------+---------------+
                    |                               |
              [Cache Hit]                      [Cache Miss]
                    |                               |
                    v                               v
         Return Cached DTO/Count        Query PostgreSQL Source
                                                    |
                                                    v
                                         Populate Cache with TTL
                                                    |
                                                    v
                                               Return Value
```

1. **Read Request**: Application checks `NotificationCacheService`.
2. **Cache Hit**: Returns deserialized DTO or unread count immediately.
3. **Cache Miss**: Reads authoritative record from PostgreSQL.
4. **Cache Population**: Writes result into Redis with an operation-specific TTL (300s for preferences, 60s for unread counts).
5. **Degradation**: If Redis throws a connection or command timeout exception, the exception is caught, recorded in metrics, and transparently treated as a cache miss, proceeding directly to PostgreSQL.

---

## 3. Invalidation Patterns & Mutation Hooks
To prevent stale cache entries from corrupting user notification or unread badge experiences, explicit cache eviction is triggered after authoritative PostgreSQL transactions commit:

| Mutation Operation | Authoritative Action | Cache Invalidation Trigger | Evicted Key Pattern |
|---|---|---|---|
| `updatePreferences` | `preferenceRepository.save(pref)` | `cacheService.evictPreferences(userId, tenantId)` | `hirr:notification:pref:tenant:{tenantId}:user:{userId}` |
| `markAsRead` | `notificationRepository.save(notif)` | `cacheService.evictUnreadCount(userId, tenantId)` | `hirr:notification:unread:tenant:{tenantId}:user:{userId}` |
| `markAsUnread` | `notificationRepository.save(notif)` | `cacheService.evictUnreadCount(userId, tenantId)` | `hirr:notification:unread:tenant:{tenantId}:user:{userId}` |
| `markAllAsRead` | `notificationRepository.markAllAsRead(...)` | `cacheService.evictUnreadCount(userId, tenantId)` | `hirr:notification:unread:tenant:{tenantId}:user:{userId}` |
| `deleteNotification` | `notificationRepository.delete(notif)` | `cacheService.evictUnreadCount(userId, tenantId)` | `hirr:notification:unread:tenant:{tenantId}:user:{userId}` |
| `createNotification` | `notificationRepository.save(notif)` | `cacheService.evictUnreadCount(userId, tenantId)` | `hirr:notification:unread:tenant:{tenantId}:user:{userId}` |

---

## 4. TTL Expiration & Self-Healing Guarantees
- Even if a network partition disrupts a cache eviction command, entries automatically self-heal upon TTL expiration:
  - **Preferences**: 300 seconds (5 minutes). Maximum window of staleness in worst-case network partition is 5 minutes.
  - **Unread Badge Count**: 60 seconds (1 minute).
  - **Event Deduplication Tokens**: 86400 seconds (24 hours).
- **Stale Data Bounds**: No cache entry is stored without an explicit, bounded TTL.

