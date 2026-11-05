# INTERNAL SERVICE AUTHENTICATION POLICY

**Document Version:** 1.0.0  
**Effective Date:** 2026-10-24  
**Applies To:** All HirrApp Microservices, Gateway, and Monolith Inter-Service Communications  

---

## 1. Authentication Model Selection & Justification

HirrApp implements a **Cryptographic HMAC-SHA256 Workload Identity Model** with constant-time verification, time-bound replay windows, caller allowlist enforcement, and pre-shared key fallback.

### Rationale
1. **Lightweight & High Performance:** Cryptographic HMAC avoids the network overhead and latency of querying a centralized OAuth2 token introspection endpoint on every internal microservice call.
2. **Replay & Tamper Proof:** Request method, full URI path, timestamp, and unique request nonces are bound into the HMAC digest. Any tampering with query parameters, paths, or HTTP methods invalidates the signature.
3. **Environment Independence:** Operates seamlessly across local container networks, Docker Compose, Kubernetes, and hybrid on-premise environments without requiring complex mTLS PKI mesh infrastructure in early migration phases.
4. **Transition to mTLS:** Prepared for Phase 40+ workload identity / mTLS migration while providing full cryptographic workload authentication today.

---

## 2. Authentication Protocols & Header Contract

When an authenticated caller workload invokes a downstream service, the following headers MUST be conveyed:

| Header Name | Required | Description | Example |
| :--- | :--- | :--- | :--- |
| `X-Caller-Service` | YES | Canonical identifier of the calling service workload | `hyrrapp-gateway` |
| `X-Internal-Timestamp` | YES (for HMAC) | Current epoch timestamp in milliseconds | `1792848371603` |
| `X-Internal-Nonce` | YES (for HMAC) | Unique UUID or request identifier | `74ee327e-0aa3-4ea6-b14d-df0a36a16196` |
| `X-Internal-Signature` | YES (for HMAC) | Hex-encoded HMAC-SHA256 signature | `e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855` |
| `X-Internal-Service-Key` | OPTIONAL | Pre-shared key for legacy callers unable to sign HMAC | `internal-service-secret-key-min-32-chars-long` |
| `X-Tenant-ID` | CONDITIONAL | Tenant company identifier context | `101` |
| `X-Correlation-ID` | YES | Distributed correlation tracking identifier | `corr-4bf92f3577b34da6` |
| `X-Traceparent` | YES | W3C Distributed tracing context header | `00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01` |

---

## 3. Cryptographic Signature Specification

### Payload Format
The signature payload is constructed as follows:
```
dataToSign = callerService + ":" + timestampMs + ":" + HTTP_METHOD + ":" + rawPathAndQuery + [":" + nonce]
```
Where:
- `callerService`: Trimmed caller identifier (e.g. `hyrrapp-gateway`).
- `timestampMs`: System time in milliseconds.
- `HTTP_METHOD`: Normalized uppercase method (`GET`, `POST`, `PUT`, `DELETE`).
- `rawPathAndQuery`: Request URI path including query string if present (e.g., `/internal/billing/entitlements/101?tier=PRO`).
- `nonce`: Unique UUID string.

### Signature Generation
```
signature = HexFormat.of().formatHex(HmacSHA256(dataToSign, secretKeyBytes))
```

---

## 4. Receiver-Side Verification Rules

Receiving services enforce the following ordered verification pipeline:
1. **Key Availability:** Verify that `hyrrapp.services.internal-service-key` is configured and >= 16 characters. If absent, reject with HTTP 403.
2. **Signature & Timestamp Check:**
   - Verify timestamp is within `MAX_ALLOWED_SKEW_MS` (5 minutes / 300,000 ms).
   - Compute expected HMAC and compare using `MessageDigest.isEqual` (constant-time comparison against side-channel timing attacks).
3. **Replay Nonce Validation:**
   - Look up `(callerService, nonce)` in `ReplayNonceGuard`.
   - If nonce was already recorded within the sliding window, reject with HTTP 403 `Replay attack detected`.
4. **Fallback Pre-Shared Key:**
   - If signature is not provided, compare `X-Internal-Service-Key` in constant time.
5. **Caller Allowlist Validation:**
   - Verify caller service name against `allowedCallerServices`.
   - Reject unapproved or unknown callers with HTTP 403 `Unauthorized or unrecognized internal service caller`.
6. **Authorization Matrix Evaluation:**
   - Verify caller is permitted to invoke the specific HTTP method and target URI via `InternalServiceAuthorizer`.
7. **Security Context Establishment:**
   - Instantiate `InternalServiceAuthenticationToken` with authorities `ROLE_INTERNAL_SERVICE` and `ROLE_SERVICE_<CALLER>`.
   - Populate `DelegatedUserContext` if end-user delegation headers are present.

---

## 5. Failure Behaviors & Error Responses

All authentication and authorization failures return HTTP 403 Forbidden with standard JSON response envelopes:
```json
{
  "error": "FORBIDDEN",
  "message": "<Sanitized reason without leaking secrets>"
}
```
Credentials and signatures are NEVER included in error messages or logs.
