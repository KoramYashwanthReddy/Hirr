# Module 06: Service-to-Service Authentication Architecture

## 1. Executive Summary

This document specifies the enterprise service-to-service authentication architecture implemented for the **HirrApp recruitment platform** as part of **Module 06**.

As HirrApp migrates from a unified Spring Boot application toward independently deployable microservices (e.g., `hyrrapp-gateway`, `hyrrapp-identity-service`, `hyrrapp-jobs-service`, `hyrrapp-billing-service`, and `hyrrapp-common`), internal communication paths require robust cryptographic authentication. Insecure assumptions—such as treating network locality or API gateway perimeter checks as sufficient authentication—are explicitly rejected. Every service independently authenticates incoming service calls targeting `/internal/**` endpoints, validates the caller workload identity against an authorized allowlist, and restricts invocation according to a least-privilege service authorization matrix.

---

## 2. Verified Service Topology and Trust Boundaries

### 2.1 Service Workload Landscape

| Service Identifier | Runtime Port | Primary Ownership Scope | Authentication Mode | Internal Endpoints |
| :--- | :---: | :--- | :--- | :--- |
| **`hyrrapp-gateway`** | 8080 | Edge routing, JWT validation, header sanitization, rate limiting | Edge Client JWT | Forwards to `/internal/**` with signed service credentials |
| **`hirrapp-monolith` / `core`** | 8081 | Legacy monolithic core domain (recruitment, profiles, companies) | Internal HMAC / PSK / JWT | Hosts `/internal/**` (entitlements, notifications, background) |
| **`hyrrapp-billing-service`** | 8082 | Subscriptions, billing, invoices, usage metering | Internal HMAC / PSK / JWT | Hosts `/internal/billing/**` |
| **`hyrrapp-notification-service`**| 8083 | Transactional notifications, email delivery, outbound webhooks | Internal HMAC / PSK / JWT | Hosts `/internal/notifications/**` |
| **`hyrrapp-jobs-service`** | 8084 | Job catalog, posting lifecycle, public search syndication | Internal HMAC / PSK / JWT | Hosts `/internal/jobs/**` |
| **`hyrrapp-common`** | N/A (Lib) | Reusable security filters, HMAC signer, authorizer, context holders | Shared Library | Standardized filter chain components |

### 2.2 Trust Boundary Model

```
[ Browser / Public Client ]
           │  (Public Internet / HTTPS)
           ▼
[ Edge NGINX Proxy (Port 80) ]
           │  (Host-internal network)
           ▼
[ API Gateway: hyrrapp-gateway (Port 8080) ]
   ├── Sanitizes untrusted client headers (strips X-User-Id, X-Tenant-Id, X-Internal-Service-Key)
   ├── Validates perimeter JWT & client rate limits
   └── Injects Authoritative Claims & Service Credentials
           │
           │  Service-to-Service Communication (HMAC / Service JWT / Mutual PSK)
           ├───────────────────────────────┬───────────────────────────────┐
           ▼                               ▼                               ▼
[ hyrrapp-core (8081) ]       [ hyrapp-billing (8082) ]     [ hyrapp-notification (8083) ]
   - InternalServiceSecurityFilter   - InternalServiceSecurityFilter   - InternalServiceSecurityFilter
   - Caller Allowlist Check          - Caller Allowlist Check          - Caller Allowlist Check
   - Service Authorization Matrix    - Service Authorization Matrix    - Service Authorization Matrix
   - Delegated User Context          - Delegated User Context          - Delegated User Context
   - Tenant Context Holder           - Tenant Context Holder           - Tenant Context Holder
```

---

## 3. Evaluated Trust Models & Selection Rationale

Three primary service-to-service authentication models were evaluated against HirrApp's Java 21 / Spring Boot 4.1.1 architecture:

| Trust Model | Evaluation Criteria | Architectural Verdict |
| :--- | :--- | :--- |
| **1. Mutual TLS (mTLS)** | Requires service mesh infrastructure (Istio/Linkerd) or container PKI certificate lifecycle management. Complex local development overhead. | **Deferred to Infrastructure Phase**: Validated as ideal target for Kubernetes production deployments, but premature for local development and hybrid monolith migration. |
| **2. OAuth 2.0 Client Credentials (Service JWT)** | Cryptographically strong; issues scoped JWT tokens per service with `iss`, `sub`, `aud`, and `exp`. Excellent for distributed environments. | **Implemented & Integrated**: `JwtTokenProvider` validates service tokens with audience matching `properties.getLocalServiceName()`. |
| **3. Time-Bound Cryptographic HMAC with Replay Nonce** | High performance, zero remote I/O latency, stateless verification, resistant to replay attacks, resilient in offline/degraded mesh environments. | **Primary / Default Mechanism**: Selected as the foundational standard implemented across `hyrrapp-common` and monolithic/microservice targets. |
| **4. Constant-Time Pre-Shared Key (PSK)** | Simple fallback for legacy bootstrap, prone to credential sprawl if unmanaged. | **Restricted Fallback**: Constant-time `MessageDigest.isEqual` comparison allowed only for explicitly configured legacy caller bootstrap. |

---

## 4. Cryptographic HMAC Request Signing Specification

### 4.1 Canonical Signature Construction
Each internal service request generated by `InternalServiceRequestInterceptor` or `InternalHmacSigner` calculates a keyed-hash message authentication code using **HMAC-SHA256**:

$$\text{CanonicalString} = \text{callerService} + \text{":"} + \text{timestampMs} + \text{":"} + \text{httpMethod} + \text{":"} + \text{requestPath} + (\text{nonce} \neq \emptyset \text{ ? } \text{":"} + \text{nonce} : \text{""})$$

