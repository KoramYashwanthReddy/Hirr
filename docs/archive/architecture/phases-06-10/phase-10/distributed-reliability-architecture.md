# Module 10 — Distributed Reliability Foundation Architecture

## 1. Executive Summary

As HirrApp migrates from a modular monolith toward independently deployable microservices across its 50-module roadmap, network communication between decoupled services inevitably encounters transient network partitions, packet loss, downstream saturation, and cascading failure modes.

**Module 10 establishes the Distributed Reliability Foundation**, providing rigorous, defense-in-depth reliability controls across synchronous HTTP communication and asynchronous messaging pathways:
- **Bounded Latency & Resource Consumption**: Enforced connection timeouts, socket read timeouts, and total end-to-end operation deadline budgets prevent thread exhaustion and queue pileups.
- **Controlled Concurrency & Isolation**: Downstream service dependencies are protected by semaphore-based Bulkheads with bounded wait queues, preventing slow or failing dependencies from monopolizing gateway or worker thread pools.
- **Failure Isolation & Circuit Breaking**: Circuit breakers detect degraded dependencies, fast-fail subsequent requests when tripping to `OPEN`, probe dependency recovery in `HALF_OPEN`, and route to safe, non-fabricating fallbacks.
- **Safe, Limited Retries**: Retries are strictly restricted to idempotent operations (GET/PUT/DELETE, or POST requests carrying verified idempotency keys) encountering transient 5xx server or connection errors, backed by exponential backoff with jitter and deadline checks. Non-idempotent operations and 4xx client errors are never retried.
- **Distributed Idempotency & Operation Coordination**: Financial, recruitment, and state-altering operations employ persistent idempotency locks in PostgreSQL, SHA-256 canonical payload fingerprinting to prevent payload substitution attacks, worker lease timeouts, and fencing tokens to prevent stale writes.
- **End-to-End Tracing & Correlation**: Request correlation IDs (`X-Correlation-ID`, `X-Request-ID`, W3C `traceparent`) are validated against regex boundaries, bound to SLF4J MDC, propagated across HTTP and Kafka boundaries, and scrubbed upon completion with CR/LF injection prevention.

---

## 2. Distributed Reliability Topology

```mermaid
flowchart TD
    subgraph Edge ["API Gateway / Edge Ingress"]
        GW_REQ[Inbound Client Request] --> GW_CORR[Extract/Sanitize Correlation-ID]
        GW_CORR --> GW_VAL[Validate Payload & Auth]
        GW_VAL --> GW_BULK[Gateway Concurrency Limiter]
    end

    subgraph ResiliencePipeline ["Resilience Pipeline (ResilientInternalExecutor)"]
        GW_BULK --> CB_CHECK{Circuit Breaker<br/>Closed / Half-Open?}
        CB_CHECK -- Open --> FB[Safe Non-Fabricating Fallback / 503]
        CB_CHECK -- Closed --> BH[Bulkhead Semaphore Acquire]
        BH -- Permit Acquired --> RETRY[Retry Policy & Deadline Budget]
        BH -- Timed Out --> BH_EX[BulkheadFullException / 429]
        RETRY --> HTTP_CALL[Bounded HTTP Call<br/>Connect: 1.5s, Read: 3.5s]
        HTTP_CALL -- 2xx OK --> CB_RECORD_OK[Record CB Success]
        HTTP_CALL -- 503/Timeout & Eligible --> RETRY_EXP[Exponential Backoff + Jitter]
        RETRY_EXP --> RETRY
        HTTP_CALL -- 4xx Client Error --> NO_RETRY[Fail-Fast 4xx to Client]
        HTTP_CALL -- 5xx Exhausted --> CB_RECORD_FAIL[Record CB Failure]
        CB_RECORD_FAIL --> TRIP_CHECK{Failure Threshold<br/>Exceeded?}
        TRIP_CHECK -- Yes --> TRIP_OPEN[Trip Circuit Breaker to OPEN]
        TRIP_CHECK -- No --> PROPAGATE_ERR[Propagate RFC 7807 Error]
    end

    subgraph Downstream ["Target Downstream Service (e.g. hyrrapp-billing-service)"]
        HTTP_CALL --> IDEM_CHECK{Idempotency Key<br/>Supplied?}
        IDEM_CHECK -- Yes --> IDEM_ENGINE[Distributed Idempotency Engine]
        IDEM_ENGINE --> FINGERPRINT[SHA-256 Payload Fingerprint Check]
        FINGERPRINT -- Matches Existing Succeeded --> REPLAY[Replay Cached Response]
        FINGERPRINT -- Payload Mismatch --> CONFLICT[IdempotencyConflictException 409]
        FINGERPRINT -- In Progress Active Lease --> IN_PROG[IdempotencyInProgressException 409]
        FINGERPRINT -- New / Reclaimed --> WORKER[Execute Core Business Logic]
        WORKER --> COMPLETE[Complete under Fencing Token & Persist Result]
        IDEM_CHECK -- No (Safe Read) --> WORKER
    end
```

---

## 3. Reliability Dimensions & Architectural Guarantees

### 3.1 Network & Operation Timeouts
1. **Connection Timeout**: Bounded at **1,500 ms** (1.5s). Prevents threads from hanging during TCP handshake attempts with dead or partitioned hosts.
2. **Socket Read Timeout**: Bounded at **3,500 ms** (3.5s). Halts requests waiting on sluggish processing or blocked upstream connections.
3. **Total Operation Deadline Budget**: In multi-step or retried operations, an overall deadline budget (e.g., 5,000 ms) tracks remaining time across retry backoffs. If `remainingDeadline < backoffDelay`, the retry is aborted immediately, preventing useless backoffs that would exceed upstream gateway deadlines.

