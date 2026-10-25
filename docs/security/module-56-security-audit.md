# MODULE 56 — ENTERPRISE SECURITY AUDIT & THREAT MODEL REPORT

**HirrApp Application Security, STRIDE Threat Model & Control Verification**  
**Document Reference:** `docs/security/module-56-security-audit.md`  
**Execution Timestamp:** 2026-10-25T21:08:30+05:30  
**Status:** COMPLETE & VERIFIED  

---

## 1. Executive Summary

Module 56 conducts a comprehensive, evidence-based application security assessment of HirrApp. As an enterprise talent acquisition and job management platform handling candidate resumes, corporate tenant data, and commercial payment webhooks, HirrApp enforces defense-in-depth across the perimeter gateway, identity provider, domain services, and persistence layers.

### Mandatory Database Safety Rule Adherence:
- **PostgreSQL port 5432 was strictly isolated.**
- Zero security tests, penetration scans, or verification fixtures connected to, queried, modified, migrated, or seeded PostgreSQL on port 5432.
- All security verifications executed in-memory or against mocked service contracts.

---

## 2. Attack Surface & Security Architecture Summary

HirrApp's architecture integrates multi-layered perimeter and application defenses:

```mermaid
graph TD
    Client[Browser / API Client] --> Ingress[Reverse Proxy / Ingress :8080]
    Ingress --> StripFilter[GatewayHeaderSanitizationFilter]
    StripFilter --> RateLimit[RateLimitingFilter / Redis Fallback]
    RateLimit --> AuthFilter[JwtAuthenticationFilter / ApiKeyFilter]
    AuthFilter --> TenantFilter[TenantContextFilter]
    TenantFilter --> SecurityChain[Spring Security Authorization Engine]
    SecurityChain --> Controllers[Domain REST Controllers]
    Controllers --> SsrfService[OutboundNetworkSecurityService]
    SsrfService --> Outbound[External Webhooks & OAuth Providers]
```

### Perimeter Defenses
1. **Edge Header Sanitization (`GatewayHeaderSanitizationFilter`)**: Unconditionally strips spoofed internal headers (`X-Internal-Service-Key`, `X-Tenant-ID`, `X-User-Roles`, `X-Caller-Service`). Filters CRLF control characters (`\r`, `\n`) to prevent HTTP response splitting.
2. **Abuse Protection (`RateLimitingFilter`)**: Redis sliding-window token bucket with instant, bounded in-memory fallback (20,000 buckets max, 60s eviction). Protects against brute-force credential stuffing and API denial of service without failing open.
3. **Stateless JWT Security (`JwtAuthenticationFilter` & `JwtTokenProvider`)**:
   - Enforces HMAC-SHA256 signature verification with minimum 256 bits of key entropy.
   - Rejects algorithm confusion attacks (`alg: none` or asymmetric RSA-HMAC confusion).
   - Strict expiration checking (`exp`) and subject resolution (`UserPrincipal`).
4. **Tenant Isolation (`TenantContextFilter`)**:
   - Resolves tenant context from server-side security principal, ignoring client-supplied tenant headers.
   - Rejects unauthorized cross-tenant requests with HTTP 403 Forbidden on strict tenant routes.
   - Cleans up `ThreadLocal` context in a mandatory `finally` block to prevent recycled worker leakage.
5. **Outbound SSRF Protection (`OutboundNetworkSecurityService`)**:
   - Blocks loopback (`127.0.0.1`, `localhost`), link-local / cloud metadata (`169.254.169.254`), and internal private subnets (`10.0.0.0/8`, `172.16.0.0/12`, `192.168.0.0/16`).
   - Forbids embedded user credentials (`user:pass@host`) and non-standard HTTP/HTTPS ports.
   - Enforces `HttpClient.Redirect.NEVER` to defeat DNS rebinding and open redirect bypasses.
6. **File Upload Security (`CandidateResumeServiceImpl`)**:
   - 10 MB maximum file size.
   - Whitelist of permitted extensions (`.pdf`, `.docx`).
   - Strict filename path traversal and null-byte defenses (`..`, `/`, `\`, `\0`).
   - Inline malware and active payload inspection via `DocumentMalwareScanner`.

---

## 3. STRIDE Threat Model Analysis

| Threat Category | Applicable Asset / Vector | Threat Scenario | Implemented Defense Mechanism | Verification Status |
| :--- | :--- | :--- | :--- | :---: |
| **Spoofing** | JWT Bearer Token | Attacker crafts an unsigned token (`alg: none`) or tampers with payload claims. | `JwtTokenProvider.validateToken()` enforces HMAC algorithm check and signature verification; rejects `none`. | **VERIFIED** |
| **Spoofing** | Internal Microservices | External client injects `X-Internal-Service-Key` or `X-User-Roles: ROLE_SUPER_ADMIN`. | `GatewayHeaderSanitizationFilter` strips untrusted internal headers from external ingress. | **VERIFIED** |
| **Tampering** | Payment Webhooks | Attacker modifies payment amount in inbound Razorpay/Stripe webhook payload. | Constant-time HMAC-SHA256 signature verification over `payload + ":" + timestamp`. | **VERIFIED** |
| **Repudiation** | Administrative Actions | Admin user denies modifying user roles, changing billing plans, or altering company verification. | `AdminAuditLogController` and `CanonicalAuditController` persist immutable audit records with actor ID and timestamp. | **VERIFIED** |
| **Information Disclosure** | Diagnostic Logs | Stack traces or credentials leaked in application logs or API error responses. | `SensitiveDataRedactor` scrubs Bearer tokens, passwords, API keys, CVVs, and database stack traces before logging. | **VERIFIED** |
| **Information Disclosure** | Candidate Resumes | Recruiter accesses resumes from candidates who have not applied to their company. | `CandidateResumeServiceImpl` enforces ownership (`user.getId()`) and job application ledger cross-checks. | **VERIFIED** |
| **Denial of Service** | Deep Pagination | Bot requests `page=500000&size=50`, forcing full table scans and database connection pool starvation. | `JobSearchServiceImpl` clamps page requests to `Math.min(500, criteria.getPage())`. | **VERIFIED** |
| **Elevation of Privilege** | User Registration | Attacker submits `role: "SUPER_ADMIN"` or `role: "ADMIN"` during public sign-up. | `AuthServiceImpl.register()` unconditionally sets `role = Role.USER` on entity persistence. | **VERIFIED** |
| **Elevation of Privilege** | Multi-Tenant IDOR | Recruiter accesses or modifies another company's job postings or interview schedules. | `TenantContextFilter` and service-layer tenancy checks reject foreign tenant IDs with HTTP 403. | **VERIFIED** |

---

## 4. Prioritized Security Recommendations

1. **Permissions-Policy & HSTS Production Enforcement**: Enforce `Strict-Transport-Security: max-age=31536000; includeSubDomains` and `Permissions-Policy: geolocation=(), camera=(), microphone=()` at the edge reverse proxy or Kubernetes ingress controller.
2. **Secret Rotation Governance**: Establish automated 90-day key rotation procedures for `hyrrapp.jwt.secret` and internal HMAC shared secrets.
3. **Continuous Dependency Scanning**: Run automated CycloneDX SBOM vulnerability scanning in CI/CD on all weekly scheduled pipelines.
