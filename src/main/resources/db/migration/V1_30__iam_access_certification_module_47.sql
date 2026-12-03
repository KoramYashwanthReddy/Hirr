-- Module 47: Centralized Enterprise Access Certification & Recertification Campaigns.
-- Enforces immutable access snapshots, self-certification prohibition, no auto-retention
-- of unreviewed access, separate remediation tracking, and append-only certification history.

CREATE TABLE IF NOT EXISTS iam_certification_campaigns (
    id BIGSERIAL PRIMARY KEY,
    campaign_code VARCHAR(64) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    campaign_type VARCHAR(24) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    department VARCHAR(120),
    workspace VARCHAR(120),
    status VARCHAR(36) NOT NULL,
    scheduled_start_at TIMESTAMPTZ NOT NULL,
    due_at TIMESTAMPTZ NOT NULL,
    completed_at TIMESTAMPTZ,
    overdue_policy VARCHAR(24) NOT NULL DEFAULT 'ESCALATE',
    created_by BIGINT NOT NULL REFERENCES users(id),
    idempotency_key VARCHAR(120),
    security_revision BIGINT NOT NULL DEFAULT 0,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_cert_camp_type CHECK (campaign_type IN ('PERIODIC', 'IDENTITY', 'ROLE', 'PERMISSION', 'PRIVILEGED_ACCESS', 'ORGANIZATIONAL')),
    CONSTRAINT chk_cert_camp_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type IN ('COMPANY', 'DEPARTMENT', 'WORKSPACE') AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_cert_camp_status CHECK (status IN ('DRAFT', 'SCHEDULED', 'ACTIVE', 'OVERDUE', 'COMPLETED_PENDING_REMEDIATION', 'COMPLETED', 'CANCELLED')),
    CONSTRAINT chk_cert_camp_dates CHECK (due_at > scheduled_start_at),
    CONSTRAINT chk_cert_camp_overdue CHECK (overdue_policy IN ('ESCALATE', 'REVOKE_FAIL_CLOSED', 'BLOCK_RETENTION'))
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_cert_camp_idempotency
    ON iam_certification_campaigns (idempotency_key)
    WHERE idempotency_key IS NOT NULL;
CREATE INDEX IF NOT EXISTS idx_cert_camp_lifecycle ON iam_certification_campaigns (status, scheduled_start_at, due_at);

CREATE TABLE IF NOT EXISTS iam_certification_items (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT NOT NULL REFERENCES iam_certification_campaigns(id),
    principal_id BIGINT NOT NULL REFERENCES users(id),
    reviewer_id BIGINT NOT NULL REFERENCES users(id),
    escalated_to_id BIGINT REFERENCES users(id),
    tenant_id BIGINT REFERENCES companies(id),
    item_type VARCHAR(24) NOT NULL,
    source_record_id BIGINT,
    canonical_identifier VARCHAR(180) NOT NULL,
    is_inherited BOOLEAN NOT NULL DEFAULT FALSE,
    inherited_from_role VARCHAR(120),
    is_protected_permission BOOLEAN NOT NULL DEFAULT FALSE,
    is_privileged BOOLEAN NOT NULL DEFAULT FALSE,
    snapshot_digest VARCHAR(128) NOT NULL,
    snapshot_captured_at TIMESTAMPTZ NOT NULL,
    decision VARCHAR(20) NOT NULL DEFAULT 'UNREVIEWED',
    decision_justification VARCHAR(500),
    decided_by BIGINT REFERENCES users(id),
    decided_at TIMESTAMPTZ,
    remediation_status VARCHAR(24) NOT NULL DEFAULT 'NONE',
    remediation_notes VARCHAR(500),
    remediated_at TIMESTAMPTZ,
    overdue_processed_at TIMESTAMPTZ,
    reminder_sent_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_cert_item_type CHECK (item_type IN ('ROLE_ASSIGNMENT', 'DIRECT_PERMISSION', 'INHERITED_PERMISSION', 'TEMPORAL_ACCESS', 'PRIVILEGED_ACCESS')),
    CONSTRAINT chk_cert_item_decision CHECK (decision IN ('UNREVIEWED', 'RETAIN', 'REVOKE', 'ESCALATE')),
    CONSTRAINT chk_cert_item_remediation CHECK (remediation_status IN ('NONE', 'PENDING', 'REMEDIATED', 'REMEDIATION_BLOCKED', 'DRIFT_DETECTED')),
    CONSTRAINT chk_cert_item_no_self_rev CHECK (reviewer_id <> principal_id AND (decided_by IS NULL OR decided_by <> principal_id))
);

CREATE INDEX IF NOT EXISTS idx_cert_items_campaign_decision ON iam_certification_items (campaign_id, decision, remediation_status);
CREATE INDEX IF NOT EXISTS idx_cert_items_reviewer ON iam_certification_items (reviewer_id, decision);

CREATE TABLE IF NOT EXISTS iam_certification_history (
    id BIGSERIAL PRIMARY KEY,
    campaign_id BIGINT NOT NULL REFERENCES iam_certification_campaigns(id),
    item_id BIGINT REFERENCES iam_certification_items(id),
    principal_id BIGINT,
    tenant_id BIGINT REFERENCES companies(id),
    event_type VARCHAR(48) NOT NULL,
    previous_status VARCHAR(36),
    new_status VARCHAR(36) NOT NULL,
    actor_id BIGINT,
    actor_username VARCHAR(160) NOT NULL,
    details VARCHAR(500) NOT NULL,
    security_revision BIGINT NOT NULL DEFAULT 0,
    correlation_id VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_cert_history_campaign ON iam_certification_history (campaign_id, created_at DESC);

CREATE OR REPLACE FUNCTION reject_iam_cert_history_mutation() RETURNS trigger
LANGUAGE plpgsql AS $$
BEGIN
    RAISE EXCEPTION 'IAM access certification history is append-only' USING ERRCODE = '42501';
END;
$$;

DROP TRIGGER IF EXISTS trg_iam_cert_history_append_only ON iam_certification_history;
CREATE TRIGGER trg_iam_cert_history_append_only
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_certification_history
    FOR EACH STATEMENT EXECUTE FUNCTION reject_iam_cert_history_mutation();
