# Module 12 — Remediation Backlog

**Module:** 12 of 50  
**Phase:** Security & Edge Infrastructure  
**Author:** Principal Security Architect & QA Governance Lead  
**Status:** ALL RESOLVED IN MODULE 12  
**Target:** `hyrrapp-gateway` & Microservices Platform

---

## 1. Resolved Remediation Items

### REM-12-01: Absence of Edge Rate Limiting on API Gateway
- **Severity:** HIGH
- **Evidence:** `services/hyrrapp-gateway/pom.xml` had no Redis starter; `GatewayDispatcherController` directly forwarded incoming requests without evaluating concurrency or request rates.
- **Impact:** Gateway could not throttle brute-force attacks against `/api/auth/login` or mitigate denial-of-service volumetric surges, putting downstream monolith and microservices at risk.
- **Remediation:** Added `spring-boot-starter-data-redis` to gateway. Implemented `GatewayRateLimiter`, `DefaultRedisRateLimitOperations`, and pre-routing rate evaluation in `GatewayDispatcherController`.
- **Status:** **RESOLVED** (Verified by `Module12RedisEdgeRateLimitingTest`)

### REM-12-02: Non-Atomic Redis Counter Operations in Monolith
- **Severity:** MEDIUM
- **Evidence:** Monolith used separate `INCR` and `EXPIRE` calls. If network interruption occurred after `INCR`, keys remained indefinitely without a TTL.
- **Impact:** User accounts or IPs could be locked out indefinitely until Redis restart or manual key eviction.
- **Remediation:** Designed and implemented atomic Redis Lua script executing `INCRBY` + `TTL` check + `EXPIRE` in a single atomic server-side evaluation.
- **Status:** **RESOLVED** (Verified in `DefaultRedisRateLimitOperations.RATE_LIMIT_LUA_SCRIPT`)

### REM-12-03: Insecure Universal Fail-Open on Redis Failure
- **Severity:** HIGH
- **Evidence:** Legacy monolith silently swallowed Redis exceptions with a generic warning and allowed all traffic through.
- **Impact:** Attacker could deliberately trigger Redis socket disconnects or connection pool starvation to disable rate limiting entirely and launch brute-force attacks on login endpoints.
- **Remediation:** Implemented tier-aware degraded mode. Sensitive tiers (`auth`, `upload`, `admin`) fail-closed when Redis is unavailable, while general routes fall back to a strictly bounded in-memory rate limiter.
- **Status:** **RESOLVED** (Verified by `testFailClosedOnSensitiveTiersUnderDegradedMode`)

### REM-12-04: Memory Leak Risk in Process-Local Fallbacks
- **Severity:** MEDIUM
- **Evidence:** Monolithic fallback used unbounded `ConcurrentHashMap<String, Counter>` without capacity bounds or eviction thread.
- **Impact:** High-cardinality IP attacks during Redis downtime could cause JVM Out-Of-Memory errors.
- **Remediation:** Created `BoundedLocalRateLimiter` with hard cap of 10,000 buckets and background scheduled daemon eviction sweeping stale buckets every 60 seconds.
- **Status:** **RESOLVED** (Verified by `testBoundedLocalLimiterCapacityCapsAndEviction`)

### REM-12-05: Missing Standardized HTTP 429 Contract & Headers
- **Severity:** LOW
- **Evidence:** Monolith returned inconsistent error structures and omitted RFC 6585 `Retry-After` headers.
- **Impact:** Frontend and mobile clients could not determine retry delay, causing continuous retry storms.
- **Remediation:** Implemented `GatewayErrorResponse` conforming to standard schema with `Retry-After: 60`, `X-RateLimit-Limit`, `X-RateLimit-Remaining`, and `X-RateLimit-Reset` headers.
- **Status:** **RESOLVED** (Verified by `testExceededLimitReturns429AndBlocksDownstream`)

---

## 2. Deferred / Post-Migration Recommendations

- **REC-12-01: Redis Cluster Topology in Production:**
  In high-throughput multi-region deployments, evaluate Redis Cluster or AWS ElastiCache / Redis Sentinel with cross-zone replication to ensure 99.999% availability for the gateway rate-limiting keyspace.
- **REC-12-02: Dynamic Tier Adjustment via Spring Cloud Config:**
  Integrate `GatewayRateLimitProperties` with Spring Cloud Bus or dynamic actuator refresh (`@RefreshScope`) to allow SREs to adjust rate limits during black-swan events without restarting gateway containers.
