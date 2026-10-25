# Redis Failure & Degraded Mode Policy

**Module:** 12 of 50  
**Phase:** Security & Edge Infrastructure  
**Author:** Principal Platform Architect & Site Reliability Engineer  
**Status:** ACTIVE  
**Enforcement Boundary:** `hyrrapp-gateway` (`DefaultRedisRateLimitOperations`, `BoundedLocalRateLimiter`)

---

## 1. Resilience Philosophy: Tier-Aware Degraded Enforcement

A common architectural vulnerability in distributed microservices is adopting a blunt binary policy when Redis is unavailable:
- **Universal Fail-Open:** Disables rate limiting entirely, opening authentication endpoints and compute-heavy endpoints to brute-force attacks and volumetric DDoS during infrastructure failures.
- **Universal Fail-Closed:** Rejects all platform traffic during a transient Redis hiccup, completely breaking system availability for innocent users.

HirrApp implements a **Tier-Aware Degraded Mode**:
1. **Abuse-Sensitive Tiers (`auth`, `upload`, `admin`):** Configured as **Fail-Closed**. If Redis is unavailable and `hyrrapp.gateway.ratelimit.fail-closed-on-sensitive=true`, requests are immediately rejected with HTTP 429 / 503 to preserve credential security and storage infrastructure.
2. **General High-Availability Tiers (`standard`, `search`):** Configured as **Degraded Fallback with Bounded Local Limiters**. Requests fall back to an in-memory, thread-safe local sliding counter (`BoundedLocalRateLimiter`).

---

## 2. In-Memory Bounded Fallback Limiter Specification

The `BoundedLocalRateLimiter` ensures that each API gateway instance can continue enforcing local rate limits safely without Redis:
- **Maximum Capacity Cap:** Exactly 10,000 buckets (`MAX_CAPACITY = 10_000`). If an attacker floods the gateway with millions of distinct IPs during Redis downtime, once 10,000 active buckets are reached, new unknown IPs are rejected to prevent Java Heap Out-Of-Memory (OOM) crashes.
- **Sliding Window:** Tracks request timestamps within each bucket using synchronized sliding-window sub-queues.
- **Periodic Background Eviction:** A daemon thread pool (`ScheduledExecutorService`) sweeps the bucket table every 60 seconds, evicting buckets whose timestamps are completely outside the active window.
- **Graceful Lifecycle:** Clean shutdown hooked into Spring ApplicationContext destruction via `@PreDestroy`.

---

## 3. Transient Failure Classification & Circuit Tripping

When calling Redis via Lettuce:
- **Socket Connect Failures / Refusals:** Classified as `REDIS_UNAVAILABLE`. Immediately activates degraded mode; increments Micrometer counter `hyrrapp.gateway.ratelimit.degraded.total{reason="redis_unavailable"}`.
- **Command Timeouts (`commandTimeout` default 500ms):** Bounded command execution guarantees that Redis degradation does not hang gateway worker threads.
- **Redis Health Probe & Actuator:** Redis connectivity is monitored via `RedisHealthIndicator`. If Redis is down, gateway health status reports `DEGRADED`, alerting SREs while the gateway continues serving non-sensitive traffic.

---

## 4. Recovery & Automatic Re-synchronization

1. **Re-connection:** Lettuce maintains automatic reconnect loops with exponential backoff.
2. **Re-synchronization:** Once the Redis connection is re-established, the next incoming request automatically routes to Redis via `DefaultRedisRateLimitOperations`.
3. **Local Bucket Cleanup:** The bounded local cache is automatically purged as keys age out, returning full authoritative distributed rate-limiting to Redis with zero manual intervention.
