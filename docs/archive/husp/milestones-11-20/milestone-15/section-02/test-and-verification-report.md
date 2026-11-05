# Module 15 — Test and Verification Report

## 1. Executive Summary
Module 15 establishes the search ingestion consumers, worker processing pipelines, idempotency guards, tenant-safe routing, and manual offset acknowledgment semantics.

The test suite executed with **100% success rate across all microservices**:
* `services/hyrrapp-common`: **91/91 tests PASS**
* `services/hyrrapp-jobs-service`: **43/43 tests PASS**
* `services/hyrrapp-search-service`: **193/193 tests PASS**
* **Total Workspace Test Count**: **327 tests executed, 0 failures, 0 errors**

---

## 2. Ingestion Test Suites Details

### 2.1 Ingestion Worker Unit Tests (`hyrrapp-search-service`)
* **Class**: `com.hyrrapp.search.ingestion.SearchIngestionWorkerTest`
  * `testProcessEvent_successIndexed`: Verifies active job event is parsed, mapped to `SearchDocumentEnvelope`, indexed into OpenSearch, and recorded in `SearchInboxEvent` with status `PROCESSED`.
  * `testProcessEvent_skippedIneligible`: Verifies that ineligible events (`status = ARCHIVED` or `status = DRAFT`) trigger document removal from OpenSearch write alias and return `SUCCESS_SKIPPED_INELIGIBLE`.
  * `testProcessEvent_successDeleted`: Verifies `action = DELETED` triggers OpenSearch delete request and returns `SUCCESS_DELETED`.
  * `testProcessEvent_skippedDuplicate`: Verifies that an event ID already present in `SearchInboxEvent` with status `PROCESSED` skips re-indexing and returns `SUCCESS_SKIPPED_DUPLICATE`.
  * `testProcessEvent_poisonQuarantined`: Verifies malformed JSON payload or missing metadata triggers DLT forwarding with `X-DLT-Reason` and returns `FAILED_POISON_QUARANTINED`.
  * `testProcessEvent_usesAuthoritativeProjection`: Verifies that if PostgreSQL projection repository has entity data, authoritative projection data is utilized.

### 2.2 Kafka Listener Offset Acknowledgment Tests (`hyrrapp-search-service`)
* **Class**: `com.hyrrapp.search.ingestion.SearchIngestionKafkaListenerTest`
  * `testSuccessfulProcessing_acknowledgesOffset`: Confirms that when worker returns `SUCCESS_*`, `acknowledgment.acknowledge()` is called immediately.
  * `testQuarantinedRecord_acknowledgesOffset`: Confirms that when poison record is quarantined to DLT, `acknowledgment.acknowledge()` is called to prevent infinite loops.
  * `testTransientFailure_doesNotAcknowledgeOffset`: Confirms that when an unexpected runtime exception occurs, `acknowledgment.acknowledge()` is NEVER called, and the exception re-throws for Spring Kafka retry.

### 2.3 Live Embedded Kafka Broker Ingestion Test (`hyrrapp-search-service`)
* **Class**: `com.hyrrapp.search.ingestion.SearchIngestionKafkaIntegrationTest`
  * **Test Scenario**: Launches in-process KRaft broker via `@EmbeddedKafka`. Produces a live `SearchOutboxEventContract` record to `husp.events.jobs.v1`. The consumer listener intercepts the record, delegates to `SearchIngestionWorker`, and verifies:
    1. The record is consumed from the broker.
    2. The message is processed and recorded in the database `search_inbox_events` table with `status = "PROCESSED"`.
    3. The offset is safely committed.

---

## 3. Maven Build and Verification Log Output
```
[INFO] -------------------------------------------------------
[INFO]  T E S T S
[INFO] -------------------------------------------------------
[INFO] Running com.hyrrapp.search.ingestion.SearchIngestionKafkaListenerTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.hyrrapp.search.ingestion.SearchIngestionWorkerTest
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running com.hyrrapp.search.ingestion.SearchIngestionKafkaIntegrationTest
2026-11-01T22:21:28.412+05:30  INFO c.h.s.i.SearchIngestionWorker : Completed processing for record at topic=husp.events.jobs.v1, offset=0 with result=SUCCESS_INDEXED
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Search Service Architecture & Safety Invariants
[INFO] Tests run: 2, Failures: 0, Errors: 0, Skipped: 0
[INFO] Running Module 12: Historical Batch Indexer & Bulk Processing Test
[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0
...
[INFO] Results:
[INFO] Tests run: 193, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

