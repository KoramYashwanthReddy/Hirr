-- =========================================================================
-- Migration V61_3: Billing Retention, Churn & Cohort Analytics Snapshots
-- Module 54: Churn, Retention, Renewal & Cohort Analytics Engine
-- =========================================================================

CREATE TABLE IF NOT EXISTS billing_retention_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_date DATE NOT NULL,
    period_type VARCHAR(30) NOT NULL,
    cohort_type VARCHAR(30) NOT NULL,
    customer_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    subscription_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    customer_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    subscription_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    gross_revenue_churn_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    net_revenue_retention_rate NUMERIC(7, 4) NOT NULL DEFAULT 100.0000,
    renewal_success_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    trial_conversion_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    reactivation_rate NUMERIC(7, 4) NOT NULL DEFAULT 0.0000,
    churned_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    total_starting_customers BIGINT NOT NULL DEFAULT 0,
    total_lost_customers BIGINT NOT NULL DEFAULT 0,
    total_renewals_due BIGINT NOT NULL DEFAULT 0,
    total_renewals_succeeded BIGINT NOT NULL DEFAULT 0,
    total_renewals_failed BIGINT NOT NULL DEFAULT 0,
    data_completeness VARCHAR(20) NOT NULL DEFAULT 'COMPLETE',
    calculation_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_billing_retention_snapshot UNIQUE (snapshot_date, period_type, cohort_type)
);

CREATE INDEX IF NOT EXISTS idx_billing_ret_snapshot_date 
    ON billing_retention_snapshots (snapshot_date, period_type);

CREATE INDEX IF NOT EXISTS idx_billing_ret_snapshot_cohort 
    ON billing_retention_snapshots (cohort_type);
