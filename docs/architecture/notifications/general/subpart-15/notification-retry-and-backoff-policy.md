# Notification & Email Microservices — Retry and Backoff Policy

## 1. Overview
Retrying requests across microservices without precise classification and backoff triggers **retry storms**, exacerbates downstream degradation, and risks duplicate execution of financial or notification actions.

This document establishes the **Retry and Backoff Policy** implemented via `com.hyrrapp.common.communication.resilience.RetryPolicy` and `CircuitBreaker`.

---

## 2. Failure Classification Matrix

| Error Category | Indicators / Exception Types | Retry Eligibility | Backoff Action |
| :--- | :--- | :--- | :--- |
| **Transient Network Failure** | `SocketTimeoutException`, `ConnectException`, `UnknownHostException` (intermittent DNS) | **Eligible** (if idempotent or GET/PUT/DELETE) | Exponential backoff with jitter up to `maxAttempts = 3` |
| **Downstream Rate Limiting** | HTTP 429 Too Many Requests | **Eligible** (Respect `Retry-After` header) | Backoff honoring `Retry-After` or progressive exponential backoff |
| **Transient Service Unavailability** | HTTP 503 Service Unavailable, HTTP 504 Gateway Timeout | **Eligible** (subject to circuit breaker state) | Exponential backoff with full jitter |
| **Client Errors (4xx)** | HTTP 400 Bad Request, 401 Unauthorized, 403 Forbidden, 404 Not Found, 422 Unprocessable | **NEVER Retry** | Immediate failure return to caller. Zero retry overhead. |
| **Data Integrity / Conflict** | `DataIntegrityViolationException`, HTTP 409 Conflict | **NEVER Retry** | Immediate error response; client must resolve data conflict. |
| **Permanent Upstream Fault** | HTTP 501 Not Implemented, HTTP 505 Version Not Supported | **NEVER Retry** | Immediate error response; fail closed. |

---

## 3. Retry Eligibility by Method & Idempotency Key

```mermaid
flowchart TD
    Req["Outgoing Request / Retry Candidate"] --> CheckMethod{Is HTTP Method Safe / Idempotent?}
    CheckMethod -->|GET, HEAD, OPTIONS| CheckStatus{Is Status / Exception Retryable?}
    CheckMethod -->|PUT, DELETE| CheckStatus
    CheckMethod -->|POST, PATCH| CheckIdemp{Does request include valid Idempotency-Key?}
    CheckIdemp -->|Yes| CheckStatus
    CheckIdemp -->|No| Reject["DO NOT RETRY<br/>(Risk of Duplicate Execution)"]
    CheckStatus -->|503, 504, SocketTimeout| Retry["Execute Retry with Backoff & Jitter"]
    CheckStatus -->|4xx, 500, 501, Non-Transient| Fail["Return Terminal Exception"]
```

1. **Idempotent HTTP Verbs (`GET`, `PUT`, `DELETE`, `HEAD`)**: Automatically retry-eligible on transient failures (503, 504, `SocketTimeoutException`).
2. **Non-Idempotent Verbs (`POST`, `PATCH`)**: Only eligible for retries if explicitly stamped with a valid client-supplied `Idempotency-Key` or domain deduplication token. Without an idempotency key, retrying a `POST /notifications` request is strictly forbidden.

---

## 4. Exponential Backoff with Jitter Formula

The backoff duration for attempt $k$ (where $k \ge 1$) is calculated using decorrelated/full jitter:

$$T_{\text{backoff}}(k) = \min\left(T_{\text{max}}, T_{\text{initial}} \cdot 2^{k-1}\right) + \text{Random}\left(0, \text{jitter}\right)$$

### Default Policy Parameters
- **`initialBackoff`**: 50 ms (internal service) / 500 ms (external SMTP)
- **`backoffMultiplier`**: 2.0
- **`maxBackoff`**: 2,000 ms (internal service) / 10,000 ms (external SMTP)
- **`maxAttempts`**: 3 attempts (1 initial + 2 retries)
- **`jitter`**: 10% to 25% randomized offset to prevent thundering herd alignment.

---

## 5. Circuit Breaker Coordination

The `RetryPolicy` operates within the envelope of the `CircuitBreaker`:
- If the downstream service circuit breaker is in `CircuitState.OPEN`, the retry loop is bypassed entirely, throwing `CircuitBreakerOpenException` or executing the registered fallback.
- Failures inside the retry loop contribute to the circuit breaker failure counter. If failure threshold ($N=3$ or $5$) is reached, the breaker trips to `OPEN` for `openDuration = 10s` to 30s.
- In `CircuitState.HALF_OPEN`, only a single canary call is permitted. A single failure immediately trips back to `OPEN`.

