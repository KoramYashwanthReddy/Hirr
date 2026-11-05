# Notification & Email Microservices — Distributed Reliability Policy

## 1. Executive Summary & Purpose
The **HirrApp Notification & Email Microservices Ecosystem** operates in a distributed, multi-tenant environment where failures across network partitions, downstream SMTP relays, database pools, and inter-service dependencies must be contained.

This document establishes the authoritative **Distributed Reliability Policy** for:
- `hyrrapp-notification-service`
- `hyrrapp-gateway`
- `hyrrapp-common` (shared resilience primitives)
- Integration boundaries with upstream business services (`hyrrapp-identity-service`, `hyrrapp-jobs-service`, `hyrrapp-interview-service`, `hyrrapp-billing-service`, monolith).

The policy enforces a **defense-in-depth reliability pattern**:
1. **Explicit Bounded Timeouts**: No unbounded network socket reads or connection hangs.
2. **Strict Retry Boundary**: Differentiating transient infrastructure errors from permanent business logic or validation failures.
3. **Circuit Breaking & Bulkheads**: Isolating failing downstream dependencies to prevent resource exhaustion and cascading thread starvation.
4. **End-to-End Idempotency**: Deduplicating notifications, emails, webhooks, and events across retries and parallel client dispatches.
5. **Contextual Correlation & Observability**: Propagating W3C Trace Context and sanitized correlation IDs across thread pools and RPC boundaries.

---

## 2. Distributed Reliability Architecture

```mermaid
flowchart TD
    Client["Client / Upstream Microservice"] -->|HTTP / REST + JWT| Gateway["HirrApp API Gateway<br/>(Bulkhead & Timeout Guard)"]
    Gateway -->|CircuitBreaker / RetryPolicy| Notification["HirrApp Notification Service<br/>(:8085)"]
    Notification -->|Idempotency Guard| Deduplication["Idempotency Filter & DB Store<br/>(idempotencyKey + Fingerprint)"]
    Notification -->|Bounded Connect/Read Timeout| SmtpRelay["SMTP Provider / SES Relay"]
    Notification -->|Bulkhead & Pooled Connection| Postgres["PostgreSQL Notification DB<br/>(:5432)"]
    Notification -->|RetryPolicy / Fail-Closed| Redis["Redis Token/Cache Store<br/>(:6379)"]

    subgraph Resilience Invariants
        CB["CircuitBreaker<br/>(CLOSED -> OPEN -> HALF_OPEN)"]
        BH["Bulkhead Concurrency Guard<br/>(Active Permit Limiter)"]
        Retry["RetryPolicy<br/>(Exponential Backoff + Jitter)"]
    end
```

---

## 3. Reliability Core Tenets

### 3.1 Fail-Safe and Fail-Fast
- Failures must manifest immediately once a retry policy or circuit breaker determines recovery is impossible within the request deadline.
- When a circuit breaker trips to `OPEN`, incoming requests are rejected immediately with `503 Service Unavailable` or routed to a deterministic, non-destructive fallback without making outbound socket calls.

### 3.2 Non-Destructive Degraded Fallbacks
- For read-only operations (e.g., retrieving notification preference templates or reading recent notification count), a degraded fallback (cached defaults or empty result set) may be returned.
- For write-operations (e.g., dispatching an email verification or billing invoice notification), **fallbacks must never fake success**. A failed dispatch must fail explicitly with structured error payloads to allow upstream orchestration or outbox reconciliation.

### 3.3 Zero Context Leakage
- Correlation IDs (`X-Correlation-Id`), Causation IDs (`X-Causation-Id`), and W3C Trace Context (`traceparent`) are bound to the logging MDC (`MDC.put()`) upon request entry and **strictly cleared** in `finally` blocks (`MDC.clear()` / `CorrelationContext.clear()`) to prevent thread-pool pollution in async worker pools.

### 3.4 Boundary Segregation
- Monolith and microservice communications use separate connection pools, distinct circuit breakers, and independent bulkhead queues. A failure in external SMTP delivery must never starve the internal database connection pool.

