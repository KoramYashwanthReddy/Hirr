# Module 10 — Gateway JWT Validation Baseline

## 1. Executive Summary & Objective

**HirrApp Microservices Migration — Module 10 of 50**
**Phase C:** Edge Routing & Security Perimeter
**Primary Objective:** Audit the application's existing JWT issuance and verification contracts, establish an authoritative perimeter authentication boundary at the API gateway, enforce route security metadata (`authRequired` and `rolesAllowed`), sanitize untrusted client identity headers, and propagate verified identity context downstream.

---

## 2. Existing JWT Implementation Baseline

Through direct inspection of [`com.hyrrapp.modules.auth.security.JwtTokenProvider`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/security/JwtTokenProvider.java) and [`com.hyrrapp.modules.auth.controller.AuthController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/auth/controller/AuthController.java):
1. **Token Type:** Compact Signed JSON Web Tokens (JWS) conforming to RFC 7519.
2. **Signing Algorithm:** HMAC-SHA (HS256, HS384, HS512). The library strictly rejects `none` and asymmetric algorithm confusion.
3. **Secret Key Material:** Sourced from `hyrrapp.jwt.secret` (environment variable `JWT_SECRET`). Key bytes are decoded via Base64 or UTF-8 with an enforced minimum of 256 bits (32 bytes).
4. **Token Expiration:** Default 24 hours (86,400,000 ms), configurable via `hyrrapp.jwt.expiration-ms`.
5. **Claims Structure:**
   - `sub` (Subject): Principal username/email (`userPrincipal.getUsername()`).
   - `userId`: Numeric unique user identifier (`Long`).
   - `role`: Canonical authority name (`userPrincipal.getRole().name()`).
   - `firstName`: User given name.
   - `lastName`: User family name.
   - `iat`: Issued-at timestamp (`java.util.Date`).
   - `exp`: Expiration timestamp (`java.util.Date`).
6. **Clock Skew Allowance:** Configured with 60 seconds tolerance to absorb minor network and container time drift.

---

## 3. Perimeter Authentication Boundary Before vs. After Module 10

| Perimeter Characteristic | Before Module 10 (Module 09 Baseline) | After Module 10 (Production-Grade Perimeter) |
| :--- | :--- | :--- |
| **Edge JWT Validation** | Missing: `GatewayDispatcherController` matched route but forwarded all requests directly to target services without validating tokens. | **Enforced:** [`GatewayJwtValidator`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayJwtValidator.java) cryptographically validates token signature, expiration, algorithm, and mandatory claims. |
| **Authentication Requirement** | Relied entirely on downstream monolith Spring Security filter chain. | **Fail-Closed:** Routes declaring `authRequired: true` reject unauthenticated or invalid requests at the gateway edge with HTTP 401 `GATEWAY_UNAUTHORIZED`. |
| **Perimeter Role Governance** | Ignored at edge: `rolesAllowed` metadata on route definitions was not evaluated. | **Enforced:** Routes declaring `rolesAllowed` (e.g., `["ADMIN", "SUPER_ADMIN"]`) reject unauthorized users with HTTP 403 `GATEWAY_FORBIDDEN`. |
| **Public Endpoints** | Routed indiscriminately. | **Preserved:** Routes declaring `authRequired: false` (e.g. `/api/auth/**`, `/api/profile/**`, `/actuator/health/**`, `/api/v1/search/**`) allow traffic through without tokens. |
| **Identity Header Sanitization** | Basic filtering of `X-Internal-Service-Key` and `X-Tenant-ID`. | **Comprehensive:** `SanitizedHeaderHttpServletRequestWrapper` strips all client-supplied identity headers (`X-Authenticated-User`, `X-User-Id`, `X-User-Roles`, etc.). |
| **Identity Propagation** | Raw client `Authorization` header forwarded downstream. | **Authoritative:** Gateway injects verified `X-Authenticated-User`, `X-User-Id`, `X-User-Roles`, and `X-Tenant-Id` headers from validated claims into downstream requests. |

---

## 4. Key Gaps Remediated in Module 10

1. **Elimination of Finding REM-09-01:**
   - Previous risk: Unauthenticated traffic hit downstream services before being rejected, wasting internal bandwidth and connection pools.
   - Remediation: [`GatewayDispatcherController`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayDispatcherController.java) now validates Bearer tokens at step 4 prior to downstream forwarding.
2. **Elimination of Finding REM-09-02:**
   - Previous risk: Administrative routes (`/api/admin/**`, `/api/super-admin/**`) relied entirely on downstream filters for authority enforcement.
   - Remediation: Route-level role checking in `GatewayDispatcherController` evaluates user claims against `route.getRolesAllowed()`.
3. **Comprehensive External Header Sanitization:**
   - Expanded [`SanitizedHeaderHttpServletRequestWrapper`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/SanitizedHeaderHttpServletRequestWrapper.java) to purge `x-authenticated-user`, `x-user-role`, `x-workspace-id`, and `x-auth-subject` preventing spoofing attacks.
