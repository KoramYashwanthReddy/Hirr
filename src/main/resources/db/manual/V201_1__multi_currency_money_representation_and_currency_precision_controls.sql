-- ==============================================================================
-- HIRRAPP MODULE 41: MULTI-CURRENCY MONEY REPRESENTATION & CURRENCY PRECISION CONTROLS
-- Phase 5: Enterprise Bounty Economics & Campaign Budgets
-- ==============================================================================

-- 1. Supported Currencies Registry Table
CREATE TABLE IF NOT EXISTS referral_supported_currencies (
    currency_code VARCHAR(3) PRIMARY KEY,
    currency_name VARCHAR(100) NOT NULL,
    currency_symbol VARCHAR(10) NOT NULL,
    minor_unit_precision INT NOT NULL,
    is_operational BOOLEAN NOT NULL DEFAULT TRUE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_rsc_code CHECK (LENGTH(currency_code) = 3),
    CONSTRAINT chk_rsc_precision CHECK (minor_unit_precision >= 0 AND minor_unit_precision <= 4)
);

CREATE INDEX IF NOT EXISTS idx_rsc_operational ON referral_supported_currencies (is_operational, is_active);

-- Seed standard global currencies
INSERT INTO referral_supported_currencies (currency_code, currency_name, currency_symbol, minor_unit_precision, is_operational, is_active)
VALUES
    ('USD', 'United States Dollar', '$', 2, TRUE, TRUE),
    ('EUR', 'Euro', '€', 2, TRUE, TRUE),
    ('GBP', 'British Pound Sterling', '£', 2, TRUE, TRUE),
    ('INR', 'Indian Rupee', '₹', 2, TRUE, TRUE),
    ('JPY', 'Japanese Yen', '¥', 0, TRUE, TRUE),
    ('KWD', 'Kuwaiti Dinar', 'KD', 3, TRUE, TRUE),
    ('CAD', 'Canadian Dollar', 'CA$', 2, TRUE, TRUE),
    ('AUD', 'Australian Dollar', 'A$', 2, TRUE, TRUE),
    ('SGD', 'Singapore Dollar', 'S$', 2, TRUE, TRUE),
    ('BHD', 'Bahraini Dinar', 'BD', 3, TRUE, TRUE),
    ('OMR', 'Omani Rial', 'OMR', 3, TRUE, TRUE),
    ('KRW', 'South Korean Won', '₩', 0, TRUE, TRUE)
ON CONFLICT (currency_code) DO UPDATE SET
    currency_name = EXCLUDED.currency_name,
    currency_symbol = EXCLUDED.currency_symbol,
    minor_unit_precision = EXCLUDED.minor_unit_precision,
    is_operational = EXCLUDED.is_operational,
    is_active = EXCLUDED.is_active,
    updated_at = NOW();

-- 2. Currency Precision & Configuration Audit Logs Table
CREATE TABLE IF NOT EXISTS referral_currency_audit_logs (
    id BIGSERIAL PRIMARY KEY,
    currency_code VARCHAR(3) NOT NULL,
    action_type VARCHAR(64) NOT NULL,
    performed_by VARCHAR(128) NOT NULL,
    details_json JSONB,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_rcal_currency ON referral_currency_audit_logs (currency_code);
CREATE INDEX IF NOT EXISTS idx_rcal_action ON referral_currency_audit_logs (action_type);

-- 3. Catalog Registration in referral_schema_migrations
INSERT INTO referral_schema_migrations (version_rank, script_name, module_number, checksum, description, installed_on)
VALUES (
    39,
    'V201_1__multi_currency_money_representation_and_currency_precision_controls.sql',
    41,
    'SHA256-M41-MULTI-CURRENCY-MONEY-PRECISION-CONTROLS',
    'Module 41: Multi-Currency Money Representation & Currency Precision Controls',
    CURRENT_TIMESTAMP
)
ON CONFLICT (version_rank) DO UPDATE SET
    script_name = EXCLUDED.script_name,
    module_number = EXCLUDED.module_number,
    description = EXCLUDED.description,
    installed_on = EXCLUDED.installed_on;

