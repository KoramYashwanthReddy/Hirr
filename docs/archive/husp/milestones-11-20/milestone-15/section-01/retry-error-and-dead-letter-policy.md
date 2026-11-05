# Module 15 — Retry Policy, Error Classification, and Dead-Letter Governance

## 1. Failure Classification Matrix
The search ingestion pipeline classifies processing errors into distinct categories based on error recoverability:

| Failure Category | Examples | Recoverability | Pipeline Action |
| :--- | :--- | :---: | :--- |
| **Transient OpenSearch Outage** | Connection refused, socket timeout, 503 cluster unavailable | Recoverable | Do NOT commit offset; throw exception for bounded retry. |
| **Transient Database Outage** | PostgreSQL connection pool timeout | Recoverable | Do NOT commit offset; throw exception for bounded retry. |
| **Malformed JSON Payload** | Unparseable syntax, missing braces | Permanent (Poison) | Route to Dead-Letter Topic (DLT); commit offset. |
| **Missing Required Metadata** | Null `eventId`, null `tenantId`, null `aggregateId` | Permanent (Poison) | Route to Dead-Letter Topic (DLT); commit offset. |
| **Unsupported Aggregate Type** | Unknown entity type not mapped in registry | Permanent (Poison) | Route to Dead-Letter Topic (DLT); commit offset. |
| **Document Already Absent (404)** | Deleting an already-deleted document | Converged Success | Treat as successful deletion (`SUCCESS_DELETED`); commit offset. |
| **Duplicate Processed Event** | Event ID already recorded in `search_inbox_events` | Idempotent Success | Skip indexing (`SUCCESS_SKIPPED_DUPLICATE`); commit offset. |

---

## 2. Bounded Retry and Backoff Configuration
Spring Kafka's `DefaultErrorHandler` is configured in [`SearchIngestionConsumerConfig.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/services/hyrrapp-search-service/src/main/java/com/hyrrapp/search/ingestion/SearchIngestionConsumerConfig.java):
* **Max Retry Attempts**: 3 (`hyrrapp.search.ingestion.max-retry-attempts`)
* **Backoff Interval**: 1,000 ms (`hyrrapp.search.ingestion.backoff-interval-ms`)
* **Behavior**: If an unhandled transient exception occurs, Spring Kafka suspends polling and re-delivers the record up to 3 times with 1-second delays before escalating.

---

## 3. Dead-Letter Topic (DLT) Governance

When an event is permanently unprocessable, it is routed to the corresponding domain DLT topic:
* Jobs DLT: `husp.events.jobs.v1.dlt`
* Candidates DLT: `husp.events.candidates.v1.dlt`
* Companies DLT: `husp.events.companies.v1.dlt`
* Content DLT: `husp.events.content.v1.dlt`

### Diagnostic Headers Attached to DLT Messages
* `X-DLT-Reason`: Error summary (e.g. `MalformedJson`, `MissingRequiredMetadata`, `UnsupportedAggregateType`).
* `X-Original-Topic`: Origin topic name.
* `X-Original-Partition`: Origin partition number.
* `X-Original-Offset`: Origin Kafka record offset.

### Operational Safety Rule
Committing the Kafka offset for a poisoned message is permitted **only after** `searchDltKafkaTemplate.send()` successfully forwards the record to the Dead-Letter Topic, guaranteeing no silent event drop.

