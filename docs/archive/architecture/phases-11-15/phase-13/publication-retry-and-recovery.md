# Module 13 — Publication, Retry, Lease Fencing & Crash Recovery

## 1. Three-Phase Non-Blocking Publisher Architecture

[`ReliableOutboxEventPublisher`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/ReliableOutboxEventPublisher.java) separates database transactions from network I/O across three distinct phases so database locks are never held across broker network calls:

1. **Phase 1 — Bounded Lease Claiming (`claimPendingBatch`)**:
   - Executes in a short, dedicated transaction (`@Transactional(propagation = Propagation.REQUIRES_NEW)`).
   - Selects up to `batchSize` (default `25`, max `100`) rows where `status = 'PENDING'`, `available_at <= now`, and `claim_until IS NULL` ordered by `available_at ASC`.
   - Transitions each row to `PROCESSING`, assigns a unique UUID `claim_token`, sets `claim_until = now + 30s`, and increments `attempt_count`.
2. **Phase 2 — Transport Dispatch Outside Database Transaction (`dispatchToTransport`)**:
   - Resolves the canonical destination topic and aggregate partition key via [`OutboxTopicResolver`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/OutboxTopicResolver.java).
   - Propagates W3C `traceparent`, `X-Correlation-ID`, and `X-Causation-ID` headers.
   - Publishes via [`OutboxKafkaPublisher`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/automation/service/OutboxKafkaPublisher.java) with a 5-second timeout (`Duration.ofSeconds(5)`) and verifies `result.acknowledged() == true` before considering broker publication successful.
3. **Phase 3 — Fenced Outcome Recording (`recordPublicationOutcome`)**:
   - Executes in a short transaction (`@Transactional(propagation = Propagation.REQUIRES_NEW)`).
   - Queries `findByEventIdAndClaimToken(eventId, claimToken)`. If the lease expired and was reclaimed by another worker while Phase 2 was stalled, the lookup returns `Optional.empty()` and the stale worker's update is safely fenced and rejected.

---

## 2. Publication Acknowledgement Semantics & The Duplicate-Publication Window

- **Client Send vs. Broker Acknowledgement vs. Consumer Completion**:
  - `OutboxKafkaPublisher.publish` awaits broker acknowledgement (`KafkaPublishResult.acknowledged()`) and offset assignment before returning.
  - Recording `status = PROCESSED` on `outbox_events` means **broker acceptance was acknowledged**, NOT that downstream consumers have finished processing.
- **Duplicate-Publication Window Handling**:
  - If the publisher sends an event, receives broker acceptance, and **crashes before Phase 3 commits `status = PROCESSED`**, the row remains in `PROCESSING` until `claim_until` (30s) expires.
  - `recoverExpiredClaims()` then resets the row to `PENDING`, preserving the **exact same `event_id`**.
  - On republication, downstream consumers detect the duplicate `event_id` via their durable consumer inbox (`uk_consumer_inbox_event_consumer` / `uk_notif_inbox_event_consumer`) and suppress duplicate business execution.

---

## 3. Bounded Retries, Exponential Backoff & Poison-Event Isolation

- **Transient vs. Non-Transient Error Classification (`isTransientFailure`)**:
  - **Non-Retryable (Immediate `DEAD_LETTER`)**: `UnmappedEventTopicException`, `IllegalArgumentException`, `ValidationException`, `JsonProcessingException`. Routed immediately to `DEAD_LETTER` on the first failure without wasting retry cycles.
  - **Retryable (Bounded Exponential Backoff)**: `IOException`, `SocketTimeoutException`, HTTP 5xx / broker unavailability.
- **Exponential Backoff with Jitter (`calculateBackoffSeconds`)**:
  - Formula: $\min(2 \times 2^{\text{attempt}-1}, 300) + \text{jitter}(0..2\text{s})$.
  - Attempt 1: ~2–4s; Attempt 2: ~4–6s; Attempt 3: ~8–10s; Attempt 4: ~16–18s; Capped at 300s.
- **Retry Exhaustion (`DEFAULT_MAX_ATTEMPTS = 5`)**:
  - When `attempt_count >= 5`, the event transitions to `OutboxStatus.DEAD_LETTER`, preserving the payload and sanitized `failure_reason` for operational inspection or controlled replay (`replayPoisonedEvent`). Exhausted events are **never silently deleted**.

---

## 4. Retention & Safe Cleanup Policy

- `ReliableOutboxEventPublisher.purgeCompletedOutboxEvents(int retentionDays)` deletes **only** rows in `OutboxStatus.PROCESSED` where `processed_at < now - retentionDays`.
- `PENDING`, `PROCESSING`, `FAILED`, and `DEAD_LETTER` records are strictly excluded from retention cleanup.

