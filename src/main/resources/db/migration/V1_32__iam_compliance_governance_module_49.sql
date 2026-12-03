-- HIAM Module 49: Centralized Enterprise Compliance Governance

CREATE TABLE IF NOT EXISTS iam_compliance_policies (
    id BIGSERIAL PRIMARY KEY,
    policy_code VARCHAR(64) NOT NULL,
    title VARCHAR(180) NOT NULL,
    policy_version VARCHAR(32) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT',
    retention_days INTEGER,
    review_frequency_days INTEGER,
    owner_id BIGINT NOT NULL REFERENCES users(id),
    approved_by BIGINT REFERENCES users(id),
    approved_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uk_compliance_policy_code_ver UNIQUE (policy_code, policy_version),
    CONSTRAINT chk_compliance_policy_scope CHECK (
        (scope_type = 'PLATFORM' AND tenant_id IS NULL)
        OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)
    ),
    CONSTRAINT chk_compliance_policy_retention CHECK (retention_days IS NULL OR retention_days > 0)
);

CREATE TABLE IF NOT EXISTS iam_compliance_controls (
    id BIGSERIAL PRIMARY KEY,
    control_code VARCHAR(64) NOT NULL,
    framework_code VARCHAR(32) NOT NULL,
    framework_version VARCHAR(32) NOT NULL,
    requirement_ref VARCHAR(80) NOT NULL,
    title VARCHAR(180) NOT NULL,
    description TEXT NOT NULL,
    control_domain VARCHAR(64) NOT NULL,
    scope_type VARCHAR(20) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    policy_id BIGINT REFERENCES iam_compliance_policies(id) ON DELETE SET NULL,
    owner_id BIGINT NOT NULL REFERENCES users(id),
    implementation_state VARCHAR(24) NOT NULL DEFAULT 'CONFIGURED',
    effectiveness_status VARCHAR(24) NOT NULL DEFAULT 'NOT_ASSESSED',
    review_due_at TIMESTAMPTZ,
    last_assessed_at TIMESTAMPTZ,
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_compliance_control_scope CHECK (
        (scope_type = 'PLATFORM' AND tenant_id IS NULL)
        OR (scope_type = 'COMPANY' AND tenant_id IS NOT NULL)
    )
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_compliance_control_framework_tenant
    ON iam_compliance_controls (control_code, framework_code, framework_version, COALESCE(tenant_id, 0));

CREATE INDEX IF NOT EXISTS idx_compliance_controls_tenant_framework
    ON iam_compliance_controls (tenant_id, framework_code, implementation_state);

CREATE TABLE IF NOT EXISTS iam_compliance_evidence (
    id BIGSERIAL PRIMARY KEY,
    evidence_code VARCHAR(64) NOT NULL UNIQUE,
    control_id BIGINT NOT NULL REFERENCES iam_compliance_controls(id) ON DELETE CASCADE,
    tenant_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    collection_mode VARCHAR(24) NOT NULL,
    source_module VARCHAR(32) NOT NULL,
    provenance_ref VARCHAR(180) NOT NULL,
    payload_json TEXT NOT NULL,
    sha256_digest VARCHAR(64) NOT NULL,
    evidence_status VARCHAR(24) NOT NULL,
    submitted_by BIGINT REFERENCES users(id),
    validated_by BIGINT REFERENCES users(id),
    validated_at TIMESTAMPTZ,
    collected_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    expires_at TIMESTAMPTZ,
    legal_hold BOOLEAN NOT NULL DEFAULT FALSE,
    legal_hold_reason VARCHAR(300),
    retention_until TIMESTAMPTZ,
    masked_fields_note VARCHAR(200),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT chk_compliance_evidence_no_self_validation CHECK (
        validated_by IS NULL OR submitted_by IS NULL OR validated_by <> submitted_by
    )
);

CREATE INDEX IF NOT EXISTS idx_compliance_evidence_control_status
    ON iam_compliance_evidence (control_id, evidence_status, collected_at DESC);

CREATE TABLE IF NOT EXISTS iam_compliance_assessments (
    id BIGSERIAL PRIMARY KEY,
    assessment_code VARCHAR(64) NOT NULL UNIQUE,
    control_id BIGINT NOT NULL REFERENCES iam_compliance_controls(id) ON DELETE CASCADE,
    tenant_id BIGINT REFERENCES companies(id) ON DELETE CASCADE,
    assessor_id BIGINT NOT NULL REFERENCES users(id),
    assessment_status VARCHAR(24) NOT NULL,
    effectiveness_result VARCHAR(24) NOT NULL,
    gap_summary VARCHAR(500),
    remediation_plan VARCHAR(500),
    evidence_snapshot_digest VARCHAR(64) NOT NULL,
    assessed_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    idempotency_key VARCHAR(120),
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_compliance_assessment_idempotency
    ON iam_compliance_assessments (idempotency_key) WHERE idempotency_key IS NOT NULL;

CREATE TABLE IF NOT EXISTS iam_compliance_audit_history (
    id BIGSERIAL PRIMARY KEY,
    policy_id BIGINT,
    control_id BIGINT,
    evidence_id BIGINT,
    assessment_id BIGINT,
    tenant_id BIGINT,
    event_type VARCHAR(48) NOT NULL,
    previous_status VARCHAR(32),
    new_status VARCHAR(32) NOT NULL,
    actor_id BIGINT,
    actor_username VARCHAR(160) NOT NULL,
    details VARCHAR(500) NOT NULL,
    correlation_id VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_compliance_history_control
    ON iam_compliance_audit_history (control_id, created_at DESC, id DESC);

CREATE OR REPLACE FUNCTION iam_compliance_protect_evidence_fn() RETURNS TRIGGER AS $$
BEGIN
    IF TG_OP = 'DELETE' THEN
        IF OLD.legal_hold = TRUE OR (OLD.retention_until IS NOT NULL AND OLD.retention_until > NOW()) THEN
            RAISE EXCEPTION 'Compliance evidence under legal hold or active retention cannot be deleted'
                USING ERRCODE = '42501';
        END IF;
        RETURN OLD;
    ELSIF TG_OP = 'UPDATE' THEN
        IF OLD.evidence_status = 'VALIDATED'
           AND (NEW.sha256_digest IS DISTINCT FROM OLD.sha256_digest OR NEW.payload_json IS DISTINCT FROM OLD.payload_json) THEN
            RAISE EXCEPTION 'Validated compliance evidence payload and digest are immutable'
                USING ERRCODE = '42501';
        END IF;
        RETURN NEW;
    END IF;
    RAISE EXCEPTION 'Truncating compliance evidence is prohibited' USING ERRCODE = '42501';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_iam_compliance_evidence_protect ON iam_compliance_evidence;
CREATE TRIGGER trg_iam_compliance_evidence_protect
    BEFORE UPDATE OR DELETE ON iam_compliance_evidence
    FOR EACH ROW EXECUTE FUNCTION iam_compliance_protect_evidence_fn();

DROP TRIGGER IF EXISTS trg_iam_compliance_evidence_no_truncate ON iam_compliance_evidence;
CREATE TRIGGER trg_iam_compliance_evidence_no_truncate
    BEFORE TRUNCATE ON iam_compliance_evidence
    FOR EACH STATEMENT EXECUTE FUNCTION iam_compliance_protect_evidence_fn();

CREATE OR REPLACE FUNCTION iam_compliance_history_immutable_fn() RETURNS TRIGGER AS $$
BEGIN
    RAISE EXCEPTION 'iam_compliance_audit_history is append-only and immutable'
        USING ERRCODE = '42501';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS trg_iam_compliance_history_immutable ON iam_compliance_audit_history;
CREATE TRIGGER trg_iam_compliance_history_immutable
    BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_compliance_audit_history
    FOR EACH STATEMENT EXECUTE FUNCTION iam_compliance_history_immutable_fn();
