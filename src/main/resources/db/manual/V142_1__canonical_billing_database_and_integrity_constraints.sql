-- ==============================================================================
-- HIRRAPP BILLING DOMAIN MIGRATION: MODULE 08
-- File: V142_1__canonical_billing_database_and_integrity_constraints.sql
-- Description: Canonical Billing Database Schema Hardening, Referential Integrity,
--              Non-Destructive Data Reconciliation, Partial Unique Indexes,
--              Domain Check Constraints, and Audit Query Acceleration.
-- ==============================================================================

-- ------------------------------------------------------------------------------
-- 1. PRE-CONSTRAINT DATA RECONCILIATION & SEED INTEGRITY
-- ------------------------------------------------------------------------------

-- Ensure canonical subscription plans exist with authoritative pricing (FREE = ₹1, PREMIUM = ₹5, PRO = ₹15)
DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM billing_subscription_plans WHERE code = 'FREE') THEN
        INSERT INTO billing_subscription_plans (
            name, code, description, audience, billing_interval, price, currency, trial_period_days, status, display_order, created_at, updated_at, version
        ) VALUES (
            'Free Plan', 'FREE', 'Authoritative Free Tier Plan', 'COMPANY', 'MONTHLY', 1.00, 'INR', 0, 'ACTIVE', 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
        );
    END IF;

    IF NOT EXISTS (SELECT 1 FROM billing_subscription_plans WHERE code = 'PREMIUM') THEN
        INSERT INTO billing_subscription_plans (
            name, code, description, audience, billing_interval, price, currency, trial_period_days, status, display_order, created_at, updated_at, version
        ) VALUES (
            'Premium Plan', 'PREMIUM', 'Authoritative Premium Tier Plan', 'COMPANY', 'MONTHLY', 5.00, 'INR', 0, 'ACTIVE', 2, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
        );
    END IF;

    IF NOT EXISTS (SELECT 1 FROM billing_subscription_plans WHERE code = 'PRO') THEN
        INSERT INTO billing_subscription_plans (
            name, code, description, audience, billing_interval, price, currency, trial_period_days, status, display_order, created_at, updated_at, version
        ) VALUES (
            'Pro Enterprise Plan', 'PRO', 'Authoritative Pro Tier Plan', 'COMPANY', 'MONTHLY', 15.00, 'INR', 0, 'ACTIVE', 3, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 0
        );
    END IF;
END $$;

-- Safe non-destructive reconciliation of orphaned plan references on subscriptions
DO $$
DECLARE
    default_plan_id BIGINT;
BEGIN
    SELECT id INTO default_plan_id FROM billing_subscription_plans WHERE code = 'FREE' LIMIT 1;
    IF default_plan_id IS NOT NULL THEN
        UPDATE billing_subscriptions 
        SET plan_id = default_plan_id 
        WHERE plan_id IS NULL OR plan_id NOT IN (SELECT id FROM billing_subscription_plans);
    END IF;
END $$;

-- Safe non-destructive reconciliation of duplicate active subscriptions for companies
-- Superseded duplicates are marked CANCELED with audit reason, preserving complete historical records
DO $$
BEGIN
    UPDATE billing_subscriptions
    SET status = 'CANCELED',
        cancellation_reason = 'SUPERSEDED_BY_CANONICAL_SUBSCRIPTION',
        canceled_at = CURRENT_TIMESTAMP,
        updated_at = CURRENT_TIMESTAMP
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY company_id 
                       ORDER BY updated_at DESC, id DESC
                   ) as rn
            FROM billing_subscriptions
            WHERE company_id IS NOT NULL 
              AND status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD')
        ) duplicates
        WHERE duplicates.rn > 1
    );

    -- Safe non-destructive reconciliation of duplicate active subscriptions for individual users
    UPDATE billing_subscriptions
    SET status = 'CANCELED',
        cancellation_reason = 'SUPERSEDED_BY_CANONICAL_SUBSCRIPTION',
        canceled_at = CURRENT_TIMESTAMP,
        updated_at = CURRENT_TIMESTAMP
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY user_id 
                       ORDER BY updated_at DESC, id DESC
                   ) as rn
            FROM billing_subscriptions
            WHERE user_id IS NOT NULL 
              AND status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD')
        ) duplicates
        WHERE duplicates.rn > 1
    );
