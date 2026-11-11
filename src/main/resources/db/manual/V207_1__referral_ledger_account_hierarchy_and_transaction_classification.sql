-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 47: Ledger Account Hierarchy & Financial Transaction Classification
-- Script: V207_1__referral_ledger_account_hierarchy_and_transaction_classification.sql
-- =============================================================================

-- 1. REFERRAL LEDGER ACCOUNTS
CREATE TABLE IF NOT EXISTS referral_ledger_accounts (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT,
    account_code VARCHAR(64) NOT NULL,
    account_name VARCHAR(128) NOT NULL,
    account_type VARCHAR(32) NOT NULL,
    account_subtype VARCHAR(64),
    parent_account_id BIGINT,
    account_path VARCHAR(255) NOT NULL DEFAULT '/',
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    is_posting_allowed BOOLEAN NOT NULL DEFAULT TRUE,
    is_system_account BOOLEAN NOT NULL DEFAULT FALSE,
    description VARCHAR(512),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT fk_ref_ledger_acct_parent FOREIGN KEY (parent_account_id) REFERENCES referral_ledger_accounts(id),
    CONSTRAINT chk_ref_ledger_acct_type CHECK (account_type IN ('ASSET', 'LIABILITY', 'EQUITY', 'REVENUE', 'EXPENSE')),
    CONSTRAINT chk_ref_ledger_acct_status CHECK (status IN ('ACTIVE', 'INACTIVE', 'CLOSED'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_ref_ledger_acct_code_comp 
ON referral_ledger_accounts(COALESCE(company_id, 0), account_code);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_acct_comp ON referral_ledger_accounts(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_acct_type ON referral_ledger_accounts(account_type);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_acct_parent ON referral_ledger_accounts(parent_account_id);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_acct_status ON referral_ledger_accounts(status);
CREATE INDEX IF NOT EXISTS idx_ref_ledger_acct_path ON referral_ledger_accounts(account_path);

-- 2. REFERRAL FINANCIAL TRANSACTION CLASSIFICATIONS
CREATE TABLE IF NOT EXISTS referral_financial_transaction_classifications (
    id BIGSERIAL PRIMARY KEY,
    classification_code VARCHAR(64) NOT NULL,
    name VARCHAR(128) NOT NULL,
    description TEXT,
    source_module VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_ref_fin_txn_cls_code UNIQUE (classification_code),
    CONSTRAINT chk_ref_fin_txn_cls_status CHECK (status IN ('ACTIVE', 'INACTIVE'))
);

CREATE INDEX IF NOT EXISTS idx_ref_fin_txn_cls_mod ON referral_financial_transaction_classifications(source_module);
CREATE INDEX IF NOT EXISTS idx_ref_fin_txn_cls_status ON referral_financial_transaction_classifications(status);

-- 3. REFERRAL LEDGER ACCOUNT MAPPINGS
CREATE TABLE IF NOT EXISTS referral_ledger_account_mappings (
    id BIGSERIAL PRIMARY KEY,
    classification_code VARCHAR(64) NOT NULL,
    company_id BIGINT,
    version_number INTEGER NOT NULL DEFAULT 1,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    effective_from TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    effective_until TIMESTAMP WITHOUT TIME ZONE,
    debit_account_code VARCHAR(64) NOT NULL,
    credit_account_code VARCHAR(64) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'USD',
    description VARCHAR(512),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_ref_ledger_map_status CHECK (status IN ('DRAFT', 'ACTIVE', 'RETIRED'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_ref_ledger_acct_map 
ON referral_ledger_account_mappings(classification_code, COALESCE(company_id, 0), version_number);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_map_lookup 
ON referral_ledger_account_mappings(classification_code, company_id, status);

CREATE INDEX IF NOT EXISTS idx_ref_ledger_map_dates 
ON referral_ledger_account_mappings(effective_from, effective_until);

-- 4. SEED STANDARD CHART OF ACCOUNTS (Platform Defaults)
INSERT INTO referral_ledger_accounts (company_id, account_code, account_name, account_type, account_subtype, parent_account_id, account_path, currency, status, is_posting_allowed, is_system_account, description)
VALUES 
(NULL, '1000-ASSETS', 'Assets Group', 'ASSET', 'ROOT', NULL, '/1000/', 'USD', 'ACTIVE', FALSE, TRUE, 'Top-level asset grouping account'),
(NULL, '1010-CASH-ESCROW', 'Cash & Escrow Clearing Account', 'ASSET', 'CURRENT_ASSET', 1, '/1000/1010/', 'USD', 'ACTIVE', TRUE, TRUE, 'Cash and escrow funds in clearing'),
(NULL, '2000-LIABILITIES', 'Liabilities Group', 'LIABILITY', 'ROOT', NULL, '/2000/', 'USD', 'ACTIVE', FALSE, TRUE, 'Top-level liability grouping account'),
(NULL, '2010-COMPANY-REFERRAL-FUNDS', 'Company Referral Funds Liability', 'LIABILITY', 'CURRENT_LIABILITY', 3, '/2000/2010/', 'USD', 'ACTIVE', TRUE, TRUE, 'Available funded balance obligation to company'),
(NULL, '2020-REWARD-PAYABLE', 'Referral Reward Payable', 'LIABILITY', 'CURRENT_LIABILITY', 3, '/2000/2020/', 'USD', 'ACTIVE', TRUE, TRUE, 'Payable obligation to referrer or candidate'),
(NULL, '2030-WITHHOLDING-TAX-PAYABLE', 'Tax Withholding Payable', 'LIABILITY', 'CURRENT_LIABILITY', 3, '/2000/2030/', 'USD', 'ACTIVE', TRUE, TRUE, 'Statutory withholding tax payable to authorities'),
(NULL, '4000-REVENUES', 'Revenues Group', 'REVENUE', 'ROOT', NULL, '/4000/', 'USD', 'ACTIVE', FALSE, TRUE, 'Top-level revenue grouping account'),
(NULL, '4010-COMMISSION-REVENUE', 'Platform Commission Revenue', 'REVENUE', 'OPERATING_REVENUE', 7, '/4000/4010/', 'USD', 'ACTIVE', TRUE, TRUE, 'Platform fees and commission earned on bounties'),
(NULL, '5000-EXPENSES', 'Expenses Group', 'EXPENSE', 'ROOT', NULL, '/5000/', 'USD', 'ACTIVE', FALSE, TRUE, 'Top-level expense grouping account'),
(NULL, '5010-REFERRAL-BOUNTY-EXPENSE', 'Referral Bounty Expense', 'EXPENSE', 'DIRECT_EXPENSE', 9, '/5000/5010/', 'USD', 'ACTIVE', TRUE, TRUE, 'Direct bounty expense recognized')
ON CONFLICT DO NOTHING;

-- 5. SEED TRANSACTION CLASSIFICATIONS
INSERT INTO referral_financial_transaction_classifications (classification_code, name, description, source_module, status)
VALUES 
('COMPANY_FUNDING_DEPOSIT', 'Company Funding Deposit', 'Inbound deposit of company referral funding', 'REFERRAL_FUNDING', 'ACTIVE'),
('REFERRAL_REWARD_SETTLEMENT', 'Referral Reward Settlement', 'Clearance and recognition of payable referral reward', 'REWARD_CLASSIFICATION', 'ACTIVE'),
('TAX_WITHHOLDING_RECOGNITION', 'Tax Withholding Recognition', 'Statutory withholding tax obligation recognized on reward', 'REWARD_WITHHOLDING', 'ACTIVE'),
('PLATFORM_FEE_RECOGNITION', 'Platform Fee Recognition', 'Platform commission and service fees recognized', 'REWARD_CLASSIFICATION', 'ACTIVE'),
('CAMPAIGN_BUDGET_RECOVERY', 'Campaign Budget Recovery', 'Recovery of unused campaign reservations back to company pool', 'CAMPAIGN_BUDGET', 'ACTIVE'),
('MANUAL_LEDGER_ADJUSTMENT', 'Manual Ledger Adjustment', 'Controlled financial adjustment performed by financial administrator', 'MANUAL_ADJUSTMENT', 'ACTIVE')
ON CONFLICT (classification_code) DO NOTHING;

-- 6. SEED PLATFORM ACCOUNT MAPPINGS (Version 1)
INSERT INTO referral_ledger_account_mappings (classification_code, company_id, version_number, status, effective_from, debit_account_code, credit_account_code, currency, description)
VALUES 
('COMPANY_FUNDING_DEPOSIT', NULL, 1, 'ACTIVE', NOW(), '1010-CASH-ESCROW', '2010-COMPANY-REFERRAL-FUNDS', 'USD', 'Default funding deposit mapping'),
('REFERRAL_REWARD_SETTLEMENT', NULL, 1, 'ACTIVE', NOW(), '2010-COMPANY-REFERRAL-FUNDS', '2020-REWARD-PAYABLE', 'USD', 'Default net reward payable settlement mapping'),
('TAX_WITHHOLDING_RECOGNITION', NULL, 1, 'ACTIVE', NOW(), '2010-COMPANY-REFERRAL-FUNDS', '2030-WITHHOLDING-TAX-PAYABLE', 'USD', 'Default tax withholding mapping'),
('PLATFORM_FEE_RECOGNITION', NULL, 1, 'ACTIVE', NOW(), '2010-COMPANY-REFERRAL-FUNDS', '4010-COMMISSION-REVENUE', 'USD', 'Default platform commission mapping')
ON CONFLICT DO NOTHING;

-- 7. REGISTER IN REFERRAL SCHEMA MIGRATIONS REGISTRY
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
    45,
    47,
    'V207_1',
    'Referral Ledger Account Hierarchy and Transaction Classification',
    'system_migration',
    NOW(),
    NOW(),
    MD5('V207_1_referral_ledger_account_hierarchy_and_transaction_classification')
) ON CONFLICT (version) DO NOTHING;

