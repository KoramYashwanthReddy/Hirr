# Module 30 — Retry Policy & Failure Classification

## 1. Failure Classification Engine

Not all errors should be retried. Repeatedly retrying a malformed payload wastes CPU, exhausts thread pools, and floods database connection pools. HirrApp classifies errors into two categories:

```mermaid
graph TD
    A[Exception Thrown During Processing] --> B{ConsumerRetryPolicy.isTransient?}
    B -->|Yes: Network Timeout, DB Lock, Connection Glitch| C[Transient Failure]
    B -->|No: IllegalArgument, Validation, JsonProcessing, Security| D[Permanent / Poison Pill]
    
    C --> E{Attempt Count >= Max Retries?}
    E -->|No| F[Status: RETRY_PENDING with Jittered Backoff]
    E -->|Yes| G[Status: DEAD_LETTER Routed to DLQ]
    
    D --> H[Status: QUARANTINED Immediately without Retries]
```

---

## 2. Exponential Backoff with Randomized Jitter

When transient failures occur, retries follow a bounded exponential backoff schedule with 20% full jitter to prevent the "thundering herd" problem:

$$	ext{Delay}(attempt) = \min\left(	ext{initialDelay} 	imes 	ext{multiplier}^{(attempt - 1)}, 	ext{maxBackoff}ight) \pm 	ext{Jitter}$$

### Default Parameters
- `initialBackoff`: 2.0 seconds
- `backoffMultiplier`: 2.0
- `maxBackoff`: 120.0 seconds (2 minutes)
- `maxRetries`: 3 attempts

### Calculated Schedule Example
- **Attempt 1**: Initial delivery fails -> Backoff ~1.8s to 2.2s.
- **Attempt 2**: Second delivery fails -> Backoff ~3.6s to 4.4s.
- **Attempt 3**: Third delivery fails -> Backoff ~7.2s to 8.8s.
- **Attempt 4**: Retries exhausted -> Routed to `DEAD_LETTER`.
