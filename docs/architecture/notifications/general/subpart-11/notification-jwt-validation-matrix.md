# HirrApp Notification & Email Microservices — JWT Validation Matrix

**Document Reference:** `docs/architecture/notification-jwt-validation-matrix.md`  
**Module:** Module 06 — Service-to-Service Authentication, JWT Validation & Distributed Tenant Isolation  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Security Architects, Backend Engineers, QA Engineers  

---

## 1. Executive Summary

This document defines the JSON Web Token (JWT) specification, signing mechanisms, claims structure, and validation matrix implemented across the HirrApp Notification and Email Microservices ecosystem (`hyrrapp-notification-service`, `hyrrapp-gateway`, `hyrrapp-monolith`).

Tokens conform to RFC 7519 and are processed using the JJWT (Java JWT) 0.12.6 library.

---

## 2. JWT Cryptographic Specification

| Property | Value | Notes & Compliance |
| :--- | :--- | :--- |
| **Algorithm** | HMAC using SHA-256 (`HS256`) | Cryptographically secure symmetric signature. |
| **Secret Key Length** | Minimum 256 bits (32 bytes) | Verified at application bootstrap (`Keys.hmacShaKeyFor`). |
| **Token Format** | Standard Compact Serialization | `<Header>.<Payload>.<Signature>` |
| **Target Architecture Evolution** | Transition to Asymmetric (`RS256` / `Ed25519`) | Target for Module 08/09 when Identity Service issues JWKS endpoints. |
| **Clock Skew Tolerance** | 60 seconds (1 minute) | Accommodates minor server NTP divergence across container cluster. |
| **Default Access Token Expiry** | 3600 seconds (1 hour) | Limits vulnerability window in the event of client token theft. |
| **Refresh Token Expiry** | 604800 seconds (7 days) | Stored securely with HTTP-only cookies and database persistence. |

---

## 3. Standard Claims & Claims Validation Rules

```json
{
  "sub": "301",
  "email": "candidate301@example.com",
  "roles": "CANDIDATE",
  "company_id": 100,
  "iat": 1798729200,
  "exp": 1798732800,
  "iss": "hyrrapp-identity-service",
  "aud": "hyrrapp-platform"
}
```

### 3.1 Claims Validation Matrix

| Claim Name | Claim Type | Validation Rule | Mandatory | Behavior on Validation Failure |
| :--- | :--- | :--- | :--- | :--- |
| **`sub` (Subject)** | String / Numeric | Must be non-null, non-blank, and parseable to numeric `userId` (Long). | **Yes** | Rejects token with `401 Unauthorized` / Logs warning `JWT subject claim is required`. |
| **`exp` (Expiration)** | Unix Timestamp (Seconds) | Must be strictly in the future (`exp > Instant.now() - clockSkew`). | **Yes** | Rejects token with `401 Unauthorized` (`ExpiredJwtException`). |
| **`iat` (Issued At)** | Unix Timestamp (Seconds) | Must be in the past or present (`iat <= Instant.now() + clockSkew`). | **Yes** | Rejects token if issued in the future. |
| **`roles` / `role`** | String or List | Must match supported roles (`USER`, `CANDIDATE`, `RECRUITER`, `ADMIN`, `SUPERADMIN`, `COMPANY_ADMIN`). | **No** (Defaults to `ROLE_USER`) | Falls back to lowest privilege `ROLE_USER` if omitted. |
| **`company_id` / `tenant_id`** | Numeric (Long) | If present, must be a valid positive non-zero Long. Binds `InternalTenantContext`. | **Conditional** (Mandatory for multi-tenant recruiter/company operations) | If absent, user operates in personal/candidate context (`tenantId = null`). |
| **`iss` (Issuer)** | String | Expected issuer: `hyrrapp-identity-service` or `hyrrapp-monolith`. | Optional (Validated in gateway) | Blocked if issuer mismatch detected during strict federated auth. |
| **`aud` (Audience)** | String / List | Expected audience: `hyrrapp-platform` or `hyrrapp-notification-service`. | Optional | Evaluated during API Gateway route dispatching. |

