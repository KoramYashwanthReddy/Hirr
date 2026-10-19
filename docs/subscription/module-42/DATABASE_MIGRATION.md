# Database Migration Specification: Section 82

## 1. Schema Overview

Section 82 is added to `src/main/resources/schema.sql` with `^^^` delimiter:

```sql
-- 82.1 Configurable Risk Evaluation Policies
CREATE TABLE IF NOT EXISTS billing_risk_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_id VARCHAR(128) NOT NULL UNIQUE,
    policy_name VARCHAR(150) NOT NULL,
    description VARCHAR(500),
    version INT NOT NULL DEFAULT 1,
    status VARCHAR(30) NOT NULL DEFAULT 'PUBLISHED',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    applicable_operations VARCHAR(255) NOT NULL DEFAULT 'ALL',
    low_threshold INT NOT NULL DEFAULT 25,
    medium_threshold INT NOT NULL DEFAULT 50,
    high_threshold INT NOT NULL DEFAULT 75,
    rules_config_json TEXT,
    created_by VARCHAR(150),
    published_by VARCHAR(150),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.2 Individual Risk Assessments
CREATE TABLE IF NOT EXISTS billing_risk_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_id VARCHAR(128) NOT NULL UNIQUE,
    assessment_type VARCHAR(50) NOT NULL,
    subject_type VARCHAR(50) NOT NULL,
    subject_id VARCHAR(128) NOT NULL,
    payment_order_id VARCHAR(128),
    payment_transaction_id BIGINT,
    billing_account_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    risk_score INT NOT NULL,
    risk_category VARCHAR(30) NOT NULL,
    recommended_decision VARCHAR(50) NOT NULL,
    applied_decision VARCHAR(50) NOT NULL,
    assessment_status VARCHAR(30) NOT NULL DEFAULT 'COMPLETED',
    policy_id VARCHAR(128),
    policy_version INT,
    processing_duration_ms BIGINT,
    correlation_id VARCHAR(128),
    client_ip VARCHAR(45),
    safe_summary VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.3 Fine-Grained Risk Signals Contributing to Assessments
CREATE TABLE IF NOT EXISTS billing_risk_signals (
    id BIGSERIAL PRIMARY KEY,
    signal_id VARCHAR(128) NOT NULL UNIQUE,
    assessment_id VARCHAR(128) NOT NULL REFERENCES billing_risk_assessments(assessment_id) ON DELETE CASCADE,
    signal_type VARCHAR(50) NOT NULL,
    signal_code VARCHAR(100) NOT NULL,
    severity VARCHAR(30) NOT NULL,
    score_contribution INT NOT NULL,
    safe_explanation VARCHAR(500) NOT NULL,
    evidence_reference VARCHAR(255),
    detection_timestamp TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.4 Risk Review Cases for Human Investigation
CREATE TABLE IF NOT EXISTS billing_risk_cases (
    id BIGSERIAL PRIMARY KEY,
    case_id VARCHAR(128) NOT NULL UNIQUE,
    assessment_id VARCHAR(128) NOT NULL REFERENCES billing_risk_assessments(assessment_id),
    subject_type VARCHAR(50) NOT NULL,
    subject_id VARCHAR(128) NOT NULL,
    billing_account_id BIGINT,
    company_id BIGINT,
    user_id BIGINT,
    severity VARCHAR(30) NOT NULL DEFAULT 'HIGH',
    status VARCHAR(30) NOT NULL DEFAULT 'OPEN',
    assigned_reviewer VARCHAR(150),
    review_reason VARCHAR(500),
    reviewer_notes TEXT,
    resolution VARCHAR(50),
    resolution_reason VARCHAR(500),
    resolved_by VARCHAR(150),
    resolved_at TIMESTAMP WITHOUT TIME ZONE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^

-- 82.5 Risk Case Decision History & Audit Trail
CREATE TABLE IF NOT EXISTS billing_risk_case_events (
    id BIGSERIAL PRIMARY KEY,
    case_id VARCHAR(128) NOT NULL REFERENCES billing_risk_cases(case_id) ON DELETE CASCADE,
    event_type VARCHAR(50) NOT NULL,
    actor_email VARCHAR(150) NOT NULL,
    actor_role VARCHAR(50),
    previous_status VARCHAR(30),
    new_status VARCHAR(30),
    notes VARCHAR(1000),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
)^^^
```

---

## 2. Indexes

Optimized for fast lookups on subject IDs, billing accounts, reviewer queues, and time windows:
- `idx_risk_policy_status` (`status, enabled`)
- `idx_risk_assess_subject` (`subject_type, subject_id`)
- `idx_risk_assess_acc` (`billing_account_id, created_at DESC`)
- `idx_risk_assess_category` (`risk_category, created_at DESC`)
- `idx_risk_assess_status` (`assessment_status`)
- `idx_risk_assess_created` (`created_at DESC`)
- `idx_risk_sig_assess` (`assessment_id`)
- `idx_risk_sig_code` (`signal_code`)
- `idx_risk_case_status` (`status, severity, created_at DESC`)
- `idx_risk_case_acc` (`billing_account_id`)
- `idx_risk_case_reviewer` (`assigned_reviewer, status`)
- `idx_risk_case_evt_case` (`case_id, created_at DESC`)
