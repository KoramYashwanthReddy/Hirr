# Retry Policies, Exponential Backoff & Dead-Letter Routing

## 1. Retry Policies & Exponential Backoff

When a job execution encounters a failure:
1. **Error Classification:**
   - **Transient Errors (`ErrorCategory.isTransient() == true`):** e.g. network disconnects, HTTP 429 rate limits, HTTP 503 gateway outages, database connection timeouts.
   - **Permanent Errors (`ErrorCategory.isTransient() == false`):** e.g. invalid JSON payload, unauthorized credentials, unsupported schema version. Permanent errors route **directly** to `DEAD_LETTER` without wasting retry attempts.
2. **Exponential Backoff Formula:**
   $$\text{Delay} = \min\left(\text{initialDelay} \times \text{multiplier}^{\text{attempt} - 1}, \text{maxDelay}\right) + \text{random}(0..\text{jitter})$$
   - Default: initial = 5s, multiplier = 2.0, max = 3600s, jitter = 0..3s.
   - `next_attempt_at` is set into the future, and status transitions to `RETRY_WAIT`.

---

## 2. Dead-Letter Queue & Manual Intervention

When `attempt_count >= max_attempts` (default 5):
- The job transitions to `DEAD_LETTER`.
- `failure_reason` is stored with sanitized diagnostic details (truncated to 950 chars, secrets scrubbed).
- The `jobsDeadLetterCount` metric is incremented.
- The job remains persisted in `background_jobs` and is surfaced on the Super Admin UI for operational inspection and manual replay/retry.
