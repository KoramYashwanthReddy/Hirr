# Module 08 — Routing Security, Failure Handling & Resilience

## 1. Zero-Trust Service-to-Service Security Controls

Internal service routing does not rely on perimeter network trust. Every inter-service HTTP request passing through or originating within HirrApp must satisfy rigorous security controls established in Modules 05 and 06:

```mermaid
sequenceDiagram
    autonumber
    participant GW as hyrrapp-gateway
    participant MS as Downstream Microservice / Monolith
    participant CB as CircuitBreaker / Bulkhead

    GW->>CB: Acquire Concurrency Permit & Check Circuit State
    alt Circuit is OPEN
        CB-->>GW: Fast-fail with CircuitBreakerOpenException (503)
    else Permit Acquired
        GW->>MS: HTTP POST /api/billing/subscribe
        Note over GW,MS: Headers attached:<br/>X-Internal-Service: hyrrapp-gateway<br/>X-Internal-Timestamp: 1730312400<br/>X-Internal-Signature: HMAC-SHA256(...)<br/>X-Correlation-Id: c-8a9d...<br/>X-Tenant-Id: tenant-42<br/>X-User-Roles: ROLE_USER,ROLE_RECRUITER
        MS->>MS: Validate Timestamp Drift (<60s) & HMAC Signature
        MS->>MS: Enforce Tenant Isolation & Context Bound
        MS-->>GW: 200 OK / 201 Created
        GW->>CB: Record Success & Release Permit
    end
```

### 1.1 Inbound Header Sanitization

When external requests arrive at `hyrrapp-gateway`, the `GatewayHeaderSanitizationFilter` strips all inbound caller-supplied headers matching:
- `X-Internal-*` (`X-Internal-Service`, `X-Internal-Signature`, `X-Internal-Timestamp`, `X-Internal-Service-Key`)
- `X-Caller-Service`
- Inbound spoofed `X-Tenant-Id` or `X-User-Roles`

Internal service identity and tenant context are generated or validated cryptographically before being propagated downstream.

---

## 2. Failure Handling & Resilience Mechanics

Distributed communication over explicit platform DNS encounters network latency, packet loss, and temporary instance restarts. To prevent cascading system failure, internal communication is fortified by three resilience tiers:

### 2.1 Circuit Breaker (`CircuitBreaker`)
- **State Machine**:
  - `CLOSED`: Normal operation.
  - `OPEN`: Fast-fails immediately when consecutive failures reach threshold (default: 5; tests: 3). Fails closed with `CircuitBreakerOpenException`.
  - `HALF_OPEN`: After `openDuration` expires (default: 10s), admits trial probe requests (`halfOpenPermits = 3`). Transitions back to `CLOSED` upon success or `OPEN` upon failure.
- **Circuit Failure Filtering**:
  - Client errors (`4xx`) are excluded from downstream failure counting (bad client requests do not indicate that the target service is broken).
  - Server errors (`5xx`), connection timeouts, and connection refused exceptions count as downstream failures.

### 2.2 Retry Policy with Exponential Backoff (`RetryPolicy`)
- **Idempotency Enforcement**:
  - Automatically retries idempotent HTTP methods (`GET`, `HEAD`, `PUT`, `DELETE`, or requests carrying `Idempotency-Key` or `X-Idempotency-Key`).
  - **Strictly never retries non-idempotent `POST` requests** without an idempotency key to prevent duplicate billing charges, duplicate job postings, or duplicate database records.
  - **Strictly never retries `4xx` client errors** (e.g. 400 Bad Request, 401 Unauthorized, 404 Not Found).

### 2.3 Bulkhead Isolation (`Bulkhead`)
- Prevents a slow or unresponsive downstream service from monopolizing calling service thread pools.
- Uses `Semaphore` with configurable `maxConcurrentCalls` and `maxWaitDuration`. When saturated, fast-fails with `BulkheadFullException` and emits metric `hyrrapp.resilience.bulkhead.rejections`.

---

## 3. Information Disclosure & Error Masking

When downstream communication fails, the error handler formats responses according to RFC 7807 (Problem Details for HTTP APIs):

```json
{
  "type": "https://hyrrapp.com/errors/service-unavailable",
  "title": "Service Unavailable",
  "status": 503,
  "detail": "Downstream billing service is temporarily unavailable. Please retry shortly.",
  "instance": "/api/billing/checkout",
  "correlationId": "c-7f41a8bc-3e89",
  "timestamp": "2026-10-30T21:45:00Z"
}
```

### 3.1 Masking Guarantees
- **No Stack Traces**: Raw Java exceptions, stack traces, and line numbers are suppressed in production.
- **No Topology Leakage**: Internal cluster hostnames (`hirrapp-billing.hirrapp.svc.cluster.local`), Kubernetes service names, IP addresses, and database ports are never revealed in error response bodies.
- **Correlation ID Tracking**: Every error payload includes the request's `correlationId`, allowing SREs to locate corresponding logs in centralized telemetry while keeping client responses clean.

