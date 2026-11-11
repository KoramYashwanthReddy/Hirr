-- =============================================================================
-- HirrApp Enterprise Referral Governance & Audit Architecture
-- Module 89: Referral Performance Analytics & Enterprise Reporting Dashboard
-- Script: V220_19__referral_performance_analytics_indexes.sql
-- =============================================================================

-- Performance indexes for referral analytics aggregations, funnel analysis, and multi-tenant reporting
CREATE INDEX IF NOT EXISTS idx_ref_sub_comp_status_created
    ON referral_submissions (company_id, submission_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_sub_camp_status_created
    ON referral_submissions (campaign_id, submission_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_sub_referrer_status_created
    ON referral_submissions (referrer_user_id, submission_status, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_sub_app_linked
    ON referral_submissions (job_application_id)
    WHERE job_application_id IS NOT NULL;

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_comp_created
    ON referral_credit_award_records (company_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_camp_created
    ON referral_credit_award_records (campaign_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_ref_cred_award_referrer_created
    ON referral_credit_award_records (referrer_user_id, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_type_created
    ON hirr_credit_ledger_transactions (transaction_type, created_at DESC);

CREATE INDEX IF NOT EXISTS idx_hirr_cred_tx_comp_type_created
    ON hirr_credit_ledger_transactions (company_id, transaction_type, created_at DESC);

