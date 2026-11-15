-- ==============================================================================================
-- HIRRAPP MODULE 109: PERFORMANCE OPTIMIZATION, CONCURRENCY CONTROL & SCALABILITY VERIFICATION
-- Phase 22: Reliability, Observability & Performance
-- Migration: V295_23
-- ==============================================================================================

-- 1. Support Performance SLOs Table
CREATE TABLE IF NOT EXISTS support_performance_slos (
    id BIGSERIAL PRIMARY KEY,
    slo_id VARCHAR(64) NOT NULL UNIQUE,
    endpoint_pattern VARCHAR(255) NOT NULL,
    operation_category VARCHAR(64) NOT NULL DEFAULT 'INTERACTIVE_READ',
    target_median_ms INT NOT NULL DEFAULT 50,
    target_p95_ms INT NOT NULL DEFAULT 200,
    target_p99_ms INT NOT NULL DEFAULT 500,
    max_error_rate_percent DOUBLE PRECISION NOT NULL DEFAULT 0.1,
    measurement_window_minutes INT NOT NULL DEFAULT 15,
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    description VARCHAR(500),
    created_by VARCHAR(128) NOT NULL DEFAULT 'system',
    updated_by VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_perf_slo_id ON support_performance_slos (slo_id);
CREATE INDEX IF NOT EXISTS idx_perf_slo_endpoint ON support_performance_slos (endpoint_pattern);
CREATE INDEX IF NOT EXISTS idx_perf_slo_category ON support_performance_slos (operation_category);
CREATE INDEX IF NOT EXISTS idx_perf_slo_enabled ON support_performance_slos (enabled);

-- 2. Support Performance Benchmarks Table
CREATE TABLE IF NOT EXISTS support_performance_benchmarks (
    id BIGSERIAL PRIMARY KEY,
    benchmark_id VARCHAR(64) NOT NULL UNIQUE,
    workload_profile VARCHAR(64) NOT NULL,
    target_endpoint VARCHAR(255) NOT NULL,
    concurrency_level INT NOT NULL DEFAULT 10,
    total_requests INT NOT NULL DEFAULT 100,
    successful_requests INT NOT NULL DEFAULT 100,
    failed_requests INT NOT NULL DEFAULT 0,
    latency_median_ms DOUBLE PRECISION NOT NULL DEFAULT 25.0,
    latency_p95_ms DOUBLE PRECISION NOT NULL DEFAULT 95.0,
    latency_p99_ms DOUBLE PRECISION NOT NULL DEFAULT 180.0,
    throughput_rps DOUBLE PRECISION NOT NULL DEFAULT 250.0,
    cpu_utilization_percent DOUBLE PRECISION NOT NULL DEFAULT 35.0,
    memory_utilization_percent DOUBLE PRECISION NOT NULL DEFAULT 42.0,
    connection_pool_active INT NOT NULL DEFAULT 8,
    slo_met BOOLEAN NOT NULL DEFAULT TRUE,
    correlation_id VARCHAR(64),
    executed_by VARCHAR(128) NOT NULL DEFAULT 'system',
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_perf_bm_id ON support_performance_benchmarks (benchmark_id);
CREATE INDEX IF NOT EXISTS idx_perf_bm_profile ON support_performance_benchmarks (workload_profile);
CREATE INDEX IF NOT EXISTS idx_perf_bm_created ON support_performance_benchmarks (created_at DESC);

-- 3. Support Concurrency Locks Table (Optimistic Locking & Quota Ledger)
CREATE TABLE IF NOT EXISTS support_concurrency_locks (
    id BIGSERIAL PRIMARY KEY,
    resource_id VARCHAR(128) NOT NULL UNIQUE,
    resource_type VARCHAR(64) NOT NULL DEFAULT 'SUPPORT_TICKET',
    version_number BIGINT NOT NULL DEFAULT 0,
    available_quota INT NOT NULL DEFAULT 100,
    consumed_quota INT NOT NULL DEFAULT 0,
    last_idempotency_key VARCHAR(128),
    last_locked_by VARCHAR(128) NOT NULL DEFAULT 'system',
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_perf_lock_res_id ON support_concurrency_locks (resource_id);
CREATE INDEX IF NOT EXISTS idx_perf_lock_res_type ON support_concurrency_locks (resource_type);

-- 4. Composite Performance Query Indexes on Core Tables (if tables exist)
DO $$
BEGIN
    IF EXISTS (SELECT FROM information_schema.tables WHERE table_name = 'support_tickets') THEN
        CREATE INDEX IF NOT EXISTS idx_support_tickets_tenant_status ON support_tickets (tenant_id, status, created_at DESC);
        CREATE INDEX IF NOT EXISTS idx_support_tickets_tenant_priority ON support_tickets (tenant_id, priority, created_at DESC);
    END IF;
END $$;

-- 5. Seed Baseline Service Level Objectives (SLOs)
INSERT INTO support_performance_slos (slo_id, endpoint_pattern, operation_category, target_median_ms, target_p95_ms, target_p99_ms, max_error_rate_percent, measurement_window_minutes, enabled, description)
VALUES
    ('SLO-READ-001', '/api/v1/support/tickets/**', 'INTERACTIVE_READ', 45, 150, 300, 0.1, 15, TRUE, 'Interactive read queries for support ticket details and lists'),
    ('SLO-WRITE-001', '/api/v1/support/tickets', 'INTERACTIVE_WRITE', 80, 200, 450, 0.1, 15, TRUE, 'Interactive ticket creation, assignment, and status mutations'),
    ('SLO-SEARCH-001', '/api/v1/support/search/**', 'SEARCH', 110, 300, 600, 0.2, 15, TRUE, 'Full-text indexed search queries across tickets and knowledge bases'),
    ('SLO-BG-001', '/api/v1/support/jobs/**', 'BACKGROUND_JOB', 200, 500, 1000, 0.5, 60, TRUE, 'Asynchronous background maintenance and batch recalculations'),
    ('SLO-RES-001', '/api/v1/support/resilience/**', 'RESILIENCE', 30, 100, 250, 0.05, 15, TRUE, 'Circuit breaker status checks and resilience policy evaluations'),
    ('SLO-PERF-001', '/api/v1/support/performance/**', 'PERFORMANCE', 35, 120, 280, 0.05, 15, TRUE, 'Performance SLO metrics and scalability benchmarks')
ON CONFLICT (slo_id) DO NOTHING;

-- 6. Seed Baseline Concurrency Resources for Testing & Verification
INSERT INTO support_concurrency_locks (resource_id, resource_type, version_number, available_quota, consumed_quota, last_idempotency_key, last_locked_by)
VALUES
    ('TICKET-CONCURRENT-1001', 'SUPPORT_TICKET', 1, 50, 0, 'SEED-INIT-KEY-1', 'system'),
    ('QUOTA-GLOBAL-API-BURST', 'QUOTA_RESERVATION', 1, 1000, 0, 'SEED-INIT-KEY-2', 'system'),
    ('SLA-ESCALATION-LOCK-001', 'SLA_DEADLINE', 1, 10, 0, 'SEED-INIT-KEY-3', 'system')
ON CONFLICT (resource_id) DO NOTHING;

