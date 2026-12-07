-- Add optimistic locking for concurrent document generation, storage recovery,
-- and administrative regeneration of the same immutable invoice document.
ALTER TABLE billing_invoice_documents
    ADD COLUMN IF NOT EXISTS version BIGINT NOT NULL DEFAULT 0;
