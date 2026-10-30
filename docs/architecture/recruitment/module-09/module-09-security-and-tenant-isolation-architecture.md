# HirrApp Module 09 — Recruitment Security, Tenant Isolation & Data Integrity Architecture

**Document Reference:** `docs/architecture/recruitment/module-09/module-09-security-and-tenant-isolation-architecture.md`  
**Module ID:** Module 09  
**Module Name:** Recruitment Security, Tenant Isolation & Data Integrity Architecture  
**Phase:** Phase 2 — Database, Security & Core Engine Architecture  
**Status:** COMPLETE / CANONICAL SPECIFICATION  
**Date:** October 2026  
**Auditor:** Principal Application Security Architect, Multi-Tenant SaaS Architect & Enterprise Java Security Engineer  

---

## 1. Executive Summary & Architectural Scope

HirrApp is an enterprise recruitment and talent acquisition platform designed to serve multiple corporate tenants, recruitment agencies, hiring managers, interviewers, and individual job-seeking candidates. Because the platform processes sensitive personal identity data, employment histories, compensation benchmarks, evaluations, and binding contractual job offers, the security architecture must guarantee:
1. **Cryptographic Identity Verification & Session Integrity:** Stateless JWT-based authentication paired with server-side distributed token revocation and rate limiting.
2. **Deterministic Multi-Tenant Boundary Isolation:** Company-owned resources (requisitions, candidate pipelines, scorecards, offers) must be physically or logically partitioned by tenant ID (`company_id`), verified on every database read and write.
3. **Decoupled Candidate Privacy Boundaries:** Candidate identity profiles exist independently of company tenant spaces; candidate data is shared with employers only through deliberate, consent-governed application snapshots.
4. **Context-Aware, Fine-Grained Authorization:** Role-based access control (RBAC) combined with relationship-based access control (ReBAC) and attribute-based access control (ABAC). Having `ROLE_RECRUITER` grants zero access unless the recruiter has an active membership in the target company and is authorized for the specific application.
5. **Zero-Trust Inter-Service Communication:** Defense-in-depth protection for modular monolith boundaries transitioning into independently deployable microservices (Module 06) via HMAC/mTLS signatures and scoped service tokens.

---

## 2. Current Architecture vs. Target Architecture Analysis

Based on repository inspection of `careertrack-backend`, the current system and target security model are contrasted below:

| Architectural Dimension | Current Codebase Implementation (`VERIFIED`) | Target Modernized Security Architecture (`TARGET SPECIFICATION`) |
| :--- | :--- | :--- |
| **System Packaging** | **Modular Monolith** sharing a single Spring Boot runtime, single PostgreSQL database schema, and single Redis instance. | **Independently Deployable Microservices** (Module 06) partitioned by bounded context (Auth, Application, Interview, Offer, Analytics) with decoupled databases. |
| **Authentication** | `JwtAuthenticationFilter` checks HS256 JWT signature via `JwtTokenProvider`, validates session in `UserSessionService`, and loads user via `CustomUserDetailsService` on *every* request. | **Stateless Asymmetric JWTs (RS256)** verified at the API Gateway, propagating signed identity claims (`X-User-Id`, `X-Company-Id`, `X-Roles`) downstream. |
| **Role Representation** | Two distinct enums exist: Global `Role` (`USER`, `ADMIN`, `SUPER_ADMIN`, `RECRUITER`, etc.) and Scoped `CompanyRole` (`COMPANY_OWNER`, `COMPANY_ADMIN`, `RECRUITER`, `HIRING_MANAGER`, `INTERVIEWER`). | **Strict Hierarchical RBAC**: Global identity (`USER` or `SYSTEM_ADMIN`) is separated from tenant-scoped capabilities; authorities in `UserPrincipal` are strictly bound to `(companyId, CompanyRole)`. |
| **Tenant Isolation** | `TenantContextFilter` runs `TenantAuthorizationService` to inspect headers (`X-Company-ID`), query params, or URI regex. Stores in `TenantContextHolder` (ThreadLocal). | **Universal Enforced Tenant Boundary**: Every recruitment route is registered under `isStrictTenantScopedPath`; automated Hibernate filters or AOP interceptors enforce `company_id` on all queries. |
| **Authorization Enforcement** | Inconsistent: some controllers use `@PreAuthorize("hasRole('RECRUITER')")` without company checks; others call `CompanyAccessPolicyService.enforceCompanyMembership()`. | **Unified Two-Tier Authorization Engine**: Method-level security enforces both capability and resource ownership (`@PreAuthorize("@recruitmentSecurity.hasAccess(principal, #applicationId, 'MOVE_STAGE')")`). |
| **Inter-Service Security** | `InternalServiceSecurityFilter` protects `/internal/**` via shared pre-shared secret key or HMAC and `ReplayNonceGuard`. | **Mutual TLS (mTLS) + Scoped Service JWTs**: Ephemeral 5-minute RSA service tokens with audience validation and fine-grained OAuth2 scopes. |
| **Audit Logging** | `TenantSecurityAuditLogger` records tenant events (`TENANT_ACCESS_DENIED`, `CROSS_TENANT_ADMIN_ACCESS`); `AuthSecurityAuditLogger` logs auth events. | **Centralized Immutable Audit Ledger**: Structured JSON audit stream capturing actor, tenant, entity, version, action, IP, and outcome, mirrored to tamper-resistant storage. |

