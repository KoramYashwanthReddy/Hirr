-- Module 38: immutable governance evidence. Canonical policy identities remain owned by IAM.
CREATE TABLE IF NOT EXISTS iam_policy_governance_versions (
    id VARCHAR(64) PRIMARY KEY,
    policy_id VARCHAR(120) NOT NULL,
    company_id BIGINT NULL,
    version_number BIGINT NOT NULL,
    parent_version_id VARCHAR(64) NULL,
    definition_digest CHAR(64) NOT NULL,
    definition_snapshot JSONB NOT NULL,
    validation_evidence JSONB NOT NULL,
    change_risk VARCHAR(32) NOT NULL,
    state VARCHAR(32) NOT NULL,
    author_id BIGINT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_iam_policy_governance_versions_policy_version UNIQUE (policy_id, company_id, version_number),
    CONSTRAINT chk_iam_policy_governance_versions_state CHECK (state IN ('DRAFT', 'VALIDATED', 'IN_REVIEW', 'APPROVED', 'REJECTED', 'WITHDRAWN'))
);

CREATE TABLE IF NOT EXISTS iam_policy_governance_drafts (
    id VARCHAR(64) PRIMARY KEY,
    policy_id VARCHAR(120) NOT NULL,
    company_id BIGINT NULL,
    definition_snapshot JSONB NOT NULL,
    justification TEXT NOT NULL,
    parent_version_id VARCHAR(64) NULL,
    revision BIGINT NOT NULL DEFAULT 0,
    author_id BIGINT NULL,
    withdrawn BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_iam_policy_governance_drafts_revision CHECK (revision >= 0)
);

CREATE TABLE IF NOT EXISTS iam_policy_governance_approvals (
    id BIGSERIAL PRIMARY KEY,
    version_id VARCHAR(64) NOT NULL REFERENCES iam_policy_governance_versions(id),
    definition_digest CHAR(64) NOT NULL,
    approver_id BIGINT NOT NULL,
    approved_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMPTZ NOT NULL,
    invalidated BOOLEAN NOT NULL DEFAULT FALSE,
    invalidated_at TIMESTAMPTZ NULL,
    CONSTRAINT uk_iam_policy_governance_approval_version_approver UNIQUE (version_id, approver_id),
    CONSTRAINT chk_iam_policy_governance_approval_expiry CHECK (expires_at > approved_at)
);

CREATE TABLE IF NOT EXISTS iam_policy_governance_releases (
    id VARCHAR(64) PRIMARY KEY,
    company_id BIGINT NULL,
    sequence_number BIGINT NOT NULL,
    manifest_digest CHAR(64) NOT NULL,
    manifest JSONB NOT NULL,
    state VARCHAR(32) NOT NULL,
    rollback_source_id VARCHAR(64) NULL,
    created_by BIGINT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_iam_policy_governance_release_sequence UNIQUE (company_id, sequence_number),
    CONSTRAINT chk_iam_policy_governance_release_state CHECK (state IN ('PUBLISHED', 'ACTIVE', 'SUPERSEDED', 'SUSPENDED'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_iam_policy_governance_active_release
    ON iam_policy_governance_releases ((COALESCE(company_id, -1))) WHERE state = 'ACTIVE';
CREATE INDEX IF NOT EXISTS idx_iam_policy_governance_versions_policy_created
    ON iam_policy_governance_versions (policy_id, created_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_iam_policy_governance_drafts_company_updated
    ON iam_policy_governance_drafts (company_id, updated_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_iam_policy_governance_approvals_version
    ON iam_policy_governance_approvals (version_id, expires_at DESC, id DESC);
