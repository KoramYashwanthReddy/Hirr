# Module 16 — Event Replay and Recovery

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Targeted Event Recovery

In addition to full table reconciliation, Module 16 provides `SearchEventReplayService` to recover stranded, failed, or unconsumed events from the `search_inbox_events` ledger:

1. **Targeted Replay by `eventId` (`replaySpecificEvent`):**
   - Retrieves the historical event payload and aggregate ID from `search_inbox_events`.
   - Constructs a synthetic `ConsumerRecord<String, String>` preserving the original aggregate key and payload.
   - Forwards the record to `SearchIngestionWorker.processEvent(syntheticRecord)`.
   - Upon successful ingestion, marks `inboxEvent.setStatus("PROCESSED")` and records `processedAt = now()`.
   - If an error occurs, marks `inboxEvent.setStatus("FAILED")` and logs the exception for operational review.

2. **Bounded Batch Replay (`replayPendingInboxEvents`):**
   - Retrieves uncompleted inbox records (`status != 'PROCESSED'`) up to a configurable batch limit (`maxEvents`, capped at 100).
   - Sequentially re-executes each uncompleted event with transactional safety.

---

## 2. Preventing Replay Side Effects

Event replay adheres to strict idempotency rules established in Module 15:
- **Idempotency Guard:** `SearchIngestionWorker` verifies whether aggregate state in the projection table or OpenSearch is already ahead of the replayed event version.
- **Stale Event Protection:** If a newer version of the entity has already been indexed, the worker yields `SUCCESS_SKIPPED_STALE`, preventing outdated replayed payloads from overwriting fresh search state.

