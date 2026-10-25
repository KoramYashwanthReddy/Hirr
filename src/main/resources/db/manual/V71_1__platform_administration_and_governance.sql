-- ==============================================================================
-- HirrApp Module 30: Platform Administration and Governance
-- Schema Hardening, Platform Operations, Assets, and Reset Governance
-- ==============================================================================

-- 1. Platform Operations Tracking
CREATE TABLE IF NOT EXISTS platform_operations (
    id BIGSERIAL PRIMARY KEY,
    operation_ref VARCHAR(64) NOT NULL UNIQUE,
    operation_name VARCHAR(100) NOT NULL,
    category VARCHAR(50) NOT NULL,
    status VARCHAR(32) NOT NULL,
    triggered_by VARCHAR(100) NOT NULL,
    started_at TIMESTAMP WITH TIME ZONE,
    completed_at TIMESTAMP WITH TIME ZONE,
    details VARCHAR(1000),
    error_message VARCHAR(1000),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_platform_op_status ON platform_operations(status);
CREATE INDEX IF NOT EXISTS idx_platform_op_started_at ON platform_operations(started_at);

-- 2. Platform Branding and Asset Governance
CREATE TABLE IF NOT EXISTS platform_assets (
    id BIGSERIAL PRIMARY KEY,
    asset_key VARCHAR(64) NOT NULL UNIQUE,
    asset_name VARCHAR(128) NOT NULL,
    content_type VARCHAR(64) NOT NULL,
    file_size_bytes BIGINT,
    storage_path VARCHAR(512),
    public_url VARCHAR(512),
    updated_by VARCHAR(100),
    updated_at TIMESTAMP WITH TIME ZONE DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_platform_asset_key ON platform_assets(asset_key);

-- 3. Controlled Platform Reset Requests
CREATE TABLE IF NOT EXISTS platform_reset_requests (
    id BIGSERIAL PRIMARY KEY,
    request_ref VARCHAR(64) NOT NULL UNIQUE,
    target_scope VARCHAR(64) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    requested_by VARCHAR(100) NOT NULL,
    status VARCHAR(32) NOT NULL,
    approval_notes VARCHAR(500),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    executed_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX IF NOT EXISTS idx_reset_request_ref ON platform_reset_requests(request_ref);
CREATE INDEX IF NOT EXISTS idx_reset_request_status ON platform_reset_requests(status);
