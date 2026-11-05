-- ====================================================================
-- HirrApp — Module 36: Messaging Reliability, Dead-Letter Queues,
-- Safe Message Replay, Backpressure & Event Reconciliation Schema
-- ====================================================================

-- 1. DEAD LETTER MESSAGES (Permanent and exhausted-retry failed messages)
CREATE TABLE IF NOT EXISTS dead_letter_messages (
    id BIGSERIAL PRIMARY KEY,
    dlq_id VARCHAR(64) NOT NULL UNIQUE,
    event_id VARCHAR(255) NOT NULL,
    event_type VARCHAR(100) NOT NULL,
    event_version INTEGER NOT NULL DEFAULT 1,
    producer VARCHAR(100) NOT NULL,
    consumer_name VARCHAR(150) NOT NULL,
    destination VARCHAR(200),
    failure_category VARCHAR(64) NOT NULL,
    failure_reason TEXT NOT NULL,
    error_details TEXT,
    attempt_count INTEGER NOT NULL DEFAULT 1,
    payload_preview TEXT,
    payload_reference VARCHAR(255),
    status VARCHAR(32) NOT NULL DEFAULT 'DEAD_LETTERED',
    tenant_id VARCHAR(128),
    correlation_id VARCHAR(64),
    trace_id VARCHAR(64),
    replay_count INTEGER NOT NULL DEFAULT 0,
    last_replayed_at TIMESTAMP WITHOUT TIME ZONE,
    last_replayed_by VARCHAR(100),
    quarantined_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_dlq_status_cat ON dead_letter_messages (status, failure_category);
CREATE INDEX IF NOT EXISTS idx_dlq_type_consumer ON dead_letter_messages (event_type, consumer_name);
CREATE INDEX IF NOT EXISTS idx_dlq_tenant_time ON dead_letter_messages (tenant_id, quarantined_at DESC);
CREATE INDEX IF NOT EXISTS idx_dlq_event_id ON dead_letter_messages (event_id);
CREATE INDEX IF NOT EXISTS idx_dlq_correlation_id ON dead_letter_messages (correlation_id);

-- 2. EVENT RECONCILIATION RUNS (Checkpoint-based audit of reconciliation operations)
CREATE TABLE IF NOT EXISTS event_reconciliation_runs (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL UNIQUE,
    scope VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    tenant_id VARCHAR(128),
    status VARCHAR(32) NOT NULL DEFAULT 'STARTED',
    checkpoint_timestamp TIMESTAMP WITHOUT TIME ZONE,
    records_inspected BIGINT NOT NULL DEFAULT 0,
    consistent_count BIGINT NOT NULL DEFAULT 0,
    inconsistent_count BIGINT NOT NULL DEFAULT 0,
    repaired_count BIGINT NOT NULL DEFAULT 0,
    unresolved_count BIGINT NOT NULL DEFAULT 0,
    initiated_by VARCHAR(100) NOT NULL,
    justification TEXT,
    started_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE,
    error_message TEXT
);

CREATE INDEX IF NOT EXISTS idx_rec_runs_status ON event_reconciliation_runs (status);
CREATE INDEX IF NOT EXISTS idx_rec_runs_started ON event_reconciliation_runs (started_at DESC);
CREATE INDEX IF NOT EXISTS idx_rec_runs_tenant ON event_reconciliation_runs (tenant_id, started_at DESC);

-- 3. EVENT RECONCILIATION ITEMS (Discovered inconsistencies and individual repair tracking)
CREATE TABLE IF NOT EXISTS event_reconciliation_items (
    id BIGSERIAL PRIMARY KEY,
    run_id VARCHAR(64) NOT NULL,
    item_ref VARCHAR(64) NOT NULL,
    inconsistency_type VARCHAR(64) NOT NULL,
    severity VARCHAR(32) NOT NULL DEFAULT 'HIGH',
    event_id VARCHAR(255),
    event_type VARCHAR(100),
    source_table VARCHAR(64),
    source_record_id BIGINT,
    details TEXT,
    repair_action VARCHAR(64) DEFAULT 'NONE',
    repair_status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    repaired_at TIMESTAMP WITHOUT TIME ZONE,
    repaired_by VARCHAR(100),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_rec_items_run ON event_reconciliation_items (run_id);
CREATE INDEX IF NOT EXISTS idx_rec_items_event_id ON event_reconciliation_items (event_id);
CREATE INDEX IF NOT EXISTS idx_rec_items_type_status ON event_reconciliation_items (inconsistency_type, repair_status);

