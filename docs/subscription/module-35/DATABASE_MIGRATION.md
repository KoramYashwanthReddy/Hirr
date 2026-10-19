# Module 35: Subscription Exceptions & Approval Engine — Database Schema Migration

## 1. Migration Overview

To support auditable subscription overrides and exceptions, Section 75 was appended to `src/main/resources/schema.sql`.

In accordance with project conventions, each SQL block concludes with the delimiter `^^^`.

---

## 2. DDL Schema Definition

```sql
-- =============================================================================
-- SECTION 75: SUBSCRIPTION OVERRIDES, EXCEPTIONS & APPROVAL WORKFLOW ENGINE
-- =============================================================================

CREATE TABLE IF NOT EXISTS subscription_exceptions (
    id BIGSERIAL PRIMARY KEY,
    exception_number VARCHAR(100) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL,
    billing_account_id BIGINT,
    subscription_id BIGINT,
    contract_id BIGINT,
    category VARCHAR(30) NOT NULL,
    exception_type VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'DRAFT',
    risk_level VARCHAR(30) NOT NULL DEFAULT 'MEDIUM',
    title VARCHAR(200) NOT NULL,
    justification VARCHAR(2000) NOT NULL,
    internal_notes TEXT,
    target_feature_code VARCHAR(100),
    target_metric_key VARCHAR(100),
    original_seat_limit INT,
    requested_seat_limit INT,
    original_quota_limit NUMERIC(18, 4),
    requested_quota_limit NUMERIC(18, 4),
    original_date_value TIMESTAMP,
    requested_date_value TIMESTAMP,
    custom_value_json TEXT,
    effective_from TIMESTAMP NOT NULL,
    effective_to TIMESTAMP,
    requester_user_id BIGINT,
    requester_email VARCHAR(150),
    assigned_reviewer_user_id BIGINT,
    assigned_reviewer_email VARCHAR(150),
    approved_by_user_id BIGINT,
    approved_by_email VARCHAR(150),
    approved_at TIMESTAMP,
    activated_at TIMESTAMP,
    expired_at TIMESTAMP,
    revoked_at TIMESTAMP,
    revoked_by_user_id BIGINT,
    revoked_by_email VARCHAR(150),
    revocation_reason VARCHAR(1000),
    failure_reason VARCHAR(1000),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0
)^^^

CREATE INDEX IF NOT EXISTS idx_sub_exc_company ON subscription_exceptions(company_id)^^^
CREATE INDEX IF NOT EXISTS idx_sub_exc_status ON subscription_exceptions(status)^^^
CREATE INDEX IF NOT EXISTS idx_sub_exc_type ON subscription_exceptions(exception_type)^^^
CREATE INDEX IF NOT EXISTS idx_sub_exc_dates ON subscription_exceptions(effective_from, effective_to)^^^

CREATE TABLE IF NOT EXISTS subscription_exception_approvals (
    id BIGSERIAL PRIMARY KEY,
    exception_id BIGINT NOT NULL REFERENCES subscription_exceptions(id) ON DELETE CASCADE,
    step_name VARCHAR(100) NOT NULL,
    reviewer_user_id BIGINT NOT NULL,
    reviewer_email VARCHAR(150) NOT NULL,
    decision VARCHAR(30) NOT NULL,
    comments VARCHAR(2000),
    decided_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_sub_exc_appr_exc ON subscription_exception_approvals(exception_id)^^^

CREATE TABLE IF NOT EXISTS subscription_exception_history (
    id BIGSERIAL PRIMARY KEY,
    exception_id BIGINT NOT NULL REFERENCES subscription_exceptions(id) ON DELETE CASCADE,
    action VARCHAR(50) NOT NULL,
    actor_user_id BIGINT,
    actor_email VARCHAR(150),
    from_status VARCHAR(30),
    to_status VARCHAR(30),
    note VARCHAR(1000),
    details TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_sub_exc_hist_exc ON subscription_exception_history(exception_id)^^^

CREATE TABLE IF NOT EXISTS subscription_exception_applications (
    id BIGSERIAL PRIMARY KEY,
    exception_id BIGINT NOT NULL REFERENCES subscription_exceptions(id) ON DELETE CASCADE,
    applied_by VARCHAR(50) NOT NULL,
    status VARCHAR(30) NOT NULL,
    message VARCHAR(1000),
    error_details TEXT,
    applied_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

CREATE INDEX IF NOT EXISTS idx_sub_exc_appl_exc ON subscription_exception_applications(exception_id)^^^
```
