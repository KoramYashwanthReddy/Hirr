-- Module 40: Distributed Policy Enforcement, Domain Adapters & Decision-Parity Verification
-- Additive forward migration aligned with rules/db/rules.md

CREATE TABLE IF NOT EXISTS iam_domain_adapters (
    id VARCHAR(64) NOT NULL,
    domain_id VARCHAR(80) NOT NULL,
    owning_module VARCHAR(120) NOT NULL,
    owning_service VARCHAR(120) NOT NULL,
    adapter_version VARCHAR(32) NOT NULL,
    supported_resources_json JSONB NOT NULL,
    supported_actions_json JSONB NOT NULL,
    supported_permissions_json JSONB NOT NULL,
    required_context_json JSONB NOT NULL,
    supported_obligations_json JSONB NOT NULL,
    supported_modes_json JSONB NOT NULL,
    compatibility_status VARCHAR(32) NOT NULL,
    compatibility_findings_json JSONB NOT NULL,
    lifecycle_state VARCHAR(32) NOT NULL,
    verification_status VARCHAR(40) NOT NULL,
    security_revision BIGINT NOT NULL DEFAULT 1,
    registered_by VARCHAR(160) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_domain_adapters PRIMARY KEY (id),
    CONSTRAINT uk_iam_domain_adapters_domain_version UNIQUE (domain_id, adapter_version),
    CONSTRAINT chk_iam_domain_adapters_lifecycle CHECK (lifecycle_state IN (
        'DISCOVERED', 'REGISTERED', 'VALIDATING', 'SHADOW_READY', 'PARITY_VERIFIED',
        'PILOT_ELIGIBLE', 'ACTIVE', 'SUSPENDED', 'INCOMPATIBLE', 'RETIRED'
    )),
    CONSTRAINT chk_iam_domain_adapters_compat CHECK (compatibility_status IN ('COMPATIBLE', 'INCOMPATIBLE', 'PENDING_VERIFICATION')),
    CONSTRAINT chk_iam_domain_adapters_sec_rev CHECK (security_revision >= 1)
);

CREATE INDEX IF NOT EXISTS idx_iam_domain_adapters_domain_state
    ON iam_domain_adapters (domain_id, lifecycle_state);

CREATE TABLE IF NOT EXISTS iam_enforcement_points (
    id VARCHAR(100) NOT NULL,
    domain_id VARCHAR(80) NOT NULL,
    adapter_id VARCHAR(64),
    layer VARCHAR(40) NOT NULL,
    location VARCHAR(255) NOT NULL,
    resource_type VARCHAR(80) NOT NULL,
    action_name VARCHAR(80) NOT NULL,
    canonical_permission VARCHAR(160) NOT NULL,
    required_obligations_json JSONB NOT NULL,
    obligation_compatible BOOLEAN NOT NULL DEFAULT FALSE,
    enforced_verified BOOLEAN NOT NULL DEFAULT FALSE,
    missing_enforcement BOOLEAN NOT NULL DEFAULT FALSE,
    verification_evidence VARCHAR(500),
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_iam_enforcement_points PRIMARY KEY (id),
    CONSTRAINT fk_iam_enforcement_points_adapter FOREIGN KEY (adapter_id) REFERENCES iam_domain_adapters (id) ON DELETE SET NULL,
    CONSTRAINT uk_iam_enforcement_points_mapping UNIQUE (domain_id, layer, resource_type, action_name, location)
);

CREATE INDEX IF NOT EXISTS idx_iam_enforcement_points_domain_adapter
    ON iam_enforcement_points (domain_id, adapter_id);
CREATE INDEX IF NOT EXISTS idx_iam_enforcement_points_missing
    ON iam_enforcement_points (missing_enforcement, domain_id);

