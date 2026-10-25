# CONSUMER INBOX SCHEMA & OWNERSHIP SPECIFICATION

## HirrApp | Production-Grade Microservices Migration

**Document:** Architecture Specification  
**Module:** 21 — Consumer Inbox, Idempotency & Ordering  
**Phase:** D — Data Ownership & Reliable Event Infrastructure  

---

## 1. Principle of Service Data Ownership

In accordance with Phase D data ownership architecture:
1. **No Shared Central Inbox:** In microservices architecture, services do not share a single monolithic inbox table across database boundaries.
2. **Service-Owned Persistence:** Each autonomous service owns its own inbox schema in its isolated service database.
3. **Monolith Compatibility:** Within the monolith, `outbox_consumer_inbox` serves as the shared persistence schema, scoped by `consumer_name` to maintain strict logical tenant and service isolation.

---

## 2. Core Schema DDL Specifications

### 2.1 Monolith Schema (`outbox_consumer_inbox`)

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
    message_key VARCHAR(255),
    aggregate_id VARCHAR(255),
    aggregate_version BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    attempt_count INT DEFAULT 1,
    processing_started_at TIMESTAMP WITHOUT TIME ZONE,
    processed_at TIMESTAMP WITHOUT TIME ZONE DEFAULT CURRENT_TIMESTAMP,
    lease_until TIMESTAMP WITHOUT TIME ZONE,
    last_error TEXT,
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_consumer_inbox_event_consumer UNIQUE (event_id, consumer_name)
);

CREATE INDEX IF NOT EXISTS idx_consumer_inbox_event ON outbox_consumer_inbox (event_id);
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_consumer_time ON outbox_consumer_inbox (consumer_name, processed_at);
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_tenant ON outbox_consumer_inbox (tenant_id, processed_at);
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_status_lease ON outbox_consumer_inbox (status, lease_until);
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_agg_seq ON outbox_consumer_inbox (consumer_name, aggregate_id, aggregate_version);
```

### 2.2 Notification Service Schema (`notification_consumer_inbox`)

Location: `services/hyrrapp-notification-service/src/main/resources/schema.sql`

```sql
CREATE TABLE IF NOT EXISTS notification_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    event_type VARCHAR(100),
    event_version INT DEFAULT 1,
    topic VARCHAR(200),
    partition_id INT,
    kafka_offset BIGINT,
    message_key VARCHAR(255),
    aggregate_id VARCHAR(255),
    aggregate_version BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'RECEIVED',
    attempt_count INT DEFAULT 1,
    processing_started_at TIMESTAMP WITHOUT TIME ZONE,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_until TIMESTAMP WITHOUT TIME ZONE,
    last_error TEXT,
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_notif_inbox_event_consumer UNIQUE (event_id, consumer_name)
);

CREATE INDEX IF NOT EXISTS idx_notif_inbox_event ON notification_consumer_inbox (event_id);
CREATE INDEX IF NOT EXISTS idx_notif_inbox_consumer_status ON notification_consumer_inbox (consumer_name, status);
CREATE INDEX IF NOT EXISTS idx_notif_inbox_agg_seq ON notification_consumer_inbox (consumer_name, aggregate_id, aggregate_version);
```

### 2.3 Billing Service Schema (`billing_consumer_inbox`)

Location: `services/hyrrapp-billing-service/src/main/resources/schema.sql`

```sql
CREATE TABLE IF NOT EXISTS billing_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    event_type VARCHAR(100),
    event_version INT DEFAULT 1,
    topic VARCHAR(200),
    partition_id INT,
    kafka_offset BIGINT,
    message_key VARCHAR(255),
    aggregate_id VARCHAR(255),
    aggregate_version BIGINT,
    status VARCHAR(30) NOT NULL DEFAULT 'RECEIVED',
    attempt_count INT DEFAULT 1,
    processing_started_at TIMESTAMP WITHOUT TIME ZONE,
    processed_at TIMESTAMP WITHOUT TIME ZONE,
    lease_until TIMESTAMP WITHOUT TIME ZONE,
    last_error TEXT,
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_billing_inbox_event_consumer UNIQUE (event_id, consumer_name)
);

CREATE INDEX IF NOT EXISTS idx_billing_inbox_event ON billing_consumer_inbox (event_id);
CREATE INDEX IF NOT EXISTS idx_billing_inbox_consumer_status ON billing_consumer_inbox (consumer_name, status);
CREATE INDEX IF NOT EXISTS idx_billing_inbox_agg_seq ON billing_consumer_inbox (consumer_name, aggregate_id, aggregate_version);
```

---

## 3. Field Semantics & Constraints

| Column Name | Type | Constraint | Architectural Purpose |
|---|---|---|---|
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Monotonic internal surrogate key for indexing and pagination. |
| `event_id` | `VARCHAR(255)` | `NOT NULL` | CloudEvents UUIDv4 event identifier from `EventEnvelope.eventId`. |
| `consumer_name` | `VARCHAR(150)` | `NOT NULL` | Logical consumer identity (e.g., `hyrrapp-notification-service.event-consumer`). |
| `tenant_id` | `VARCHAR(128)` | Nullable | Tenant isolation identifier (Company ID) for multi-tenant querying. |
| `event_type` | `VARCHAR(100)` | Nullable | Canonical event type name (e.g., `job.published`, `application.submitted`). |
| `aggregate_id` | `VARCHAR(255)` | Nullable | Authoritative business aggregate identifier (`jobId`, `applicationId`). |
| `aggregate_version`| `BIGINT` | Nullable | Monotonic per-aggregate sequence version for causal ordering. |
| `status` | `VARCHAR(30)` | `NOT NULL` | State machine lifecycle: `RECEIVED`, `PROCESSING`, `PROCESSED`, `RETRY_PENDING`, `DEAD_LETTER`. |
| `lease_until` | `TIMESTAMP` | Nullable | Processing lease expiry timestamp; allows stale claim recovery on worker crash. |
| `attempt_count` | `INT` | `DEFAULT 1` | Cumulative processing attempts for bounded retry exhaustion. |
| `last_error` | `TEXT` | Nullable | Sanitized error diagnostic string (no credentials or private PII). |
| `processed_at` | `TIMESTAMP` | Nullable | Timestamp when business mutation committed successfully. |
