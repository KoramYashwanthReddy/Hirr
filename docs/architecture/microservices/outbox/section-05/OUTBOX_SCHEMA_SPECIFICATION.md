# OUTBOX SCHEMA SPECIFICATION

## Module 18: Transactional Outbox Schema & Repository

**Author:** Distributed Systems Reliability & Database Architecture Lead  
**Target Table:** `outbox_events`  
**Migration Reference:** `V63_1__transactional_outbox_and_inbox_hardening.sql` & `src/main/resources/schema.sql` (Sections 12 & 78)

---

## 1. Table DDL & Column Definitions

```sql
CREATE TABLE IF NOT EXISTS outbox_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL UNIQUE,
    event_type VARCHAR(50) NOT NULL,
    aggregate_type VARCHAR(50) NOT NULL,
    aggregate_id BIGINT NOT NULL,
    user_id BIGINT,
    tenant_id VARCHAR(128),
    correlation_id VARCHAR(128),
    causation_id VARCHAR(128),
    event_version INT NOT NULL DEFAULT 1,
    aggregate_version BIGINT,
    payload TEXT NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    attempt_count INT NOT NULL DEFAULT 0,
    available_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    last_attempt_at TIMESTAMP WITHOUT TIME ZONE,
    failure_reason VARCHAR(1000),
    claim_token VARCHAR(64),
    claim_until TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

### Column Dictionary

| Column Name | Data Type | Nullable | Constraints / Default | Description |
| :--- | :--- | :---: | :--- | :--- |
| `id` | `BIGSERIAL` | No | `PRIMARY KEY` | Synthetic row identifier for internal indexing |
| `event_id` | `VARCHAR(255)` | No | `UNIQUE` | Globally unique, stable UUID for deduplication |
| `event_type` | `VARCHAR(50)` | No | Enum representation | Canonical event name (e.g., `JOB_APPLICATION_SUBMITTED`) |
| `aggregate_type` | `VARCHAR(50)` | No | - | Logical aggregate category (e.g., `JOB_APPLICATION`, `JOB_POSTING`) |
| `aggregate_id` | `BIGINT` | No | - | Canonical scalar identifier of the aggregate |
| `user_id` | `BIGINT` | Yes | - | User actor ID triggering the domain mutation |
| `tenant_id` | `VARCHAR(128)`| Yes | - | Multi-tenant or company boundary identifier |
| `correlation_id`| `VARCHAR(128)`| Yes | - | Distributed tracing correlation ID |
| `causation_id` | `VARCHAR(128)`| Yes | - | Identifier of upstream event causing this mutation |
| `event_version` | `INT` | No | `DEFAULT 1` | Schema version of the event payload |
| `aggregate_version`| `BIGINT` | Yes | - | Aggregate version for optimistic concurrency and ordering |
| `payload` | `TEXT` | No | Valid JSON | Serialized CloudEvents payload DTO |
| `status` | `VARCHAR(30)` | No | `DEFAULT 'PENDING'` | Lifecycle state: `PENDING`, `PROCESSING`, `PUBLISHED`, `FAILED`, `DLQ` |
| `attempt_count` | `INT` | No | `DEFAULT 0` | Cumulative relay dispatch attempts |
| `available_at` | `TIMESTAMP` | No | - | Earliest timestamp for relay pickup (supports backoff) |
| `occurred_at` | `TIMESTAMP` | No | - | Business event occurrence instant |
| `processed_at` | `TIMESTAMP` | Yes | - | Instant event reached terminal `PUBLISHED` state |
| `last_attempt_at`| `TIMESTAMP` | Yes | - | Timestamp of most recent relay dispatch attempt |
| `failure_reason`| `VARCHAR(1000)`| Yes| - | Diagnostic error message upon publication failure |
| `claim_token` | `VARCHAR(64)` | Yes | - | UUID token acquired by relay worker instance |
| `claim_until` | `TIMESTAMP` | Yes | - | Lease expiration timestamp for worker crash recovery |
| `created_at` | `TIMESTAMP` | No | `CURRENT_TIMESTAMP` | Database insertion timestamp |
| `updated_at` | `TIMESTAMP` | No | `CURRENT_TIMESTAMP` | Record modification timestamp |

---

## 2. Indexing Strategy

```sql
-- 1. Relay polling index: Bounded retrieval of pending events ready for dispatch
CREATE INDEX IF NOT EXISTS idx_outbox_events_status_avail 
    ON outbox_events (status, available_at);

-- 2. Relay worker leasing & claim recovery index: Fast lookup of expired worker leases
CREATE INDEX IF NOT EXISTS idx_outbox_events_claim_lease 
    ON outbox_events (status, claim_until, available_at);

-- 3. Tenant-scoped operational querying & isolation
CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_status 
    ON outbox_events (tenant_id, status);

-- 4. Aggregate concurrency and ordering validation
CREATE INDEX IF NOT EXISTS idx_outbox_events_agg_ver 
    ON outbox_events (aggregate_type, aggregate_id, aggregate_version);

-- 5. Safe retention purging index (targeting PROCESSED events older than cutoff)
CREATE INDEX IF NOT EXISTS idx_outbox_events_status_processed 
    ON outbox_events (status, processed_at);

-- 6. Event type & audit lookup
CREATE INDEX IF NOT EXISTS idx_outbox_events_type_created 
    ON outbox_events (event_type, created_at);
```

---

## 3. Data Integrity & Safety Rules

1. **No Foreign Keys to Business Tables:** The `outbox_events` table contains ZERO foreign key constraints to `job_applications`, `jobs`, `users`, or `companies`. This allows aggregates to be extracted into standalone microservice databases without altering the outbox schema.
2. **Payload Size Limit:** Enforces a maximum payload size of 1 MB. Payloads exceeding this threshold must be truncated or stored in object storage with an S3 URI reference.
3. **No Credential Exposure:** Event payloads MUST NOT contain raw passwords, API keys, JWT tokens, or credit card details.\n