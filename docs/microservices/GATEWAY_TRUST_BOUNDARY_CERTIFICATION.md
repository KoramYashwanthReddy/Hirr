# Gateway Trust Boundary Certification

## 1. Overview & Trust Architecture

The HirrApp edge API Gateway enforces a **Zero-Trust Perimeter** model. In this architecture, no external client is trusted to declare its own identity, tenant membership, or authorization roles via HTTP headers. All authoritative context is established at the gateway perimeter through cryptographic token verification and propagated downstream through secure, authenticated channels.

```
       [ Public Internet / Untrusted Client ]
                         │
                         ▼ (HTTPS / Public Edge)
          ┌──────────────────────────────┐
          │     HirrApp API Gateway      │
          │  1. Header Sanitization      │
          │  2. Resource Limits Check    │
          │  3. Cryptographic JWT Check  │
          │  4. Role Verification        │
          │  5. Redis Edge Rate Limiter  │
          │  6. Concurrency Bulkhead     │
          └──────────────┬───────────────┘
                         │
        Authoritative Injected Identity Headers:
        - X-User-Id / X-User-Roles / X-Authenticated-User
        - X-Tenant-Id / X-Company-Id
        - X-Correlation-Id / X-Request-Id
        - X-Caller-Service: hyrrapp-gateway
        - X-Internal-Service-Key: <HMAC Secret>
                         │
         ┌───────────────┴───────────────┐
         ▼                               ▼
┌──────────────────┐           ┌──────────────────┐
│   hyrrapp-core   │           │ hyrrapp-billing  │
│    (Monolith)    │           │ (Microservice)   │
└──────────────────┘           └──────────────────┘
```

---

## 2. Perimeter Boundaries & Verification

### 2.1 External Client Trust Boundary

* **Ingress Contract**: Clients supply authentication credentials strictly via the standard `Authorization: Bearer <JWT>` header or session cookies where configured.
* **Header Sanitization**: `GatewayHeaderSanitizationFilter` strips all untrusted identity, tenant, and internal headers (`X-User-*`, `X-Company-*`, `X-Tenant-*`, `X-Organization-*`, `X-Caller-*`, `X-Internal-*`, `X-Hyrr-*`). CRLF characters (`\r`, `\n`) are stripped from all surviving header values to prevent HTTP response splitting and log injection.
* **Direct Internal Route Blocking**: External requests targeting `/internal/**` are unconditionally blocked with HTTP 403 `FORBIDDEN_INTERNAL_ROUTE`.

### 2.2 Gateway-to-Monolith & Gateway-to-Microservice Boundary

* **Authoritative Identity Injection**: `GatewayForwardingService` extracts user identity strictly from the verified `GatewayUserPrincipal` and injects:
  * `X-User-Id`: Numeric unique identifier of the authenticated user.
  * `X-User-Roles`: Assigned role (e.g., `JOB_SEEKER`, `RECRUITER`, `COMPANY_ADMIN`, `ADMIN`).
  * `X-Authenticated-User`: Username or email subject claim.
  * `X-Tenant-Id` & `X-Company-Id`: Active corporate tenant identifier.
* **Internal Mutual Service Authentication**: Injects `X-Caller-Service: hyrrapp-gateway` and `X-Internal-Service-Key: <HMAC secret>` (min 32 chars). Downstream services (`hyrrapp-billing`, `hyrrapp-notification`, `hyrrapp-core`) validate these headers using `InternalServiceSecurityFilter` and reject unauthorized callers with HTTP 401/403.
* **Approved Downstream Targets**: Downstream targets are validated against an immutable approved set (`core`, `billing`, `notification`, `auth`, `company`, `jobs`, `application`, `interview`, `social`, `recommendation`, `search`, `governance`, `local`). Any request attempting to forward to an unapproved host is rejected with HTTP 502 `GATEWAY_INVALID_TARGET`, eliminating open-proxy vulnerabilities.

---

## 3. Trusted Proxy Assumptions & Client IP Resolution

* `ClientIpResolver` inspects `X-Forwarded-For` by extracting the rightmost non-trusted hop based on configured `trustedProxyHops` (default: 1), preventing IP spoofing attacks designed to evade edge rate limiting.
* Hop-by-hop HTTP headers (`connection`, `keep-alive`, `proxy-authenticate`, `proxy-authorization`, `te`, `trailer`, `transfer-encoding`, `upgrade`) are stripped prior to downstream dispatch and response return.

---

## 4. Remaining Trust Boundary Observations

1. **Internal TLS (mTLS)**: Currently, service-to-service communication relies on network-level isolation and shared HMAC internal service keys. Full mutual TLS (mTLS) with x509 certificates across container network namespaces belongs to Phase H (Production Hardening & Deployment / Module 48).
2. **Downstream Token Validation**: Downstream services currently rely on perimeter JWT verification and internal service key authentication. In Phase D/E, as extracted services deploy across independent VPCs, service-to-service JWTs will be introduced.
