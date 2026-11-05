# Module 12 — Rate Limiting Baseline & Redis Failure Analysis

**Module:** 12 of 50  
**Phase:** Security & Edge Infrastructure  
**Author:** Principal Java Platform Architect, Spring Boot Microservices Engineer, Redis Specialist  
**Status:** COMPLETE (Audited & Implemented)  
**Target Services:** `hyrrapp-gateway` (Edge API Gateway), Monolith Core (`careertrack-backend`)

---

## 1. Executive Summary

This document establishes the architecture baseline and forensic root-cause analysis for edge rate limiting across HirrApp's API Gateway and migrating microservices. Historical alerts reported Redis connectivity warnings involving keys matching `hirr:rate:api:...` and failed atomic `INCR` operations.

An exhaustive audit of the monolith repository and newly extracted API gateway revealed:
1. **Monolith Implementation:** A monolithic `RedisRateLimitService` existed in the monolith core guarded by `@ConditionalOnProperty(name = "app.redis.enabled", havingValue = "true")`. When Redis was disabled or unavailable in development/staging environments without a live Redis server running on `localhost:6379`, calls to `cacheService.increment()` failed with socket connection errors, triggering logged warnings:
   `Redis atomic INCR failed for key [hirr:rate:api:...]: RedisConnectionFailureException`
   followed by fallback to an in-process local counter or silent degradation.
2. **Gateway Implementation Void:** Prior to Module 12, the API Gateway (`services/hyrrapp-gateway`) lacked `spring-boot-starter-data-redis` and had no distributed edge rate limiting filter or controller interceptor. Downstream services were vulnerable to DDoS, credential brute-forcing, and high-frequency scraping.
3. **Module 12 Resolution:** Module 12 introduces a production-grade, distributed edge rate limiter in `hyrrapp-gateway` using atomic Redis Lua scripts (`INCRBY` + `EXPIRE` + `TTL`) backed by a bounded local in-memory fallback (`BoundedLocalRateLimiter`, capped at 10,000 buckets) with configurable fail-open/fail-closed degraded modes.

---

## 2. Forensic Investigation of Historical Redis Warnings

### 2.1 Monolith Configuration Audit
- **Redis Starter:** `spring-boot-starter-data-redis` using Lettuce client.
- **Connection Properties:** `spring.data.redis.host: ${REDIS_HOST:localhost}`, `port: ${REDIS_PORT:6379}`, `password: ${REDIS_PASSWORD:}`.
- **Root Cause of Failures:**
  1. **Non-Atomic Two-Step Counter:** The legacy monolith attempted separate `INCR` and `EXPIRE` calls. If a network partition or crash occurred between `INCR` and `EXPIRE`, keys were left in Redis without a TTL, causing indefinite lockouts.
  2. **Unvalidated Lettuce Connection Initialization:** When the application started in containerized environments where Redis had a 3–5 second initialization delay, eager health checks and rate limit lookups failed immediately with `RedisConnectionException: Unable to connect to [localhost:6379]`.
  3. **Silent Exception Swallowing:** Exceptions were caught and logged as warnings while allowing requests to pass unchecked, effectively granting unlimited traffic under failure conditions.

### 2.2 Monolith vs. Gateway Architecture Gap
| Capability | Legacy Monolith (`careertrack-backend`) | Target Gateway (`hyrrapp-gateway`) Baseline | Module 12 Target Implementation |
|---|---|---|---|
| **Enforcement Layer** | Controller Filter / Interceptor inside monolith | None (Missing) | Edge Gateway (`GatewayDispatcherController`) |
| **Redis Client** | Spring Data Redis (Lettuce) | Not present in `pom.xml` | `spring-boot-starter-data-redis` (Lettuce) |
| **Counter Atomicity** | Non-atomic `INCR` + `EXPIRE` | None | Atomic Lua Script (`INCRBY` + `EXPIRE` + `TTL`) |
| **Fallback Mechanism** | Primitive `ConcurrentHashMap` without eviction | None | `BoundedLocalRateLimiter` (10k bucket cap, LRU/TTL eviction) |
| **Degraded Mode Policy**| Always fail-open (insecure) | N/A | Tier-aware: Fail-closed on auth/admin/upload; fail-open on standard |
| **Downstream Protection**| None (computed inside service) | Forwarded all traffic | Blocks at gateway before downstream forward |

---

## 3. Rate-Limiting Dimensions & Identity Derivation

### 3.1 Dimension Separation: Rate Limiting vs. Business Quotas
- **Edge Rate Limiting (Module 12):** Protects compute resources, downstream network bandwidth, database connections, and authentication endpoints against volumetric attacks, credential brute-forcing, and denial-of-service. Controlled by Gateway Redis counters.
- **Commercial Entitlements & Subscription Quotas (Module 11 / hyrrapp-billing-service):** Controls business usage (e.g., job postings allowed per month, resume candidate views, recruiter seat count). Handled authoritatively by PostgreSQL database records and transactional billing services, never by ephemeral Redis rate-limit counters.

### 3.2 Caller Identity Hierarchy
Edge rate limits are enforced based on the verified caller identity established in Module 10 (`GatewayJwtValidator`):
1. **Authenticated Users:** Identified by `hirr:rate:edge:{tier}:user:{userId}`. Prevents corporate NAT or shared office IP addresses from throttling hundreds of co-workers sharing an external IP.
2. **Anonymous Callers:** Identified by `hirr:rate:edge:{tier}:ip:{clientIp}` where `clientIp` is resolved through `ClientIpResolver` enforcing strict trusted-proxy-hops validation against spoofed `X-Forwarded-For` headers.
3. **Exempted Internal Traffic:** Internal service calls (`/internal/**`) with verified `X-Internal-Service-Key` (Module 11) and operational Actuator health probes (`/actuator/**`) are exempted from edge rate limiting to ensure platform health telemetry and inter-service messaging are never throttled.

---

## 4. Key Takeaways & Architecture Principles

1. **Gatekeeper Pattern:** Rate limiting executes before route resolution and before downstream HTTP forwarding. Throttled requests immediately return HTTP 429 without consuming downstream thread pools.
2. **Zero In-Memory Leakage:** All local fallback buckets are strictly bounded (10,000 buckets) with periodic background eviction (every 60s) to prevent memory exhaustion under DDoS.
3. **Zero Secrets in Keys or Metrics:** Redis keys and Micrometer metrics use bounded tags (`tier`, `outcome`, `identityType`) and strictly forbid raw JWTs, session tokens, passwords, or PII.
