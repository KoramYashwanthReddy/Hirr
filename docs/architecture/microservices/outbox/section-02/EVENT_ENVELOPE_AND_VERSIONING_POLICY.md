# Event Envelope & Schema Versioning Policy

### 1. Canonical CloudEvents Envelope Standard
All events across HirrApp must be encapsulated in `com.hyrrapp.common.event.EventEnvelope<T>`:
```json
{
  "eventId": "c7a84093-66a9-4673-8f0a-7cb201886c91",
  "eventType": "job.published",
  "eventVersion": 1,
  "occurredAt": "2026-10-24T18:42:00.000Z",
  "producer": "hyrrapp-job-service",
  "correlationId": "corr-8f0a-7cb2",
  "causationId": "cmd-pub-9921",
  "aggregateType": "JOB",
  "aggregateId": "1001",
  "tenantId": 501,
  "payload": { ... },
  "metadata": { ... }
}
```

### 2. Invariant Envelope Fields
* `eventId`: Non-null UUID string. Guarantees deduplication at consumer inbox (Module 21).
* `eventType`: Dot-delimited canonical type identifier.
* `eventVersion`: Major integer version (e.g., 1 for schema 1.x.y).
* `occurredAt`: UTC timestamp of the domain event occurrence.
* `producer`: Originating service identifier.
* `aggregateId`: Non-null business identifier used as Kafka message key.
* `payload`: Strongly typed contract record/DTO.

### 3. Versioning Strategy: Semantic Versioning (SemVer)
* **PATCH (1.0.x):** Non-structural fixes, documentation updates, or description adjustments.
* **MINOR (1.x.0):** Additive backward-compatible field additions. Existing consumers ignore unknown fields.
* **MAJOR (x.0.0):** Breaking changes (field removals, type alterations, mandatory semantic shifts). Requires a new topic or parallel dual-writing migration.\n