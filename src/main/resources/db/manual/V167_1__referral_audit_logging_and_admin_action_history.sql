-- =============================================================================
-- HirrApp Enterprise Referral & Bounty Management System
-- Module 07: Referral Audit Logging & Administrative Action History
-- Script: V167_1__referral_audit_logging_and_admin_action_history.sql
-- =============================================================================

CREATE TABLE IF NOT EXISTS referral_audit_events (
    id BIGSERIAL PRIMARY KEY,
    event_uuid VARCHAR(64) NOT NULL,
    idempotency_key VARCHAR(128),
    event_type VARCHAR(64) NOT NULL,
    action_category VARCHAR(64) NOT NULL,
    resource_type VARCHAR(64) NOT NULL,
    resource_id BIGINT,
    referral_id BIGINT,
    campaign_id BIGINT,
    company_id BIGINT,
    actor_user_id BIGINT,
    actor_display_name VARCHAR(150) NOT NULL,
    actor_email_masked VARCHAR(150),
    actor_role VARCHAR(64) NOT NULL,
    outcome VARCHAR(32) NOT NULL DEFAULT 'SUCCESS',
    change_summary VARCHAR(500) NOT NULL,
    previous_state_snapshot TEXT,
    resulting_state_snapshot TEXT,
    admin_reason VARCHAR(500),
    correlation_id VARCHAR(64) NOT NULL,
    source_channel VARCHAR(64) NOT NULL DEFAULT 'WEB_API',
    metadata_json TEXT,
    occurred_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_ref_audit_event_uuid UNIQUE (event_uuid),
    CONSTRAINT uk_ref_audit_idempotency UNIQUE (idempotency_key),
    CONSTRAINT chk_ref_audit_outcome CHECK (outcome IN ('SUCCESS', 'REJECTED', 'DENIED', 'FAILURE'))
)^^^

CREATE INDEX IF NOT EXISTS idx_ref_audit_referral_time
    ON referral_audit_events (referral_id, occurred_at DESC, id DESC)^^^

CREATE INDEX IF NOT EXISTS idx_ref_audit_company_time
    ON referral_audit_events (company_id, occurred_at DESC, id DESC)^^^

CREATE INDEX IF NOT EXISTS idx_ref_audit_company_category_time
    ON referral_audit_events (company_id, action_category, occurred_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_ref_audit_company_actor_time
    ON referral_audit_events (company_id, actor_user_id, occurred_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_ref_audit_company_outcome_time
    ON referral_audit_events (company_id, outcome, occurred_at DESC)^^^

CREATE INDEX IF NOT EXISTS idx_ref_audit_correlation
    ON referral_audit_events (correlation_id)^^^

-- Immutability Trigger: Prevent UPDATE or DELETE on referral_audit_events
CREATE OR REPLACE FUNCTION fn_prevent_referral_audit_event_mutation()
RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'Referral audit records in referral_audit_events are append-only and immutable (operation % prohibited)', TG_OP
        USING ERRCODE = '42501';
END;
$$ LANGUAGE plpgsql^^^

DROP TRIGGER IF EXISTS trg_ref_audit_events_immutable ON referral_audit_events^^^
CREATE TRIGGER trg_ref_audit_events_immutable
    BEFORE UPDATE OR DELETE ON referral_audit_events
    FOR EACH ROW
    EXECUTE FUNCTION fn_prevent_referral_audit_event_mutation()^^^

-- Row-Level Security (RLS) on referral_audit_events (Append-only SELECT + INSERT; no UPDATE/DELETE policy)
ALTER TABLE referral_audit_events ENABLE ROW LEVEL SECURITY^^^

DROP POLICY IF EXISTS rls_ref_audit_events_select ON referral_audit_events^^^
CREATE POLICY rls_ref_audit_events_select ON referral_audit_events
    FOR SELECT
    USING (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
        OR (
            NULLIF(current_setting('hyrrapp.current_user_id', true), '') IS NOT NULL
            AND actor_user_id = NULLIF(current_setting('hyrrapp.current_user_id', true), '')::BIGINT
        )
    )^^^

DROP POLICY IF EXISTS rls_ref_audit_events_insert ON referral_audit_events^^^
CREATE POLICY rls_ref_audit_events_insert ON referral_audit_events
    FOR INSERT
    WITH CHECK (
        COALESCE(current_setting('hyrrapp.platform_admin_bypass', true), 'false') = 'true'
        OR company_id IS NULL
        OR (
            NULLIF(current_setting('hyrrapp.current_tenant_id', true), '') IS NOT NULL
            AND company_id = NULLIF(current_setting('hyrrapp.current_tenant_id', true), '')::BIGINT
        )
    )^^^

INSERT INTO referral_schema_migrations (version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success)
VALUES (4, 'V167_1__referral_audit_logging_and_admin_action_history.sql', 7, 'Referral Audit Logging & Administrative Action History', 'a7c3e91f8b204d65c19283746509ab12', 'SYSTEM_BOOTSTRAP', 52, TRUE)
ON CONFLICT (version_rank) DO NOTHING^^^

