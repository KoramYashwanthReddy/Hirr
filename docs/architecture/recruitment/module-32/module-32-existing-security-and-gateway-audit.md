# Module 32: Existing Security & Gateway Audit

## 1. Executive Summary
This audit inspects the security architecture, authentication mechanisms, token validation routines, service-to-service trust boundaries, tenant isolation models, and API gateway routing capabilities within HirrApp as of Module 32.

HirrApp operates primarily as a **modular monolith** with internal service communication boundaries and an **in-process transitional API Gateway router** (`com.hyrrapp.gateway`). All modules (Modules 01 through 31) share a PostgreSQL 15+ database and Spring Boot 3 context, while maintaining logical domain boundaries, tenant isolation policies, and internal service communication protocols.

---

## 2. Service Topology & Deployment Model Audit

### 2.1 Topology Classification
- **Current Model:** Modular Monolith with In-Process Gateway Layer and Asynchronous Outbox Event Subsystems.
- **Microservices Readiness:** Internal communication filters (`InternalServiceSecurityFilter`), HMAC request signing (`InternalHmacSigner`), route resolution (`GatewayRouteRegistry`), and Service JWT tokens (`JwtTokenProvider`) allow modules to be extracted into independently deployable microservices without changing the security contracts.
- **Physical Processes:** Single Spring Boot process communicating with PostgreSQL (port 5432) and Redis (caching and rate-limiting).

### 2.2 In-Process Gateway Audit (`com.hyrrapp.gateway`)
- **`GatewayProperties`:** Configures API prefixes (`/api`), header sanitization flags, timeout thresholds, and CORS policies.
- **`GatewayRouteRegistry`:** Authoritative registry holding path patterns, destination targets (`local` vs remote HTTP endpoints), authentication requirements, and rate limit tiers.
- **`GatewayHeaderSanitizationFilter` & `SanitizedHeaderHttpServletRequestWrapper`:** Ingress filter stripping untrusted headers (`X-Internal-Service-Key`, `X-Caller-Service`, `X-Tenant-ID`, `X-User-Roles`) from public traffic and blocking direct external access to `/internal/**`.
- **`GatewayForwardingService`:** Reverse proxy forwarding engine with circuit breakers, bulkheads, and timeouts for routing to extracted remote services.

---

## 3. Authentication & JWT Infrastructure Audit

### 3.1 Authentication Mechanism
- Stateless JWT bearer token authentication managed by `JwtAuthenticationFilter`, `JwtTokenProvider`, and `CustomUserDetailsService`.
- Tokens are signed using HMAC-SHA256 (`HS256`, `HS384`, `HS512`) with a cryptographically enforced minimum secret key length of 256 bits.
- Session revocation and blacklisting managed by `UserSessionService` and `TokenBlacklistService`.

### 3.2 Audit Findings & Hardening Applied in Module 32
| Area | Baseline State | Module 32 Hardening |
| :--- | :--- | :--- |
| **Token Claims** | Included `userId`, `role`, `firstName`, `lastName`. Missing explicit `iss`, `aud`, and `typ`. | Added authoritative `iss: "hyrrapp"`, `aud: "hyrrapp-api"`, `typ: "USER"`, and `notBefore` validation. |
| **Service Identity** | Authenticated solely via HMAC or pre-shared key. | Added signed **Service JWT tokens** (`typ: "SERVICE"`, `iss: "hyrrapp-service"`, `aud: "<target-service>"`, `scopes: [...]`). |
| **Token Masquerading** | User token could theoretically be passed to internal service endpoints. | Enforced strict separation: `validateUserToken()` rejects `typ: "SERVICE"`, while `validateServiceToken()` rejects `typ: "USER"`. |
| **Internal Endpoints** | `/internal/**` required `ROLE_INTERNAL_SERVICE`. | Protected by `InternalServiceSecurityFilter` supporting Service JWTs, HMAC signatures with replay nonce protection, and pre-shared key verification. |

---

## 4. Authorization & Route Boundaries Audit

### 4.1 Server-Side Authorization Invariants
- Public paths are strictly enumerated in `SecurityConfig.java` (e.g. login, registration, public job searches).
- Administrative operations under `/api/super-admin/**` and `/api/admin/**` enforce `hasRole('SUPER_ADMIN')` or `hasAnyRole('ADMIN', 'SUPER_ADMIN')`.
- Recruitment workflows under `/api/recruitment/**` and `/api/v1/recruitment/**` enforce `hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')`.
- Candidate portal routes under `/api/candidate/**` require authenticated user access.
- Actuator endpoints beyond basic health (`/actuator/health`, `/actuator/info`) are restricted to `hasAnyRole('ADMIN', 'SUPER_ADMIN')`.

### 4.2 Tenant Isolation
- Managed by `TenantContextFilter` and `TenantAuthorizationService`.
- Context descriptor is bound to `TenantContextHolder` (ThreadLocal) and strictly cleared in `finally` blocks to prevent thread-pool context leakage.
- Strict tenant paths (`/api/recruitment/`, `/api/recruiter/`, `/api/company/`, etc.) reject unauthorized cross-tenant requests with HTTP 403.

