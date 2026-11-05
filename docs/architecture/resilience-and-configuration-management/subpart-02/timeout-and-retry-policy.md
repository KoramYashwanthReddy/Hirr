# MODULE 06 — TIMEOUT & BOUNDED RETRY POLICY

## 1. Explicit Timeout Strategy

To eliminate thread starvation and indefinite blocking across internal service communication, every internal HTTP call enforces strict, layered timeouts.

### 1.1. Timeout Hierarchy
1. **Connection Timeout (`defaultConnectTimeoutMs: 3000ms`)**:
   * Maximum time allowed to establish a TCP handshake with the downstream service.
   * Prevents threads from hanging when a downstream pod is dead, unscheduled, or unreachable.
2. **Read / Socket Timeout (`defaultReadTimeoutMs: 5000ms`)**:
   * Maximum time allowed waiting for response packets after connection establishment.
   * Bounds long-running database queries or slow downstream calculations.
3. **Bulkhead Acquisition Timeout (`bulkheadMaxWaitDurationMs: 250ms`)**:
   * Maximum time allowed for an executing thread to acquire a concurrent permit before rejecting the request.

---

## 2. Bounded Retry Policy & Backoff Algorithm

The retry mechanism is implemented in [`RetryPolicy.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-common/src/main/java/com/hyrrapp/common/communication/resilience/RetryPolicy.java).

### 2.1. Backoff with Full Jitter Formula
To prevent the "thundering herd" problem where multiple retrying clients overwhelm a recovering service simultaneously, retries use bounded exponential backoff with full jitter:

$$\text{backoff}_i = \min\left(\text{maxBackoff},\; \text{initialBackoff} \times \text{multiplier}^{(i-1)}\right)$$
$$\text{sleepTime}_i = \text{random}(0,\; \text{backoff}_i)$$

* Default Initial Backoff: `100ms`
* Default Max Backoff: `1000ms`
* Backoff Multiplier: `2.0`
* Max Attempts: `3` (1 initial call + 2 retries)

```java
long calculated = (long) (initialBackoff.toMillis() * Math.pow(backoffMultiplier, attempt - 1));
long capped = Math.min(calculated, maxBackoff.toMillis());
long jitter = ThreadLocalRandom.current().nextLong(capped / 2, capped + 1);
```

---

## 3. Strict Idempotency & Retry Eligibility Rules

### 3.1. When Retries ARE Permitted:
* **Naturally Idempotent HTTP Methods**: `GET`, `HEAD`, `OPTIONS`, `PUT`, `DELETE`.
* **Non-Idempotent HTTP Methods (`POST`) with Explicit Idempotency**: Permitted ONLY when the request carries an `Idempotency-Key` or `X-Idempotency-Key` header.
* **Transient Error Conditions**:
  * Network I/O errors (`IOException`, `SocketTimeoutException`, `ConnectException`).
  * Transient HTTP 5xx errors: `502 Bad Gateway`, `503 Service Unavailable`, `504 Gateway Timeout`.

### 3.2. When Retries ARE STRICTLY FORBIDDEN:
* **All 4xx Client Errors**:
  * `400 Bad Request`: Permanent validation failure.
  * `401 Unauthorized` / `403 Forbidden`: Authentication/authorization failure.
  * `404 Not Found`: Target entity does not exist.
  * `409 Conflict`: Business state conflict.
  * `422 Unprocessable Entity`: Semantic validation defect.
* **Non-Idempotent POST without Idempotency Key**:
  * Calling `/internal/billing/checkout` without an idempotency key will NEVER be retried automatically to prevent duplicate financial charges.
* **Exhausted Request Deadlines**: If the caller's total timeout budget has expired.

---

## 4. `Retry-After` Header Handling

When a downstream service responds with `503 Service Unavailable` or `429 Too Many Requests` containing a standard `Retry-After` header:
1. The retry policy parses the header value (either seconds or HTTP-date).
2. If the indicated delay is less than or equal to `maxBackoff` (1000ms), the retry policy respects the downstream request.
3. If the indicated delay exceeds allowable limits, the retry is aborted immediately, preventing long caller thread blockage.
