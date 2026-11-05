# Module 05 — Security, Request Validation & Rate Limiting

> **Module:** 05 — API Gateway, Service Routing, Request Validation & Centralized Entry-Point Security  
> **Date:** 2026-10-30  
> **Status:** VERIFIED (Enterprise Perimeter Security & Rate Limiting Validated)  
> **Prerequisites:** Modules 01 (Audit), 02 (Boundaries), 04 (Database Security)

---

## 1. Security Architecture Overview

The HirrApp API Gateway enforces a defense-in-depth security perimeter. It ensures that no unauthenticated or malformed requests reach downstream microservices, while guaranteeing that untrusted client headers cannot forge tenant or user identities.

---

## 2. Perimeter JWT Authentication Engine

JWT authentication is managed by `com.hyrrapp.gateway.GatewayJwtValidator`.

### 2.1 Cryptographic Enforcement
- **Algorithm Restriction:** Permitted algorithms are strictly restricted to HMAC-SHA families (`HS256`, `HS384`, `HS512`). Tokens using the `none` algorithm or asymmetric key confusion attacks (e.g., RS256 with HMAC public key) are rejected immediately (`UNAUTHORIZED_ALGORITHM`).
- **Key Material Verification:** The signing secret (`hyrrapp.jwt.secret`) is verified at startup to contain **at least 256 bits (32 bytes)** of key entropy. Bootstrapping aborts with an `IllegalStateException` if the secret is weak.
- **Clock Skew Tolerance:** Configured to `60` seconds (`hyrrapp.jwt.clock-skew-seconds`) to tolerate network NTP drift while rejecting expired tokens (`TOKEN_EXPIRED`).

### 2.2 Claim Extraction & Principal Modeling
Upon successful signature verification, the validator extracts authoritative claims:
- `sub` $\rightarrow$ `username` (mandatory, non-blank).
- `userId` $\rightarrow$ `Long` (authoritative scalar identity).
- `role` / `roles` $\rightarrow$ `List<String>` (e.g., `ROLE_CANDIDATE`, `ROLE_RECRUITER`, `ROLE_ADMIN`, `ROLE_SUPER_ADMIN`).
- `tenantId` $\rightarrow$ `String` (canonical company / workspace boundary).

The resulting immutable `GatewayUserPrincipal` is injected into the request lifecycle.

---

## 3. Anti-Spoofing & Header Sanitization Policy

### 3.1 Inbound Header Stripping
External clients can attempt to bypass authorization by transmitting forged internal identity headers. The gateway deploys `GatewayHeaderSanitizationFilter` utilizing `SanitizedHeaderHttpServletRequestWrapper` to strip the following headers from all external requests:

| Header Name | Risk if Not Stripped | Sanitization Action |
|---|---|---|
| `x-internal-service-key` | Allows client to impersonate internal microservice | **Stripped & Logged as Warning** |
| `x-caller-service` | Allows client to forge service-to-service origin | **Stripped & Logged as Warning** |
| `x-user-id` | Allows user impersonation without credentials | **Stripped & Logged as Warning** |
| `x-authenticated-user` | Spoofs authenticated username | **Stripped & Logged as Warning** |
| `x-user-roles` | Escalates privileges to ADMIN / SUPER_ADMIN | **Stripped & Logged as Warning** |
| `x-tenant-id` | Cross-tenant data breach | **Stripped & Logged as Warning** |
| `x-company-id` | Cross-company workspace leakage | **Stripped & Logged as Warning** |

### 3.2 Downstream Header Injection
Once the gateway validates the inbound bearer token, `GatewayForwardingService` generates and injects **authoritative** headers:
- `X-Correlation-ID`: End-to-end request tracing identifier.
- `X-Authenticated-User`: Validated username from token `sub`.
- `X-User-Id`: Validated numeric ID from token `userId`.
- `X-User-Roles`: Validated roles string.
- `X-Tenant-Id`: Validated tenant / company ID from token claims.
- `x-internal-service-key`: Cryptographic secret proving the call originated from the trusted gateway.
- `x-caller-service`: Identifies caller as `hyrrapp-gateway`.

---

## 4. Resource Limits & Buffer Overflow Protections

To protect the platform against denial-of-service (DoS) and memory exhaustion, `GatewayProperties.ResourceLimitConfig` enforces strict perimeter constraints:

| Limit Category | Threshold | HTTP Status Code on Breach | Error Code |
|---|---|---|---|
| **Maximum URI Length** | 2,048 characters | **HTTP 414** URI Too Long | `URI_TOO_LONG` |
| **Maximum Header Block Size** | 16,384 bytes (16 KB) | **HTTP 431** Request Header Fields Too Large | `HEADERS_TOO_LARGE` |
| **Auth Request Body** | 65,536 bytes (64 KB) | **HTTP 413** Payload Too Large | `PAYLOAD_TOO_LARGE` |
| **Standard API Body** | 1,048,576 bytes (1 MB) | **HTTP 413** Payload Too Large | `PAYLOAD_TOO_LARGE` |
| **Form / Application Body** | 5,242,880 bytes (5 MB) | **HTTP 413** Payload Too Large | `PAYLOAD_TOO_LARGE` |
| **Resume & Document Upload** | 10,485,760 bytes (10 MB) | **HTTP 413** Payload Too Large | `PAYLOAD_TOO_LARGE` |

---

## 5. Distributed Edge Rate Limiting (Module 12 Integration)

Rate limiting is orchestrated by `com.hyrrapp.gateway.ratelimit.GatewayRateLimiter`:

### 5.1 Tier Configurations

| Rate Limit Tier | Window | Max Requests | Target Routes | Client Key |
|---|---|---|---|---|
| `auth` | 60 seconds | **10** | `/api/auth/login`, `/api/auth/register`, `/api/v1/identity/**` | IP address (or username) |
| `verif_submit` | 60 seconds | **5** | `/api/company-verification/**` | Company ID / IP address |
| `upload` | 60 seconds | **10** | `/api/resumes/**`, `/api/documents/**` | Authenticated User ID |
| `premium_insights` | 60 seconds | **30** | `/api/v1/recommendations/**` | Authenticated User ID |
| `search` | 60 seconds | **30** | `/api/v1/search/**` | Client IP / User ID |
| `api` (Standard) | 60 seconds | **60** | All standard authenticated API endpoints | Authenticated User ID |

### 5.2 Failure Policy & Degraded Mode
- **Sensitive Tiers (`auth`, `verif_submit`):** **Fail-Closed.** If Redis becomes unreachable, requests are rejected with HTTP 429 / HTTP 503 to prevent unthrottled brute-force password spraying.
- **Standard Tiers (`api`, `search`):** **Fail-Open with Local Fallback.** Falls back to `BoundedLocalRateLimiter` (bounded in-memory LRU cache with max 20,000 buckets) to protect downstream services without taking the platform offline.
- **Client Response Headers:**
  - `Retry-After: <seconds>`
  - `X-RateLimit-Limit: <max>`
  - `X-RateLimit-Remaining: <remaining>`
  - `X-RateLimit-Reset: <seconds>`

---

## 6. CORS Policy & CSRF Strategy

### 6.1 CORS Policy
Configured in `GatewayProperties.CorsConfig`:
- **Allowed Origins:** `http://localhost:3000`, `http://localhost:5500`, `http://localhost:8080`, plus production domain overrides via `hyrrapp.gateway.cors.allowed-origins`.
- **Allowed Methods:** `GET`, `POST`, `PUT`, `PATCH`, `DELETE`, `OPTIONS`.
- **Allowed Headers:** `*` (permits standard headers, `Authorization`, `X-Requested-With`, `Content-Type`).
- **Credentials:** `allowCredentials=true` (supports secure cookies and session contexts where needed).

### 6.2 CSRF Strategy
- `csrf.disable()` is applied at the Gateway level because all public REST endpoints utilize stateless JWT Bearer token authentication via the `Authorization` header, which is immune to browser CSRF cross-origin script injection.
- Downstream endpoints serving cookie-based sessions retain CSRF protection within their respective services.

---

## 7. Standardized Error Response Contract

All perimeter rejections and downstream forwarding failures return a uniform JSON error payload:

```json
{
  "timestamp": "2026-10-30T15:20:47.012Z",
  "status": 429,
  "code": "RATE_LIMIT_EXCEEDED",
  "message": "Rate limit exceeded for tier 'auth'. Please retry after 60 seconds.",
  "path": "/api/auth/login",
  "correlationId": "c9a4f210-9b34-45e1-8889-112344556677"
}
```

### Safety Guarantees:
- **No Java Stack Traces** returned to clients.
- **No Internal IP Addresses or Hostnames** leaked in error messages.
- **No Database Connection Strings or Credentials** exposed.
- Downstream connectivity errors report safe messages (`Gateway could not establish connection to target: <service>`).

