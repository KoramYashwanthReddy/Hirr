# HirrApp Notification & Email Microservices — Security Trust Model

**Document Reference:** `docs/architecture/notification-security-trust-model.md`  
**Module:** Module 06 — Service-to-Service Authentication, JWT Validation & Distributed Tenant Isolation  
**Status:** Approved & Implemented  
**Date:** October 31, 2026  
**Audience:** Security Architects, Distributed Systems Engineers, DevSecOps  

---

## 1. Executive Summary & Security Principles

The HirrApp Notification & Email Microservices ecosystem enforces a **Zero-Trust Network Architecture (ZTNA)**. In this model:
1. **Perimeter Defense is Not Sufficient:** Even though requests pass through the API Gateway, internal microservices (`hyrrapp-notification-service`, `hyrrapp-email-service`) do not blindly trust upstream callers or ambient network location.
2. **Explicit Verification of All Ingress:** Every HTTP request, SSE connection, and WebSocket session is authenticated, authorized, and scoped by tenant before execution.
3. **Defense-in-Depth:** Identity and claims are validated at multiple layers: Gateway perimeter, microservice filter chain, method security (`@PreAuthorize`), and JPA query filters.
4. **Header Sanitization:** Client-supplied internal headers (`X-User-Id`, `X-Tenant-Id`, `X-Internal-Service-Key`, etc.) are stripped at the Gateway to prevent header injection and tenant spoofing.
5. **No Long-Lived Secrets in Tokens:** User tokens are short-lived HMAC-SHA256 JWTs; internal service keys are rotated out-of-band and verified using constant-time string comparisons.

---

## 2. Trust Zones & Ingress Boundaries

```
[ External Client / Web App / Mobile ]
               │
               │ HTTPS (TLS 1.3) + Bearer JWT
               ▼
┌──────────────────────────────────────────────────────────────────────────┐
│                          API Gateway (Port 8080)                         │
│  - GatewayHeaderSanitizationFilter (Strips untrusted client X- headers)   │
│  - GatewayJwtValidator (HMAC-SHA256 signature, expiry, claims audit)     │
│  - GatewayRouteRegistry & GatewayDispatcher (Route & Role Matching)      │
└────────────────────────────────────┬─────────────────────────────────────┘
                                     │
                     ┌───────────────┴───────────────┐
                     │ Internal VPC / Service Mesh   │
                     │ Header: X-Internal-Service-Key│
                     │ Header: X-Caller-Service      │
                     ▼                               ▼
┌─────────────────────────────────────────┐  ┌───────────────────────────────┐
│       hyrrapp-notification-service      │  │        hyrrapp-monolith       │
│               (Port 8085)               │  │          (Port 8080)          │
│ ┌─────────────────────────────────────┐ │  │ ┌───────────────────────────┐ │
│ │ InternalNotificationAuthFilter      │ │  │ │ Existing Auth Filter Chain│ │
│ │ (Validates X-Internal-Service-Key & │ │  │ └───────────────────────────┘ │
│ │  Approved Caller Whitelist)         │ │  └───────────────────────────────┘
│ ├─────────────────────────────────────┤ │
│ │ NotificationJwtAuthenticationFilter │ │
│ │ (Direct user JWT validation &       │ │
│ │  Verified Gateway header binding)   │ │
│ └─────────────────────────────────────┘ │
└─────────────────────────────────────────┘
```

### 2.1 Zone Definitions

| Zone | Boundary | Communication Protocol | Authentication Required | Tenant Context Source |
| :--- | :--- | :--- | :--- | :--- |
| **Zone 0: Public External** | Internet to API Gateway | HTTPS / TLS 1.3 | Public for auth/register/health; Bearer JWT for all domain APIs | Extracted from JWT claim (`company_id` / `tenant_id`) |
| **Zone 1: Perimeter Gateway** | Edge reverse proxy / router | In-process Spring Security | Validates client JWT, sanitizes spoofable headers | Verified claims propagated down via sanitized headers |
| **Zone 2: Service-to-Service** | Gateway to Microservices / Microservice to Microservice | Internal HTTP/gRPC/AMQP with Service Key | `X-Internal-Service-Key` + `X-Caller-Service` identity whitelist | Explicitly declared in payload or bound via `InternalTenantContext` |
| **Zone 3: Data Tier** | Microservice to PostgreSQL / Redis | Encrypted JDBC / Redis TLS | Database credentials, schema-level role authorization | Enforced via SQL WHERE clauses on `tenant_id` / `user_id` |

---

## 3. Perimeter vs. Internal Authentication

