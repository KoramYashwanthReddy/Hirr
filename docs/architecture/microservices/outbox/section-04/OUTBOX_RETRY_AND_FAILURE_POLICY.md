# OUTBOX RETRY & FAILURE POLICY

## Module 19: Classification, Exponential Backoff & Jitter

---

## 1. Failure Classification

| Category | Exception Types | Handling Strategy | Target State |
| :--- | :--- | :--- | :--- |
| **Transient** | `TimeoutException`, `ConnectException`, `NetworkException`, `KafkaStorageException` | Exponential backoff with jitter up to 5 attempts | `PENDING` (with future `available_at`) |
| **Permanent / Non-Retryable** | `UnmappedEventTopicException`, `IllegalArgumentException`, `ValidationException`, `JsonProcessingException` | Immediate poison quarantine; no retries wasted | `DEAD_LETTER` |
| **Exhaustion** | Any transient failure reaching `attemptCount >= 5` | Automatic poison quarantine | `DEAD_LETTER` |

---

## 2. Exponential Backoff Algorithm

```
delay = min(initialDelay * (multiplier ^ (attempt - 1)), maxDelay) + jitter
```

### Configuration Parameters:
* `initialDelay`: 2 seconds
* `multiplier`: 2.0
* `maxDelay`: 300 seconds (5 minutes)
* `jitter`: 0 to 2 seconds randomized
* `maxAttempts`: 5

### Backoff Schedule:
1. **Attempt 1:** 2s + jitter (2s – 4s)
2. **Attempt 2:** 4s + jitter (4s – 6s)
3. **Attempt 3:** 8s + jitter (8s – 10s)
4. **Attempt 4:** 16s + jitter (16s – 18s)
5. **Attempt 5:** Routed to `DEAD_LETTER`\n