# Module 14 — Event Backbone Architecture

## 1. Architectural Purpose and Flow
The Hirr Unified Search Platform (HUSP) requires asynchronous, highly available event distribution from authoritative relational business services (PostgreSQL) to downstream search indexing pipelines (OpenSearch). 

The event backbone decouples business transaction processing from search indexing latency and OpenSearch cluster availability.

### Canonical End-to-End Event Flow
```mermaid
sequenceDiagram
    autonumber
    actor Recruiter as Recruiter / Client
    participant JobService as hyrrapp-jobs-service
    participant Postgres as PostgreSQL (Authoritative DB)
    participant OutboxPub as JobSearchOutboxPublisher
    participant Kafka as Apache Kafka Cluster (Broker)
    participant IngestionWorker as Search Ingestion Worker (Module 15)
    participant OpenSearch as OpenSearch Index (Derived Store)

    Recruiter->>JobService: POST /api/v1/jobs (Create/Publish)
    activate JobService
    Note over JobService,Postgres: Single Local Transaction
    JobService->>Postgres: INSERT JobPosting
    JobService->>Postgres: INSERT JobSearchOutboxEvent (status=PENDING)
    JobService-->>Recruiter: 201 Created (Committed)
    deactivate JobService

    Note over OutboxPub,Kafka: Asynchronous Decoupled Transport (Module 14)
    OutboxPub->>Postgres: SELECT * FROM outbox WHERE status='PENDING'
    OutboxPub->>Kafka: send(ProducerRecord with acks=all, key=tenantId:aggregateId)
    Kafka-->>OutboxPub: ACK (TopicPartition, Offset)
    OutboxPub->>Postgres: UPDATE outbox SET status='PUBLISHED', published_at=NOW()

    Note over Kafka,OpenSearch: Downstream Ingestion & Idempotent Indexing (Module 15)
    Kafka->>IngestionWorker: Consume husp.events.jobs.v1
    IngestionWorker->>OpenSearch: Bulk Index with external_version_gte
    OpenSearch-->>IngestionWorker: Index Acknowledged
```

---

## 2. Core Architectural Invariants

### 2.1 PostgreSQL Remains Authoritative
* PostgreSQL is the immutable source of truth for all business entities (`JobPosting`, `Candidate`, `Company`, etc.).
* OpenSearch is strictly a derived search representation.
* The outbox table (`job_search_outbox_events`) is the durable record of business mutations awaiting transport.

### 2.2 Decoupled Durability (No Distributed Dual-Writes)
* Business transactions commit exclusively to PostgreSQL.
* A complete failure or network partition of Apache Kafka has **zero impact** on business mutations. Jobs, applications, and status updates succeed without interruption.
* Pending outbox records accumulate safely in PostgreSQL until Kafka connectivity is restored.

### 2.3 Strict Acknowledgment Invariant
* An outbox record is **NEVER** marked as `PUBLISHED` simply because `kafkaTemplate.send()` was invoked.
* `JobSearchOutboxPublisher` waits for the `SendResult` future. Only when the Kafka broker confirms delivery outcome with partition and offset metadata is the outbox status updated to `PUBLISHED`.
* If Kafka returns an exception or times out, the outbox record remains `PENDING` (or transitions to `FAILED` after 5 retry attempts with forwarding to the Dead-Letter Topic).

### 2.4 Monotonicity and Idempotency Alignment
* Outbox records carry `aggregateVersion` derived from Hibernate's `@Version` on the aggregate root.
* Kafka partitioning preserves strict per-aggregate message ordering on a single partition (`tenantId:aggregateId`).
* Downstream workers in Module 15 can consume at-least-once deliveries safely using optimistic external versioning in OpenSearch.

