# HirrApp Unified Search Platform (HUSP) — Module 72
## New-Result Detection and Deduplication Engine

### 1. The Repeat-Notification Problem

In automated search alert systems, naive implementations re-execute a query and notify the user whenever matching documents are found, resulting in alert fatigue and repetitive notifications for items already seen or delivered.

### 2. High-Watermark vs. Delivery Ledger Comparison

HUSP evaluated two primary deduplication architectures:

1. **High-Watermark Timestamp (`last_executed_at`)**:
   - Compares document `created_at` or `indexed_at` against `last_executed_at`.
   - **Vulnerabilities**: Clock skew, asynchronous ingestion delays, batch backfilling, and document updates that do not alter creation timestamps can cause missed alerts or duplicate alerts.

2. **Immutable Delivery Ledger (`search_alert_deliveries`) [SELECTED ARCHITECTURE]**:
   - Appends an audit row for every item delivered to a user under a specific saved search.
   - Enforces unique constraint: `UNIQUE (saved_search_id, result_id)`.
   - Ensures mathematical guarantee that no item is ever notified twice under the same saved search.

```
       Search Execution (Query Returns Result IDs: R1, R2, R3, R4)
                                    |
                                    v
       Query Delivery Ledger: SELECT result_id FROM search_alert_deliveries
                              WHERE saved_search_id = :id
                              (Returned Delivered: R1, R2)
                                    |
                                    v
       Set Difference Computation:
       New Results = {R1, R2, R3, R4} - {R1, R2} = {R3, R4}
                                    |
                 +------------------+------------------+
                 |                                     |
           New Results > 0                      New Results == 0
                 |                                     |
                 v                                     v
       1. Record Ledger (R3, R4)                 1. No Ledger Insert
       2. Send Notification (2 new items)        2. Suppress Notification
       3. Status: COMPLETED                      3. Status: COMPLETED
                                                    (0 new matches)
```

### 3. Ledger Schema

```sql
CREATE TABLE IF NOT EXISTS search_alert_deliveries (
    id BIGSERIAL PRIMARY KEY,
    saved_search_id BIGINT NOT NULL REFERENCES search_saved_searches(id) ON DELETE CASCADE,
    result_id VARCHAR(128) NOT NULL,
    domain VARCHAR(50) NOT NULL DEFAULT 'JOB',
    delivered_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    execution_id VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    CONSTRAINT uk_search_alert_delivery UNIQUE (saved_search_id, result_id),
    CONSTRAINT uk_search_alert_delivery_idempotency UNIQUE (idempotency_key)
);
```

### 4. Idempotency Key Structure
Every ledger entry derives a deterministic idempotency key:
`search_alert_delivery_{savedSearchId}_{resultId}`

Ensures safe multi-instance concurrency even if multiple scheduler workers run concurrently during partition recoveries.

