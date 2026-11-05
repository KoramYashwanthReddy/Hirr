# HirrApp Notification & Email Microservices — Module 06 Security Verification

**Document Reference:** `docs/architecture/notification-module-06-security-verification.md`  
**Module:** Module 06 — Service-to-Service Authentication, JWT Validation & Distributed Tenant Isolation  
**Status:** Verification Completed & Passed  
**Date:** October 31, 2026  
**Audience:** Platform Architects, Principal Engineers, Security Auditors  

---

## 1. Executive Summary

This document certifies the security baseline, automated test execution, and compliance results for **Module 06 (Service-to-Service Authentication, JWT Validation & Distributed Tenant Isolation)** of the HirrApp 50-module microservices migration roadmap.

All security test suites across `hyrrapp-notification-service`, `hyrrapp-gateway`, and the shared communication security layer were executed and verified against real Spring Boot ApplicationContexts.

---

## 2. Test Execution Summary

| Test Suite | Module / Component | Tests Executed | Passed | Failures | Errors | Execution Time |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| `Module06ServiceToServiceAuthenticationTest` | Shared Common Security (`hyrrapp-common` / Monolith) | 10 | 10 | 0 | 0 | ~0.6 s |
| `Module15NotificationSecurityAndConsentTest` | `hyrrapp-notification-service` (Security & Consent) | 6 | 6 | 0 | 0 | ~1.5 s |
| `Module14NotificationApiContractAndCompatibilityTest` | `hyrrapp-notification-service` (API Contracts) | 7 | 7 | 0 | 0 | ~22.0 s |
| `Module23NotificationInboxPreferencesQuietHoursDigestTest`| `hyrrapp-notification-service` (Inbox/Digest Isolation)| 11 | 11 | 0 | 0 | ~1.8 s |
| `GatewayJwtValidationAndHeaderSanitizationTest` | `hyrrapp-gateway` (Perimeter JWT & Header Sanitization) | 11 | 11 | 0 | 0 | ~11.9 s |
| **Total Security Verification Suite** | **Ecosystem Security Tests** | **45** | **45** | **0** | **0** | **~37.8 s** |

---

## 3. Detailed Verification Scenarios

### 3.1 Service-to-Service Security (`Module06ServiceToServiceAuthenticationTest`)
1. **HMAC Signature Validation:** Internal requests signed with HMAC-SHA256 and valid timestamps pass validation.
2. **Replay Nonce Guard:** Duplicate nonces within the sliding window are detected and rejected (`Replay attack detected! Duplicate nonce`).
3. **Clock Skew Enforcement:** Requests with timestamps diverging more than 300,000ms (5 minutes) are rejected.
4. **Untrusted Identity Blocking:** Requests from unapproved service caller identities (`untrusted-rogue-service`) are rejected.
5. **Caller Authorization Matrix:** Fine-grained endpoint permissions are enforced per caller service (`hirrapp-jobs` denied `POST /internal/billing/admin/reset`).

### 3.2 Gateway Perimeter Verification (`GatewayJwtValidationAndHeaderSanitizationTest`)
1. **Valid Token Dispatching:** Valid HMAC-SHA256 JWT tokens pass authentication; `X-User-Id`, `X-User-Email`, `X-User-Role` headers are injected downstream.
2. **Expired Token Rejection:** Tokens with `exp < now` are rejected with `HTTP 401 Unauthorized` and message `JWT token has expired`.
3. **Malformed Token Rejection:** Invalid token structures are rejected with `HTTP 401 Unauthorized` and message `JWT token structure is malformed`.
4. **Missing Subject Rejection:** Tokens without a `sub` claim are rejected with `HTTP 401 Unauthorized` and message `JWT subject claim is required`.
5. **Untrusted Header Stripping:** Client-supplied spoofed headers (`X-User-Id`, `X-Tenant-Id`, `X-Internal-Service-Key`) are stripped before routing to downstream microservices.
6. **Role-Based Access Control:** Unauthorized callers attempting to access `/api/admin/**` routes without `ROLE_ADMIN` receive `HTTP 403 Forbidden`.

### 3.3 Service Internal Authentication (`InternalNotificationAuthFilter`)
1. **Internal Endpoint Protection:** Unauthenticated requests to `/internal/**` fail with `HTTP 403 Forbidden` (`UNAUTHORIZED_INTERNAL_CALL`).
2. **Shared Secret Validation:** Requests with valid `X-Internal-Service-Key` are authenticated with authorities `ROLE_INTERNAL_SERVICE` and `ROLE_ADMIN`.
3. **Approved Caller Whitelist:** Callers declaring an unapproved `X-Caller-Service` identity (e.g., `malicious-service`) are rejected with `HTTP 403 Forbidden` (`UNAUTHORIZED_CALLER_SERVICE`).

### 3.4 Tenant Isolation & User Boundary Verification (`Module15` & `Module23`)
1. **User Segregation:** Authenticated user 301 cannot read, mark as read, or modify preferences for user 302.
2. **Tenant Scoping:** Company admins can only manage notification templates and policies for their own `company_id`.
3. **Context Cleanup:** `InternalTenantContext.clear()` executes reliably in filter `finally` blocks, ensuring zero thread pool context leakage.
4. **SSE Ticket Security:** Single-use tickets expire within 60 seconds and cannot be reused or shared across users.

---

## 4. Compliance Sign-Off Matrix

| Requirement / Standard | Implementation Mechanism | Status | Evidence |
| :--- | :--- | :--- | :--- |
| **RFC 7519 JWT Compliance** | JJWT 0.12.6 parsing & validation | Verified | `NotificationJwtTokenProvider.java` |
| **OWASP ASVS 4.0 - Authentication** | Dual-control perimeter + service secret | Verified | `GatewayJwtValidator.java`, `InternalNotificationAuthFilter.java` |
| **OWASP ASVS 4.0 - Multi-Tenancy** | Thread-bound `InternalTenantContext` + scoped queries | Verified | `Module15NotificationSecurityAndConsentTest.java` |
| **CWE-287 (Improper Authentication)** | Unauthenticated `/api/**` blocked with 401 | Verified | `NotificationSecurityConfiguration.java` |
| **CWE-284 (Improper Access Control)** | Cross-user notification mutations blocked with 403/404 | Verified | `Module23NotificationInboxPreferencesQuietHoursDigestTest.java` |
| **CWE-294 (Authentication Bypass by Capture-replay)**| Nonce-based replay guard with sliding window cache | Verified | `ReplayNonceGuard.java` |
| **Thread Safety & Context Isolation** | Explicit `finally` block `clear()` | Verified | `NotificationJwtAuthenticationFilter.java` |

---

## 5. Module 06 Sign-Off

Module 06 (Service-to-Service Authentication, JWT Validation & Distributed Tenant Isolation) is hereby certified as complete, verified, and ready for production deployment within the HirrApp microservices roadmap.
