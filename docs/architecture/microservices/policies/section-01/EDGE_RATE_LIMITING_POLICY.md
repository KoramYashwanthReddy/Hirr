# Edge Rate Limiting Policy

**Module:** 12 of 50  
**Phase:** Security & Edge Infrastructure  
**Author:** Principal Security Architect & API Gateway Engineer  
**Status:** ACTIVE  
**Enforcement Boundary:** `hyrrapp-gateway` (`GatewayDispatcherController`)

---

## 1. Policy Overview

HirrApp implements a centralized, distributed edge rate-limiting policy at the API Gateway. The policy enforces tiered rate limits to prevent brute-force attacks, scraping, and volumetric denial-of-service, while ensuring high availability for legitimate users and internal services.

---

## 2. Rate-Limiting Tiers & Operational Limits

The following policy tiers are defined and externally configurable via `hyrrapp.gateway.ratelimit.*`:

| Tier Name | Target Paths & Routes | Request Limit | Time Window | Burst Cap | Fail-Closed Policy | Rationale |
|---|---|---|---|---|---|---|
| **`auth`** | `/api/auth/**`, `/api/v1/auth/**`, `/oauth2/**` | 10 req | 60 sec | 15 req | **TRUE** | Protects against credential stuffing, brute force, and token endpoint abuse. |
| **`search`** | `/api/jobs/search`, `/api/v1/jobs/search`, `/api/recommendations/**` | 30 req | 60 sec | 45 req | FALSE | Protects heavy compute, full-text Elasticsearch/database indexing, and ML recommendations. |
| **`upload`** | `/api/resumes/upload`, `/api/documents/**`, `/api/files/**` | 10 req | 60 sec | 15 req | **TRUE** | Prevents storage exhaustion, multipart buffer flooding, and antivirus scanning CPU spikes. |
| **`admin`** | `/api/admin/**`, `/api/v1/admin/**`, `/api/superadmin/**` | 60 req | 60 sec | 90 req | **TRUE** | Restricts administrative operations and sensitive privilege mutations. |
| **`standard`** | All other `/api/**` business routes | 120 req | 60 sec | 180 req | FALSE | Default general API quota for job search, applications, user profiles, and notifications. |
| **`exempted`**| `/internal/**`, `/actuator/**` | Unlimited | N/A | N/A | N/A | Inter-service traffic with internal authentication (Module 11) and platform health checks. |

*Note: All limits above are provisional defaults externalized via `application.yml` and Spring environment properties. They can be dynamically overridden without recompilation.*

---

## 3. Policy Resolution Flow

Requests arriving at `GatewayDispatcherController` are evaluated in the following sequence:

```
[Inbound Request]
        |
        v
[Is Path /internal/** or /actuator/**?] 
    |---> YES: Skip rate limiting (Tier: 'exempted', ALLOW)
    |
    v NO
[Resolve Tier from Path] (auth > upload > admin > search > standard)
        |
        v
[Derive Identity]
    |-- Has Valid JWT Principal? --> Key = "hirr:rate:edge:{tier}:user:{userId}"
    \-- Anonymous Request?       --> Key = "hirr:rate:edge:{tier}:ip:{clientIp}"
        |
        v
[Execute Atomic Redis Evaluation] (Lua Script)
    |-- Redis Healthy:
    |       \-- Counter <= Limit  --> ALLOW (Inject X-RateLimit-* headers)
    |       \-- Counter > Limit   --> REJECT (Return HTTP 429 + Retry-After)
    |
    \-- Redis Unhealthy / Degraded:
            \-- Is Sensitive Tier (auth/upload/admin) & failClosedOnSensitive=true?
            |       \--> REJECT (HTTP 429 / 503, Block Brute-force)
            \-- Standard Tier:
                    \--> Consume from BoundedLocalRateLimiter (Max 10,000 buckets)
```

---

## 4. Distinction from Commercial Subscription Entitlements

Edge rate limiting operates exclusively on request velocity and network concurrency:
- **Rate Limiting (Network & Compute Protection):** Tracks requests per second or minute. Keys are stored in Redis with short TTLs (60 seconds).
- **Billing Quotas (Commercial Contracts):** Tracks business entities (e.g. 5 active job postings per employer on Starter tier). Stored authoritatively in PostgreSQL (`company_subscriptions`, `billing_invoices`) and enforced by `hyrrapp-billing-service`.
- **Invariance:** Exceeding a billing quota never triggers an edge HTTP 429; it returns HTTP 403 Forbidden with business error code `SUBSCRIPTION_QUOTA_EXCEEDED`. Conversely, edge rate limiting returns HTTP 429 `RATE_LIMIT_EXCEEDED` regardless of commercial plan status.
