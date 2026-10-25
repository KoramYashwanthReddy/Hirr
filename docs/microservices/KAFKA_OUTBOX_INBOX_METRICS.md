# KAFKA, OUTBOX AND INBOX EVENT METRICS
## Asynchronous Messaging Reliability, Idempotency, and Lag Telemetry

**Module:** 24 — Metrics, Health & SLO Instrumentation  

---

### 1. Transactional Outbox Lifecycle Metrics
The outbox relay cycle measures three fundamental states:
1. **Backlog Gauge (`hyrrapp.outbox.backlog`):** Tracks the instantaneous count of uncommitted or pending records in the outbox table.
2. **Oldest Event Age Gauge (`hyrrapp.outbox.oldest_event_age_seconds`):** Tracks the latency between database transaction commit and Kafka publication.
3. **Dispatch Counters (`hyrrapp.outbox.dispatched.total`):** Categorized by `event_type` and `outcome`.

```
[ Outbox Event Committed ] ---> Backlog++
                                   |
                             (Relay Sweep)
                                   |
         +-------------------------+-------------------------+
         |                                                   |
 (Dispatch Success)                                   (Broker Failure)
         |                                                   |
   Backlog--                                           Retry Counter++
 Dispatched Counter++                                        |
                                                      (Max Retries Exceeded)
                                                             |
                                                      Quarantine Counter++
                                                      DEAD_LETTER Status
```

---

### 2. Consumer Inbox Idempotency Metrics
The consumer inbox pattern guarantees effectively-once processing through:
* `hyrrapp.inbox.received.total`: Measures incoming event ingestion.
* `hyrrapp.inbox.duplicate.total`: Measures duplicates suppressed by:
  * `outcome=ALREADY_PROCESSED`: Deduplicated based on historical database commitment.
  * `outcome=ACTIVE_LEASE`: Concurrently arriving delivery suppressed while worker holds unexpired lease.
* `hyrrapp.inbox.ordering.violation.total`:
  * `violation=duplicate_stale`: Monotonic aggregate version is $\le$ last committed version.
  * `violation=sequence_gap`: Monotonic aggregate version has gap requiring replay or ordering pause.
* `hyrrapp.inbox.dlq.total`: Tracks poison records durably quarantined to `.dlq` Kafka topics.

---

### 3. Bounded Cardinality Guarantees
All Kafka and messaging metrics enforce strict tag length limits (max 50 chars) and lowercase alphanumeric sanitization. Under no circumstances are individual event IDs, aggregate IDs, user UUIDs, partition offsets, or message payloads attached as metric dimensions.