### 3.2 Safe Retry Semantics
- **Eligible Methods**: By default, only safe and naturally idempotent HTTP methods are eligible for retry: `GET`, `HEAD`, `OPTIONS`, `PUT`, `DELETE`.
- **Conditional POST Retries**: `POST` operations are **strictly prohibited** from retrying unless they explicitly supply a verified `Idempotency-Key` or `X-Idempotency-Key` header.
- **Client Error Non-Retry Rule**: Any `4xx` status (e.g. 400 Bad Request, 401 Unauthorized, 403 Forbidden, 404 Not Found, 422 Unprocessable Entity) is classified as non-retryable. Retrying client errors wastes resources and cannot succeed without client payload modification.
- **Exponential Backoff with Full Jitter**:
  $$\text{Delay} = \min(\text{maxBackoff}, \text{initialBackoff} \times \text{multiplier}^{\text{attempt}}) \times \text{uniform}(0.75, 1.25)$$
  Decorrelated jitter prevents the "thundering herd" problem where synchronized clients flood recovering services.

### 3.3 Circuit Breaking & Fallback Guarantees
- **State Machine**: `CLOSED` (normal routing) $\to$ `OPEN` (fast failure for configured sleep window) $\to$ `HALF_OPEN` (probing with trial requests) $\to$ `CLOSED` (healed) or `OPEN` (probe failed).
- **Failure Threshold**: Configurable sliding count (default: 5 failures within window) with configurable open duration (default: 15s).
- **Safe Non-Fabricating Fallbacks**: Fallbacks must never fabricate false business data. For search/recommendation domains, fallbacks return graceful empty lists or cached non-critical views with degradation headers. For financial/billing domains, fallbacks fail fast with RFC 7807 problem details rather than guessing financial state.

### 3.4 Concurrency Bulkheads
- **Downstream Semaphore Isolation**: Each remote dependency has an independent bulkhead semaphore (default: 25 concurrent calls, 250ms max wait duration).
- **Thread Pool Protection**: If a downstream service slows from 50ms to 3,000ms, only its designated bulkhead saturates. Other service calls (e.g., Auth, Profile, Application) continue unimpeded.

### 3.5 Distributed Idempotency Engine
- **Multi-Tenant Scoping**: All idempotency records are uniquely constrained by `(scope, idempotency_key)` where scope encapsulates tenant/billing account boundaries (`ACCOUNT:<id>` or `TENANT:<id>`).
- **Cryptographic Fingerprint Conflict Detection**: Canonical SHA-256 payload hashing ensures that reusing an idempotency key with modified arguments (e.g. altering payment amount from \$100 to \$500) triggers `IdempotencyConflictException` rather than replaying the prior transaction.
- **Fencing Tokens & Lease Expiration**: In-progress operations acquire exclusive leases (`IN_PROGRESS`). If a processing node crashes, the lease expires after 15 minutes, allowing a standby worker to reclaim the lease with an incremented fencing token, neutralizing late-arriving writes from the zombie worker.

### 3.6 Correlation-ID & Distributed Tracing
- **Validation**: Inbound trace identifiers (`X-Correlation-ID`, `X-Request-ID`) must conform to strict character constraints (`^[a-zA-Z0-9\-_]{8,64}$`). Any header containing control characters (`\r`, `\n`) or non-conforming lengths is rejected and replaced with a cryptographically random UUID.
- **Propagation**: Propagated across Spring HTTP client templates, downstream REST calls, Micrometer metrics, and Kafka `EventEnvelope` metadata.
- **Guaranteed Cleanup**: Spring Web `Filter` implementations enforce `MDC.clear()` in a `finally` block, preventing memory leaks and trace bleed across worker thread pools.

---

## 4. Integration with Prior Modules

| Previous Module | Integration Point with Module 10 |
| :--- | :--- |
| **Module 05 & 06 (Gateway & S2S Auth)** | Gateway sanitizes incoming headers, establishes the initial `X-Correlation-ID`, verifies internal service signatures, and enforces edge concurrency limits. |
| **Module 07 (Centralized Config)** | Timeout durations, retry limits, and circuit breaker thresholds are dynamically bindable via `InternalServiceProperties` and `@ConfigurationProperties`. |
| **Module 08 (Service Routing & Health)** | `InternalServiceEndpointResolver` coordinates with `CircuitBreakerRegistry` and `ServiceDependencyHealthIndicator` to report degraded downstream health status. |
| **Module 09 (Event Contracts & Messaging)** | Event publication is idempotent via `EventIdempotencyGuard`; event envelopes carry propagated `correlationId`, `causationId`, and tenant metadata. |

---

## 5. Architectural Integrity Verification

The architecture is implemented in production code and verified via automated regression and specification suites:
1. `com.hyrrapp.common.communication.resilience.Module10DistributedReliabilityTest` (14 specification tests).
2. `com.hyrrapp.common.communication.resilience.Module25ResilienceImplementationTest` (15 regression tests).
3. `com.hyrrapp.modules.billing.idempotency.DistributedIdempotencyAndOperationCoordinationSecurityTest` (19 regression tests).
4. `com.hyrrapp.gateway.Module13GatewayRoutingTimeoutsAndLimitsTest` (78 gateway tests).