### 3.1 External Endpoints (`/api/**`, `/api/v1/**`)
- **Primary Mechanism:** RFC 7519 JSON Web Token (`Authorization: Bearer <token>`).
- **Processing Filter:** `NotificationJwtAuthenticationFilter`.
- **Validation Steps:**
  1. Header presence: Extracts string after `Bearer `.
  2. Signature verification: HMAC-SHA256 signature validated against `hyrrapp.jwt.secret` (minimum 256 bits).
  3. Expiration verification: Rejects tokens where `exp < Instant.now()`.
  4. Subject claim: Non-empty `sub` claim parsed into `userId` (Long).
  5. Security Context Injection: Instantiates `NotificationPrincipal` implementing Spring Security `UserDetails`, assigns `ROLE_<role>`, and populates `SecurityContextHolder`.
  6. Tenant Context Binding: If `company_id` claim is present, populates `InternalTenantContext.setTenantId(companyId)`.

### 3.2 Internal Endpoints (`/internal/**`)
- **Primary Mechanism:** Shared Secret Header + Service Identification.
  - Header 1: `X-Internal-Service-Key` (or legacy fallback `X-Internal-Secret`).
  - Header 2: `X-Caller-Service` (identifying caller, e.g., `jobs-service`, `identity-service`, `gateway`).
- **Processing Filter:** `InternalNotificationAuthFilter`.
- **Validation Steps:**
  1. Path matching: Intercepts all paths starting with `/internal/`.
  2. Secret Key matching: Verifies against `hyrrapp.services.internal-service-key`. If mismatch or missing, immediate `HTTP 403 Forbidden` (`code: UNAUTHORIZED_INTERNAL_CALL`).
  3. Caller Whitelist: Compares `X-Caller-Service` against `APPROVED_CALLERS` set (`identity`, `jobs`, `profile`, `company`, `application`, `billing`, `gateway`, `monolith`, `interview`, etc.). If invalid, returns `HTTP 403 Forbidden` (`code: UNAUTHORIZED_CALLER_SERVICE`).
  4. Authority Grant: Grants `ROLE_INTERNAL_SERVICE` and `ROLE_ADMIN` to the execution context.

---

## 4. Real-Time Streaming Authentication (SSE & WebSockets)

### 4.1 Server-Sent Events (SSE) `/api/notifications/stream`
- **Security Vulnerability Mitigated:** Browser EventSource API does not support custom headers (`Authorization: Bearer <jwt>`), which historically forced developers to pass JWTs in query parameters, causing token leakage in browser history, proxy access logs, and CDN logs.
- **Remediation Implemented (Ticket Exchange Pattern):**
  1. User authenticates via standard REST call: `POST /api/notifications/stream-ticket` with standard `Authorization: Bearer <jwt>`.
  2. Server generates a single-use, cryptographically random UUID ticket tied to the user's `userId` and `tenantId` in memory/Redis with a 60-second TTL.
  3. Client opens SSE connection: `GET /api/notifications/stream?ticket=<uuid>`.
  4. Server validates ticket, consumes it (single-use deletion), binds the SSE emitter to the user's stream, and closes connection if ticket is expired or reused.

### 4.2 WebSockets `/ws/**`
- Handshake endpoint allows STOMP connection establishment.
- Stomp channel interceptor validates user JWT during `CONNECT` command frame, extracting user credentials and binding session attributes before allowing topic subscriptions (`/topic/notifications/{userId}`).

---

## 5. Defense-in-Depth & Security Hardening Matrix

| Security Threat | Attack Vector | Mitigating Layer | Implemented Defense Mechanism |
| :--- | :--- | :--- | :--- |
| **Tenant Spoofing** | Malicious user injects `X-Tenant-Id: 99` | Gateway & Service Filter | Gateway strips header; Notification Service ignores unverified headers unless validated internal key is supplied. |
| **Token Tampering** | Attacker modifies JWT role to `ROLE_ADMIN` | `NotificationJwtTokenProvider` | Cryptographic signature verification rejects altered payload. |
| **Replay Attack** | Stolen expired JWT replayed by attacker | JWT Claims Validator | Strict `exp` timestamp verification rejects expired tokens. |
| **Internal API Exposure** | Attacker calls `/internal/notifications/send` | `InternalNotificationAuthFilter` | Blocked at ingress unless exact 32+ char service secret is provided. |
| **Service Impersonation** | Rogue container sends fake caller name | `InternalNotificationAuthFilter` | `X-Caller-Service` verified against strictly approved caller whitelist. |
| **Context Leakage** | Thread pool thread retains previous tenant | OncePerRequestFilter `finally` | `InternalTenantContext.clear()` executed in filter `finally` block on every request. |

