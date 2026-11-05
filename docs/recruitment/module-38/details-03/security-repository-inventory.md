# Module 38: Security Repository Inventory & Architecture Audit

## 1. Overview

This document records the actual security components, configuration classes, servlet filters, authentication providers, authorization interceptors, repositories, and data models discovered during the repository audit of HirrApp.

---

## 2. Spring Security Filter Chain

The primary security configuration resides in `com.hyrrapp.config.SecurityConfig` (`@Configuration`, `@EnableWebSecurity`, `@EnableMethodSecurity`).

Requests pass through a deterministic chain of pre-authentication and authorization filters:
1. `SafeHttpLoggingFilter`: Redacts sensitive headers, tokens, and authorization parameters from incoming HTTP logs.
2. `CorrelationFilter`: Establishes `X-Correlation-ID` and MDC trace logging.
3. `GatewayHeaderSanitizationFilter`: Strips untrusted proxy/gateway headers from external callers.
4. `RateLimitingFilter`: Tiered token-bucket/sliding-window rate limiting keyed by authenticated user or client IP.
5. `InternalServiceSecurityFilter`: Protects `/internal/**` endpoints via HMAC signature validation and nonce replay guards.
6. `ApiKeyAuthenticationFilter`: Validates integration partner API keys where configured.
7. `JwtAuthenticationFilter`: Extracts `Authorization: Bearer <token>`, validates signature and claims, and establishes `SecurityContextHolder`.
8. `TenantContextFilter`: Resolves explicit `X-Company-ID` or path parameter, verifies active company membership, and sets `TenantContextHolder`.
9. `PlatformMaintenanceFilter`: Intercepts non-admin traffic during scheduled system maintenance windows.
10. `UsernamePasswordAuthenticationFilter`: Standard Spring Security authentication processor.

---

## 3. Authentication Infrastructure

| Component | Class Name | Functionality |
|:---|:---|:---|
| **JWT Provider** | `JwtTokenProvider` | Generates and cryptographically validates HS256 tokens; checks expiration, not-before, algorithm, issuer, and audience. |
| **User Details Service** | `CustomUserDetailsService` | Loads active user accounts, verified emails, and global roles from `UserRepository`. |
| **Authentication EntryPoint** | `JwtAuthenticationEntryPoint` | Intercepts unauthenticated requests; returns RFC 7807 JSON `401 Unauthorized`. |
| **Access Denied Handler** | `CustomAccessDeniedHandler` | Intercepts unauthorized/forbidden requests; returns RFC 7807 JSON `403 Forbidden`. |
| **Password Encoder** | `BCryptPasswordEncoder` | Work factor 10 BCrypt password hashing for credentials at rest. |

---

## 4. Multi-Tenant Authorization & Isolation Services

| Component | Class Name | Functionality |
|:---|:---|:---|
| **Tenant Filter** | `TenantContextFilter` | Enforces tenant resolution on all `/api/recruiter/**`, `/api/recruitment/**`, and `/api/company/**` endpoints. |
| **Tenant Service** | `TenantAuthorizationServiceImpl` | Queries `CompanyMemberRepository` for active membership in requested tenant; rejects cross-tenant spoofing. |
| **Thread Context** | `TenantContextHolder` | Scopes verified `TenantContextDescriptor` to request thread; guarantees `clear()` in `finally` block. |
| **Audit Telemetry** | `TenantSecurityAuditLogger` | Durable structured logging of `TENANT_CONTEXT_RESOLVED`, `TENANT_ACCESS_DENIED`, and `CROSS_TENANT_ADMIN_ACCESS`. |

---

## 5. Recruitment REST Controllers & Security Scopes

| Controller | Base Path | Declared Security Scope |
|:---|:---|:---|
| `RecruitmentDocumentController` | `/api/recruitment/documents` | `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")` |
| `HiringCollaborationController`| `/api/recruitment/decisions` | `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")`; `/override` restricted to `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN` |
| `JobOfferController` | `/api/recruitment/offers` | `@PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")`; `/approve` restricted to `COMPANY_ADMIN`, `COMPANY_OWNER`, `ADMIN` |
| `CandidateOfferController` | `/api/v1/candidate/offers` | `@PreAuthorize("isAuthenticated()")` with strict ownership validation (`candidateId == user.id`) |
| `CandidatePreHireController` | `/api/candidate/pre-hire` | `@PreAuthorize("isAuthenticated()")` with case ownership check |
| `RecruiterPreHireVerificationController` | `/api/v1/recruitment/pre-hire` | Recruiter tenant-scoped verification management |
| `ScreeningWorkflowController` | `/api/recruitment/screening` | Recruiter tenant-scoped screening queue and evaluation |
| `InterviewEvaluationController`| `/api/v1/interviews/{id}/evaluations` | Interviewer assigned access with blind-review enforcement |

---

## 6. Repository Data Access & Query Scope

Recruitment entities enforce tenant scoping through indexed `company_id` columns and parameterized JPQL queries:
- `JobOfferRepository`: `findByIdAndCompanyId(offerId, companyId)`
- `HiringDecisionRepository`: `findByApplicationIdAndCompanyId(applicationId, companyId)`
- `ApplicationDocumentRepository`: `findByIdAndCompanyId(documentId, companyId)`
- `PreHireWorkflowRepository`: `findByCompanyIdAndStatus(...)`
- Parameterized queries eliminate all SQL/JPQL injection attack surfaces.

