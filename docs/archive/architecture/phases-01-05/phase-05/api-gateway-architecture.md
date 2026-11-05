# Module 05 — API Gateway, Service Routing, Request Validation & Centralized Entry-Point Security

> **Module:** 05 — API Gateway, Service Routing, Request Validation & Centralized Entry-Point Security  
> **Date:** 2026-10-30  
> **Status:** VERIFIED (Gateway Architecture Operational, Hardened, and Validated)  
> **Prerequisites:** Modules 01 (Audit), 02 (Boundaries), 03 (Build System), 04 (Data Ownership)

---

## 1. Executive Summary

Module 05 establishes the centralized API Gateway entry point (`hyrrapp-gateway`) for HirrApp. As an enterprise edge reverse-proxy and security barrier, the gateway coordinates client traffic across legacy monolithic routes and newly extracted microservices without requiring changes to public client API contracts.

### Key Architectural Deliverables & Outcomes
1. **Dedicated Gateway Application:** Packaged as an independent Spring Boot application (`services/hyrrapp-gateway`), operating on port `8080` as the authoritative single entry point.
2. **Reverse-Proxy Routing with Dynamic Cutover:** Built with Spring MVC and Spring `RestClient`, routing requests via a centralized registry (`GatewayRouteRegistry`) with 68 mapped routes. Supports zero-downtime, toggleable cutover flags (`hyrrapp.gateway.cutover-*`) directing traffic between the transitional monolith (`core`) and autonomous microservices (`billing`, `notification`, `identity`, `profile`, `jobs`, `applications`, etc.).
3. **Perimeter Authentication & JWT Validation:** Cryptographic HMAC signature verification (minimum 256 bits verified), algorithm enforcement (HS256/384/512), token expiration, issuer/audience validation, and authoritative claim extraction via `GatewayJwtValidator`.
4. **Header Sanitization & Anti-Spoofing:** `GatewayHeaderSanitizationFilter` strips untrusted external spoofing headers (`x-internal-service-key`, `x-caller-service`, `x-user-id`, `x-authenticated-user`, `x-tenant-id`, `x-company-id`), preventing privilege escalation.
5. **Direct Internal Route Protection:** All external attempts to invoke `/internal/**` are unconditionally blocked at the perimeter with HTTP 403 `FORBIDDEN_INTERNAL_ROUTE`.
6. **Distributed Edge Rate Limiting:** Redis-backed token bucket / sliding window rate limiter (`GatewayRateLimiter`) with fail-closed security for sensitive tiers (`auth`) and fallback to an in-memory bounded local rate limiter for standard traffic.
7. **Resilience, Concurrency & Circuit Breaking:** Integrated with `ResilientInternalExecutor`, enforcing concurrency permits (global cap: 200, per-target cap: 50), timeout profiles, and circuit breaker protection returning standard HTTP 503 and HTTP 504 errors.
8. **Automated Verification:** 78 comprehensive tests pass across 7 test classes with 0 failures, 0 errors, and 0 skips.

---

## 2. Gateway Technology Selection & Runtime Model

### 2.1 Architectural Evaluation
When selecting the gateway engine for HirrApp, two primary Spring architectures were evaluated:

| Criterion | Spring Cloud Gateway (Reactive / WebFlux) | Spring MVC + RestClient Gateway (Servlet-based) |
|---|---|---|
| **Runtime Model** | Reactive (Netty / Project Reactor) | Servlet / Virtual Threads (Tomcat / Java 21) |
| **Spring Boot Compatibility** | Requires `spring-cloud-starter-gateway` matching Boot 4.1.1 | Native to Spring Boot 4.1.1 (`spring-boot-starter-webmvc`) |
| **Classpath Harmony** | Conflicts with Servlet APIs and standard JDBC drivers | 100% compatible with shared `hyrrapp-common` contracts |
| **Blocking Code Hazard** | High: Any synchronous security or Redis call blocks event loop | Zero: Synchronous calls are isolated in virtual/platform threads |
| **Memory Footprint** | Low Netty footprint, high reactive stack complexity | **44.18 MB** executable JAR; lightweight and predictable |
| **Selection Decision** | Rejected (dependency version divergence) | **SELECTED (Optimal for Java 21 LTS + Boot 4.1.1)** |

