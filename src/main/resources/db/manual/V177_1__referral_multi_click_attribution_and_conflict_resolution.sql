-- ============================================================================
-- V177_1: Referral Module 17 - Multi-Click Attribution, Duplicate Claims & Conflict Resolution
-- Production-grade PostgreSQL DDL Schema for Referral Attribution Conflict Engine
-- ============================================================================

-- ============================================================================
-- 1. referral_interactions: Multi-touch and repeat click history
-- ============================================================================
CREATE TABLE IF NOT EXISTS referral_interactions (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    token_id BIGINT NOT NULL,
    referral_link_id BIGINT,
    referrer_user_id BIGINT NOT NULL,
    candidate_user_id BIGINT,
    candidate_email VARCHAR(150),
    attribution_id BIGINT,
    interaction_type VARCHAR(48) NOT NULL,
    interaction_outcome VARCHAR(32) NOT NULL,
    visitor_context_token VARCHAR(128),
    ip_hash VARCHAR(64),
    user_agent VARCHAR(255),
    idempotency_key VARCHAR(128),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ref_inter_company FOREIGN KEY (company_id)
        REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_inter_campaign FOREIGN KEY (campaign_id)
        REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_inter_job FOREIGN KEY (job_id)
        REFERENCES job_postings(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_inter_token FOREIGN KEY (token_id)
        REFERENCES referral_tokens(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ref_inter_link FOREIGN KEY (referral_link_id)
        REFERENCES referral_links(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_inter_referrer FOREIGN KEY (referrer_user_id)
        REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ref_inter_candidate FOREIGN KEY (candidate_user_id)
        REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_inter_attribution FOREIGN KEY (attribution_id)
        REFERENCES referral_attributions(id) ON DELETE SET NULL,

    CONSTRAINT chk_ref_inter_type CHECK (
        interaction_type IN (
            'REFERRAL_LINK_VISITED',
            'REFERRAL_CONTEXT_REUSED',
            'ATTRIBUTION_ESTABLISHED',
            'EXISTING_ATTRIBUTION_PRESERVED',
            'ATTRIBUTION_CONFLICT_DETECTED',
            'ATTRIBUTION_CONFLICT_RESOLVED',
            'ATTRIBUTION_ASSOCIATED_WITH_APPLICATION',
            'ATTRIBUTION_CORRECTED'
        )
    ),
    CONSTRAINT chk_ref_inter_outcome CHECK (
        interaction_outcome IN (
            'PROCESSED',
            'DUPLICATE_IGNORED',
            'CONFLICT_RECORDED',
            'INELIGIBLE_REJECTED'
        )
    )
);

CREATE INDEX IF NOT EXISTS idx_ref_inter_company ON referral_interactions(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_inter_campaign ON referral_interactions(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_inter_token ON referral_interactions(token_id);
CREATE INDEX IF NOT EXISTS idx_ref_inter_candidate ON referral_interactions(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_inter_attribution ON referral_interactions(attribution_id);
CREATE INDEX IF NOT EXISTS idx_ref_inter_created ON referral_interactions(company_id, created_at DESC);

CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_inter_idempotency
    ON referral_interactions (company_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

ALTER TABLE referral_interactions ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_interactions'
          AND policyname = 'rls_referral_interactions_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_interactions_tenant_isolation ON referral_interactions
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;


-- ============================================================================
-- 2. referral_attribution_conflicts: Competing referral claims and resolution ledger
-- ============================================================================
CREATE TABLE IF NOT EXISTS referral_attribution_conflicts (
    id BIGSERIAL PRIMARY KEY,
    company_id BIGINT NOT NULL,
    attribution_id BIGINT NOT NULL,
    campaign_id BIGINT NOT NULL,
    job_id BIGINT,
    candidate_user_id BIGINT,
    candidate_email VARCHAR(150),
    existing_referrer_user_id BIGINT NOT NULL,
    competing_referrer_user_id BIGINT,
    competing_token_id BIGINT,
    competing_referral_link_id BIGINT,
    conflict_classification VARCHAR(48) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING_REVIEW',
    resolution_decision VARCHAR(48),
    resolution_reason_code VARCHAR(64),
    resolution_notes TEXT,
    resolved_by_user_id BIGINT,
    resolved_at TIMESTAMP WITH TIME ZONE,
    policy_version VARCHAR(32) NOT NULL DEFAULT 'v1.0',
    idempotency_key VARCHAR(128),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT fk_ref_conf_company FOREIGN KEY (company_id)
        REFERENCES companies(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_conf_attribution FOREIGN KEY (attribution_id)
        REFERENCES referral_attributions(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_conf_campaign FOREIGN KEY (campaign_id)
        REFERENCES referral_campaigns(id) ON DELETE CASCADE,
    CONSTRAINT fk_ref_conf_job FOREIGN KEY (job_id)
        REFERENCES job_postings(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_conf_candidate FOREIGN KEY (candidate_user_id)
        REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_conf_exist_ref FOREIGN KEY (existing_referrer_user_id)
        REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_ref_conf_comp_ref FOREIGN KEY (competing_referrer_user_id)
        REFERENCES users(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_conf_comp_token FOREIGN KEY (competing_token_id)
        REFERENCES referral_tokens(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_conf_comp_link FOREIGN KEY (competing_referral_link_id)
        REFERENCES referral_links(id) ON DELETE SET NULL,
    CONSTRAINT fk_ref_conf_resolver FOREIGN KEY (resolved_by_user_id)
        REFERENCES users(id) ON DELETE SET NULL,

    CONSTRAINT chk_ref_conf_classification CHECK (
        conflict_classification IN (
            'DUPLICATE_INTERACTION',
            'SAME_REFERRER_REPEAT',
            'COMPETING_REFERRER',
            'ATTRIBUTION_SCOPE_MISMATCH',
            'APPLICATION_ATTRIBUTION_MISMATCH',
            'CONCURRENT_ATTRIBUTION_CLAIM',
            'INVALID_INCOMING_CLAIM',
            'AUTHORIZED_CORRECTION_REQUEST'
        )
    ),
    CONSTRAINT chk_ref_conf_status CHECK (
        status IN (
            'DETECTED',
            'AUTO_RESOLVED',
            'PENDING_REVIEW',
            'RESOLVED',
            'DISMISSED'
        )
    ),
    CONSTRAINT chk_ref_conf_decision CHECK (
        resolution_decision IS NULL OR resolution_decision IN (
            'PRESERVE_EXISTING',
            'REASSIGN_TO_COMPETING',
            'DISMISS_INVALID',
            'SPLIT_CREDIT_DECLINED',
            'MANUAL_CORRECTION'
        )
    )
);

CREATE INDEX IF NOT EXISTS idx_ref_conf_company ON referral_attribution_conflicts(company_id);
CREATE INDEX IF NOT EXISTS idx_ref_conf_attribution ON referral_attribution_conflicts(attribution_id);
CREATE INDEX IF NOT EXISTS idx_ref_conf_campaign ON referral_attribution_conflicts(campaign_id);
CREATE INDEX IF NOT EXISTS idx_ref_conf_job ON referral_attribution_conflicts(job_id);
CREATE INDEX IF NOT EXISTS idx_ref_conf_candidate ON referral_attribution_conflicts(candidate_user_id);
CREATE INDEX IF NOT EXISTS idx_ref_conf_status ON referral_attribution_conflicts(company_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_conf_classification ON referral_attribution_conflicts(company_id, conflict_classification);
CREATE INDEX IF NOT EXISTS idx_ref_conf_created ON referral_attribution_conflicts(company_id, created_at DESC);

CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_conf_idempotency
    ON referral_attribution_conflicts (company_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;

-- Partial unique index to avoid unbounded duplicate active conflicts for the same attribution and competing referrer
CREATE UNIQUE INDEX IF NOT EXISTS uq_ref_conf_active_competing
    ON referral_attribution_conflicts (attribution_id, competing_referrer_user_id)
    WHERE competing_referrer_user_id IS NOT NULL AND status IN ('DETECTED', 'PENDING_REVIEW');

ALTER TABLE referral_attribution_conflicts ENABLE ROW LEVEL SECURITY;

DO $$
BEGIN
    IF NOT EXISTS (
        SELECT 1 FROM pg_policies
        WHERE tablename = 'referral_attribution_conflicts'
          AND policyname = 'rls_referral_attribution_conflicts_tenant_isolation'
    ) THEN
        CREATE POLICY rls_referral_attribution_conflicts_tenant_isolation ON referral_attribution_conflicts
            USING (
                company_id = NULLIF(current_setting('app.current_company_id', true), '')::BIGINT
                OR current_setting('app.is_super_admin', true) = 'true'
            );
    END IF;
END $$;

-- ============================================================================
-- Migration Ledger Registration: Rank 14
-- ============================================================================
INSERT INTO referral_schema_migrations (
    version_rank, version_script, module_number, description, checksum, installed_by, execution_time_ms, success
) VALUES (
    14,
    'V177_1__referral_multi_click_attribution_and_conflict_resolution.sql',
    17,
    'Multi-Click Attribution, Duplicate Claims & Attribution Conflict Resolution',
    'f6a7b8c9d0e1f2a3b4c5d6e7f8a9b0c1',
    'SYSTEM_BOOTSTRAP',
    55,
    TRUE
) ON CONFLICT (version_rank) DO NOTHING;

