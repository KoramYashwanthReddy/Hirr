-- ==============================================================================
-- Module 37: Distributed Cache Strategy, Redis Isolation, Invalidation & Consistency
-- ==============================================================================

CREATE TABLE IF NOT EXISTS distributed_cache_policies (
    namespace VARCHAR(100) PRIMARY KEY,
    service_name VARCHAR(100) NOT NULL,
    domain VARCHAR(100) NOT NULL,
    canonical_source VARCHAR(100) NOT NULL,
    default_ttl_seconds BIGINT NOT NULL DEFAULT 300,
    max_ttl_seconds BIGINT NOT NULL DEFAULT 3600,
    jitter_ratio NUMERIC(4,2) NOT NULL DEFAULT 0.15,
    allow_negative_caching BOOLEAN NOT NULL DEFAULT FALSE,
    negative_ttl_seconds BIGINT NOT NULL DEFAULT 60,
    tenant_isolated BOOLEAN NOT NULL DEFAULT TRUE,
    eviction_eligible BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS distributed_cache_invalidation_events (
    id BIGSERIAL PRIMARY KEY,
    invalidation_id VARCHAR(64) NOT NULL UNIQUE,
    namespace VARCHAR(100) NOT NULL,
    cache_key_pattern VARCHAR(255) NOT NULL,
    tenant_id VARCHAR(128),
    resource_type VARCHAR(100),
    resource_id VARCHAR(100),
    resource_version BIGINT,
    reason VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    error_message TEXT,
    triggered_by VARCHAR(128) NOT NULL,
    correlation_id VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    completed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_dist_cache_inval_status ON distributed_cache_invalidation_events (status);
CREATE INDEX IF NOT EXISTS idx_dist_cache_inval_namespace ON distributed_cache_invalidation_events (namespace);
CREATE INDEX IF NOT EXISTS idx_dist_cache_inval_tenant ON distributed_cache_invalidation_events (tenant_id);
CREATE INDEX IF NOT EXISTS idx_dist_cache_inval_created ON distributed_cache_invalidation_events (created_at);

