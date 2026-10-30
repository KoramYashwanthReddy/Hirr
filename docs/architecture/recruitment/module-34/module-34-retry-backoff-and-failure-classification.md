# Module 34 — Retry Backoff & Failure Classification

## 1. Error Classification Taxonomy
Job and notification failures are categorized by `ErrorCategory` to avoid futile retries on deterministic errors:

| ErrorCategory | Classification | Transient? | Action |
|---|---|---|---|
| `TRANSIENT_NETWORK` | Network timeout, socket disconnect | Yes | Retry with exponential backoff & jitter |
| `TRANSIENT_RATE_LIMIT` | External API 429 Too Many Requests | Yes | Retry with increased backoff delay |
| `TRANSIENT_SERVICE_UNAVAILABLE` | External service 503 error | Yes | Retry with exponential backoff |
| `PERMANENT_INVALID_INPUT` | Malformed payload, null email | No | Immediately route to DEAD_LETTER |
| `PERMANENT_UNAUTHORIZED` | Invalid API credentials | No | Route to DEAD_LETTER and trigger alert |
| `PERMANENT_NOT_FOUND` | Target entity deleted | No | Route to DEAD_LETTER |
| `UNKNOWN` | Unhandled runtime exception | Depends | Retry up to `maxAttempts` |

## 2. Exponential Backoff with Randomized Jitter
The delay before the next retry is computed using truncated exponential backoff with full jitter to avoid thundering-herd spikes against downstream email servers:

$$\text{delay} = \min\left(\text{initialDelay} \times \text{multiplier}^{(\text{attempt} - 1)}, \text{maxDelay}\right) + \text{random}(0, \text{jitter})$$

Defaults configured in HirrApp:
- `initialDelay`: 5 seconds
- `multiplier`: 2.0
- `maxDelay`: 3600 seconds (1 hour)
- `jitter`: 3 seconds
- `maxAttempts`: 5

