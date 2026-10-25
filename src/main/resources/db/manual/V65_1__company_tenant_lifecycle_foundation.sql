-- ============================================================================
-- HirrApp Enterprise Microservices Migration
-- Module 18: Company and Tenant Management
-- Migration: V65_1__company_tenant_lifecycle_foundation.sql
-- ============================================================================

-- 1. Index on companies for lifecycle status and verification status query optimization
CREATE INDEX IF NOT EXISTS idx_companies_status_verification
    ON companies (status, verification_status);

-- 2. Index on companies for active/deleted tenant resolution
CREATE INDEX IF NOT EXISTS idx_companies_deleted_status
    ON companies (deleted, status);

-- 3. Composite index on company_members for high-throughput final-owner invariant checks
CREATE INDEX IF NOT EXISTS idx_company_members_owner_guard
    ON company_members (company_id, role, status);

-- 4. Unique composite index ensuring only 1 active membership per user per company
CREATE UNIQUE INDEX IF NOT EXISTS uk_company_members_active_user_company
    ON company_members (company_id, user_id)
    WHERE status = 'ACTIVE';
