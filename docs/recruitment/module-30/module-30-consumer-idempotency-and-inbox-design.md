# Module 30 — Consumer Idempotency & Inbox Design

## 1. 3-Tier Idempotency Model

To achieve effectively-once execution at scale without imposing excessive locking overhead on the PostgreSQL database, HirrApp implements a tiered deduplication architecture:

```
[ Incoming Event ]
       │
       ▼
┌──────────────────────────────────────────────┐
│ Tier 1: In-Memory / Redis Hot Cache          │  < 1 ms latency
│ Check: isAlreadyProcessed(eventId, consumer) │  Filtered without DB query
└──────────────────────────────────────────────┘
       │ (Cache Miss)
       ▼
┌──────────────────────────────────────────────┐
│ Tier 2: PostgreSQL outbox_consumer_inbox     │  ACID-Guaranteed
│ Unique Constraint: (event_id, consumer_name) │  FOR UPDATE SKIP LOCKED / Insert Claim
└──────────────────────────────────────────────┘
       │ (Claim Acquired)
       ▼
┌──────────────────────────────────────────────┐
│ Tier 3: Causal Aggregate Ordering Guard      │  Monotonic version check
│ Check: incomingVersion <= highestProcessed   │  Detects stale replays & gaps
└──────────────────────────────────────────────┘
       │ (Valid Sequence)
       ▼
[ Atomic Business Transaction Execution ]
```

---

## 2. Consumer Inbox Database Schema

The `outbox_consumer_inbox` table serves as the authoritative stateful barrier for all consumer groups across HirrApp:

```sql
CREATE TABLE IF NOT EXISTS outbox_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    event_type VARCHAR(100),
    event_version INT DEFAULT 1,
    topic VARCHAR(200),
    partition_id INT,
    kafka_offset BIGINT,
    messageKey VARCHAR(255),
    aggregate_id VARCHAR(255),
    aggregate_version BIGINT,
    attempt_count INT DEFAULT 1,
    processing_started_at TIMESTAMP WITHOUT TIME ZONE,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_until TIMESTAMP WITHOUT TIME ZONE,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    last_error TEXT,
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_consumer_inbox_event_consumer UNIQUE (event_id, consumer_name)
);
```

### High-Performance Indexes
1. `uk_consumer_inbox_event_consumer`: Unique constraint on `(event_id, consumer_name)` preventing race-condition dual claims.
2. `idx_consumer_inbox_status_lease`: Composite index on `(status, lease_until)` for high-throughput recovery of expired leases.
3. `idx_consumer_inbox_agg_seq`: Composite index on `(consumer_name, aggregate_id, aggregate_version)` for instant ordering verification.
4. `idx_consumer_inbox_tenant_status`: Composite index on `(tenant_id, status)` optimizing tenant-isolated operator dashboard queries.
5. `idx_consumer_inbox_status_started`: Composite index on `(status, processing_started_at)` for SLA monitoring and telemetry.

---

## 3. Idempotency Execution Patterns

### 3.1 Initial Delivery (Success)
- Worker issues `claimExecution` with a 5-minute lease.
- PostgreSQL inserts record with `status = 'PROCESSING'`.
- Business mutations execute.
- Worker calls `markSuccess`. Status updates to `'PROCESSED'` / `'COMPLETED'`, `lease_until` cleared, `processed_at` recorded.
- Local database transaction commits.

### 3.2 Duplicate Delivery Suppression
- Worker issues `claimExecution` for identical `(eventId, consumerName)`.
- Existing record found with `status = 'PROCESSED'`.
- `IdempotencyClaimResult.alreadyProcessed()` returned immediately.
- Worker skips business execution and cleanly acknowledges offset to Kafka.

### 3.3 Concurrent Delivery Race Condition
- Two worker threads concurrently ingest duplicate messages.
- Thread 1 inserts claim into `outbox_consumer_inbox`.
- Thread 2 attempts insertion and triggers `DataIntegrityViolationException`.
- Thread 2 catches the exception, re-queries existing record, identifies active lease, and backs off without duplicate execution.
