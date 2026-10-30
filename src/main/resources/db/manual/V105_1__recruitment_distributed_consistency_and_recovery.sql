-- V105_1__recruitment_distributed_consistency_and_recovery.sql
-- Module 31: Recruitment Distributed Consistency, Compensation & Recovery

-- 1. Auditable Reconciliation Event Logs Table
CREATE TABLE IF NOT EXISTS recruitment_reconciliation_logs (
    id BIGSERIAL PRIMARY KEY,
    reconciliation_type VARCHAR(100) NOT NULL,
    entity_type VARCHAR(100) NOT NULL,
    entity_id BIGINT NOT NULL,
    company_id BIGINT NOT NULL,
    status VARCHAR(40) NOT NULL,
    discrepancy_details TEXT,
    action_taken VARCHAR(100),
    operator VARCHAR(150),
    reconciled_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 2. Indexes for fast operational auditing and telemetry
CREATE INDEX IF NOT EXISTS idx_rrl_company_type
    ON recruitment_reconciliation_logs (company_id, reconciliation_type);

CREATE INDEX IF NOT EXISTS idx_rrl_status_time
    ON recruitment_reconciliation_logs (status, reconciled_at);

CREATE INDEX IF NOT EXISTS idx_rrl_entity
    ON recruitment_reconciliation_logs (entity_type, entity_id);