### 2.2 Selected Technology Stack
- **Framework:** Spring Boot 4.1.1 on Java 21 LTS.
- **HTTP Client:** Spring Framework 6.2 `RestClient` configured with connection/read timeouts and Apache HttpClient pooling.
- **Security:** Spring Security 6.x configured in stateless mode with custom filter chaining.
- **JWT Cryptography:** `jjwt-api:0.12.6`, `jjwt-impl:0.12.6`, `jjwt-jackson:0.12.6`.
- **Caching & Rate Limiting:** `spring-boot-starter-data-redis` + Lettuce driver.
- **Resilience:** Circuit breakers and bulkheads provided by `hyrrapp-common.communication.resilience`.

---

## 3. Gateway vs. Backend Responsibility Matrix

The gateway acts as an edge perimeter defense, while downstream backend services remain the authoritative guardians of business invariants:

| Concern | Gateway Responsibility | Backend Service Responsibility |
|---|---|---|
| **Entry Point & Networking** | Terminate external client requests, enforce TLS, route by path prefix | Listen only on internal cluster network / loopback |
| **Authentication** | Cryptographic JWT verification, signature check, expiration check | Trust internal caller key (`x-internal-service-key`) + extract validated principal |
| **Authorization** | Coarse-grained perimeter route protection (e.g., require ADMIN for `/api/admin/**`) | Fine-grained business authorization (e.g., user is member of company, application belongs to job) |
| **Header Trust** | Strip untrusted client headers; inject authoritative `x-authenticated-user`, `x-user-id` | Consume authoritative headers without re-parsing raw JWT tokens |
| **Rate Limiting** | Edge rate limiting by IP / User ID across sensitive routes (auth, uploads) | Domain-specific quota limits (e.g., job postings per billing plan) |
| **Input Validation** | Perimeter limits: URI length $\le 2048$, headers $\le 16$ KB, body size $\le 10$ MB | Business domain validation: payload fields, email syntax, resume schemas |
| **Data Ownership** | Zero persistence, zero JPA repositories, zero database access | Authoritative table ownership, schema migrations, transactional consistency |
| **Error Handling** | Standardized `GatewayErrorResponse` for network/perimeter failures (401, 403, 404, 413, 429, 502, 503, 504) | Business domain errors (e.g., `JobClosedException`, `DuplicateCandidateException`) |

---

## 4. Reverse-Proxy Dispatching & Forwarding Architecture

Incoming HTTP requests are processed through a strictly ordered pipeline:

```
[ Client Request ]
       │
       ▼
[ GatewayHeaderSanitizationFilter ]  ──> Strips untrusted x-user-id, x-internal-service-key
       │                             ──> Blocks external requests to /internal/** (HTTP 403)
       ▼
[ GatewayDispatcherController ]
       │
       ├─► 1. URI Length Check (> 2048 chars ──> HTTP 414 URI Too Long)
       ├─► 2. Header Size Check (> 16 KB ─────> HTTP 431 Request Headers Too Large)
       ├─► 3. Route Matching (AntPathMatcher specificity comparator)
       ├─► 4. Destination Validation (Verifies target in approvedTargets set)
       ├─► 5. Loopback Prevention (Rejects targets 'gateway' or 'local' ──> HTTP 502)
       ├─► 6. Payload Size Limits (Auth: 64 KB, Forms: 5 MB, Uploads: 10 MB ──> HTTP 413)
       ├─► 7. Perimeter JWT Validation (Cryptographic HMAC, HS256/384/512, expiration ──> HTTP 401/403)
       ├─► 8. Edge Rate Limiter (Redis token bucket + local fallback ──> HTTP 429)
       ├─► 9. Concurrency Manager (Target limit: 50, global: 200 ──> HTTP 503)
       │
       ▼
[ GatewayForwardingService ]
       │
       ├─► Injects X-Correlation-ID, X-Request-ID, traceparent
       ├─► Injects Authoritative Identity: X-Authenticated-User, X-User-Id, X-User-Roles, X-Tenant-Id
       ├─► Injects Internal Service Auth: x-internal-service-key, x-caller-service
       ├─► Executes through ResilientInternalExecutor (Circuit Breaker, Bulkhead, Timeouts)
       │
       ▼
[ Target Microservice / Legacy Monolith ]
       │
       ▼
[ Response Sanitization ]  ──> Strips hop-by-hop headers (Connection, Transfer-Encoding)
       │                   ──> Appends X-RateLimit-* headers & X-Correlation-ID
       ▼
[ Client Response ]
```