$$\text{Signature} = \text{HexEncode}(\text{HMAC-SHA256}(\text{internalServiceKey}, \text{CanonicalString}))$$

### 4.2 Header Contract
A compliant service-to-service invocation carries:
- `X-Internal-Signature`: Hex-encoded HMAC-SHA256 signature.
- `X-Internal-Timestamp`: Epoch timestamp in milliseconds.
- `X-Internal-Nonce` (or `X-Request-ID`): Random UUIDv4 ensuring nonce uniqueness.
- `X-Caller-Service`: Verified caller service identifier (e.g., `hyrrapp-gateway`, `hirrapp-monolith`).
- `X-Tenant-ID`: Current tenant/company scope identifier.
- `X-User-Id`, `X-Authenticated-User`, `X-User-Roles`: Optional delegated end-user context.

### 4.3 Verification Rules
In [`InternalServiceSecurityFilter.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalServiceSecurityFilter.java):
1. **Clock Skew Threshold**: Requests with $|t_{\text{current}} - t_{\text{timestamp}}| > 300,000 \text{ ms}$ (5 minutes) are rejected with HTTP 403 `Invalid or expired internal HMAC signature`.
2. **Replay Protection**: Nonce and timestamp are checked against [`ReplayNonceGuard.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/ReplayNonceGuard.java). Duplicate nonces within the sliding 5-minute cache return HTTP 403 `Replay attack detected: duplicate or expired request nonce`.
3. **Query Parameter Tampering**: Full request path and query string are included in the signature hash. Tampering with query parameters invalidates the signature.

---

## 5. Caller Identity Allowlist & Least-Privilege Authorization

### 5.1 Caller Identity Allowlist
Proving cryptographic key possession is insufficient on its own; a caller must declare a recognized, authorized workload identifier configured in `InternalServiceProperties.allowedCallerServices`:
- Approved callers: `hirrapp-monolith`, `hirrapp-core`, `hyrrapp-core`, `hirrapp-gateway`, `hyrrapp-gateway`, `hyrrapp-billing-service`, `hyrrapp-notification-service`, `hirrapp-jobs`, `hirrapp-worker`, `hirrapp-interview`, etc.
- Unknown or rogue callers (e.g. `untrusted-rogue-service`) are unconditionally rejected with HTTP 403 `Unauthorized or unrecognized internal service caller`.

### 5.2 Caller-to-Receiver Authorization Matrix ([`InternalServiceAuthorizer.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/communication/InternalServiceAuthorizer.java))

Even validly authenticated services are restricted to approved functional pathways:

| Caller Service | Permitted Method | Permitted Path Pattern | Functional Purpose |
| :--- | :---: | :--- | :--- |
| **`hyrrapp-gateway`** | `*` | `/internal/**` | Reverse-proxy forwarding for validated edge requests |
| **`hirrapp-monolith` / `core`** | `GET` | `/internal/billing/entitlements/**` | Querying tenant plan quotas & features |
| **`hirrapp-monolith` / `core`** | `POST` | `/internal/notifications/dispatch` | Enqueuing transactional notifications |
| **`hirrapp-monolith` / `core`** | `POST` | `/internal/notifications/webhook` | Triggering customer webhooks |
| **`hyrrapp-billing-service`** | `POST` | `/internal/notifications/dispatch` | Dispatches invoice & payment notifications |
| **`hyrrapp-billing-service`** | `POST` | `/internal/notifications/webhook` | Dispatches payment lifecycle webhooks |
| **`hirrapp-worker`** | `POST` | `/internal/**` | Scheduled batch and reconciliation jobs |
| **`hirrapp-jobs`** | `GET` | `/internal/billing/entitlements/**` | Verifies job posting entitlements |
| **`hirrapp-interview`** | `POST` | `/internal/notifications/**` | Dispatches interview invite/reminder alerts |

Any call outside this matrix (e.g. `hirrapp-jobs` attempting `POST /internal/billing/admin/reset` or `DELETE /internal/billing/subscriptions/all`) is blocked with HTTP 403 `Caller service '...' is not authorized`.

---

## 6. Protection of `/internal/**` Endpoints

1. **Spring Security Configuration**:
   [`SecurityConfig.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/SecurityConfig.java) defines:
   ```java
   .requestMatchers("/internal/**").hasRole("INTERNAL_SERVICE")
   ```
2. **Perimeter Interception**:
   `hyrrapp-gateway` intercepts external client attempts to invoke `/internal/**` and immediately aborts the request with **HTTP 403 Forbidden** (`FORBIDDEN_INTERNAL_ROUTE`), ensuring direct internal endpoints cannot be reached by public web clients.
3. **Internal Security Filter**:
   `InternalServiceSecurityFilter` intercepts all incoming `/internal/**` requests prior to `UsernamePasswordAuthenticationFilter`, establishing an `InternalServiceAuthenticationToken` with authorities `ROLE_INTERNAL_SERVICE` and `ROLE_SERVICE_<CALLER>`.

---

## 7. Credential & Secret Hygiene

- **No Hardcoded Production Secrets**: Shared keys and signing secrets are externalized via `InternalServiceProperties` (`hyrrapp.services.internal-service-key`).
- **Log Masking**: [`SensitiveDataRedactor.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/common/observability/logging/SensitiveDataRedactor.java) redacts internal service keys, bearer tokens, passwords, and private keys from application logs.
- **Constant-Time Verification**: All signature and key comparisons use `MessageDigest.isEqual` to prevent timing side-channel attacks.

