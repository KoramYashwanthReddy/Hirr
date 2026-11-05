# Hirr Unified Search Platform (HUSP) — Module 49: Search Data Consistency and Lifecycle Verification

## 1. Data Consistency Model

HUSP uses a **PostgreSQL-authoritative, event-driven eventual consistency architecture** with transactional outbox guarantees and anti-resurrection protection.

```mermaid
sequenceDiagram
    participant App as Application Core
    participant PG as PostgreSQL (Authoritative)
    participant Outbox as Outbox Publisher / Debezium
    participant Kafka as Kafka (CDC Events)
    participant Worker as SearchIngestionWorker
    participant Tombstones as SearchTombstoneRepository
    participant OS as OpenSearch Cluster

    Note over App,PG: 1. Mutation Phase (ACID Transaction)
    App->>PG: INSERT / UPDATE / DELETE Entity
    App->>PG: INSERT INTO search_outbox_events
    App->>PG: COMMIT

    Note over Outbox,Kafka: 2. Outbox Relay
    Outbox->>Kafka: Read outbox & publish to topic

    Note over Kafka,OS: 3. Ingestion & Anti-Resurrection Guard
    Kafka->>Worker: Consume ConsumerRecord
    Worker->>Tombstones: Check isTombstoned(entityType, entityId)
    alt If Entity is Tombstoned
        Worker-->>Worker: Drop event (SUCCESS_SKIPPED_DUPLICATE)
    else Active Entity
        Worker->>Worker: Check aggregateVersion >= existingVersion
        Worker->>OS: Index or Delete document
        Worker-->>Worker: Commit Kafka Offset
    end
```

---

## 2. End-to-End Lifecycle Verification

| Lifecycle Stage | Event Action | PostgreSQL State | OpenSearch Index State | Tombstone State | Verification Outcome |
|---|---|---|---|---|---|
| **1. Create** | `CREATED` | Entity inserted with `aggregateVersion=1` | Document indexed into `husp-*-search-v1` | None | Search query retrieves newly created entity within < 100ms. |
| **2. Searchable** | Query | Active row | Indexed document | None | Entity appears in BM25 search results with full scoring. |
| **3. Update** | `UPDATED` | Version incremented to `aggregateVersion=2` | Document updated via deterministic merge | None | Search results immediately reflect modified fields (title, tags, status). |
| **4. Deletion** | `DELETED` | Row removed or soft-deleted | Document removed (`DELETE /{index}/_doc/{id}`) | Persistent Tombstone saved with 90-day TTL | Search query completely excludes deleted entity (0 hits). |
| **5. Anti-Resurrection** | `UPDATED` (Stale) | Deleted | Not present | Active Tombstone present | Worker detects tombstone and returns `SUCCESS_SKIPPED_DUPLICATE`. Document is NOT recreated. |

---

## 3. Tombstone Anti-Resurrection Verification

In distributed streaming architectures, network delays or outbox replay can deliver stale `UPDATED` events after a `DELETED` event has already been executed.
Without safeguards, this causes "zombie resurrection" of deleted data, violating GDPR Right to Erasure.

In Module 49:
- `SearchTombstoneRepository` stores `{ entityType, entityId, tenantId, aggregateVersion, deletedAt, expiresAt, reason }`.
- When `SearchIngestionWorker.processEvent()` receives any event for an entity whose ID exists in the tombstone repository, it asserts `isTombstoned == true`.
- Processing terminates immediately with `SearchIngestionResult.SUCCESS_SKIPPED_DUPLICATE`, and no write is sent to OpenSearch.
- Verified in automated test `testAntiResurrectionTombstoneSuppressesReindexing`.

