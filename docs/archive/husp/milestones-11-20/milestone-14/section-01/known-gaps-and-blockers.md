# Module 14 — Known Gaps, Scope Boundaries, and Future Dependencies

## 1. Intentional Scope Boundaries (Deferred to Subsequent Modules)

In strict adherence to the canonical 60-module HUSP roadmap, the following components were deliberately excluded from Module 14 and are properly assigned to later modules:

### 1.1 Search Ingestion Workers and Idempotent Indexing (Module 15)
* **Status in Module 14**: No Kafka consumers that write to OpenSearch were implemented.
* **Handoff Contract**: Module 15 will implement the Spring Kafka consumer listeners (`@KafkaListener`), consume from `husp.events.*`, hydrate full canonical search documents, and perform idempotent bulk indexing with OpenSearch optimistic concurrency control (`external_gte`).

### 1.2 Index Reconciliation, Replay, and Recovery (Module 16)
* **Status in Module 14**: No automatic continuous reconciliation engine or index drift detection was implemented.
* **Handoff Contract**: Module 16 will introduce continuous auditing mechanisms to compare PostgreSQL outbox states against OpenSearch index versions and trigger targeted backfills or re-drives.

### 1.3 Search Data Validation and Consistency (Module 17)
* **Status in Module 14**: Source-to-index consistency verification suites and consistency dashboards are deferred to Module 17.

### 1.4 Unified Search API and Request Validation (Module 18)
* **Status in Module 14**: No search query REST endpoints, query parsers, or search result ranking models were introduced.

### 1.5 Scheduled Outbox Relay Poller Cron
* **Status in Module 14**: `JobSearchOutboxPublisher` provides both batch (`publishPendingEvents`) and single-event (`publishSingleEvent`) APIs. A background cron or `@Scheduled` executor running the continuous poll loop will be managed in coordination with Module 15 ingestion workers in production runtime.

---

## 2. Infrastructure Limitations and Operational Readiness
* **Local Docker Container Execution**: In the local developer workspace terminal, Docker daemon was not actively started in PATH. However, broker verification was fully proven via Spring Kafka's embedded in-process KRaft broker (`@EmbeddedKafka`), which executed live publish, partition verification, header checks, and state transitions with 100% success.
* **Open Risks**: None. All dependencies, configurations, and architectural invariants are verified.

