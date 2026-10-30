# Authentication Architecture & Audit Report

## 1. Overview
The HirrApp platform employs a stateless, token-based authentication architecture utilizing JSON Web Tokens (JWT) conforming to RFC 7519. The authentication subsystem is mediated by `JwtTokenProvider`, `JwtAuthenticationFilter`, and Spring Security 6.x filters.

---

## 2. Token Lifecycle & Specifications

| Dimension | Specification | Implementation Reference |
|---|---|---|
| **Token Type** | Stateless Bearer JWT | `com.hyrrapp.security.JwtTokenProvider` |
| **Signature Algorithm** | HMAC-SHA512 (`HS512`) | Minimum key length >= 512 bits (64 bytes) |
| **Alg Enforcement** | Strict prefix check (`alg.startsWith("HS")`) | Rejects `none`, RSA/EC algorithm confusion |
| **Expiration Policy** | Access Token: 60 minutes; Refresh Token: 7 days | Validated on every incoming request |
| **Subject Identifier** | Canonical User UUID | Stored in standard `sub` claim |
| **Tenant Scope** | Embedded `companyId` / `tenantId` claim | Bound to authenticated user session |
| **Role Authorities** | List of Spring Security GrantedAuthorities | `ROLES` claim parsed into `SimpleGrantedAuthority` |

---

## 3. Security Defenses & Validation Mechanisms

### 3.1 Algorithm Confusion Protection
`JwtTokenProvider` inspects the unparsed header to verify the algorithm matches expected HMAC suites. Any token presenting `alg: none` or asymmetric public key signatures disguised as HMAC secret keys is rejected immediately with an authentication failure.

### 3.2 Anonymous Access Demarcation
Publicly accessible endpoints are explicitly whitelisted in `SecurityConfig`:
- `/api/auth/**` (Login, registration, token refresh)
- `/api/public/**` (Public careers portal, active job listings)
- `/actuator/health` (Read-only liveness and readiness probes)
- `/v3/api-docs/**`, `/swagger-ui/**` (API documentation)

All recruitment operational endpoints (`/api/recruitment/**`) and candidate self-service endpoints (`/api/candidate/**`) strictly mandate an authenticated security context.

### 3.3 Session Management
The session creation policy is configured as `SessionCreationPolicy.STATELESS`. No server-side HTTP sessions are maintained, mitigating session fixation and cross-site request forgery attacks on API endpoints.\n