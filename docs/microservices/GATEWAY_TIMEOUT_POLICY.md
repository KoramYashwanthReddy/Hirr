# Gateway Timeout Policy

**Module:** 13 of 50  
**Phase:** C — API Gateway, Security & Traffic Management  
**Author:** Principal API Gateway Architect & SRE Lead  
**Status:** ACTIVE  
**Enforcement Layer:** `hyrrapp-gateway` (`GatewayForwardingService`, `InternalRestClientFactory`, `GatewayPolicyResolver`)

---

## 1. Multi-Layer Timeout Architecture

Edge request processing is protected by explicit deadlines across three distinct networking layers:

```
[Client / Browser]
        |
        v (Gateway Server Socket: Server Read/Write Timeout = 30,000 ms)
[HirrApp API Gateway]
        |
        +---> Concurrency Acquisition Deadline = 1,000 ms (Semaphore acquisition)
        |
        +---> Connection Establishment Timeout = 1,000 ms – 3,000 ms (TCP handshake)
        |
        +---> Response / Read Timeout = 2,000 ms – 15,000 ms (Upstream wait deadline)
        v
[Target Microservice / Core Monolith]
```

---

## 2. Configured Timeout Profiles & Property Mapping

All timeout budgets are externalized under `hyrrapp.gateway.timeouts.*` and can be overridden via Spring Environment variables:

| Timeout Profile | Connect Timeout (Default) | Read Timeout (Default) | Applicable Configuration Properties | Target Routes |
|---|---|---|---|---|
| **`FAST_API`** | 1,000 ms | 2,000 ms | `hyrrapp.gateway.timeouts.fast-api-connect-timeout-ms`<br>`hyrrapp.gateway.timeouts.fast-api-read-timeout-ms` | `/api/auth/**`, `/actuator/**`, `/internal/**` |
| **`STANDARD_API`** | 2,000 ms | 4,000 ms | `hyrrapp.gateway.timeouts.standard-api-connect-timeout-ms`<br>`hyrrapp.gateway.timeouts.standard-api-read-timeout-ms` | Standard CRUD: `/api/users/**`, `/api/jobs/**`, `/api/billing/**`, `/api/notifications/**` |
| **`COMPLEX_API`** | 3,000 ms | 8,000 ms | `hyrrapp.gateway.timeouts.complex-api-connect-timeout-ms`<br>`hyrrapp.gateway.timeouts.complex-api-read-timeout-ms` | High-compute: `/api/v1/recommendations/**`, `/api/analytics/**`, `/api/v1/search/**` |
| **`UPLOAD`** | 3,000 ms | 15,000 ms | `hyrrapp.gateway.timeouts.upload-connect-timeout-ms`<br>`hyrrapp.gateway.timeouts.upload-read-timeout-ms` | File transfers: `/api/resumes/**`, `/api/documents/**`, `/api/company-verification/**` |
| **`DOWNLOAD`** | 3,000 ms | 15,000 ms | `hyrrapp.gateway.timeouts.download-connect-timeout-ms`<br>`hyrrapp.gateway.timeouts.download-read-timeout-ms` | Bulk exports, document downloads, audit ledger exports |
| **`WEBHOOK`** | 2,000 ms | 5,000 ms | `hyrrapp.gateway.timeouts.webhook-connect-timeout-ms`<br>`hyrrapp.gateway.timeouts.webhook-read-timeout-ms` | Payment & ATS webhook egress: `/api/webhooks/**`, `/api/v1/webhooks/**` |

---

## 3. Safe Cancellation & Non-Idempotent Retry Safeguards

### 3.1 Strict Prohibition on Unsafe Automatic Retries
- When a request times out waiting for an upstream response, the gateway **DOES NOT** perform automatic retries for non-idempotent operations (`POST` or `PATCH` without idempotency key).
- **Rationale:** A timeout does NOT mean the downstream service failed to execute the transaction; it only means the gateway did not receive the response within the allocated deadline. Retrying a `POST /api/applications/apply` or `POST /api/billing/checkout` could duplicate job submissions or charge credit cards multiple times.

### 3.2 Idempotent Retries
Only requests explicitly marked with `Idempotency-Key` or `X-Idempotency-Key` headers or safe HTTP verbs (`GET`, `HEAD`, `OPTIONS`) are permitted bounded retries via Resilience4j (Module 25).

---

## 4. HTTP 504 Gateway Timeout Response Contract

When an upstream deadline is exceeded, the gateway returns:

```http
HTTP/1.1 504 Gateway Timeout
Content-Type: application/json
X-Correlation-Id: req_e4d2a1b0-9f8e-4a6c-b3a1-00a0c91e6bf6

{
  "timestamp": "2026-10-24T14:27:40.226Z",
  "status": 504,
  "error": "Gateway Timeout",
  "code": "GATEWAY_UPSTREAM_TIMEOUT",
  "message": "Upstream service timed out waiting for response from: core",
  "path": "/api/auth/login",
  "correlationId": "req_e4d2a1b0-9f8e-4a6c-b3a1-00a0c91e6bf6"
}
```

*Invariant:* Error responses NEVER leak internal IP addresses, ports, database credentials, or internal stack traces.
