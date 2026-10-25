-- ============================================================
-- V70_1: PAYMENTS, INVOICES, AND FINANCIAL RECONCILIATION HARDENING (MODULE 29)
-- ============================================================

-- Ensure Payment Transaction Indexing and Columns
CREATE INDEX IF NOT EXISTS idx_tx_provider_order ON billing_payment_transactions (provider_order_id);
CREATE INDEX IF NOT EXISTS idx_tx_provider_payment ON billing_payment_transactions (provider_payment_id);
CREATE INDEX IF NOT EXISTS idx_tx_status ON billing_payment_transactions (status);
CREATE INDEX IF NOT EXISTS idx_tx_billing_account ON billing_payment_transactions (billing_account_id);
CREATE INDEX IF NOT EXISTS idx_tx_customer ON billing_payment_transactions (customer_type, customer_id);
CREATE INDEX IF NOT EXISTS idx_tx_idempotency ON billing_payment_transactions (idempotency_key);
CREATE INDEX IF NOT EXISTS idx_tx_created ON billing_payment_transactions (created_at DESC);

-- Ensure Invoices Immutability and Performance Indexing
CREATE INDEX IF NOT EXISTS idx_invoice_no ON billing_invoices (invoice_number);
CREATE INDEX IF NOT EXISTS idx_invoice_tx ON billing_invoices (transaction_id);
CREATE INDEX IF NOT EXISTS idx_invoice_account ON billing_invoices (billing_account_id);
CREATE INDEX IF NOT EXISTS idx_invoice_status ON billing_invoices (status, payment_status);
CREATE INDEX IF NOT EXISTS idx_invoice_date ON billing_invoices (invoice_date DESC);

-- Ensure Webhook Ingestion Event Deduplication
CREATE INDEX IF NOT EXISTS idx_webhook_provider_event ON billing_webhook_events (provider, provider_event_id);
CREATE INDEX IF NOT EXISTS idx_webhook_status ON billing_webhook_events (status);
CREATE INDEX IF NOT EXISTS idx_webhook_created ON billing_webhook_events (created_at DESC);

-- Ensure Reconciliation Exception Queue Indexing
CREATE INDEX IF NOT EXISTS idx_rec_runs_status ON billing_reconciliation_runs (status, start_time DESC);
CREATE INDEX IF NOT EXISTS idx_rec_disc_category ON billing_reconciliation_discrepancies (category, status);
