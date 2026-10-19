-- Migration V61_2: Revenue Metrics, MRR, ARR & Subscription Analytics Snapshots (Module 53)
CREATE TABLE IF NOT EXISTS billing_revenue_snapshots (
    id BIGSERIAL PRIMARY KEY,
    snapshot_date DATE NOT NULL,
    period_type VARCHAR(30) NOT NULL,
    currency VARCHAR(10) NOT NULL,
    mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    arr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    new_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    expansion_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    contraction_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    churned_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    net_new_mrr NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    active_subscriptions_count BIGINT NOT NULL DEFAULT 0,
    active_accounts_count BIGINT NOT NULL DEFAULT 0,
    arpa NUMERIC(19, 2) NOT NULL DEFAULT 0.00,
    data_completeness VARCHAR(20) NOT NULL DEFAULT 'COMPLETE',
    calculation_version VARCHAR(20) NOT NULL DEFAULT 'v1',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_billing_rev_snapshot UNIQUE (snapshot_date, period_type, currency)
);

CREATE INDEX IF NOT EXISTS idx_billing_rev_snapshot_date
    ON billing_revenue_snapshots (snapshot_date, period_type);

CREATE INDEX IF NOT EXISTS idx_billing_rev_snapshot_curr
    ON billing_revenue_snapshots (currency);
