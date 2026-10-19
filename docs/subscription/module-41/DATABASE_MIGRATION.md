# Module 41: Database Migration Specification

## 1. Overview

Module 41 introduces Section 81 of `src/main/resources/schema.sql` to persist immutable security authorization audit events and track cross-tenant IDOR incidents, privilege escalations, and administrative bypasses.

---

## 2. Table Definition: `billing_security_authorization_audits`

```sql
-- =========================================================================
-- HIRRAPP BILLING — MODULE 41: SUBSCRIPTION API AUTHORIZATION & OWNERSHIP ENFORCEMENT
-- =========================================================================

-- 81.1 Billing Security Authorization Audit Trail (Cross-Tenant / IDOR Incident Logging)
CREATE TABLE IF NOT EXISTS billing_security_authorization_audits (
    id BIGSERIAL PRIMARY KEY,
    audit_id VARCHAR(128) NOT NULL UNIQUE,
    actor_user_id BIGINT,
    actor_email VARCHAR(150) NOT NULL,
    action VARCHAR(100) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id VARCHAR(128),
    tenant_id VARCHAR(100),
    outcome VARCHAR(40) NOT NULL,
    severity VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    denial_reason VARCHAR(500),
    ip_address VARCHAR(45),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 81.2 Indexes for Security Audits & Diagnostics
CREATE INDEX IF NOT EXISTS idx_sec_auth_audit_actor ON billing_security_authorization_audits (actor_user_id, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sec_auth_audit_outcome ON billing_security_authorization_audits (outcome, created_at DESC)^^^
CREATE INDEX IF NOT EXISTS idx_sec_auth_audit_res ON billing_security_authorization_audits (resource_type, resource_id)^^^
CREATE INDEX IF NOT EXISTS idx_sec_auth_audit_tenant ON billing_security_authorization_audits (tenant_id, created_at DESC)^^^
```

---

## 3. Data Dictionary

| Column | Data Type | Constraints | Description |
| :--- | :--- | :--- | :--- |
| `id` | `BIGSERIAL` | `PRIMARY KEY` | Auto-incrementing internal surrogate primary key |
| `audit_id` | `VARCHAR(128)` | `NOT NULL UNIQUE` | Unique event identifier (`SEC-AUD-{UUID}`) |
| `actor_user_id` | `BIGINT` | `NULLABLE` | Authoritative user ID of the caller (null if anonymous) |
| `actor_email` | `VARCHAR(150)` | `NOT NULL` | Email of the caller or "anonymous" |
| `action` | `VARCHAR(100)` | `NOT NULL` | Evaluated action (e.g. `ACCESS_SUBSCRIPTION`, `DOWNLOAD_INVOICE_PDF`, `RELEASE_QUOTA_RESERVATION`) |
| `resource_type` | `VARCHAR(64)` | `NOT NULL` | Resource classification (`SUBSCRIPTION`, `BILLING_ACCOUNT`, `INVOICE`, `COMPANY`) |
| `resource_id` | `VARCHAR(128)` | `NULLABLE` | Targeted resource identifier |
| `tenant_id` | `VARCHAR(100)` | `NULLABLE` | Authoritative company or tenant identifier |
| `outcome` | `VARCHAR(40)` | `NOT NULL` | `DENIED_IDOR_ATTEMPT`, `DENIED_UNAUTHORIZED_TENANT`, `DENIED_INSUFFICIENT_ROLE`, `DENIED_INSUFFICIENT_PERMISSION`, `ALLOWED_OWNER`, `ALLOWED_PRIVILEGED_ADMIN` |
| `severity` | `VARCHAR(30)` | `NOT NULL` | `INFO`, `MEDIUM`, `HIGH`, `CRITICAL` |
| `denial_reason` | `VARCHAR(500)` | `NULLABLE` | Sanitized denial rationale without exposing sensitive tokens |
| `ip_address` | `VARCHAR(45)` | `NULLABLE` | Remote client IP address |
| `created_at` | `TIMESTAMP` | `NOT NULL` | Exact UTC timestamp when the authorization decision occurred |
