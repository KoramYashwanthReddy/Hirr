# Module 13 — Known Gaps, Scope Boundaries, and Future Dependencies

## 1. Intentional Scope Boundaries (Deferred to Subsequent Modules)

In strict adherence to the canonical 60-module HUSP roadmap, the following capabilities were deliberately excluded from Module 13 and are properly assigned to their designated modules:

### 1.1 Kafka Search Event Backbone and Topic Governance (Module 14)
* **Status in Module 13**: No Kafka producers, consumers, serializers, or brokers were introduced.
* **Handoff Contract**: Module 14 will implement the outbox poller / CDC reader (`JobSearchOutboxEventRepository.findTop50ByStatusOrderByCreatedAtAsc`) to publish events to Kafka topic `husp.events.jobs.v1` and transition status to `PUBLISHED`.

### 1.2 Ingestion Workers and Idempotent OpenSearch Indexing (Module 15)
* **Status in Module 13**: No direct OpenSearch index calls are made from `JobServiceImpl` or `JobSearchOutboxService`.
* **Handoff Contract**: Module 15 workers will ingest Kafka messages, hydrate full `JobSearchDocument` instances, and perform idempotent OpenSearch bulk indexing with optimistic concurrency control (`external_gte`).

### 1.3 Outbox Relay for Remaining Entities (Candidates, Companies, Content)
* **Status in Module 13**: Module 13 focused on the primary authoritative business service in the repository (`hyrrapp-jobs-service`).
* **Handoff Contract**: When candidate, application, and company domain services are expanded in the monorepo, their respective transactional boundaries will mirror the `SearchOutboxEventContract` established in `hyrrapp-common`.

### 1.4 Automated Scheduled Outbox Purging Job
* **Status in Module 13**: Retention policies and chunked delete queries are documented in `MODULE_13_RETENTION_AND_OPERATIONAL_SAFETY.md`. The cron scheduler will be activated once Kafka publication in Module 14 is active in production.

---

## 2. Blockers and Open Risks
* **No Active Blockers**: All architectural prerequisites for Module 13 are fully met.
* **Pre-flight Checks for Module 14**:
  * Ensure Kafka broker cluster availability and Spring Cloud Stream / Kafka dependencies are configured in accordance with Module 14 specifications.
  * Topic naming convention and schema registry contracts to be finalized in Module 14.