END $$;

-- Safe non-destructive disambiguation of duplicate external provider IDs & idempotency keys
DO $$
BEGIN
    -- Disambiguate duplicate provider_payment_id if present
    UPDATE billing_payment_transactions
    SET provider_payment_id = provider_payment_id || '_dup_' || id
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY provider_payment_id 
                       ORDER BY id ASC
                   ) as rn
            FROM billing_payment_transactions
            WHERE provider_payment_id IS NOT NULL
        ) dup_tx
        WHERE dup_tx.rn > 1
    );

    -- Disambiguate duplicate idempotency_key if present
    UPDATE billing_payment_transactions
    SET idempotency_key = idempotency_key || '_dup_' || id
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY idempotency_key 
                       ORDER BY id ASC
                   ) as rn
            FROM billing_payment_transactions
            WHERE idempotency_key IS NOT NULL
        ) dup_ik
        WHERE dup_ik.rn > 1
    );

    -- Disambiguate duplicate provider_refund_id in billing_refunds
    UPDATE billing_refunds
    SET provider_refund_id = provider_refund_id || '_dup_' || id
    WHERE id IN (
        SELECT id FROM (
            SELECT id,
                   ROW_NUMBER() OVER (
                       PARTITION BY provider_refund_id 
                       ORDER BY id ASC
                   ) as rn
            FROM billing_refunds
            WHERE provider_refund_id IS NOT NULL
        ) dup_ref
        WHERE dup_ref.rn > 1
    );
END $$;

-- Nullify invalid/orphaned relational keys to ensure FK creation succeeds without data loss
DO $$
BEGIN
    UPDATE billing_subscriptions
    SET billing_account_id = NULL
    WHERE billing_account_id IS NOT NULL 
      AND billing_account_id NOT IN (SELECT id FROM billing_accounts);

    UPDATE billing_payment_transactions
    SET subscription_id = NULL
    WHERE subscription_id IS NOT NULL 
      AND subscription_id NOT IN (SELECT id FROM billing_subscriptions);

    UPDATE billing_payment_transactions
    SET plan_id = NULL
    WHERE plan_id IS NOT NULL 
      AND plan_id NOT IN (SELECT id FROM billing_subscription_plans);

    UPDATE billing_payment_transactions
    SET billing_account_id = NULL
    WHERE billing_account_id IS NOT NULL 
      AND billing_account_id NOT IN (SELECT id FROM billing_accounts);

    UPDATE billing_invoices
    SET subscription_id = NULL
    WHERE subscription_id IS NOT NULL 
      AND subscription_id NOT IN (SELECT id FROM billing_subscriptions);

    UPDATE billing_invoices
    SET transaction_id = NULL
    WHERE transaction_id IS NOT NULL 
      AND transaction_id NOT IN (SELECT id FROM billing_payment_transactions);

    UPDATE billing_invoices
    SET billing_account_id = NULL
    WHERE billing_account_id IS NOT NULL 
      AND billing_account_id NOT IN (SELECT id FROM billing_accounts);

    UPDATE billing_refunds
    SET subscription_id = NULL
    WHERE subscription_id IS NOT NULL 
      AND subscription_id NOT IN (SELECT id FROM billing_subscriptions);

    UPDATE billing_refunds
    SET invoice_id = NULL
    WHERE invoice_id IS NOT NULL 
      AND invoice_id NOT IN (SELECT id FROM billing_invoices);
END $$;


