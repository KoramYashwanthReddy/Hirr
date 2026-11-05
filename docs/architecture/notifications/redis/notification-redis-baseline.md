# Module 37: Notification & Delivery Redis Baseline Report

## 1. Executive Summary & Inventory
This document establishes the architectural baseline of Redis usage across HirrApp's Notification & Email Microservices (`hyrrapp-notification-service` and supporting libraries).

HirrApp is transitioning toward an independently deployable microservices topology. Previously, Redis connection warnings (`Connection refused: localhost:6379`) were emitted repeatedly during local development and testing when rate limiting was evaluated, and scheduled jobs lacked a distributed lock coordination layer to prevent duplicate task execution across multiple replicas.

### Inventory Summary
- **Dependencies**: `org.springframework.boot:spring-boot-starter-data-redis` and `org.apache.commons:commons-pool2` configured in `services/hyrrapp-notification-service/pom.xml`.
- **Client Library**: Lettuce 6.x via Spring Data Redis.
- **Connection Model**: Standalone configuration with non-blocking initialization (`validateConnection: false`), command timeouts (2000ms), and connection pooling (`poolMaxActive: 16`, `poolMaxIdle: 8`, `poolMinIdle: 2`, `poolMaxWaitMs: 2000`).
- **Persistence**: Durable business data strictly resides in PostgreSQL (port 5432). Redis stores no unbacked durable business records.

---

## 2. Redis Responsibility Matrix

| Use Case | Service | Purpose | Key Pattern | Stored Value | TTL | Source of Truth | Criticality Class | Failure Policy | Concurrency Model |
|---|---|---|---|---|---|---|---|---|---|
| **Notification Preferences** | `notification` | Cache user delivery preferences | `hirr:notification:pref:tenant:{tenantId}:user:{userId}` | JSON (`NotificationPreferenceResponse`) | 300s (5m) | PostgreSQL (`notification_preferences`) | Category A (Disposable Cache) | Fallback to PostgreSQL | Multi-reader cache-aside |
| **Unread Notification Count** | `notification` | Fast badge counter for UI | `hirr:notification:unread:tenant:{tenantId}:user:{userId}` | String (Long integer) | 60s (1m) | PostgreSQL (`notifications`) | Category A (Disposable Cache) | Fallback to PostgreSQL | Multi-reader, evict on update |
| **Distributed Scheduler Lock** | `notification` | Prevent concurrent scheduled job sweep across instances | `hirr:notification:lock:scheduler:{jobType}` | UUID + WorkerId token | 10s–60s | None (Temporary lease) | Category B (Coordination State) | Fail closed (skip tick or use DB claim) | Mutual exclusion via atomic SET NX PX |
| **Rate Limiter Counters** | `notification` | Throttle spam per tenant, user, or endpoint | `hirr:notification:rate:{scope}:{identifier}` | String (Integer count) | 60s (window) | Transient rate window | Category C (Correctness Counter) | Bounded local LRU rate limiter | Atomic Lua INCRBY/EXPIRE |
| **Event Deduplication** | `notification` | Inbox deduplication for domain events | `hirr:notification:dedup:{eventKey}` | String (`PROCESSED`) | 86400s (24h) | PostgreSQL (Inbox entity) | Category B/C (Idempotency Token) | Fallback to DB inbox verification | Atomic SET NX |

---

## 3. Data Criticality Classification

### Category A — Disposable Cache
- **Data**: User preferences, unread notification counts.
- **Characteristics**: Ephemeral derived views. If Redis goes down or keys are evicted, data is transparently reloaded from PostgreSQL with zero data loss.
- **Eviction Tolerant**: Yes.

### Category B — Coordination State
- **Data**: Distributed scheduler locks, cluster-wide task leases.
- **Characteristics**: Mutual exclusion across multiple pod replicas. Owned by unique UUID tokens; released atomically via Lua script.
- **Eviction Tolerant**: Sensitive. Leases are bounded with explicit expiration to prevent deadlock if a pod crashes.

### Category C — Correctness-Sensitive Counters
- **Data**: Rate limiting token windows, tenant dispatch quotas.
- **Characteristics**: Must not fail-open to unlimited traffic during outages. Bounded in-memory fallback (`BoundedNotificationLocalRateLimiter`) throttles traffic during Redis downtime.
- **Eviction Tolerant**: Strict bounds required.

### Category D — Durable Business Data
- **Data**: Notifications, delivery records, user consent, subscription projections.
- **Policy**: **NEVER stored solely in Redis**. Stored durably in PostgreSQL with ACID transaction boundaries.

---

## 4. Root Cause Analysis of Previous Connection Warnings
1. **Warning Cause**: `spring-boot-starter-data-redis` auto-configuration attempted to connect to `localhost:6379` during startup or test runs when no Redis instance was active.
2. **Impact**: Every rate limit check caught the connection exception and logged a full stack trace or warning line on every single invocation.
3. **Remediation**:
   - Centralized configuration in `NotificationRedisProperties` with `hyrrapp.notification.redis.enabled: false` as the safe default for local environments.
   - Resilient `LettuceConnectionFactory` with `validateConnection: false` and `ClientOptions.DisconnectedBehavior.REJECT_COMMANDS`.
   - Bounded warning throttling (`lastWarnEpochMs`) logging connection errors at most once per 30 seconds rather than flooding logs.
   - Concurrency-safe local in-memory fallbacks for caching, rate limiting, and locking.

