-- HirrApp Unified Search Platform (HUSP) — Module 73
-- Migration V138_1: Advanced Search History and Search Template Management

-- 1. Search Execution Histories (Full structured audit log of user searches)
CREATE TABLE IF NOT EXISTS search_execution_histories (
    id BIGSERIAL PRIMARY KEY,
    execution_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    domain VARCHAR(50) NOT NULL DEFAULT 'JOB',
    title VARCHAR(255),
    query_text VARCHAR(500),
    query_definition_json TEXT NOT NULL,
    filters_summary VARCHAR(1000),
    sort_criteria VARCHAR(100),
    status VARCHAR(50) NOT NULL DEFAULT 'SUCCESS',
    result_count INT NOT NULL DEFAULT 0,
    duration_ms BIGINT NOT NULL DEFAULT 0,
    source VARCHAR(50) NOT NULL DEFAULT 'DIRECT_SEARCH',
    schema_version INT NOT NULL DEFAULT 1,
    executed_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_search_exec_hist_user_time
    ON search_execution_histories(user_id, executed_at DESC);
CREATE INDEX IF NOT EXISTS idx_search_exec_hist_user_domain
    ON search_execution_histories(user_id, domain);
CREATE INDEX IF NOT EXISTS idx_search_exec_hist_user_status
    ON search_execution_histories(user_id, status);

-- 2. Search Templates (Reusable search definitions, categories, and tags)
CREATE TABLE IF NOT EXISTS search_templates (
    id BIGSERIAL PRIMARY KEY,
    template_id VARCHAR(64) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL,
    tenant_id BIGINT NOT NULL DEFAULT 0,
    name VARCHAR(255) NOT NULL,
    description VARCHAR(1000),
    category VARCHAR(100) NOT NULL DEFAULT 'GENERAL',
    tags_json TEXT,
    domain VARCHAR(50) NOT NULL DEFAULT 'JOB',
    query_definition_json TEXT NOT NULL,
    schema_version INT NOT NULL DEFAULT 1,
    usage_count INT NOT NULL DEFAULT 0,
    last_used_at TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_search_templates_user_cat
    ON search_templates(user_id, category);
CREATE INDEX IF NOT EXISTS idx_search_templates_user_domain
    ON search_templates(user_id, domain);
CREATE INDEX IF NOT EXISTS idx_search_templates_user_updated
    ON search_templates(user_id, updated_at DESC);

