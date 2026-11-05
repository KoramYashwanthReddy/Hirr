# Module 15 — Search Ingestion Consumer Architecture

## 1. Architectural Purpose and Flow
The HUSP Search Ingestion subsystem connects the asynchronous Kafka event backbone with OpenSearch 2.x derived search indices without compromising the source-of-truth integrity of PostgreSQL.

### Canonical End-to-End Ingestion Flow
```mermaid
sequenceDiagram
    autonumber
    participant Kafka as Apache Kafka (husp.events.*)
    participant Listener as SearchIngestionKafkaListener
    participant Worker as SearchIngestionWorker
    participant Postgres as PostgreSQL (hyrrapp_search_db)
    participant OpenSearch as OpenSearch 2.x (Derived Alias)
    participant DLT as Dead-Letter Topic (husp.events.*.dlt)

    Kafka->>Listener: ConsumerRecord (key=1001:42, headers, JSON payload)
    activate Listener
    Listener->>Worker: processEvent(record)
    activate Worker

    Worker->>Worker: Validate Event Structure & Headers
    alt Malformed / Incompatible Event
        Worker->>DLT: send(record + X-DLT-Reason)
        Worker-->>Listener: FAILED_POISON_QUARANTINED
        Listener->>Kafka: ack.acknowledge() (Commit Offset)
    else Valid Event
        Worker->>Postgres: Check SearchInboxEvent (Idempotency Guard)
        alt Duplicate Already Processed
            Worker-->>Listener: SUCCESS_SKIPPED_DUPLICATE
            Listener->>Kafka: ack.acknowledge()
        else Fresh Event
            Worker->>Worker: Check Eligibility & Stale Version
            alt Action == DELETED or Status Ineligible (ARCHIVED/DRAFT)
                Worker->>OpenSearch: delete(index=write_alias, id=doc_id)
                Worker->>Postgres: INSERT SearchInboxEvent(PROCESSED)
                Worker-->>Listener: SUCCESS_DELETED / SUCCESS_SKIPPED_INELIGIBLE
                Listener->>Kafka: ack.acknowledge()
            else Action == CREATED / UPDATED / STATUS_CHANGED
                Worker->>Worker: Map to SearchDocumentEnvelope
                Worker->>OpenSearch: index(index=write_alias, id=doc_id, envelope)
                Worker->>Postgres: INSERT SearchInboxEvent(PROCESSED)
                Worker-->>Listener: SUCCESS_INDEXED
                Listener->>Kafka: ack.acknowledge()
            end
        end
    end
    deactivate Worker
    deactivate Listener
```

---

## 2. Core Architectural Principles

### 2.1 PostgreSQL Remains Authoritative
* Search ingestion workers update OpenSearch derived indexes. OpenSearch **never** becomes the authoritative database.
* When events contain reference payloads, authoritative entity state is confirmed via PostgreSQL projection repositories.

### 2.2 Manual Offset Acknowledgment (`AckMode.MANUAL_IMMEDIATE`)
* Offset commitment is decoupled from network record receipt.
* A record's offset is committed **only** after the OpenSearch write has succeeded, or when a poisoned message has been safely quarantined to the Dead-Letter Topic.
* Transient errors prevent offset commitment, allowing Spring Kafka's retry and backoff container to safely retry.

### 2.3 Resilient Simulation Mode
* The worker dynamically adapts using Spring's `ObjectProvider<OpenSearchClient>`. If OpenSearch is disabled or temporarily offline in test environments, ingestion executes in safe simulation mode rather than crashing.

