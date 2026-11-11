-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 46: Immutable Double-Entry Financial Ledger
-- Script: V206_1__referral_immutable_double_entry_financial_ledger.sql
-- =============================================================================

-- 1. REFERRAL LEDGER JOURNALS
CREATE TABLE IF NOT EXISTS referral_ledger_journals (
    id BIGSERIAL PRIMARY KEY,
    journal_number VARCHAR(64) NOT NULL,
    company_id BIGINT,
    posting_status VARCHAR(32) NOT NULL DEFAULT 'POSTED',
    source_module VARCHAR(64) NOT NULL,
    source_event_reference VARCHAR(128) NOT NULL,
    idempotency_key VARCHAR(128) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    total_debit_amount NUMERIC(18, 4) NOT NULL,
    total_credit_amount NUMERIC(18, 4) NOT NULL,
    entry_count INTEGER NOT NULL,
    description VARCHAR(512),
    reversal_of_journal_id BIGINT,
    reversed_by_journal_id BIGINT,
    compensation_reason TEXT,
    posted_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    posted_by_user_id BIGINT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_ledger_jrn_number UNIQUE (journal_number),
    CONSTRAINT uk_ref_ledger_jrn_idemp UNIQUE (idempotency_key),
    CONSTRAINT fk_ref_ledger_jrn_rev_of FOREIGN KEY (reversal_of_journal_id) REFERENCES referral_ledger_journals(id),
    CONSTRAINT fk_ref_ledger_jrn_rev_by FOREIGN KEY (reversed_by_journal_id) REFERENCES referral_ledger_journals(id),
    CONSTRAINT chk_ref_ledger_jrn_status CHECK (posting_status IN ('POSTED', 'COMPENSATED', 'FAILED')),
    CONSTRAINT chk_ref_ledger_jrn_balance CHECK (total_debit_amount = total_credit_amount),
    CONSTRAINT chk_ref_ledger_jrn_entries CHECK (entry_count >= 2),
    CONSTRAINT chk_ref_ledger_jrn_positive CHECK (total_debit_amount > 0 AND total_credit_amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_jrn_comp ON referral_ledger_journals(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_jrn_status ON referral_ledger_journals(posting_status);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_jrn_src ON referral_ledger_journals(source_module, source_event_reference);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_jrn_curr ON referral_ledger_journals(currency);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_jrn_posted_at ON referral_ledger_journals(posted_at);

-- 2. REFERRAL LEDGER ENTRIES
CREATE TABLE IF NOT EXISTS referral_ledger_entries (
    id BIGSERIAL PRIMARY KEY,
    journal_id BIGINT NOT NULL,
    entry_sequence INTEGER NOT NULL,
    account_code VARCHAR(64) NOT NULL,
    account_name VARCHAR(128) NOT NULL,
    direction VARCHAR(16) NOT NULL,
    amount NUMERIC(18, 4) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    company_id BIGINT,
    memo VARCHAR(255),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_ref_ledger_entry_jrn FOREIGN KEY (journal_id) REFERENCES referral_ledger_journals(id) ON DELETE RESTRICT,
    CONSTRAINT uk_ref_ledger_entry_seq UNIQUE (journal_id, entry_sequence),
    CONSTRAINT chk_ref_ledger_entry_dir CHECK (direction IN ('DEBIT', 'CREDIT')),
    CONSTRAINT chk_ref_ledger_entry_amt CHECK (amount > 0)
);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_entry_jrn ON referral_ledger_entries(journal_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_entry_acct ON referral_ledger_entries(account_code, currency);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_entry_comp ON referral_ledger_entries(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_entry_dir ON referral_ledger_entries(direction);

-- 3. REFERRAL LEDGER AUDIT LOGS
CREATE TABLE IF NOT EXISTS referral_ledger_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    event_type VARCHAR(64) NOT NULL,
    target_type VARCHAR(64) NOT NULL,
    target_reference VARCHAR(128) NOT NULL,
    journal_id BIGINT,
    actor_user_id BIGINT,
    details TEXT,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_audit_comp ON referral_ledger_audit_logs(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_audit_event ON referral_ledger_audit_logs(event_type);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_audit_ref ON referral_ledger_audit_logs(target_reference);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_audit_time ON referral_ledger_audit_logs(created_at);

-- 4. DATABASE IMMUTABILITY TRIGGERS
CREATE OR REPLACE FUNCTION trg_ref_ledger_prevent_journal_modification()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'Posted ledger journals are immutable and cannot be deleted. Journal: %', OLD.journal_number;
    ELSIF TG_OP = 'UPDATE' THEN
        -- Only permit updating reversed_by_journal_id, compensation_reason, posting_status (to COMPENSATED), and updated_at
        IF (NEW.journal_number <> OLD.journal_number OR
            NEW.idempotency_key <> OLD.idempotency_key OR
            NEW.total_debit_amount <> OLD.total_debit_amount OR
            NEW.total_credit_amount <> OLD.total_credit_amount OR
            NEW.currency <> OLD.currency OR
            NEW.source_module <> OLD.source_module OR
            NEW.source_event_reference <> OLD.source_event_reference OR
            (NEW.company_id IS DISTINCT FROM OLD.company_id)) THEN
            RAISE EXCEPTION 'Core financial attributes of posted journals are immutable. Journal: %', OLD.journal_number;
        END IF;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_ref_ledger_journal_immutability ON referral_ledger_journals;
CREATE TRIGGER trg_ref_ledger_journal_immutability
BEFORE UPDATE OR DELETE ON referral_ledger_journals
FOR EACH ROW EXECUTE FUNCTION trg_ref_ledger_prevent_journal_modification();

CREATE OR REPLACE FUNCTION trg_ref_ledger_prevent_entry_modification()
RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        RAISE EXCEPTION 'Ledger entries are strictly immutable and cannot be deleted. Entry ID: %', OLD.id;
    ELSIF TG_OP = 'UPDATE' THEN
        RAISE EXCEPTION 'Ledger entries are strictly immutable and cannot be modified. Entry ID: %', OLD.id;
    END IF;
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_ref_ledger_entry_immutability ON referral_ledger_entries;
CREATE TRIGGER trg_ref_ledger_entry_immutability
BEFORE UPDATE OR DELETE ON referral_ledger_entries
FOR EACH ROW EXECUTE FUNCTION trg_ref_ledger_prevent_entry_modification();

-- 5. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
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
    44,
    46,
    'V206_1',
    'Referral Immutable Double-Entry Financial Ledger',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V206_1_referral_immutable_double_entry_financial_ledger')
) ON CONFLICT (version) DO NOTHING;