---

## 5. Transitional Routing Architecture

To prevent breaking existing functionality while microservices are extracted:

1. **Default Target (`core`):**
   - By default, unextracted business capabilities route to the legacy monolithic backend running on port `8081` (or local port mapping).
   - This ensures full backward compatibility for existing controllers, sessions, and databases.
2. **Extracted Microservices Targets:**
   - Routes targeting already extracted and standalone microservices route directly to their ports:
     - `billing` $\rightarrow$ `http://localhost:8083`
     - `notification` $\rightarrow$ `http://localhost:8082`
     - `identity` $\rightarrow$ `http://localhost:8084`
3. **Feature-Flagged Cutover Overrides:**
   - `GatewayRouteRegistry.applyCutoverOverrides()` reads dynamic configuration flags:
     - `hyrrapp.gateway.cutover-identity=true` $\rightarrow$ redirects `/api/auth/**` to `identity`
     - `hyrrapp.gateway.cutover-profile=true` $\rightarrow$ redirects `/api/profile/**` to `profile`
     - `hyrrapp.gateway.cutover-company=true` $\rightarrow$ redirects `/api/company/**` to `company`
     - `hyrrapp.gateway.cutover-jobs=true` $\rightarrow$ redirects `/api/jobs/**` to `jobs`
     - `hyrrapp.gateway.cutover-applications=true` $\rightarrow$ redirects `/api/applications/**` to `application`
   - Enables canary cutover, shadow routing, and immediate rollback without code redeployment.

---

## 6. Security Boundaries & Risk Mitigations

| Threat Vector | Gateway Defense Mechanism | Verification Test |
|---|---|---|
| **Internal Route Bypassing** | External requests to `/internal/**` are denied by security filter and dispatcher | `GatewayHeaderSanitizationFilterTest` |
| **Identity Header Spoofing** | Strips `x-user-id`, `x-authenticated-user`, `x-tenant-id` from inbound client requests | `testUntrustedInboundHeadersAreStripped` |
| **Token Algorithm Confusion** | Enforces HMAC-SHA signing; explicitly rejects `none` or asymmetric keys | `testNoneAlgorithmTokenRejected` |
| **Expired / Tampered JWT** | Cryptographic signature and clock-skew expiration validation | `testExpiredTokenRejected`, `testTamperedSignature` |
| **Denial of Service (DoS) via Payload** | Dynamic body size limits: 64 KB for auth, 5 MB for forms, 10 MB for uploads | `Module13GatewayRoutingTimeoutsAndLimitsTest` |
| **Header Injection Attacks** | Rejects requests with header block exceeding 16 KB (HTTP 431) | `testHeadersTooLargeRejectedWith431` |
| **URI Buffer Overflow** | Rejects request URIs longer than 2048 characters (HTTP 414) | `testUriTooLongRejectedWith414` |
| **Brute Force & Credential Stuffing** | Edge rate limiter allows max 10 requests / 60s on auth tier | `Module12RedisEdgeRateLimitingTest` |
| **Cascading Downstream Failure** | Circuit breaker trips to OPEN on consecutive failures, shedding load with HTTP 503 | `Module13GatewayRoutingTimeoutsAndLimitsTest` |

---

## 7. Migration Limitations & Next Steps

1. **Service-to-Service Mutual Authentication (Module 06):** While the gateway injects the `x-internal-service-key`, mutual cryptographic mTLS or asymmetric internal token minting will be finalized in Module 06.
2. **Centralized Configuration & Dynamic Discovery (Module 07 & 09):** Target service URLs currently resolve via properties and local ports; dynamic service discovery (Consul / Eureka / Kubernetes DNS) will be established in later modules.
3. **Observability & Distributed Tracing (Module 10 & 34):** The gateway injects correlation IDs and W3C traceparents; centralized OpenTelemetry collection will be connected in Module 34.

