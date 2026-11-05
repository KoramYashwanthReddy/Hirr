# Module 14 — Gateway Security & Compatibility Certification

## Executive Summary

| Attribute | Details |
| :--- | :--- |
| **Project** | HirrApp Enterprise Platform |
| **Phase** | Phase C — API Gateway, Security & Traffic Management |
| **Module** | Module 14 of 50 |
| **Module Name** | Gateway Security & Compatibility Certification |
| **Status** | **PASS** (Certified with Verified Evidence) |
| **Verification Scope** | Modules 09–13 Synthesis, Perimeter Attack Surface, Cryptographic JWT Validation, Role Normalization, Anti-Spoofing, Internal Route Defense-in-Depth, Redis Rate Limiting, Timeouts & Resource Bounds, Error Envelope & Non-Disclosure, Frontend Compatibility |
| **Automated Tests Executed** | 67 tests in `services/hyrrapp-gateway`, 159 tests across `services/pom.xml` reactor |
| **Test Failures / Errors** | 0 Failures, 0 Errors |
| **Database Safety** | PostgreSQL port 5432 strictly untouched; 100% isolated unit and MockMvc test doubles |

---

## 1. Certification Scope & Architecture Baseline

Module 14 represents the formal certification gate for Phase C (API Gateway, Security & Traffic Management) of the HirrApp microservices migration plan. It verifies that the edge API Gateway operates as an independently deployable reverse-proxy and perimeter security enforcement point that harmonizes routing, security, rate limiting, and resource bounds without regressing existing monolith or extracted microservice functionality.

### Architecture Examined

* **Edge Gateway Module**: `services/hyrrapp-gateway` running on Java 21 and Spring Boot 4.x.
* **Perimeter Filters**:
  * `GatewayHeaderSanitizationFilter`: OncePerRequest perimeter filter that sanitizes untrusted client-supplied identity/tenant headers, enforces CRLF prevention, and immediately blocks direct external calls to internal service paths (`/internal/**`).
  * `GatewaySecurityConfiguration`: Stateless Spring Security filter chain enforcing perimeter authorization, permitting `/api/**` to be governed by the gateway dispatcher, permitting `/actuator/health/**`, and strictly rejecting `/internal/**`.
* **Universal Edge Dispatcher**:
  * `GatewayDispatcherController`: Governs all `/api/**` and `/internal/**` paths. Enforces URL length bounds (HTTP 414), header size limits (HTTP 431), payload size limits (HTTP 413), route resolution via specificity comparison, cryptographic JWT validation, role-based access control, distributed Redis edge rate limiting (HTTP 429), and outbound concurrency permits (HTTP 503).
* **Downstream Forwarding Service**:
  * `GatewayForwardingService`: Integrates with `InternalRestClientFactory`, applies route-specific connection/read timeouts, injects authoritative identity (`X-User-Id`, `X-User-Roles`, `X-Authenticated-User`, `X-Tenant-Id`, `X-Company-Id`), injects internal mutual service authentication credentials (`X-Caller-Service`, `X-Internal-Service-Key`), strips hop-by-hop response headers, and maps upstream timeouts to HTTP 504 `GATEWAY_UPSTREAM_TIMEOUT`.

---

## 2. Review of Modules 09–13 Implementation & Evidence

| Prior Module | Focus Area | Verified Implementation | Test Evidence | Certification Assessment |
| :--- | :--- | :--- | :--- | :--- |
| **Module 09** | Route Inventory & Compatibility | `GatewayRouteRegistry` with 38 canonical routes; deterministic specificity comparator via `AntPathMatcher`. | `GatewayRouteInventoryAndCompatibilityTest.java` (6 tests) | **CERTIFIED** |
| **Module 10** | Gateway JWT Validation & Header Sanitization | `GatewayJwtValidator` (HMAC-SHA256/384/512, expiration, subject, clock skew) & `SanitizedHeaderHttpServletRequestWrapper`. | `GatewayJwtValidationAndHeaderSanitizationTest.java` (15 tests) | **CERTIFIED** |
| **Module 11** | Internal Service Authentication | `InternalTenantContext`, `InternalServiceProperties`, caller service allowlist, shared HMAC secret token injection. | `CommonContractsAndCommunicationTest.java` & `BillingServiceIntegrationTest.java` | **CERTIFIED** |
| **Module 12** | Redis Edge Rate Limiting | `GatewayRateLimiter`, `DefaultRedisRateLimitOperations` with atomic Lua script (`INCRBY` + TTL), sensitive tier fail-closed, bounded local fallback. | `Module12RedisEdgeRateLimitingTest.java` (9 tests) | **CERTIFIED** |
| **Module 13** | Timeouts & Resource Limits | 6 timeout profiles (`FAST_API` through `WEBHOOK`), 4 request body profiles (`AUTH` 64KB, `STANDARD` 1MB, `FORM` 5MB, `UPLOAD` 10MB), global/per-target concurrency semaphore bulkheads. | `Module13GatewayRoutingTimeoutsAndLimitsTest.java` (10 tests) | **CERTIFIED** |

---

## 3. Threat Modeling & Attack Surface Verification

An extensive threat audit of the gateway perimeter was performed against STRIDE principles:

1. **Spoofing (Identity Impersonation)**:
   * *Threat*: An external attacker injects `X-User-Id`, `X-User-Roles`, `X-Company-Id`, or `X-Tenant-Id` headers into public requests to impersonate company administrators or other tenants.
   * *Enforcement & Verification*: `SanitizedHeaderHttpServletRequestWrapper` strips all `X-User-*`, `X-Company-*`, `X-Tenant-*`, `X-Organization-*`, `X-Caller-*`, `X-Internal-*`, and `X-Hyrr-*` headers at the servlet filter entry point. Furthermore, `GatewayForwardingService` uses an explicit allowlist of forwarded headers (`Authorization`, `Content-Type`, `Accept`, `X-Requested-With`, `User-Agent`) and injects identity headers strictly from cryptographically verified JWT claims.
