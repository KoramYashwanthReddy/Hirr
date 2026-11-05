-- ==============================================================================
-- HIRRAPP BILLING DOMAIN MIGRATION: MODULE 10
-- File: V143_1__financial_ledger_allocations_and_invoicing_hardening.sql
-- Description: Financial Recordkeeping, Payment-to-Invoice Allocation,
--              Credit Note References, and Immutability Constraints.
-- ==============================================================================

-- 1. Create Payment-to-Invoice Allocations Table
CREATE TABLE IF NOT EXISTS billing_payment_allocations (
    id BIGSERIAL PRIMARY KEY,
    allocation_reference VARCHAR(100) NOT NULL UNIQUE,
    transaction_id BIGINT NOT NULL,
    invoice_id BIGINT NOT NULL,
    billing_account_id BIGINT,
    allocated_amount NUMERIC(12, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    idempotency_key VARCHAR(150) UNIQUE,
    allocated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    allocated_by VARCHAR(150) NOT NULL DEFAULT 'SYSTEM',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_alloc_tx FOREIGN KEY (transaction_id) 
        REFERENCES billing_payment_transactions(id) ON DELETE RESTRICT,
    CONSTRAINT fk_alloc_inv FOREIGN KEY (invoice_id) 
        REFERENCES billing_invoices(id) ON DELETE RESTRICT,
    CONSTRAINT fk_alloc_account FOREIGN KEY (billing_account_id) 
        REFERENCES billing_accounts(id) ON DELETE SET NULL,
    CONSTRAINT chk_alloc_amount_positive CHECK (allocated_amount > 0)
);

-- Performance and Query Acceleration Indexes
CREATE INDEX IF NOT EXISTS idx_alloc_tx ON billing_payment_allocations (transaction_id);
CREATE INDEX IF NOT EXISTS idx_alloc_inv ON billing_payment_allocations (invoice_id);
CREATE INDEX IF NOT EXISTS idx_alloc_account ON billing_payment_allocations (billing_account_id);
CREATE INDEX IF NOT EXISTS idx_alloc_created ON billing_payment_allocations (created_at DESC);

-- 2. Ensure Index on Corrected Invoice Reference for Credit Notes
CREATE INDEX IF NOT EXISTS idx_invoice_corrected_ref ON billing_invoices (corrected_invoice_id);
CREATE INDEX IF NOT EXISTS idx_invoice_correction_type ON billing_invoices (correction_type);

