# Module 32: Service-to-Service Authentication

## 1. Internal Trust Architecture
Internal endpoints under `/internal/**` represent communication boundaries between background workers, asynchronous event processors, external calendar synchronizers, and internal business subsystems.

These endpoints must **never** be accessible by end users or arbitrary external clients. Module 32 implements a 3-tier service authentication mechanism enforced by `InternalServiceSecurityFilter`:

```
Incoming Request -> [InternalServiceSecurityFilter]
                          |
                          +---> Path != /internal/** -> Skip to next filter
                          |
                          v Path == /internal/**
         +----------------+----------------+
         |                                 |
 [Authorization: Bearer <jwt>]   [HMAC Headers or Internal Key]
         |                                 |
         v                                 v
 (Validate Service JWT)            (Validate HMAC or Pre-Shared Key)
  - typ == SERVICE                  - Signature == HMAC-SHA256(...)
  - aud == localServiceName         - Time skew < 5 minutes
  - Reject if typ == USER           - Nonce not in ReplayNonceGuard
         |                                 |
         +----------------+----------------+
                          |
                          v
         [Set InternalServiceAuthenticationToken]
              - Grants ROLE_INTERNAL_SERVICE
              - Sets InternalTenantContext
```

---

## 2. Authentication Mechanisms Supported

### 2.1 Signed Service JWT Tokens (OAuth 2.0 / Module 32)
- Generated via `jwtTokenProvider.generateServiceToken(callerService, targetAudience, scopes, lifetimeMs)`.
- **Payload Structure:**
  - `sub`: Caller service name (e.g. `recruitment-worker`, `calendar-sync`).
  - `iss`: `hyrrapp-service`.
  - `aud`: Intended receiving service (e.g. `hirrapp-monolith`).
  - `typ`: `SERVICE`.
  - `scopes`: Permitted operations (e.g. `["recruitment:reconcile", "events:publish"]`).
  - `roles`: `["ROLE_INTERNAL_SERVICE"]`.
- **User Token Exclusion:** If a regular user token (`typ: "USER"`) is passed to `/internal/**`, it is immediately rejected with HTTP 403: *"User tokens cannot be used as internal service credentials"*.

### 2.2 Time-Bound Cryptographic HMAC Request Signatures
- Implemented in `InternalHmacSigner`.
- Signed over `callerService + timestamp + method + path + nonce` using HMAC-SHA256.
- Enforces a 5-minute maximum time skew window (`MAX_ALLOWED_SKEW_MS = 300,000ms`).
- **Replay Protection:** `ReplayNonceGuard` records unique nonces within the validity window. Duplicate requests with the same nonce are rejected with HTTP 403: *"Replay attack detected: duplicate or expired request nonce"*.

### 2.3 Constant-Time Pre-Shared Key Verification (Fallback)
- Evaluates `X-Internal-Key` using constant-time `MessageDigest.isEqual()` to prevent timing attacks.

