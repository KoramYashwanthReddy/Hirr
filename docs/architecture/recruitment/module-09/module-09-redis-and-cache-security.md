# HirrApp Module 09 — Redis & Cache Security Architecture

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-redis-and-cache-security.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Distributed Caching Architect & Systems Security Specialist  

---

## 1. Redis Architectural Role & Key Space Taxonomy

HirrApp uses Redis as a high-performance distributed caching tier, distributed lock provider, rate limiting counter store, and authentication token blacklist.

As verified in `com.hyrrapp.config.redis.RedisKeyService`, all keys adhere to a strict hierarchical naming convention:

```
[ Root Namespace: "hirr" ]
            |
    +-------+-------+--------------------+-------------------+
    |               |                    |                   |
[ Auth & Token ] [ Rate Limiting ] [ Distributed Lock ] [ Tenant Data ]
  hirr:blacklist:  hirr:rate:        hirr:lock:           hirr:company:{cid}:
  hirr:session:    hirr:otp:                              hirr:dashboard:
```

### 1.1 Complete Key Taxonomy & TTL Specifications

| Cache Key Pattern | Purpose & Data Stored | TTL (Expiration) | Tenant Scoped? | Contains PII / Sensitive Data? |
| :--- | :--- | :---: | :---: | :---: |
| `hirr:blacklist:jwt:{sha256}` | Hash of revoked JWT tokens | Remaining token lifespan (max 24h) | Global | No (Hashed digest only) |
| `hirr:session:revoked:{userId}` | Timestamp of full user session revocation | 24 hours | Global | No |
| `hirr:rate:{type}:{identifier}` | Sliding-window request counters | 60 seconds | Yes (by IP or User) | No |
| `hirr:otp:email:{email}` | Cryptographic 6-digit verification code | 5 minutes | Global | Yes (Email hash) |
| `hirr:lock:application:{appId}` | Redlock distributed lock for stage move | 10 seconds | Yes | No |
| `hirr:company:{cid}:application:{id}` | Cached application summary card | 15 minutes | **YES (`companyId`)**| Yes (Candidate Name, Stage) |
| `hirr:company:{cid}:job:{jobId}` | Cached job requisition metadata | 1 hour | **YES (`companyId`)**| No |
| `hirr:dashboard:recruiter:{recruiterId}`| Aggregated recruiter metrics | 5 minutes | **YES (User & Tenant)**| No (Counts only) |
| `hirr:interviewer:eval:{ivId}:draft` | Scorecard draft auto-save | 48 hours | **YES (Interviewer)** | Yes (Rough notes) |

---

## 2. Cross-Tenant Cache Isolation & Key Collisions

A major security vulnerability in multi-tenant SaaS applications is caching resources with generic keys like `application:1042`. If Company A and Company B both read application `1042`, Company B could read Company A's cached recruiter notes or candidate salary evaluations.

### 2.1 Mandatory Tenant Namespacing
1. **Rule:** Every cached business entity belonging to a corporate tenant MUST include `{companyId}` in its key prefix:
   $$\text{Key} = \text{"hirr:company:"} + \text{companyId} + \text{":application:"} + \text{applicationId}$$
2. **Access Assertion:** Before returning cached data from `RedisCacheService`, the service must assert:
   ```java
   if (!cachedDto.getCompanyId().equals(TenantContextHolder.getContext().getTenantId())) {
       log.error("Cross-tenant cache access attempted for key {}", key);
       redisTemplate.delete(key);
       throw new AccessDeniedException("Cross-tenant cache access blocked");
   }
   ```

---

## 3. Cache Invalidation & Event-Driven Eviction Architecture

Stale cached permissions or outdated application statuses can lead to unauthorized access or conflicting stage moves.

```
[ Application Stage Moved / Membership Revoked ]
                       |
                       v
     [ Domain Event Emitted via Outbox ]
                       |
                       v
        [ CacheInvalidationService ]
                       |
         +-------------+-------------+
         |                           |
         v                           v
[ Evict Entity Cache ]      [ Evict Dashboard Counters ]
hirr:company:12:application:1042  hirr:dashboard:recruiter:302
```

### 3.1 Mandatory Invalidation Triggers
1. **Stage Transition (`recruitment.application.stage_changed.v1`):** Evicts `hirr:company:{cid}:application:{id}` and triggers background eviction of `hirr:dashboard:recruiter:*`.
2. **Company Membership Revocation (`company.membership.revoked`):** Evicts all cached user permissions and publishes to `hirr:session:revoked:{userId}`.
3. **Scorecard Submission (`recruitment.evaluation.scorecard_submitted.v1`):** Purges `hirr:interviewer:eval:{ivId}:draft` immediately upon successful submission.

---

## 4. Fail-Open vs. Fail-Closed Resilience Policy

When the Redis cluster encounters a network partition, failover, or outage, the application must behave deterministically based on security impact:

| Operation Type | Redis Dependency | Failure Mode Decision | Justification & Acceptance Criteria |
| :--- | :--- | :---: | :--- |
| **Token Revocation Check** | `RedisTokenBlacklistStore` | **FAIL-CLOSED (Deny Access)** | If the blacklist cannot be consulted, the system must NOT trust potentially revoked tokens. Throws HTTP `503 Service Unavailable`. |
| **API Rate Limiting** | `RateLimitingFilter` | **FAIL-OPEN (Permit Traffic)** | A transient Redis hiccup must not cause a platform-wide outage for legitimate candidates applying for jobs. Logs warning metric `rate_limiter.redis_down`. |
| **Entity Read Cache** | `RedisCacheService` | **FAIL-OPEN (Bypass to PostgreSQL)** | Falls back directly to PostgreSQL primary/replica database. Emits cache miss telemetry. |
| **Distributed Locks** | `RedisLockService` | **FAIL-CLOSED (Reject Mutation)** | Stage moves and offer creations cannot proceed without distributed concurrency locks to prevent race conditions. |

---

## 5. Redis Infrastructure & Network Hardening

1. **VPC Isolation:** The Redis cluster resides in an isolated private database subnet with zero public internet ingress.
2. **TLS 1.3 In-Transit Encryption:** All communication between Spring Boot application nodes and Redis uses mandatory TLS encryption (`rediss://`).
3. **Authentication & ACLs:** Spring Boot connects using a dedicated `hyrrapp_app` Redis user restricted to `hirr:*` key prefixes, with administrative commands (`FLUSHALL`, `CONFIG`, `KEYS`) renamed or disabled.

---

**Next Artifact:** `module-09-microservices-security-and-trust-boundaries.md`

