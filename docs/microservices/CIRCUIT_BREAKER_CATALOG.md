# CIRCUIT BREAKER CATALOG & STATE CONFIGURATION
## Downstream Failure Isolation and Bounded Recovery State Machines

**Project:** HirrApp Enterprise Talent Platform  
**Phase:** Phase E — Observability, Resilience & Runtime Security  
**Module:** 25 of 50  
**Status:** PASS  

---

## 1. Circuit Breaker State Model

Every internal and external service dependency in HirrApp is protected by an autonomous `CircuitBreaker` instance implementing a three-state automaton:

```
        +-------------------------------------------------------+
        |                                                       |
        v                                                       |
   +----------+   Failure Threshold Exceeded (5)   +----------+ |
   |  CLOSED  | ---------------------------------► |   OPEN   | |
   +----------+                                    +----------+ |
        ▲                                                |      |
        |                                                | Open Duration (10s)
        | 3 Probe                                        | Expired
        | Successes                                      v      |
        |                                          +-----------+|
        +----------------------------------------- | HALF_OPEN ||
                                                   +-----------+|
                                                         |      |
                                                         +------+
                                                    Single Probe Failure
```

- **CLOSED:** Calls proceed unimpeded. Consecutive failures are tracked. Expected domain rejections (404, 400) do NOT increment failure counters.
- **OPEN:** Calls fast-fail immediately with `CircuitBreakerOpenException` without contacting downstream hosts. If a safe degraded fallback is supplied, it executes.
- **HALF_OPEN:** After open duration expires (default 10s), up to 3 trial probe requests are permitted. If any probe fails, the circuit re-opens immediately. If all 3 succeed, the circuit recovers to `CLOSED`.

---

## 2. Circuit Breaker Catalog

| Target Service | Failure Threshold | Open Duration | Half-Open Permits | Monitored Failure Types | Degraded Fallback Available? |
|---|---|---|---|---|---|
| **company-service** | 5 | 10 seconds | 3 | 5xx, Timeout, ConnectException | No (Fails fast to client 503) |
| **job-service** | 5 | 10 seconds | 3 | 5xx, Timeout, ConnectException | No (Fails fast to client 503) |
| **application-service** | 5 | 10 seconds | 3 | 5xx, Timeout, ConnectException | No (Fails fast to client 503) |
| **interview-service** | 5 | 10 seconds | 3 | 5xx, Timeout, ConnectException | No (Fails fast to client 503) |
| **notification-service** | 3 | 15 seconds | 2 | 5xx, Timeout, ConnectException | Yes (Outbox queueing) |
| **recommendation-service** | 3 | 30 seconds | 2 | 5xx, Timeout, ConnectException | Yes (Return cached/popular jobs) |
| **search-service** | 3 | 20 seconds | 2 | 5xx, Timeout, ConnectException | Yes (Fallback to database search) |
| **billing-service** | 3 | 30 seconds | 1 | 5xx, Timeout, ConnectException | Strictly NO (Never fake payments) |
| **auth-service** | 3 | 10 seconds | 2 | 5xx, Timeout, ConnectException | Strictly NO (Never fake auth) |

---

## 3. Observability Integration

Transitions and rejections are instrumented directly into Micrometer:
- `internal.circuit_breaker.transitions`: Counter tagged by `target_service`, `from_state`, `to_state`.
- `internal.circuit_breaker.rejections`: Counter tagged by `target_service` recording calls blocked while in `OPEN` state.