---

## 3. Trust Boundaries & Security Enclaves

The recruitment security architecture defines five strict trust boundaries:

```
[ UNTRUSTED INTERNET ]
         |
    (TLS 1.3 / WAF / Cloudflare)
         |
+--------v--------------------------------------------------------------------+
| ENCLAVE 1: PUBLIC / API GATEWAY EDGE                                        |
| - RateLimitingFilter (DDoS & Brute Force Protection)                        |
| - GatewayHeaderSanitizationFilter (Strips forged X-User-Id / X-Company-Id)  |
| - CORS & Security Headers (CSP, HSTS, X-Frame-Options: DENY)               |
+--------+--------------------------------------------------------------------+
         |
         v
+--------+--------------------------------------------------------------------+
| ENCLAVE 2: AUTHENTICATION & IDENTITY PERIMETER                             |
| - JwtAuthenticationFilter (HS256 -> RS256 Signature Validation)             |
| - TokenBlacklistService (Checks Redis revoked session / logout state)       |
| - TenantContextFilter (Establishes & validates active Company Membership)   |
+--------+--------------------------------------------------------------------+
         |
    (Authenticated SecurityContextHolder & TenantContextHolder)
         |
+--------v--------------------------------------------------------------------+
| ENCLAVE 3: BUSINESS DOMAIN & RECRUITMENT LOGIC                              |
| - Candidate Portal Space (Sanitized self-service access)                    |
| - Corporate Tenant Space (Recruiter, Hiring Manager, Interviewer Workspaces)|
| - CompanyAccessPolicyService (Enforces company approval & membership)       |
| - ApplicationStateEngineService (Lifecycle state machine transitions)       |
+--------+--------------------------------------------------------------------+
         |
    (ACID Database Transactions & Internal Service Bus)
         |
+--------v--------------------------------------------------------------------+
| ENCLAVE 4: DATA PERSISTENCE & CACHING TIER                                  |
| - PostgreSQL Database (Row-Level Security, Tenant Foreign Keys, Indexes)    |
| - outbox_events (Reliable asynchronous domain event dispatch)               |
| - Redis (Tenant-prefixed caching, distributed locks, rate limit buckets)    |
+--------+--------------------------------------------------------------------+
         |
    (HMAC / mTLS / ReplayNonceGuard)
         |
+--------v--------------------------------------------------------------------+
| ENCLAVE 5: ASYNCHRONOUS CONSUMERS & BACKGROUND WORKERS                      |
| - Scheduled SLA Task Monitors                                               |
| - Outbox Event Dispatchers                                                  |
| - Email & Webhook Delivery Pipelines                                        |
+-----------------------------------------------------------------------------+
```

---

## 4. Key Verified Findings & Architectural Vulnerabilities

Repository inspection uncovered the following concrete findings that must be addressed:

1. **Authority Flattener Defect in `UserPrincipal.java:34` (`VERIFIED`):**
   - *Evidence:* When `UserPrincipal.create(user, memberships)` runs, it iterates over all companies where the user is an active member and adds `new SimpleGrantedAuthority("ROLE_" + member.getRole().name())` into a single flat set.
   - *Security Risk:* If User A is a `RECRUITER` at Company 10 and an ordinary `INTERVIEWER` at Company 20, their security principal holds `ROLE_RECRUITER` for *every* request. Any endpoint relying purely on `@PreAuthorize("hasRole('RECRUITER')")` will permit User A to perform recruiter operations on Company 20 resources!
2. **Unenforced Path Whitelist in `TenantContextFilter.java:76` (`VERIFIED`):**
   - *Evidence:* Method `isStrictTenantScopedPath(uri)` only matches `/api/recruiter/`, `/api/hiring-manager/`, `/api/interviewer/`, `/api/company/`, and `/api/company-verification/`.
   - *Security Risk:* Core recruitment paths like `/api/applications`, `/api/v1/applications`, `/api/interviews`, `/api/recruitment/decisions`, and `/api/offers` are NOT listed in `isStrictTenantScopedPath`. If tenant resolution encounters an invalid company parameter, the exception is swallowed and request execution proceeds without an active tenant context.
3. **Database State Mutation Bypass in `HiringManagerController.java:382` (`VERIFIED`):**
   - *Evidence:* `makeHiringDecision` executes `application.setStatus(decision)` directly via entity setter rather than delegating to the lifecycle engine.
   - *Security Risk:* Bypasses company access verification, audit logging, and outbox event creation.
4. **Token Revocation Storage (`VERIFIED`):**
   - *Evidence:* `RedisTokenBlacklistStore.java` and `InMemoryTokenBlacklistStore.java` are present in `com.hyrrapp.modules.auth.service`. If Redis is unavailable, the system fails over to in-memory, which lacks cluster-wide synchronization.

---

**Next Artifact:** `module-09-role-permission-and-resource-access-matrix.md`

