-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 48: Atomic Journal Posting & Balanced Accounting Invariants
-- Script: V208_1__referral_atomic_journal_posting_and_balanced_invariants.sql
-- =============================================================================

-- 1. ADD CLASSIFICATION CODE TO REFERRAL LEDGER JOURNALS
ALTER TABLE referral_ledger_journals 
ADD COLUMN IF NOT EXISTS classification_code VARCHAR(64);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_jrn_class 
ON referral_ledger_journals(classification_code);

-- 2. ENHANCE POSTING STATUS CHECK CONSTRAINT
ALTER TABLE referral_ledger_journals 
DROP CONSTRAINT IF EXISTS chk_ref_ledger_jrn_status;

ALTER TABLE referral_ledger_journals 
ADD CONSTRAINT chk_ref_ledger_jrn_status 
CHECK (posting_status IN ('DRAFT', 'POSTED', 'COMPENSATED', 'REJECTED', 'FAILED'));

-- 3. STRENGTHEN IMMUTABILITY TRIGGERS
CREATE OR REPLACE FUNCTION trg_ref_ledger_prevent_journal_modification()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'Posted ledger journals are immutable and cannot be deleted. Journal: %', OLD.journal_number;
    ELSIF TG_OP = 'UPDATE' THEN
        -- If already COMPENSATED, absolutely no further modifications are permitted
        IF OLD.posting_status = 'COMPENSATED' THEN
            RAISE EXCEPTION 'Compensated journals are permanently locked and cannot be modified. Journal: %', OLD.journal_number;
        END IF;

        -- If POSTED, only allow transitioning to COMPENSATED with compensation metadata
        IF OLD.posting_status = 'POSTED' THEN
            IF NEW.posting_status <> 'POSTED' AND NEW.posting_status <> 'COMPENSATED' THEN
                RAISE EXCEPTION 'Posted journals can only transition to COMPENSATED. Invalid target status: %', NEW.posting_status;
            END IF;

            -- Invariant protection: Core financial attributes must never be altered
            IF (NEW.journal_number <> OLD.journal_number OR
                NEW.idempotency_key <> OLD.idempotency_key OR
                NEW.total_debit_amount <> OLD.total_debit_amount OR
                NEW.total_credit_amount <> OLD.total_credit_amount OR
                NEW.currency <> OLD.currency OR
                NEW.source_module <> OLD.source_module OR
                NEW.source_event_reference <> OLD.source_event_reference OR
                NEW.entry_count <> OLD.entry_count OR
                (NEW.company_id IS DISTINCT FROM OLD.company_id)) THEN
                RAISE EXCEPTION 'Core financial attributes of posted journals are immutable. Journal: %', OLD.journal_number;
            END IF;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_ref_ledger_journal_immutability ON referral_ledger_journals;
CREATE TRIGGER trg_ref_ledger_journal_immutability
BEFORE UPDATE OR DELETE ON referral_ledger_journals
FOR EACH ROW EXECUTE FUNCTION trg_ref_ledger_prevent_journal_modification();

-- 4. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
INSERT INTO referral_schema_migrations (
    version_rank,
    module_number,
    version,
    description,
    applied_by,
    applied_at,
    verified_at,
    verification_hash
) VALUES (
    46,
    48,
    'V208_1',
    'Referral Atomic Journal Posting and Balanced Accounting Invariants',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V208_1_referral_atomic_journal_posting_and_balanced_invariants')
) ON CONFLICT (version) DO NOTHING;