---

## 4. Token Parsing & Security Filter Workflow

```
[ Incoming Request with Authorization: Bearer <token> ]
                     │
                     ▼
┌────────────────────────────────────────────────────────┐
│     NotificationJwtAuthenticationFilter.doFilter()      │
│  1. Extract Authorization header                       │
│  2. Strip "Bearer " prefix                             │
│  3. Check StringUtils.hasText()                        │
└────────────────────┬───────────────────────────────────┘
                     │ Token present
                     ▼
┌────────────────────────────────────────────────────────┐
│     NotificationJwtTokenProvider.validateToken()       │
│  1. Parse compact claims with signing key              │
│  2. Catch ExpiredJwtException -> return false          │
│  3. Catch MalformedJwtException -> return false        │
│  4. Catch SignatureException -> return false           │
│  5. Catch IllegalArgumentException -> return false     │
└────────────────────┬───────────────────────────────────┘
                     │ Valid (true)
                     ▼
┌────────────────────────────────────────────────────────┐
│             Claims Extraction & Binding                │
│  - tokenProvider.getUserId(jwt)       -> userId        │
│  - tokenProvider.getEmail(jwt)        -> email         │
│  - tokenProvider.getRole(jwt)         -> role          │
│  - tokenProvider.getCompanyId(jwt)    -> companyId     │
└────────────────────┬───────────────────────────────────┘
                     │
                     ▼
┌────────────────────────────────────────────────────────┐
│           SecurityContext & Tenant Setup               │
│  - NotificationPrincipal.of(userId, email, role, ...)  │
│  - SecurityContextHolder.getContext().setAuth(...)     │
│  - InternalTenantContext.setTenantId(companyId)        │
└────────────────────┬───────────────────────────────────┘
                     │
                     ▼
┌────────────────────────────────────────────────────────┐
│                  filterChain.doFilter()                │
│             (Execute downstream handlers)              │
└────────────────────┬───────────────────────────────────┘
                     │
                     ▼ (finally)
┌────────────────────────────────────────────────────────┐
│               InternalTenantContext.clear()            │
│          (Prevent thread local memory leaks)           │
└────────────────────────────────────────────────────────┘
```

---

## 5. Gateway vs. Service Validation Comparison

| Validation Dimension | API Gateway (`GatewayJwtValidator`) | Notification Service (`NotificationJwtTokenProvider`) |
| :--- | :--- | :--- |
| **Execution Point** | Edge network ingress | In-process service filter |
| **Token Validation** | Validates signature, expiry, and non-empty subject | Validates signature, expiry, subject, and claims |
| **Role Authorization** | Checks route-level required roles (`ADMIN`, `USER`) | Enforces method-level `@PreAuthorize` & URL matchers |
| **Header Propagation** | Strips incoming client `X-User-Id`, injects verified `X-User-Id` | Uses direct JWT if present; accepts headers only with service key |
| **Revocation Check** | Redis distributed token blacklist check | Fallback to Gateway validation; Redis check for sensitive operations |
| **Failure Response** | `401 Unauthorized` with JSON error payload | `401 Unauthorized` / `403 Forbidden` standard JSON response |

---

## 6. Test Suite Evidence

All JWT validation scenarios are verified through automated JUnit 5 / Spring MockMvc tests:
- `GatewayJwtValidationAndHeaderSanitizationTest.java` (11 tests, 0 failures):
  - Valid JWT allows access and injects headers.
  - Expired JWT produces `401 Unauthorized`.
  - Malformed JWT produces `401 Unauthorized`.
  - JWT without subject produces `401 Unauthorized`.
  - Client attempting to smuggle `X-User-Id` without JWT has header stripped.
- `Module15NotificationSecurityAndConsentTest.java` (8 tests, 0 failures):
  - Valid user JWT accesses own notifications.
  - User A cannot access User B's notifications.
  - Admin endpoints reject non-admin user JWTs with `403 Forbidden`.
  - Invalid JWT fails with `401 Unauthorized`.

