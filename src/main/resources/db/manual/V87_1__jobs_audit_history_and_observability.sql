-- ==============================================================================
-- HirrApp Module 35: Job Audit History, Operational Logging, Metrics & Observability
-- Indexing on target_id, tenant isolation indexes, and query performance hardening
-- ==============================================================================

-- 1. Index target_id on super_admin_audit_logs for fast resource-specific audit lookups (e.g. jobId)
CREATE INDEX IF NOT EXISTS idx_audit_target_id ON super_admin_audit_logs(target_id);

-- 2. Composite index on target_id and tenant_id for tenant-isolated audit queries
CREATE INDEX IF NOT EXISTS idx_audit_target_tenant ON super_admin_audit_logs(target_id, tenant_id);
