CREATE TABLE IF NOT EXISTS app_audit_chain_partitions (
    id BIGSERIAL PRIMARY KEY,
    partition_key VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT,
    current_sequence BIGINT NOT NULL DEFAULT 0,
    latest_hash VARCHAR(64) NOT NULL DEFAULT '0000000000000000000000000000000000000000000000000000000000000000',
    last_event_at TIMESTAMP WITH TIME ZONE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_audit_part_company ON app_audit_chain_partitions(company_id);

CREATE TABLE IF NOT EXISTS app_audit_platform_events (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    event_type VARCHAR(64) NOT NULL,
    event_category VARCHAR(64) NOT NULL,
    schema_version VARCHAR(20) NOT NULL DEFAULT '1.0.0',
    actor_type VARCHAR(32) NOT NULL DEFAULT 'USER',
    actor_id VARCHAR(64),
    actor_email VARCHAR(255) NOT NULL,
    actor_role VARCHAR(64),
    company_id BIGINT,
    company_scope VARCHAR(128) NOT NULL DEFAULT 'GLOBAL',
    target_resource_type VARCHAR(64) NOT NULL,
    target_resource_id VARCHAR(255) NOT NULL,
    action VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    reason TEXT,
    correlation_id VARCHAR(128),
    source_component VARCHAR(100) NOT NULL DEFAULT 'HIRRAPP_CORE',
    metadata_json TEXT,
    retention_category VARCHAR(64) NOT NULL DEFAULT 'GENERAL_AUDIT',
    chain_partition_key VARCHAR(64) NOT NULL DEFAULT 'GLOBAL',
    chain_sequence BIGINT NOT NULL DEFAULT 1,
    previous_record_hash VARCHAR(64) NOT NULL,
    integrity_hash VARCHAR(64) NOT NULL,
    event_timestamp TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_audit_partition_sequence UNIQUE (chain_partition_key, chain_sequence)
);

CREATE INDEX IF NOT EXISTS idx_audit_evt_category ON app_audit_platform_events(event_category, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_evt_actor ON app_audit_platform_events(actor_email, recorded_at DESC);
CREATE INDEX IF NOT EXISTS idx_audit_evt_correlation ON app_audit_platform_events(correlation_id);
CREATE INDEX IF NOT EXISTS idx_audit_evt_chain ON app_audit_platform_events(chain_partition_key, chain_sequence);
