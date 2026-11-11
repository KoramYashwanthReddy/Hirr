-- ================================================================================================
-- V220_24: Referral Data Privacy, Retention, Deletion & Sensitive Information Protection
-- Module 95
-- ================================================================================================

-- 1. Referral Retention Policies (Configurable retention periods and lifecycle actions)
CREATE TABLE IF NOT EXISTS referral_retention_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL UNIQUE,
    category_name VARCHAR(64) NOT NULL,
    retention_days INT NOT NULL DEFAULT 180,
    action VARCHAR(32) NOT NULL DEFAULT 'ANONYMIZE',
    enabled BOOLEAN NOT NULL DEFAULT TRUE,
    legal_basis VARCHAR(128),
    description VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_ref_ret_pol_code ON referral_retention_policies (policy_code);
CREATE INDEX IF NOT EXISTS idx_ref_ret_pol_category ON referral_retention_policies (category_name);

COMMENT ON TABLE referral_retention_policies IS 'Defines configurable retention periods, legal bases, and lifecycle actions across referral data categories';

-- 2. Referral Legal Holds (Protects records from erasure or automated retention expiry)
CREATE TABLE IF NOT EXISTS referral_legal_holds (
    id BIGSERIAL PRIMARY KEY,
    hold_ref VARCHAR(64) NOT NULL UNIQUE,
    scope VARCHAR(32) NOT NULL,
    target_id BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    placed_by_user_id BIGINT,
    placed_by_email VARCHAR(120),
    placed_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    released_at TIMESTAMP WITHOUT TIME ZONE,
    release_reason VARCHAR(500),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_ref_legal_hold_ref ON referral_legal_holds (hold_ref);
CREATE INDEX IF NOT EXISTS idx_ref_legal_hold_target ON referral_legal_holds (scope, target_id, active);

COMMENT ON TABLE referral_legal_holds IS 'Prevents automated erasure or retention deletion of candidate, submission, or company records under active dispute or compliance investigation';

-- 3. Referral Privacy Requests (GDPR Right to Erasure, Subject Access, and Processing Restriction)
CREATE TABLE IF NOT EXISTS referral_privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    request_ref VARCHAR(64) NOT NULL UNIQUE,
    request_type VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING',
    candidate_user_id BIGINT NOT NULL,
    candidate_email VARCHAR(150),
    company_id BIGINT,
    reason VARCHAR(500),
    rejection_reason VARCHAR(500),
    legal_hold_blocked BOOLEAN NOT NULL DEFAULT FALSE,
    anonymized_records_count INT NOT NULL DEFAULT 0,
    purged_files_count INT NOT NULL DEFAULT 0,
    idempotency_key VARCHAR(128) UNIQUE,
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMP WITHOUT TIME ZONE
);

CREATE UNIQUE INDEX IF NOT EXISTS idx_ref_priv_req_ref ON referral_privacy_requests (request_ref);
CREATE INDEX IF NOT EXISTS idx_ref_priv_req_user ON referral_privacy_requests (candidate_user_id, status);
CREATE INDEX IF NOT EXISTS idx_ref_priv_req_status_created ON referral_privacy_requests (status, created_at DESC);
CREATE UNIQUE INDEX IF NOT EXISTS idx_ref_priv_req_idem ON referral_privacy_requests (idempotency_key);

COMMENT ON TABLE referral_privacy_requests IS 'Tracks candidate privacy requests and erasures, enforcing legal hold checks and referential-safe pseudonymization';

-- 4. Referral Data Lifecycle Logs (Audit trail for retention sweeps, anonymization, and legal holds)
CREATE TABLE IF NOT EXISTS referral_data_lifecycle_logs (
    id BIGSERIAL PRIMARY KEY,
    operation_type VARCHAR(64) NOT NULL,
    policy_code VARCHAR(64),
    target_user_id BIGINT,
    company_id BIGINT,
    anonymized_count INT NOT NULL DEFAULT 0,
    purged_count INT NOT NULL DEFAULT 0,
    dry_run BOOLEAN NOT NULL DEFAULT FALSE,
    details TEXT,
    performed_by VARCHAR(120),
    created_at TIMESTAMP WITHOUT TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_ref_lifecycle_op_time ON referral_data_lifecycle_logs (operation_type, created_at DESC);
CREATE INDEX IF NOT EXISTS idx_ref_lifecycle_user ON referral_data_lifecycle_logs (target_user_id, created_at DESC);

COMMENT ON TABLE referral_data_lifecycle_logs IS 'Immutable compliance audit log documenting all retention policy executions, candidate erasures, and legal hold transitions';