CREATE TABLE IF NOT EXISTS iam_enforcement_mode_configs (
    id VARCHAR(64) NOT NULL,
    scope_key VARCHAR(200) NOT NULL,
    domain_id VARCHAR(80) NOT NULL,
    service_name VARCHAR(120) NOT NULL,
    operation_name VARCHAR(120) NOT NULL,
    resource_type VARCHAR(80) NOT NULL,
    company_id BIGINT,
    current_mode VARCHAR(32) NOT NULL,
    adapter_id VARCHAR(64) NOT NULL,
    adapter_version VARCHAR(32) NOT NULL,
    release_id VARCHAR(64),
    pilot_eligible BOOLEAN NOT NULL DEFAULT FALSE,
    pilot_cohort VARCHAR(120),
    emergency_restricted BOOLEAN NOT NULL DEFAULT FALSE,
    security_revision BIGINT NOT NULL DEFAULT 1,
    updated_by VARCHAR(160) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_enforcement_mode_configs PRIMARY KEY (id),
    CONSTRAINT uk_iam_enforcement_mode_scope UNIQUE (scope_key),
    CONSTRAINT fk_iam_enforcement_mode_adapter FOREIGN KEY (adapter_id) REFERENCES iam_domain_adapters (id),
    CONSTRAINT chk_iam_enforcement_mode CHECK (current_mode IN (
        'LEGACY_ONLY', 'LEGACY_WITH_SHADOW', 'DUAL_RESTRICTIVE', 'CANONICAL_PILOT',
        'CANONICAL_ENFORCED', 'RESTRICTED', 'DISABLED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_iam_enforcement_mode_domain_tenant
    ON iam_enforcement_mode_configs (domain_id, company_id, current_mode);

CREATE TABLE IF NOT EXISTS iam_enforcement_mode_history (
    id BIGSERIAL NOT NULL,
    config_id VARCHAR(64) NOT NULL,
    domain_id VARCHAR(80) NOT NULL,
    company_id BIGINT,
    previous_mode VARCHAR(32) NOT NULL,
    next_mode VARCHAR(32) NOT NULL,
    actor VARCHAR(160) NOT NULL,
    reason VARCHAR(500) NOT NULL,
    evidence_digest VARCHAR(64) NOT NULL,
    resulting_revision BIGINT NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_iam_enforcement_mode_history PRIMARY KEY (id),
    CONSTRAINT fk_iam_enforcement_mode_history_cfg FOREIGN KEY (config_id) REFERENCES iam_enforcement_mode_configs (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_iam_enforcement_mode_history_cfg
    ON iam_enforcement_mode_history (config_id, created_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS iam_policy_consumers (
    id VARCHAR(64) NOT NULL,
    service_name VARCHAR(120) NOT NULL,
    domain_id VARCHAR(80) NOT NULL,
    evaluator_version VARCHAR(32) NOT NULL,
    adapter_id VARCHAR(64),
    adapter_version VARCHAR(32) NOT NULL,
    expected_release_id VARCHAR(64),
    acknowledged_release_id VARCHAR(64),
    acknowledged_sequence BIGINT NOT NULL DEFAULT 0,
    acknowledged_digest CHAR(64),
    policy_revision BIGINT NOT NULL DEFAULT 0,
    security_revision BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(32) NOT NULL,
    last_acknowledged_at TIMESTAMPTZ,
    last_reconciled_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_policy_consumers PRIMARY KEY (id),
    CONSTRAINT uk_iam_policy_consumers_service_domain UNIQUE (service_name, domain_id),
    CONSTRAINT fk_iam_policy_consumers_adapter FOREIGN KEY (adapter_id) REFERENCES iam_domain_adapters (id) ON DELETE SET NULL,
    CONSTRAINT chk_iam_policy_consumers_status CHECK (status IN ('PENDING', 'ACKNOWLEDGED', 'STALE', 'INCOMPATIBLE', 'FAILED', 'SUSPENDED'))
);

CREATE INDEX IF NOT EXISTS idx_iam_policy_consumers_status
    ON iam_policy_consumers (status, domain_id);

CREATE TABLE IF NOT EXISTS iam_policy_consumer_acks (
    id BIGSERIAL NOT NULL,
    consumer_id VARCHAR(64) NOT NULL,
    release_id VARCHAR(64) NOT NULL,
    sequence_number BIGINT NOT NULL,
    manifest_digest CHAR(64) NOT NULL,
    evaluator_version VARCHAR(32) NOT NULL,
    status VARCHAR(32) NOT NULL,
    failure_reason VARCHAR(500),
    acknowledged_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_iam_policy_consumer_acks PRIMARY KEY (id),
    CONSTRAINT fk_iam_policy_consumer_acks_consumer FOREIGN KEY (consumer_id) REFERENCES iam_policy_consumers (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_iam_policy_consumer_acks_consumer
    ON iam_policy_consumer_acks (consumer_id, acknowledged_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS iam_shadow_evaluations (
    id VARCHAR(64) NOT NULL,
    correlation_id VARCHAR(120) NOT NULL,
    company_id BIGINT,
    domain_id VARCHAR(80) NOT NULL,
    adapter_id VARCHAR(64) NOT NULL,
    enforcement_point_id VARCHAR(100) NOT NULL,
    resource_type VARCHAR(80) NOT NULL,
    action_name VARCHAR(80) NOT NULL,
    legacy_outcome VARCHAR(24) NOT NULL,
    canonical_outcome VARCHAR(24) NOT NULL,
    completeness VARCHAR(32) NOT NULL,
    legacy_obligations_json JSONB NOT NULL,
    canonical_obligations_json JSONB NOT NULL,
    policy_release_id VARCHAR(64),
    policy_revision BIGINT NOT NULL DEFAULT 0,
    legacy_version VARCHAR(32) NOT NULL,
    evaluator_version VARCHAR(32) NOT NULL,
    adapter_version VARCHAR(32) NOT NULL,
    sampled BOOLEAN NOT NULL DEFAULT FALSE,
    isolation_verified BOOLEAN NOT NULL DEFAULT TRUE,
    evaluated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_iam_shadow_evaluations PRIMARY KEY (id)
);

CREATE INDEX IF NOT EXISTS idx_iam_shadow_evaluations_domain_time
    ON iam_shadow_evaluations (domain_id, evaluated_at DESC, id DESC);
CREATE INDEX IF NOT EXISTS idx_iam_shadow_evaluations_tenant_time
    ON iam_shadow_evaluations (company_id, evaluated_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS iam_decision_comparisons (
    id VARCHAR(64) NOT NULL,
    shadow_evaluation_id VARCHAR(64),
    company_id BIGINT,
    domain_id VARCHAR(80) NOT NULL,
    adapter_id VARCHAR(64) NOT NULL,
    enforcement_point_id VARCHAR(100) NOT NULL,
    legacy_outcome VARCHAR(24) NOT NULL,
    canonical_outcome VARCHAR(24) NOT NULL,
    classification VARCHAR(40) NOT NULL,
    comparability_status VARCHAR(32) NOT NULL,
    obligation_discrepancy BOOLEAN NOT NULL DEFAULT FALSE,
    field_discrepancy BOOLEAN NOT NULL DEFAULT FALSE,
    tenant_discrepancy BOOLEAN NOT NULL DEFAULT FALSE,
    resource_discrepancy BOOLEAN NOT NULL DEFAULT FALSE,
    auth_discrepancy BOOLEAN NOT NULL DEFAULT FALSE,
    explicit_deny_discrepancy BOOLEAN NOT NULL DEFAULT FALSE,
    grant_boundary_discrepancy BOOLEAN NOT NULL DEFAULT FALSE,
    policy_release_id VARCHAR(64),
    security_revision BIGINT NOT NULL DEFAULT 0,
    evidence_digest CHAR(64) NOT NULL,
    reproduced_simulation_id VARCHAR(64),
    compared_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_iam_decision_comparisons PRIMARY KEY (id),
    CONSTRAINT fk_iam_decision_comparisons_shadow FOREIGN KEY (shadow_evaluation_id) REFERENCES iam_shadow_evaluations (id) ON DELETE SET NULL,
    CONSTRAINT chk_iam_decision_comparisons_class CHECK (classification IN (
        'EXACT_MATCH', 'OUTCOME_MATCH_RESTRICTION_DIFF', 'ACCESS_EXPANSION',
        'ACCESS_REDUCTION', 'INCOMPLETE_COMPARISON', 'UNSUPPORTED_SEMANTICS'
    ))
);

CREATE INDEX IF NOT EXISTS idx_iam_decision_comparisons_domain_time
    ON iam_decision_comparisons (domain_id, classification, compared_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS iam_enforcement_discrepancies (
    id VARCHAR(64) NOT NULL,
    dedup_key VARCHAR(200) NOT NULL,
    company_id BIGINT,
    domain_id VARCHAR(80) NOT NULL,
    adapter_id VARCHAR(64) NOT NULL,
    enforcement_point_id VARCHAR(100) NOT NULL,
    classification VARCHAR(64) NOT NULL,
    severity VARCHAR(24) NOT NULL,
    lifecycle_state VARCHAR(40) NOT NULL,
    baseline_outcome VARCHAR(24) NOT NULL,
    canonical_outcome VARCHAR(24) NOT NULL,
    changed_restrictions_json JSONB NOT NULL,
    policy_release_id VARCHAR(64),
    security_revision BIGINT NOT NULL DEFAULT 0,
    owner_id VARCHAR(120),
    remediation_evidence VARCHAR(1000),
    intentional_approval_actor VARCHAR(160),
    intentional_justification VARCHAR(500),
    occurrence_count BIGINT NOT NULL DEFAULT 1,
    detected_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_enforcement_discrepancies PRIMARY KEY (id),
    CONSTRAINT uk_iam_enforcement_discrepancies_dedup UNIQUE (dedup_key),
    CONSTRAINT chk_iam_enforcement_discrepancies_sev CHECK (severity IN ('CRITICAL', 'HIGH', 'MEDIUM', 'LOW', 'INFO')),
    CONSTRAINT chk_iam_enforcement_discrepancies_state CHECK (lifecycle_state IN (
        'DETECTED', 'TRIAGED', 'UNDER_INVESTIGATION', 'REMEDIATION_REQUIRED',
        'REMEDIATED', 'VERIFICATION_PENDING', 'VERIFIED', 'APPROVED_INTENTIONAL_DIFFERENCE', 'REOPENED'
    ))
);

CREATE INDEX IF NOT EXISTS idx_iam_enforcement_discrepancies_domain_sev
    ON iam_enforcement_discrepancies (domain_id, severity, lifecycle_state, updated_at DESC);
CREATE INDEX IF NOT EXISTS idx_iam_enforcement_discrepancies_tenant
    ON iam_enforcement_discrepancies (company_id, lifecycle_state);

CREATE TABLE IF NOT EXISTS iam_discrepancy_audit (
    id BIGSERIAL NOT NULL,
    discrepancy_id VARCHAR(64) NOT NULL,
    action VARCHAR(40) NOT NULL,
    previous_state VARCHAR(40),
    next_state VARCHAR(40) NOT NULL,
    actor VARCHAR(160) NOT NULL,
    details VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_iam_discrepancy_audit PRIMARY KEY (id),
    CONSTRAINT fk_iam_discrepancy_audit_disc FOREIGN KEY (discrepancy_id) REFERENCES iam_enforcement_discrepancies (id) ON DELETE CASCADE
);

CREATE INDEX IF NOT EXISTS idx_iam_discrepancy_audit_disc
    ON iam_discrepancy_audit (discrepancy_id, created_at DESC, id DESC);

CREATE TABLE IF NOT EXISTS iam_security_revisions (
    id BIGSERIAL NOT NULL,
    revision_scope_key VARCHAR(160) NOT NULL,
    revision_type VARCHAR(40) NOT NULL,
    tenant_id BIGINT,
    principal_id BIGINT,
    current_revision BIGINT NOT NULL DEFAULT 1,
    updated_by VARCHAR(160) NOT NULL,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT pk_iam_security_revisions PRIMARY KEY (id),
    CONSTRAINT uk_iam_security_revisions_scope UNIQUE (revision_scope_key),
    CONSTRAINT chk_iam_security_revisions_val CHECK (current_revision >= 1)
);

CREATE INDEX IF NOT EXISTS idx_iam_security_revisions_type_tenant
    ON iam_security_revisions (revision_type, tenant_id);

CREATE TABLE IF NOT EXISTS iam_enforcement_verification_runs (
    id VARCHAR(64) NOT NULL,
    scope VARCHAR(64) NOT NULL,
    domain_id VARCHAR(80),
    readiness_decision VARCHAR(24) NOT NULL,
    pg_verified BOOLEAN NOT NULL DEFAULT FALSE,
    redis_verified BOOLEAN NOT NULL DEFAULT FALSE,
    parity_coverage_pct NUMERIC(5, 2) NOT NULL DEFAULT 0.00,
    unresolved_critical_count INT NOT NULL DEFAULT 0,
    unresolved_high_count INT NOT NULL DEFAULT 0,
    evidence_json JSONB NOT NULL,
    executed_by VARCHAR(160) NOT NULL,
    executed_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT pk_iam_enforcement_verification_runs PRIMARY KEY (id),
    CONSTRAINT chk_iam_enforcement_verification_decision CHECK (readiness_decision IN ('GO', 'CONDITIONAL_GO', 'NO_GO'))
);

CREATE INDEX IF NOT EXISTS idx_iam_enforcement_verification_scope_time
    ON iam_enforcement_verification_runs (scope, executed_at DESC, id DESC);
