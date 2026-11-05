# Module 37 — Redis Architecture and Usage Audit

## 1. Executive Summary

This document details the architectural audit of Redis utilization across HirrApp as part of **Module 37: Distributed Cache Strategy, Redis Isolation, Invalidation & Cross-Service Consistency**. 

HirrApp employs Redis for performance acceleration, rate limiting, distributed locking, and transient coordination. This audit establishes baseline patterns, inventories every active Redis call site, analyzes the root cause of historical atomic `INCR` log warnings, and defines the target state for microservices evolution.

---

## 2. Inventory of Redis Call Sites

The following core modules and services utilize Redis infrastructure:

| Component | Class / Location | Key Prefix | Redis Operations | Failure Behavior |
|:---|:---|:---|:---|:---|
| **Rate Limiter** | `RedisRateLimitService` | `hirr:rate:{type}:{id}` | Atomic Lua `INCRBY` + `EXPIRE` | Fallback to bounded local in-memory buckets (`MAX_FALLBACK_BUCKETS = 20_000`) |
| **Distributed Lock** | `RedisLockService` | `hirr:lock:{resource}` | Canonical Redlock Lua script (`SET NX PX` / `DEL` if token matches) | Fails closed / aborts concurrent critical section |
| **Authentication & Tokens** | `RedisTokenBlacklistStore` / `RedisOtpStore` | `hirr:blacklist:jwt:{sha256}` / `hirr:otp:email:{email}` | `set`, `hasKey`, `get` | Fails closed: rejects revoked tokens; enforces cooldown |
| **Subscription & Pricing** | `SubscriptionCacheServiceImpl` | `hirr:sub:catalog` / `hirr:sub:plan:{id}` | Read-through cache-aside with generation token | Loads from PostgreSQL `subscription_plans` |
| **Recruitment Domain** | `RecruitmentCacheServiceImpl` | `hirr:recruitment:v1:tenant:{id}:*` | `getOrLoadWithTenantGuard` | Loads from PostgreSQL `jobs`, `job_applications` |
| **Recommendations** | `RecommendationCacheServiceImpl` | `hirr:rec:{category}:u:{userId}:*` | `get`, `set` with version tracking | Loads from PostgreSQL `recommendation_runs` |
| **Platform Cache Layer** | `DistributedCacheManagerServiceImpl` | `hirr:{service}:{domain}:{version}:{tenantScope}:{key}` | Coalesced read-through cache-aside, negative caching | Loads from canonical PostgreSQL loaders |

---

## 3. Historical `INCR` Failure Investigation & Root Cause

### 3.1 Observed Failure Symptom
During test runs and development environments when Redis is not running locally on `localhost:6379`, the system repeatedly logs:
```text
Redis atomic INCR failed for key [hirr:rate:api:127.0.0.1]: Unable to connect to Redis
```

### 3.2 Root Cause Analysis
1. **Invocation Path**:
   - Web requests pass through `RateLimitFilter` or `ApiSecurityFilter`.
   - The filter invokes `RedisRateLimitService.isAllowed(key, maxRequests, windowSeconds)`.
   - `RedisRateLimitService` calls `cacheService.increment(key, 1, windowSeconds)`.
2. **Failure Handling**:
   - In `RedisCacheService.java`, the method executes atomic Lua script `INCR_EXPIRE_SCRIPT`.
   - When Lettuce/Redis connection fails (`RedisConnectionFailureException`), `RedisCacheService.handleFailure("Redis atomic INCR", key, ex)` is triggered.
   - It activates an internal circuit breaker for 10 seconds and throttles log warnings to once per 30 seconds.
3. **Security Safeguard Verification**:
   - `RedisRateLimitService` catches the null/error response from `cacheService.increment(...)`.
   - Crucially, it does **not** fail open. It activates an in-memory `ConcurrentHashMap<String, FallbackBucket>` bounded at 20,000 buckets.
   - As a result, rate limiting continues to be enforced locally per JVM instance, eliminating any security vulnerability during Redis degradation.

---

## 4. Current Deployment Topology vs Target Microservices Topology

```mermaid
graph TD
    subgraph Current Monolith Deployment
        App[HirrApp Spring Boot Instance] -->|Port 6379| RedisCluster[(Redis Shared Instance)]
        App -->|Port 5432| PostgresDB[(PostgreSQL Canonical DB)]
    end

    subgraph Target Microservices Architecture
        GW[API Gateway] --> SvcRec[Recruitment Service]
        GW --> SvcBill[Billing Service]
        GW --> SvcAuth[Auth Service]
        
        SvcRec -->|Namespace Isolation| RedisCluster
        SvcBill -->|Namespace Isolation| RedisCluster
        SvcAuth -->|Namespace Isolation| RedisCluster
        
        SvcRec --> RecDB[(Recruitment DB)]
        SvcBill --> BillDB[(Billing DB)]
        SvcAuth --> AuthDB[(Auth DB)]
    end
```

### Key Principles:
1. **PostgreSQL is the Canonical Source of Truth**: Redis is strictly a performance read accelerator and transient coordinator.
2. **Namespace Isolation**: Each service domain operates within an explicit, non-overlapping key namespace (`hirr:{service}:{domain}:{version}:...`).
3. **No Unrestricted Commands**: `FLUSHALL` and `FLUSHDB` are strictly prohibited in application code and operational runbooks.

