# MODULE 06 — SECURITY & MULTI-TENANT ISOLATION

## 1. Zero-Trust Internal Service Security

In HirrApp, internal network boundaries are never assumed to be secure. Network location or service discovery membership is NEVER treated as proof of identity. Every inter-service request is cryptographically authenticated and checked for anti-replay tampering.

```mermaid
sequenceDiagram
    autonumber
    participant GW as HirrApp Gateway
    participant Client as RestClient + Interceptor
    participant Filter as InternalServiceSecurityFilter
    participant Target as Target Controller

    GW->>Client: Forward Request
    Note over Client: Compute Nonce (UUID), Timestamp (now)<br/>Canonical Payload: method:path:timestamp:nonce:tenantId<br/>Mint HMAC-SHA256 signature
    Client->>Filter: HTTP Request + Headers:<br/>X-Internal-Signature, X-Internal-Timestamp,<br/>X-Internal-Nonce, X-Caller-Service, X-Tenant-ID
    Note over Filter: 1. Check Nonce uniqueness (ReplayNonceGuard)<br/>2. Verify Timestamp skew (< 300s)<br/>3. Recompute HMAC with shared secret<br/>4. Populate InternalTenantContext
    Filter->>Target: Authorized Request Execution
    Target-->>Filter: Response Envelope
    Filter-->>GW: Clean Response
```

---

## 2. Cryptographic HMAC Signature & Replay Protection

### 2.1. Signature Generation Formula
Implemented in [`InternalHmacSigner.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalHmacSigner.java):

$$\text{CanonicalString} = \text{method} + \text{":"} + \text{path} + \text{":"} + \text{timestamp} + \text{":"} + \text{nonce} + (\text{tenantId} \ne \text{null} \;?\;\text{":"} + \text{tenantId} : \text{""})$$
$$\text{Signature} = \text{HexEncode}\left(\text{HmacSHA256}(\text{CanonicalString},\; \text{secretKey})\right)$$

### 2.2. Replay Nonce & Timestamp Guard
Implemented in [`ReplayNonceGuard.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/ReplayNonceGuard.java):
* **Timestamp Skew Tolerance**: Maximum 300 seconds (5 minutes) clock drift.
* **Nonce Deduplication**: Nonces are stored in a concurrent, time-bounded cache. If a duplicate nonce is presented within the allowed window, `ReplayNonceGuard` flags a replay attack, logs a security warning, and rejects the request with HTTP 401 Unauthorized.

---

## 3. Ingress Header Sanitization & Anti-Spoofing

External clients connecting through the API Gateway must never be allowed to forge internal identity.
Implemented in [`GatewayHeaderSanitizationFilter.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-gateway/src/main/java/com/hyrrapp/gateway/GatewayHeaderSanitizationFilter.java):

```java
private static final Set<String> FORBIDDEN_INGRESS_HEADERS = Set.of(
    "x-tenant-id",
    "x-internal-key",
    "x-internal-signature",
    "x-internal-timestamp",
    "x-internal-nonce",
    "x-caller-service"
);
```

Any external request containing any of these headers has them removed before the request is processed or forwarded by the gateway. Internal headers are minted exclusively by verified internal client interceptors.

---

## 4. Multi-Tenant Context Isolation & Thread Safety

Multi-tenant isolation is enforced at the thread level via [`InternalTenantContext.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/InternalTenantContext.java):

1. **Context Extraction**: Upon receiving an authorized internal request, `InternalServiceSecurityFilter` extracts `X-Tenant-ID` and sets `InternalTenantContext.setCurrentTenantId(tenantId)`.
2. **Authoritative Ownership Verification**: Controllers and services verify that the requesting tenant has ownership of the target resource:
   ```java
   if (!callerTenant.equals(targetCompanyId.toString())) {
       log.warn("Cross-tenant access attempt blocked: callerTenant={}, targetCompanyId={}", 
                callerTenant, targetCompanyId);
       return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
   }
   ```
3. **Mandatory ThreadLocal Cleanup**: The filter runs inside a `try-finally` block, guaranteeing that `InternalTenantContext.clear()` is executed when the request completes, preventing tenant context leaks across pooled servlet threads.

---

## 5. Information Leakage Prevention

In accordance with enterprise data protection standards:
* **Error Envelopes**: RFC 7807 compliant error responses return standardized error codes (`INVALID_CREDENTIALS`, `UNAUTHORIZED`, `SERVICE_UNAVAILABLE`) and correlation IDs, never raw stack traces, database schema details, or SQL queries.
* **Sensitive Headers**: Credentials, JWTs, and HMAC secrets are completely redacted from all outgoing logs and distributed trace tags by [`SensitiveDataRedactor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java).
