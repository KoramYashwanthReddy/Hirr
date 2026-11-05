# HUSP Module 52 — Event and Ingestion Recovery

## 1. Event Pipeline Topology

HUSP uses Apache Kafka as an asynchronous event distribution bus connecting domain write services to search indexing consumers.

### Key Event Topics
- `hyrrapp.domain.candidates.events`
- `hyrrapp.domain.jobs.events`
- `hyrrapp.domain.companies.events`
- `hyrrapp.domain.documents.events`
- `hyrrapp.search.dead-letter-queue` (DLQ)

---

## 2. Ingestion Recovery Scenarios

### Scenario A: Search Ingestion Pipeline Lag / Outage
If the search indexing consumer crashes or is stopped for maintenance:
1. Domain events continue to buffer durably in Kafka partitions (retention configured for 7 days).
2. Upon service restoral, consumers resume from the last committed consumer group offset.
3. High watermark lag drops until the search index is fully caught up with domain updates.

### Scenario B: Consumer Desynchronization / Lost Messages
If consumer offset commits were corrupted or events were dropped:
1. **Targeted Offset Rewind**: Rewind consumer group offsets to a known good timestamp preceding the incident.
2. **Idempotent Ingestion**: All HUSP search indexing operations use deterministic document IDs (`candidate.getId().toString()`) and version timestamps. Re-indexing existing messages is fully idempotent.

### Scenario C: Post-Disaster Dual-Write Ingestion
During full index reconstruction (`SearchDisasterRecoveryService`):
1. **Live Updates to Active Alias**: Current updates from Kafka continue indexing to the active production index (or local SQL projections in degraded mode).
2. **Shadow Ingestion**: The reconstruction pipeline populates the recovery index `hirrapp_candidates_dr_...`.
3. **Cutover Sieve**: Prior to alias cutover, CDC reconciliation ensures all modifications made during the reconstruction run are captured before swapping the alias.

---

## 3. Dead Letter Queue (DLQ) Recovery & Replay

Failed indexing envelopes routed to `hyrrapp.search.dead-letter-queue` must be processed as part of post-recovery stabilization:
- Operator inspects DLQ payload and error headers via search admin CLI or actuator.
- Once schema mappings or transient failures are resolved, DLQ messages are replayed into the primary ingest topic.
- Audit records document all DLQ replay actions.

