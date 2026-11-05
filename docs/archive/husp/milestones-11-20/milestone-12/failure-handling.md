# Module 12: Failure Handling and Partial Failure Isolation

## 1. Overview
Enterprise data backfill across distributed systems must expect and isolate partial failures. Module 12 implements defensive containment so that individual document errors or transient network failures do not invalidate entire backfill jobs.

## 2. Failure Classification & Isolation Boundaries

| Failure Tier | Example Scenario | Containment Action | Resulting Status |
| :--- | :--- | :--- | :--- |
| **Document Tier** | Schema validation error, malformed skill string, mapping exception | Skip offending document, record error detail, continue processing remaining batch | `COMPLETED_WITH_ERRORS` |
| **Bulk Item Tier** | OpenSearch version conflict (HTTP 409), document type mismatch | Isolate failed item from `BulkResponseItem`, increment `failedCount`, preserve successful items | `COMPLETED_WITH_ERRORS` |
| **Batch Network Tier** | Connection reset, timeout, OpenSearch node failover | Record batch failure in checkpoint, retry next batch or abort domain cleanly | `FAILED` |
| **Domain Catastrophic Tier** | Database connection pool exhausted, missing extractor | Catch exception at domain boundary, mark domain `FAILED`, persist checkpoint, continue remaining domains | `FAILED` |

## 3. Error Logging and Diagnostic Detail
`DomainBackfillReport` maintains an in-memory list of up to 100 error details per domain:
* Document ID
* Root cause exception message
* OpenSearch HTTP status code and error type (e.g., `version_conflict_engine_exception`)

This enables operations teams to pinpoint specific corrupted records in PostgreSQL without searching through gigabytes of application logs.

## 4. Idempotency on Retry
Because every document ID is deterministically formatted (`{type}:{sourceId}`), retrying a failed batch or resuming an interrupted backfill executes an idempotent upsert in OpenSearch. There is zero risk of duplicate records.

