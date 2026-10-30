# Module 29: Retry Policy & Dead-Letter Recovery

## 1. Exponential Backoff with Jitter
When a publication attempt encounters a transient error (e.g., broker disconnect, socket timeout):
- Attempt count is incremented: `attemptCount++`.
- Backoff duration is calculated using exponential backoff with full jitter:
  $$T_{\text{wait}} = \min(T_{\text{max}}, T_{\text{initial}} \times 2^{\text{attempt}}) \times \text{jitter}(0.8, 1.2)$$
- The record's `available_at` timestamp is set to `now() + T_wait`.
- `status` returns to `PENDING` and `claim_token` is cleared.

## 2. Dead-Letter Routing (Poison Pill Isolation)
If an event fails repeatedly and reaches maximum attempts (default: 5):
- The event status transitions to `DEAD_LETTER`.
- `failure_reason` records the terminal diagnostic stack trace.
- The event is quarantined so that it stops consuming worker cycles and does not head-of-line block subsequent events for other aggregates.

## 3. Operator Replay Capability
Super administrators and operations engineers can inspect and replay quarantined dead-letter events:
- Invokes `ReliableOutboxEventPublisher.replayPoisonedEvent(eventId, reason, operatorId)`.
- Resets `status = 'PENDING'`, `attempt_count = 0`, `failure_reason = NULL`, and `available_at = now()`.
- Logs an administrative audit trail capturing who initiated the replay and why.

