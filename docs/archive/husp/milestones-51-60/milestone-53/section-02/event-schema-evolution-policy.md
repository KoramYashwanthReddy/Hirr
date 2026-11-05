# HUSP Module 53 — Event Schema Evolution Policy

## 1. Event Topology & Governance

HUSP relies on Apache Kafka for asynchronous event ingestion from business domains (jobs, candidates, companies, content) into the search derivation tier (`SearchIngestionWorker`).

### Topic Naming Structure:
- Format: `husp.events.<domain>.v<major_version>` (e.g. `husp.events.jobs.v1`).
- Dead Letter Topic (DLT): `husp.events.<domain>.v<major_version>.dlt`.

---

## 2. Event Envelope Structure

Every event published to HUSP topics must carry standard headers and payload attributes:

### Standard Headers (`HuspKafkaTopicCatalog`):
- `X-Event-ID`: Unique event UUID for idempotency deduplication.
- `X-Tenant-ID`: Authoritative tenant/company identifier.
- `X-Aggregate-Type`: Domain aggregate code (`JOB_POSTING`, `CANDIDATE`, `COMPANY`, `RECRUITMENT_CONTENT`).
- `X-Aggregate-ID`: Domain entity primary key.
- `X-Aggregate-Version`: Monotonically increasing entity version for stale-event filtering.
- `X-Correlation-ID`: End-to-end tracing identifier.
- `X-Schema-Version`: Schema version integer or string (e.g., `1`, `2`).

### Supported Schema Versions:
- **Version 1 (Baseline)**: Initial event structure with basic attributes (`title`, `department`, `status`).
- **Version 2 (Extended)**: Backward-compatible extension supporting richer metadata (`experienceLevel`, `skills`, `workMode`, `salaryRange`).
- **Unsupported Versions (Version $\ge$ 3 or malformed)**: Explicitly quarantined to the topic's `.dlt` dead letter queue with reason `UnsupportedSchemaVersion`.

---

## 3. Safe Schema Evolution Rules

1. **Additive Compatibility**:
   Producers may add optional fields to the event payload. Consumers extract fields using Jackson `JsonNode.has()` and provide safe fallback defaults.
2. **Schema Versioning in Payloads**:
   The `schemaVersion` attribute may be passed either via the `X-Schema-Version` Kafka header or inside the root JSON body. If omitted, `SearchIngestionWorker` defaults to `schemaVersion = 1`.
3. **Idempotency & Replay Invariance**:
   All events are deduplicated against `SearchInboxEvent` using `eventId`. Replaying older supported events (e.g. schema version 1) is completely safe and idempotent.
4. **Stale-Event and Tombstone Suppression**:
   Event versioning changes must never compromise anti-resurrection guards. If an entity is marked by an active `SearchTombstone`, incoming create/update events of any schema version are suppressed (`SUCCESS_SKIPPED_DUPLICATE`).
5. **No Breaking Schema Mutations**:
   Field types must never change (e.g. `tenantId` must remain a numeric long). Required fields cannot be removed from event contracts without a multi-phase migration.