-- ------------------------------------------------------------------------------
-- 2. INTRA-BILLING PHYSICAL FOREIGN KEY CONSTRAINTS
-- ------------------------------------------------------------------------------

DO $$
BEGIN
    -- billing_subscriptions -> billing_subscription_plans
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_sub_plan') THEN
        ALTER TABLE billing_subscriptions
            ADD CONSTRAINT fk_billing_sub_plan
            FOREIGN KEY (plan_id) REFERENCES billing_subscription_plans(id) ON DELETE RESTRICT;
    END IF;

    -- billing_subscriptions -> billing_accounts
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_sub_account') THEN
        ALTER TABLE billing_subscriptions
            ADD CONSTRAINT fk_billing_sub_account
            FOREIGN KEY (billing_account_id) REFERENCES billing_accounts(id) ON DELETE SET NULL;
    END IF;

    -- billing_payment_transactions -> billing_subscriptions
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_tx_sub') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT fk_billing_tx_sub
            FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE SET NULL;
    END IF;

    -- billing_payment_transactions -> billing_subscription_plans
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_tx_plan') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT fk_billing_tx_plan
            FOREIGN KEY (plan_id) REFERENCES billing_subscription_plans(id) ON DELETE SET NULL;
    END IF;

    -- billing_payment_transactions -> billing_accounts
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_tx_account') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT fk_billing_tx_account
            FOREIGN KEY (billing_account_id) REFERENCES billing_accounts(id) ON DELETE SET NULL;
    END IF;

    -- billing_invoices -> billing_subscriptions
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_inv_sub') THEN
        ALTER TABLE billing_invoices
            ADD CONSTRAINT fk_billing_inv_sub
            FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE SET NULL;
    END IF;

    -- billing_invoices -> billing_payment_transactions
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_inv_tx') THEN
        ALTER TABLE billing_invoices
            ADD CONSTRAINT fk_billing_inv_tx
            FOREIGN KEY (transaction_id) REFERENCES billing_payment_transactions(id) ON DELETE SET NULL;
    END IF;

    -- billing_invoices -> billing_accounts
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_inv_account') THEN
        ALTER TABLE billing_invoices
            ADD CONSTRAINT fk_billing_inv_account
            FOREIGN KEY (billing_account_id) REFERENCES billing_accounts(id) ON DELETE SET NULL;
    END IF;

    -- billing_refunds -> billing_payment_transactions
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_refund_tx') THEN
        ALTER TABLE billing_refunds
            ADD CONSTRAINT fk_billing_refund_tx
            FOREIGN KEY (transaction_id) REFERENCES billing_payment_transactions(id) ON DELETE RESTRICT;
    END IF;

    -- billing_refunds -> billing_subscriptions
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_refund_sub') THEN
        ALTER TABLE billing_refunds
            ADD CONSTRAINT fk_billing_refund_sub
            FOREIGN KEY (subscription_id) REFERENCES billing_subscriptions(id) ON DELETE SET NULL;
    END IF;

    -- billing_refunds -> billing_invoices
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'fk_billing_refund_inv') THEN
        ALTER TABLE billing_refunds
            ADD CONSTRAINT fk_billing_refund_inv
            FOREIGN KEY (invoice_id) REFERENCES billing_invoices(id) ON DELETE SET NULL;
    END IF;
END $$;


-- ------------------------------------------------------------------------------
-- 3. DOMAIN INTEGRITY CHECK CONSTRAINTS
-- ------------------------------------------------------------------------------

