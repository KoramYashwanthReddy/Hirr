# Retry Policies, Exponential Backoff & Dead-Letter Routing

## 1. Retry Strategy & Exponential Backoff

When a network dispatch or transport fails (e.g. downstream gateway timeout, temporary network split):
- The outbox publisher increments `attempt_count`.
- If `attempt_count < max_attempts` (default 5):
  - Calculates backoff delay:
    $$\text{delay} = \min(2 \times 2^{\text{attemptCount} - 1}, 300) + \text{jitter}(0..2)$$
  - Sets `available_at = now + delay`.
  - Resets status to `PENDING` and clears `claim_token` and `claim_until`.
  - Preserves the stable `eventId`.
- This ensures retries do not storm downstream systems simultaneously (thundering herd mitigation via jitter).

---

## 2. Dead-Letter Queue Routing

If an event reaches `attempt_count >= 5`:
- The event is transitioned to `DEAD_LETTER`.
- `failure_reason` is populated with a sanitized error message (truncated to 500 characters, secrets redacted).
- Claim tokens are cleared.
- The `deadLetterCount` metric is incremented.
- The event remains permanently stored in `outbox_events` and is surfaced via the Super Admin operational dashboard for investigation, reconciliation, and manual retry.

---

## 3. Worker Crash Recovery (Lease Reaper)

If an instance crashes, freezes, or experiences an abnormal termination while processing a claimed batch:
- The `claim_until` timestamp ensures the lock is ephemeral (default 30 seconds).
- The scheduled `recoverExpiredClaims` method runs periodically (every 60 seconds).
- It queries events in `status = 'PROCESSING'` where `claim_until < now`.
- If maximum attempts have been reached, it marks the event `DEAD_LETTER`.
- Otherwise, it clears the claim and resets status to `PENDING` with `available_at = now`, making it immediately claimable by healthy surviving workers.