2. **Tampering (Token & Payload Manipulation)**:
   * *Threat*: Attackers alter JWT payloads, sign with a forged key, use expired tokens, or attempt algorithm confusion ("none" or asymmetric algos).
   * *Enforcement & Verification*: `GatewayJwtValidator` validates HMAC signatures against the 256-bit secret, rejects tokens signed with attacker keys (verified in `testForgedSignatureRejected`), rejects expired tokens (`testExpiredTokenRejected`), rejects premature tokens with future `nbf` claims (`testPrematureTokenRejected`), and enforces strict algorithm prefix matching (`HS*`).
3. **Repudiation (Tracing & Auditability)**:
   * *Threat*: Requests cannot be correlated across microservices, hindering security incident response.
   * *Enforcement & Verification*: Correlation IDs are extracted or generated at the perimeter via `CorrelationContext` and injected into every downstream request (`X-Correlation-Id`, `X-Request-Id`) and response header.
4. **Information Disclosure (Internal Leakage)**:
   * *Threat*: Error responses leak Java stack traces, database credentials, internal cluster IPs, or backend hostnames.
   * *Enforcement & Verification*: `GatewayErrorResponse` standardizes all error payloads. Tests verify that stack traces, database connection strings, passwords, and internal hostnames are strictly excluded from all error bodies.
5. **Denial of Service (Resource Exhaustion)**:
   * *Threat*: Attackers exhaust memory or thread pools using massive request bodies, gigantic URIs, huge header blocks, slow downstream requests, or excessive request floods.
   * *Enforcement & Verification*: Gateway enforces 2,048-char URI limits (HTTP 414), 16 KB header limits (HTTP 431), 64 KB / 1 MB / 5 MB / 10 MB payload limits (HTTP 413), dual-tier concurrency semaphores (global ceiling 200, target ceiling 50 with HTTP 503 fast-failure), route-specific timeouts (HTTP 504), and distributed Redis rate limiting (HTTP 429).
6. **Elevation of Privilege (Role Bypass)**:
   * *Threat*: Unprivileged users access `/api/admin/**` or `/api/super-admin/**` endpoints.
   * *Enforcement & Verification*: `GatewayDispatcherController` inspects `route.getRolesAllowed()`, comparing against principal roles with normalized `ROLE_` prefix tolerance. Verified in `testAdminRouteRejectsNonAdminRole` (HTTP 403), `testAdminRouteAllowsAdminRole` (HTTP 200), and `testAdminRouteAllowsPrefixedRoleAdmin` (HTTP 200).

---

## 4. Key Defects Remediated in Module 14

1. **Header Sanitization Gaps Sealed (`SanitizedHeaderHttpServletRequestWrapper.java`)**:
   * *Finding*: `x-company-id`, `x-company-roles`, `x-organization-id`, `x-caller-identity`, and custom `x-hyrr-*` headers were not explicitly listed in `UNTRUSTED_EXTERNAL_HEADERS`.
   * *Remediation*: Added these headers and a wildcard prefix check `lower.startsWith("x-hyrr-")`.
2. **Missing Canonical Upload and V1 Routes Added (`GatewayRouteRegistry.java`)**:
   * *Finding*: Routes `/api/resumes/**`, `/api/documents/**`, `/api/files/**`, `/api/v1/company/**`, `/api/v1/companies/**`, and `/api/v1/interviews/**` were mapped in the controller but missing from the route registry, causing false 404s for legitimate uploads.
   * *Remediation*: Registered default routes with `UPLOAD` and `STANDARD` profiles across registry and controller.
3. **Role Prefix Normalization Added (`GatewayUserPrincipal.java`)**:
   * *Finding*: Comparing `ROLE_ADMIN` against `ADMIN` failed due to strict string equality.
   * *Remediation*: Implemented `normalizeRole(String r)` stripping `ROLE_` prefix during authority comparison.
4. **Premature Token (NBF) Contract Handling (`GatewayJwtValidator.java`)**:
   * *Finding*: Tokens with future `notBefore` claims threw generic `JwtException` rather than returning a clear RFC-standard error code.
   * *Remediation*: Added `catch (PrematureJwtException)` returning `TOKEN_NOT_YET_VALID`.
5. **Dual Tenant Context Propagation (`GatewayForwardingService.java`)**:
   * *Finding*: Downstream services expected either `X-Tenant-Id` or `X-Company-Id`.
   * *Remediation*: Injected both `X-Tenant-Id` and `X-Company-Id` from validated principal claims.
6. **Defense-in-Depth Filter Activation (`GatewayProperties.java`)**:
   * *Finding*: `blockDirectInternalAccess` was defaulted to `false`.
   * *Remediation*: Updated default to `true` to ensure the servlet filter blocks direct `/internal/**` external calls immediately.

---

## 5. Certification Decision

**FINAL DECISION: PASS (CERTIFIED)**

The HirrApp API Gateway is formally certified for production-grade security, deterministic routing, bounded resource usage, zero-trust perimeter identity propagation, distributed edge rate limiting, and comprehensive API/frontend backward compatibility. All 28 acceptance criteria are satisfied with verified automated test evidence. The platform is ready to proceed to **Phase D (Data Architecture & Service Decoupling)** starting with **Module 15 — Cross-Domain JPA Coupling Inventory**.
