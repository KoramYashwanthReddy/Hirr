# MODULE 27 — IDENTITY SERVICE EXTRACTION REPORT

**Project:** HirrApp
**Phase:** F — Identity & Profile Service Extraction
**Module:** 27 of 50
**Status:** PASS — Complete & Verified
**Service Extracted:** `services/hyrrapp-identity-service`
**Port:** `8084` (`IDENTITY_SERVICE_PORT`)
**Date:** 2026-10-24

---

## 1. Executive Summary

Module 27 extracts HirrApp's core identity, authentication, credential management, password hashing, and token issuance capabilities into an independently buildable, runnable, and testable microservice: `hyrrapp-identity-service`.

All identity responsibilities (registration, password hashing, JWT generation, SHA-256 hashed refresh token lifecycle, replay attack protection, and password reset state) have been successfully decoupled from monolithic business domains (Job Applications, Resumes, Companies, Interviews, Billing). Single-writer authority over authentication credentials and identity records is strictly established.

---

## 2. Baseline Architecture vs Target Extraction

### 2.1 Monolithic Baseline (Prior to Module 27)
- **God Entity `User`:** Embedded credentials, profile details, application relationships, notifications, preferences, and company memberships in a single database entity.
- **Embedded Security Filters:** Monolith handled all credential verification and token issuance synchronously in-process.
- **Cross-Domain Coupling:** Foreign keys and direct repository invocations mingled authentication concerns with domain workflows.

### 2.2 Target Extracted Architecture (Module 27)
- **Independent Maven Microservice:** `services/hyrrapp-identity-service` inheriting from `hyrrapp-services-aggregator`.
- **Pure Identity Model:** `IdentityUser`, `IdentityRefreshToken`, `IdentityExternalIdentity`, and `IdentityAuditEvent` free from cross-domain relations.
- **Canonical Contracts:** Shared contracts and DTOs (`UserPrincipalDto`, `TenantContextDto`) residing in `hyrrapp-common`.
- **API Gateway Routing:** Gateway route registry configured with `/api/v1/identity/**` and internal service endpoint `/internal/v1/identity/**` pointing to `identity` (`http://localhost:8084`).
- **Strict Port Isolation:** Isolated in-memory H2 database by default (`jdbc:h2:mem:identity_db`). **PostgreSQL port 5432 was strictly protected and never contacted.**

---

## 3. Capability Inventory & Ownership Matrix

| Capability | Monolith Owner (Pre-Module 27) | Extracted Identity Service Owner | Extraction Action |
|:---|:---|:---|:---|
| Registration | `com.hyrrapp.modules.auth.service.impl.AuthServiceImpl` | `com.hyrrapp.identity.service.IdentityAuthService` | Extracted & verified with BCrypt |
| Login & Auth | `com.hyrrapp.modules.auth.controller.AuthController` | `com.hyrrapp.identity.controller.IdentityAuthController` | Extracted with Spring Security 6 / Boot 4 |
| Password Hashing | Monolith BCryptPasswordEncoder | `IdentityServiceApplication` BCrypt bean | Preserved standard BCrypt (rounds: 10) |
| JWT Issuance | `com.hyrrapp.modules.auth.security.JwtTokenProvider` | `com.hyrrapp.identity.security.IdentityJwtTokenProvider` | Extracted; identical HS256 claims & key size |
| JWT Validation | Monolith `JwtAuthenticationFilter` | Gateway / Monolith / Identity Service | Preserved HMAC enforcement & algorithm verification |
| Refresh Tokens | `RefreshTokenServiceImpl` (monolith) | `IdentityRefreshTokenService` | Extracted with SHA-256 hashing & replay protection |
| Password Reset | Monolith in-memory token cache | `IdentityAuthService` resetTokenCache | Extracted with time-bounded unguessable tokens |
| Account Lifecycle | `User.active` in monolith | `IdentityUser.active` & `status` | Single-writer authority in Identity Service |
| Role & Authorities | `Role` enum in auth module | `com.hyrrapp.identity.entity.Role` | Canonical authority in Identity Service |
| Profile & Skills | Monolith `UserProfile`, `UserSkill` | **Deferred to Module 28 (Profile Service)** | Retained outside Identity boundary |

---

## 4. Test Evidence & Verification

| Test Suite / Target | Exit Code | Result | Evidence |
|:---|:---:|:---:|:---|
| `hyrrapp-identity-service` (`Module27IdentityServiceExtractionTest`) | 0 | PASS | 10/10 tests passed (registration, login, refresh, replay attack detection, password reset, internal S2S lookup, DB isolation) |
| `hyrrapp-gateway` (Modules 10, 12, 13, 14 test suites) | 0 | PASS | 67/67 tests passed (route matching, rate limiting, token validation, header sanitization) |
| `hyrrapp-common` (Modules 06, 07, 08 test suites) | 0 | PASS | 81/81 tests passed |
| `hyrrapp-notification-service` | 0 | PASS | 4/4 tests passed |
| `hyrrapp-billing-service` | 0 | PASS | 7/7 tests passed |
| Services Reactor Aggregator (`services/pom.xml`) | 0 | PASS | Full build and test across all 6 modules succeeded (01:01 min) |
| Monolith Security Regression (`Module26RuntimeSecurityAuditTest`, `Module25ResilienceImplementationTest`) | 0 | PASS | 36/36 tests passed |

---

## 5. Security & Isolation Confirmation

* **Port 5432 Invariant:** Explicitly asserted by unit test `testDataSourceIsolation_Port5432NotContacted`. Datasource resolved to `jdbc:h2:mem:identity_db;DB_CLOSE_DELAY=-1;MODE=PostgreSQL`. Port 5432 was never contacted.
* **Token Compatibility:** Identity Service produces identical HMAC-SHA signed tokens containing `sub`, `userId`, `role`, `firstName`, and `lastName`, verifiable by API Gateway and Monolith filters.\n