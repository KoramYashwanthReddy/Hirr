# Database Migration Specification — Section 80

### Schema Objects Added to `src/main/resources/schema.sql`

```sql
-- =========================================================================
-- HIRRAPP BILLING — MODULE 40: REDIS CACHE, INVALIDATION & SUBSCRIPTION CONSISTENCY
-- =========================================================================

-- 80.1 Billing Cache Generation Tokens (Authoritative Multi-Instance Generation Tracking)
CREATE TABLE IF NOT EXISTS billing_cache_generations (
    id BIGSERIAL PRIMARY KEY,
    cache_category VARCHAR(64) NOT NULL UNIQUE,
    current_generation BIGINT NOT NULL DEFAULT 1,
    last_invalidated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    invalidated_by VARCHAR(128),
    invalidation_reason VARCHAR(255),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 80.2 Billing Cache Invalidation Events (Audit Trail & Outbox Cross-Instance Delivery)
CREATE TABLE IF NOT EXISTS billing_cache_invalidation_events (
    id BIGSERIAL PRIMARY KEY,
    invalidation_id VARCHAR(128) NOT NULL UNIQUE,
    cache_category VARCHAR(64) NOT NULL,
    cache_key_pattern VARCHAR(255) NOT NULL,
    generation_token BIGINT,
    reason VARCHAR(255),
    status VARCHAR(30) NOT NULL DEFAULT 'PENDING',
    retry_count INT NOT NULL DEFAULT 0,
    error_message VARCHAR(1000),
    triggered_by VARCHAR(128),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE
)^^^

-- 80.3 Indexes for Cache Invalidation & Operational Diagnostics
CREATE INDEX IF NOT EXISTS idx_cache_gen_category ON billing_cache_generations (cache_category)^^^
CREATE INDEX IF NOT EXISTS idx_cache_inval_status_created ON billing_cache_invalidation_events (status, created_at)^^^
CREATE INDEX IF NOT EXISTS idx_cache_inval_cat ON billing_cache_invalidation_events (cache_category)^^^
CREATE INDEX IF NOT EXISTS idx_cache_inval_id ON billing_cache_invalidation_events (invalidation_id)^^^
```
