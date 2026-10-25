# OUTBOX POISON-EVENT RUNBOOK

## Module 19: Detection, Diagnostics, Operator Replay & Governance

---

## 1. Poison-Event Isolation Guarantees

An event in `DEAD_LETTER` status is permanently excluded from automatic polling. It will never block subsequent events in the outbox. The event's original payload, event ID, aggregate metadata, and failure reason are preserved immutably.

---

## 2. Operator Investigation & Diagnostic Procedure

1. **Query Dead-Letter Backlog:**
   ```sql
   SELECT event_id, event_type, aggregate_type, aggregate_id, attempt_count, failure_reason, created_at 
   FROM outbox_events 
   WHERE status = 'DEAD_LETTER' 
   ORDER BY created_at DESC;
   ```
2. **Analyze Failure Reason:**
   - If `UnmappedEventTopicException`: Update topic mappings in `OutboxTopicResolver` or deploy missing topic definition in Module 20.
   - If `Kafka broker outage`: Verify Kafka cluster health.
   - If `Payload serialization error`: Investigate aggregate DTO compatibility.

---

## 3. Controlled Operator Replay

Authorized administrators replay poisoned events via `ReliableOutboxEventPublisher.replayPoisonedEvent`:

```java
boolean replayed = relay.replayPoisonedEvent(eventId, "Kafka broker restored and topic provisioned", "admin@hyrrapp.com");
```

### Replay Lifecycle Guarantees:
* Validates that the event exists and has `status = 'DEAD_LETTER'`. Rejects active/processing events.
* Resets `status = 'PENDING'`, `attempt_count = 0`, and `available_at = NOW()`.
* Clears previous `claim_token`, `claim_until`, and `failure_reason`.
* Records structured audit log containing operator identity and replay justification.\n