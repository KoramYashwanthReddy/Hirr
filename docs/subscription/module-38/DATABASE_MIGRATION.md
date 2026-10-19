# Database Migration Specification — Section 78

## 1. Overview
Module 38 database migrations are appended to `src/main/resources/schema.sql` under Section 78, using the standard HirrApp statement delimiter `^^^`.

---

## 2. DDL Statements

```sql
-- ============================================================
-- 78. TRANSACTIONAL OUTBOX & RELIABLE DOMAIN EVENT PUBLISHING ENGINE (MODULE 38)
-- ============================================================

-- 78.1 Outbox Event Envelope Columns on outbox_events
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS tenant_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS correlation_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS causation_id VARCHAR(128)^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS event_version INT NOT NULL DEFAULT 1^^^
ALTER TABLE outbox_events ADD COLUMN IF NOT EXISTS aggregate_version BIGINT^^^

-- 78.2 Outbox Consumer Deduplication Registry (Inbox Table)
CREATE TABLE IF NOT EXISTS outbox_consumer_inbox (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(255) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    tenant_id VARCHAR(128),
    processed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    status VARCHAR(30) NOT NULL DEFAULT 'PROCESSED',
    metadata TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_consumer_inbox_event_consumer UNIQUE (event_id, consumer_name)
)^^^

-- 78.3 Outbox Performance, Tenant Scoping & Operational Indexes
CREATE INDEX IF NOT EXISTS idx_outbox_events_tenant_status ON outbox_events (tenant_id, status)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_agg_ver ON outbox_events (aggregate_type, aggregate_id, aggregate_version)^^^
CREATE INDEX IF NOT EXISTS idx_outbox_events_claim_lease ON outbox_events (status, claim_until, available_at)^^^
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_event ON outbox_consumer_inbox (event_id)^^^
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_consumer_time ON outbox_consumer_inbox (consumer_name, processed_at)^^^
CREATE INDEX IF NOT EXISTS idx_consumer_inbox_tenant ON outbox_consumer_inbox (tenant_id, processed_at)^^^
```

---

## 3. Index Rationale
- `idx_outbox_events_claim_lease`: Accelerates publisher polling (`status = 'PENDING'`, `available_at <= now`, `claim_until IS NULL`).
- `idx_outbox_events_tenant_status`: Ensures fast multi-tenant queries and prevents cross-tenant performance degradation.
- `idx_outbox_events_agg_ver`: Enables aggregate version check queries to enforce event ordering.
- `idx_consumer_inbox_event`: Enables O(1) deduplication check on `event_id`.
