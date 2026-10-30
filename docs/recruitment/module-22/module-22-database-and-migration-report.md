# Module 22: Database Schema & Migration Report

## 1. Overview

Module 22 adds durable storage for webhook delivery logging and replay protection, and builds on top of the `calendar_connections`, `calendar_oauth_states`, and `external_calendar_events` relational structures.

All schema modifications strictly adhere to HirrApp database standards:
- PostgreSQL 16+ compatibility.
- Zero destructive DDL (no `DROP TABLE`, `TRUNCATE`, or column drops).
- Explicit `NOT NULL` constraints, foreign keys, and performant indexes.
- Scripts added to `src/main/resources/schema.sql` and manual migration `src/main/resources/db/manual/V96_1__calendar_integration_and_webhook_reliability.sql`.

---

## 2. Relational Model

```
                    users (id)
                       ▲
                       │ user_id
                       │
             calendar_connections
             ├── id (BIGSERIAL PK)
             ├── user_id (FK -> users)
             ├── provider (VARCHAR)
             ├── calendar_id (VARCHAR)
             ├── access_token (BYTEA / TEXT - AES-256 Encrypted)
             ├── refresh_token (BYTEA / TEXT - AES-256 Encrypted)
             ├── status (CONNECTED, EXPIRED, DISCONNECTED)
             └── last_synced_at
                       ▲
                       │ connection_id
                       │
           external_calendar_events ────────┐
           ├── id (BIGSERIAL PK)            │
           ├── interview_id (FK -> interviews)
           ├── connection_id (FK)           │
           ├── provider                     │
           ├── external_event_id            │
           ├── etag                         │
           ├── status (SYNCED, PENDING_RETRY, FAILED)
           ├── retry_count                  │
           ├── next_retry_at                │
           └── last_synced_at               │
                                            │
                                            ▼
                              calendar_webhook_deliveries
                              ├── id (BIGSERIAL PK)
                              ├── provider (VARCHAR)
                              ├── delivery_id (VARCHAR)
                              ├── resource_id (VARCHAR)
                              ├── event_type (VARCHAR)
                              ├── payload_hash (VARCHAR)
                              ├── status (RECEIVED, PROCESSED, DUPLICATE, FAILED)
                              ├── error_message (TEXT)
                              ├── received_at (TIMESTAMPTZ)
                              └── processed_at (TIMESTAMPTZ)
                              └── UNIQUE (provider, delivery_id)
```

---

## 3. Detailed Table Specifications

### 3.1 `calendar_webhook_deliveries`
```sql
CREATE TABLE IF NOT EXISTS calendar_webhook_deliveries (
    id BIGSERIAL PRIMARY KEY,
    provider VARCHAR(64) NOT NULL,
    delivery_id VARCHAR(255) NOT NULL,
    resource_id VARCHAR(255),
    event_type VARCHAR(64),
    payload_hash VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'RECEIVED',
    error_message TEXT,
    received_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    processed_at TIMESTAMP WITH TIME ZONE,
    CONSTRAINT uk_calendar_webhook_provider_delivery UNIQUE (provider, delivery_id)
);

CREATE INDEX IF NOT EXISTS idx_calendar_webhook_deliveries_provider ON calendar_webhook_deliveries(provider);
CREATE INDEX IF NOT EXISTS idx_calendar_webhook_deliveries_received_at ON calendar_webhook_deliveries(received_at);
CREATE INDEX IF NOT EXISTS idx_calendar_webhook_deliveries_status ON calendar_webhook_deliveries(status);
```

### 3.2 Index Performance Rationale
1. **`uk_calendar_webhook_provider_delivery`**:
   Guarantees $O(1)$ unique constraint lookups for deduplication. Replayed webhooks from Google or Microsoft are rejected with fast idempotent acknowledgement without scanning the table.
2. **`idx_calendar_webhook_deliveries_received_at`**:
   Enables automated audit retention cleanup jobs to purge delivery records older than 30 or 90 days.
3. **`idx_calendar_events_retry`**:
   Supports index scan for `status = 'PENDING_RETRY' AND next_retry_at <= NOW()` during scheduled background sweeper jobs.

---

## 4. Migration Execution Verification
- Migration file: `V96_1__calendar_integration_and_webhook_reliability.sql`
- Syntax validated against PostgreSQL 16 dialect.
- Execution idempotency: All DDL statements utilize `IF NOT EXISTS`.

