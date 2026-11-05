# HUSP Module 48 — Retry Policy and Backoff Design

## 1. Objectives & Architectural Principles

The HUSP Bounded Retry Subsystem (`BoundedRetryPolicy` and `SearchRetryExecutor`) provides resilience against transient network blips, temporary engine node restarts, and socket timeouts while strictly preventing:
1. **Retry Storms**: Uncoordinated synchronized retries overwhelming an already struggling dependency.
2. **Cascading Latency**: Endless retry loops delaying responses until client or gateway timeouts elapse.
3. **Poison-Pill Cycling**: Retrying permanent semantic or validation failures.

---

## 2. Mathematical Backoff Formulation with Randomized Full Jitter

The backoff interval for retry attempt $a$ ($a \ge 1$) is defined as:

$$\text{Base}(a) = \min\left(\text{maxBackoffMs},\ \text{initialBackoffMs} \times \text{multiplier}^{a-1}\right)$$

$$\text{Delay}(a) = \text{Base}(a) \times \left(1 - \text{jitterFactor} + 2 \times \text{jitterFactor} \times \mathcal{U}(0, 1)\right)$$

Where:
- $\text{initialBackoffMs} = 50\text{ ms}$ (configurable via `hyrrapp.search.resilience.retry.initial-backoff-ms`)
- $\text{maxBackoffMs} = 500\text{ ms}$ (configurable via `hyrrapp.search.resilience.retry.max-backoff-ms`)
- $\text{multiplier} = 2.0$ (configurable via `hyrrapp.search.resilience.retry.backoff-multiplier`)
- $\text{jitterFactor} = 0.25$ (randomized spread of $\pm 25\%$)
- $\mathcal{U}(0, 1)$ is a uniform random deviate from `ThreadLocalRandom.current()`

### Concrete Sample Delay Ranges Across Attempts

| Attempt ($a$) | Nominal Base Delay | Jitter Factor ($\pm 25\%$) | Minimum Delay | Maximum Delay | Expected Delay |
| :---: | :---: | :---: | :---: | :---: | :---: |
| **Attempt 1** | $50\text{ ms}$ | $0.25$ | $37.5\text{ ms}$ | $62.5\text{ ms}$ | $50.0\text{ ms}$ |
| **Attempt 2** | $100\text{ ms}$ | $0.25$ | $75.0\text{ ms}$ | $125.0\text{ ms}$ | $100.0\text{ ms}$ |
| **Attempt 3** | $200\text{ ms}$ | $0.25$ | $150.0\text{ ms}$ | $250.0\text{ ms}$ | $200.0\text{ ms}$ |
| **Capped ($a \ge 5$)** | $500\text{ ms}$ | $0.25$ | $375.0\text{ ms}$ | $500.0\text{ ms}$ | $437.5\text{ ms}$ |

---

## 3. Deadline and Budget Ceilings

In distributed search orchestration, retrying after a gateway has already timed out is wasteful. The retry policy checks cumulative elapsed time against `totalBudgetMs`:

$$\text{canRetry}(a, \text{elapsedMs}) = (a < \text{maxAttempts}) \land (\text{elapsedMs} + \text{Delay}(a) \le \text{totalBudgetMs})$$

- If an explicit domain execution budget is provided (e.g. from `DomainExecutionPlan.getTimeoutMs()`), it dynamically overrides `totalBudgetMs`.
- If the estimated delay plus elapsed time exceeds the deadline, retries terminate immediately with `errors.retry_exhausted` recorded in telemetry.

---

## 4. Execution Flow Diagram

```mermaid
flowchart TD
    Start["Search Execution Request"] --> Classify{"Transient / Retryable Error?"}
    Classify -- No --> FailImmediate["Rethrow Immediately (HTTP 4xx / 403 / 500)"]
    Classify -- Yes --> BudgetCheck{"Attempt < maxAttempts AND<br/>elapsed + delay <= totalBudgetMs?"}
    BudgetCheck -- No --> Exhausted["Record retry_exhausted<br/>Throw SearchExecutionUnavailableException"]
    BudgetCheck -- Yes --> JitterCalc["Calculate Delay with Full Jitter<br/>Base * (1 - J + 2J * rand)"]
    JitterCalc --> Sleep["Thread.sleep(Delay)<br/>Respect Interruption"]
    Sleep --> NextAttempt["Execute Attempt (a + 1)"]
    NextAttempt --> Success{"Success?"}
    Success -- Yes --> RecordSuccess["Record retries.success<br/>Return Result"]
    Success -- No --> Classify
```

---

## 5. Thread Interruption & Cancellation Safety

If a caller cancels the HTTP request or the Spring asynchronous worker terminates:
- `InterruptedException` caught during backoff sleep immediately restores the interrupt flag:
  `Thread.currentThread().interrupt();`
- Throws `SearchExecutionUnavailableException("Operation interrupted during retry backoff")`.
- Prevents zombie threads from lingering in background sleep states.

