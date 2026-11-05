# Enterprise Security Architecture & Inter-Service Trust

## 1. Zero-Trust Security Model

HirrApp implements a Defense-in-Depth, Zero-Trust security model across both edge perimeter and private service-to-service communication.

```mermaid
graph LR
    subgraph Edge
        Ingress[Ingress Request] --> GW[Edge Gateway :8080]
        GW -->|Sanitize & Strip Spoofed Headers| Filter[GatewayHeaderSanitizationFilter]
    end

    subgraph Internal Network
        Filter -->|Public Path| ServiceA[Microservice A :8083]
        ServiceA -->|HMAC-SHA256 Signed Outbound| Signer[InternalHmacSigner]
        Signer -->|X-Internal-Timestamp + X-Internal-Signature| ServiceB[Microservice B :8082]
        ServiceB -->|Verify Skew < 300s + Constant-Time Equality| SecFilter[InternalServiceSecurityFilter]
    end
```

---

## 2. Time-Bound Cryptographic HMAC Request Signing

Direct service-to-service calls over internal REST channels are protected against spoofing, tampering, and replay attacks using HMAC-SHA256 request signatures:

### 2.1 Canonical Signature Construction
When an internal HTTP client makes a request, the `InternalHmacSigner` calculates:
```
canonicalData = serviceName + ":" + timestamp + ":" + requestPath
signature = HexEncode(HMAC-SHA256(canonicalData, sharedSecretKey))
```

### 2.2 Replay Protection Window
* **Maximum Allowed Skew**: 5 minutes (`300,000 milliseconds`).
* If `Math.abs(currentTime - requestTimestamp) > 300,000`, the filter immediately rejects the request with HTTP `403 Forbidden` (`Internal request timestamp out of allowed window`).

### 2.3 Constant-Time Equality Verification
Signatures are validated using `MessageDigest.isEqual(expectedBytes, providedBytes)` to prevent side-channel timing attacks from deducing the secret key.

### 2.4 Backward Compatibility
The filter maintains a fallback to constant-time pre-shared key validation (`X-Internal-Service-Key`) for legacy components during the transitional migration phase.

---

## 3. Webhook Authenticity & Tamper Resistance

External payment providers (e.g., Razorpay, Stripe) deliver asynchronous transaction notifications to `/api/v1/billing/webhook/payment`.

Idempotency alone does not prove authenticity. The billing service enforces cryptographic verification:
1. **Signature Header**: Ingress request must provide `X-Webhook-Signature`.
2. **Timestamp Freshness**: Ingress request must provide `X-Webhook-Timestamp` within the 5-minute freshness window.
3. **Cryptographic Validation**: The signature is computed over `payload + ":" + timestamp` and matched in constant time.
4. **Rejection**: Any tampered payload or forged signature results in HTTP `401 Unauthorized`.

---

## 4. Multi-Tenant Isolation at Service Boundaries

Tenant isolation is verified at every microservice boundary rather than relying exclusively on gateway perimeter checks:
* Ingress requests carry the authenticated `X-Tenant-Id` header (injected by gateway JWT validation).
* Target controllers (such as `BillingController` on `/api/v1/billing/subscription?companyId=...`) explicitly assert that caller `X-Tenant-Id` equals `targetCompanyId`.
* Mismatched tenant contexts are rejected with HTTP `403 Forbidden` (`Cross-tenant access attempt blocked`) and trigger security audit warnings.