DO $$
BEGIN
    -- Non-negative subscription current price
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_sub_price_non_negative') THEN
        ALTER TABLE billing_subscriptions
            ADD CONSTRAINT chk_billing_sub_price_non_negative
            CHECK (current_price >= 0);
    END IF;

    -- Subscription valid lifecycle status domain
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_sub_status_valid') THEN
        ALTER TABLE billing_subscriptions
            ADD CONSTRAINT chk_billing_sub_status_valid
            CHECK (status IN ('ACTIVE', 'TRIALING', 'PAST_DUE', 'CANCEL_SCHEDULED', 'CANCELED', 'EXPIRED', 'IN_GRACE_PERIOD', 'SUSPENDED'));
    END IF;

    -- Non-negative transaction amount
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_tx_amount_non_negative') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT chk_billing_tx_amount_non_negative
            CHECK (amount >= 0);
    END IF;

    -- Transaction valid status domain
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_tx_status_valid') THEN
        ALTER TABLE billing_payment_transactions
            ADD CONSTRAINT chk_billing_tx_status_valid
            CHECK (status IN ('PENDING', 'SUCCESS', 'SUCCEEDED', 'FAILED', 'REFUNDED', 'PARTIALLY_REFUNDED', 'PROCESSING'));
    END IF;

    -- Non-negative invoice amounts
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_inv_amounts_non_negative') THEN
        ALTER TABLE billing_invoices
            ADD CONSTRAINT chk_billing_inv_amounts_non_negative
            CHECK (total_amount >= 0 AND subtotal >= 0 AND amount_paid >= 0 AND amount_due >= 0);
    END IF;

    -- Strictly positive refund amount
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_refund_amount_positive') THEN
        ALTER TABLE billing_refunds
            ADD CONSTRAINT chk_billing_refund_amount_positive
            CHECK (amount > 0);
    END IF;

    -- Non-negative plan catalog price
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'chk_billing_plan_price_non_negative') THEN
        ALTER TABLE billing_subscription_plans
            ADD CONSTRAINT chk_billing_plan_price_non_negative
            CHECK (price >= 0);
    END IF;
END $$;


-- ------------------------------------------------------------------------------
-- 4. PARTIAL UNIQUE INDEXES (ACTIVE CONCURRENCY & PROVIDER UNIQUENESS)
-- ------------------------------------------------------------------------------

-- Ensure maximum of 1 active/trialing/grace subscription per company
CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_sub_active_company
    ON billing_subscriptions (company_id)
    WHERE status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD')
      AND company_id IS NOT NULL;

-- Ensure maximum of 1 active/trialing/grace subscription per individual user
CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_sub_active_user
    ON billing_subscriptions (user_id)
    WHERE status IN ('ACTIVE', 'TRIALING', 'CANCEL_SCHEDULED', 'IN_GRACE_PERIOD')
      AND user_id IS NOT NULL;

-- Provider payment ID idempotency & anti-double-charge constraint
CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_tx_provider_payment
    ON billing_payment_transactions (provider_payment_id)
    WHERE provider_payment_id IS NOT NULL;

-- API idempotency key uniqueness per transaction
CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_tx_idempotency_key
    ON billing_payment_transactions (idempotency_key)
    WHERE idempotency_key IS NOT NULL;

-- Gateway refund identifier uniqueness
CREATE UNIQUE INDEX IF NOT EXISTS uq_billing_refund_provider_id
    ON billing_refunds (provider_refund_id)
    WHERE provider_refund_id IS NOT NULL;


-- ------------------------------------------------------------------------------
-- 5. AUDIT & QUERY ACCELERATION INDEXES
-- ------------------------------------------------------------------------------

CREATE INDEX IF NOT EXISTS idx_billing_sub_company_status
    ON billing_subscriptions (company_id, status);

CREATE INDEX IF NOT EXISTS idx_billing_sub_user_status
    ON billing_subscriptions (user_id, status);

CREATE INDEX IF NOT EXISTS idx_billing_tx_cust_date
    ON billing_payment_transactions (customer_id, customer_type, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_billing_inv_company_date
    ON billing_invoices (company_id, invoice_date DESC);

CREATE INDEX IF NOT EXISTS idx_billing_inv_user_date
    ON billing_invoices (user_id, invoice_date DESC);

