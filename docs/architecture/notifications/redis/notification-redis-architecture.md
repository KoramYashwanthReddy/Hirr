# Module 37: Notification & Delivery Redis Architecture

## 1. Architectural Scope & Principles
This document defines the Redis architecture for the HirrApp Notification & Email Microservice (`hyrrapp-notification-service`).

### Architectural Principles:
1. **Single Source of Truth**: PostgreSQL remains the durable system of record for all business entities (notifications, delivery receipts, user preferences, subscription states).
2. **Explicit Data Separation**: Disposable cache data (Category A) is strictly isolated from coordination state (Category B) and rate limiting counters (Category C).
3. **Resilient Failure Modes**: Redis downtime must never bring down the notification service or compromise data integrity.
4. **Tenant Isolation**: All tenant-scoped cache and rate-limit keys must incorporate the authenticated tenant identifier to prevent cross-tenant data leakage.
5. **Atomic Coordination**: Distributed locking uses atomic Redis primitives (`SET NX PX`) and atomic Lua scripts for ownership-verified release.

---

## 2. Component Topology & Interaction Diagram

```
                        +---------------------------+
                        |     hyrrapp-gateway       |
                        +-------------+-------------+
                                      |
                           (HTTP / REST / Admin API)
                                      |
                                      v
                        +-------------+-------------+
                        | hyrrapp-notification-svc  |
                        +------+-------------+------+
                               |             |
           (Authoritative DB)  |             |  (Cache & Coordination)
                               v             v
                     +---------+----+   +----+---------+
                     |  PostgreSQL  |   |    Redis     |
                     |  (Port 5432) |   | (Standalone/ |
                     +--------------+   |   Sentinel)  |
                                        +--------------+
```

### Detailed Component Roles:
- **`NotificationRedisConfiguration`**: Bootstraps the `LettuceConnectionFactory`, `StringRedisTemplate`, and `RedisTemplate` with custom serializers and connection pool limits.
- **`NotificationRedisProperties`**: Binds configuration parameters (`host`, `port`, `timeouts`, `poolMaxActive`, `operation TTLs`).
- **`NotificationRedisKeyService`**: Centralized key namespace manager enforcing collision-resistant formatting and input sanitization.
- **`NotificationCacheService`**: High-level domain cache service providing cache-aside logic for user preferences, unread notification counts, and event deduplication.
- **`NotificationDistributedLockService`**: Distributed locking coordinator with atomic acquisition, Lua-script release, and lease renewal.
- **`AdminNotificationCacheController`**: Secured administrative endpoints (`/api/admin/observability/cache/**`) for telemetry inspection and cache eviction.

---

## 3. Lettuce Client Configuration & Pooling Model
The Lettuce driver is configured with connection pooling (`GenericObjectPoolConfig` via `commons-pool2`) and protective client options:

```java
SocketOptions socketOptions = SocketOptions.builder()
        .connectTimeout(Duration.ofMillis(2000))
        .keepAlive(true)
        .build();

ClientOptions clientOptions = ClientOptions.builder()
        .socketOptions(socketOptions)
        .autoReconnect(true)
        .disconnectedBehavior(ClientOptions.DisconnectedBehavior.REJECT_COMMANDS)
        .build();
```

- **`disconnectedBehavior: REJECT_COMMANDS`**: Ensures that when Redis is disconnected, commands fail fast rather than hanging threads indefinitely.
- **`autoReconnect: true`**: Automatically reconnects as soon as the Redis server or network partition recovers.
- **`validateConnection: false`**: Allows the notification service container to start up and pass liveness checks even if Redis is temporarily unreachable during cluster maintenance.

