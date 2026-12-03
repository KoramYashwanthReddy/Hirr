-- Persist registry evidence without activating role assignments or mappings.
CREATE TABLE iam_canonical_roles (
    id BIGSERIAL PRIMARY KEY,
    canonical_id VARCHAR(160) NOT NULL UNIQUE,
    namespace VARCHAR(60) NOT NULL,
    role_code VARCHAR(80) NOT NULL,
    tenant_id BIGINT REFERENCES companies(id),
    scope_type VARCHAR(16) NOT NULL,
    classification VARCHAR(80) NOT NULL,
    owner VARCHAR(160) NOT NULL,
    provenance VARCHAR(500) NOT NULL,
    description VARCHAR(1000) NOT NULL,
    protected_role BOOLEAN NOT NULL DEFAULT TRUE,
    lifecycle VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_canonical_role_id CHECK (canonical_id = namespace || ':' || role_code),
    CONSTRAINT chk_canonical_role_namespace CHECK (namespace ~ '^[A-Z][A-Z0-9_]{0,59}$'),
    CONSTRAINT chk_canonical_role_code CHECK (role_code ~ '^[A-Z][A-Z0-9_]{0,79}$'),
    CONSTRAINT chk_canonical_role_scope CHECK ((scope_type = 'PLATFORM' AND tenant_id IS NULL) OR (scope_type = 'TENANT' AND tenant_id IS NOT NULL)),
    CONSTRAINT chk_canonical_role_lifecycle CHECK (lifecycle IN ('DRAFT','REVIEWED','RETIRED')),
    CONSTRAINT chk_canonical_role_version CHECK (version >= 0),
    CONSTRAINT uk_canonical_role_tenant_ref UNIQUE (id, tenant_id)
);
CREATE UNIQUE INDEX uk_canonical_role_platform_name ON iam_canonical_roles(namespace, role_code) WHERE tenant_id IS NULL;
CREATE UNIQUE INDEX uk_canonical_role_tenant_name ON iam_canonical_roles(tenant_id, namespace, role_code) WHERE tenant_id IS NOT NULL;
CREATE INDEX idx_canonical_role_tenant_lifecycle ON iam_canonical_roles(tenant_id, lifecycle, id);

CREATE FUNCTION protect_canonical_role_identity() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF (NEW.canonical_id, NEW.namespace, NEW.role_code, NEW.tenant_id, NEW.scope_type)
       IS DISTINCT FROM (OLD.canonical_id, OLD.namespace, OLD.role_code, OLD.tenant_id, OLD.scope_type) THEN
        RAISE EXCEPTION 'canonical role identity is immutable' USING ERRCODE = '23514';
    END IF;
    RETURN NEW;
END; $$;
CREATE TRIGGER trg_canonical_role_identity BEFORE UPDATE ON iam_canonical_roles
FOR EACH ROW EXECUTE FUNCTION protect_canonical_role_identity();

CREATE TABLE iam_canonical_role_versions (
    id BIGSERIAL PRIMARY KEY,
    role_id BIGINT NOT NULL REFERENCES iam_canonical_roles(id),
    revision BIGINT NOT NULL CHECK (revision > 0),
    snapshot TEXT NOT NULL,
    actor_id BIGINT NOT NULL REFERENCES users(id),
    reason VARCHAR(500) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_canonical_role_revision UNIQUE(role_id, revision)
);
CREATE INDEX idx_canonical_role_version_history ON iam_canonical_role_versions(role_id, revision DESC);

CREATE TABLE iam_legacy_role_mappings (
    id BIGSERIAL PRIMARY KEY,
    role_id BIGINT NOT NULL REFERENCES iam_canonical_roles(id),
    tenant_id BIGINT REFERENCES companies(id),
    source VARCHAR(160) NOT NULL,
    legacy_code VARCHAR(160) NOT NULL,
    provenance VARCHAR(500) NOT NULL,
    verification_state VARCHAR(20) NOT NULL DEFAULT 'UNVERIFIED',
    version BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_legacy_role_mapping_state CHECK (verification_state IN ('UNVERIFIED','VERIFIED','REJECTED','RETIRED')),
    CONSTRAINT chk_legacy_role_mapping_version CHECK (version >= 0),
    CONSTRAINT fk_legacy_role_mapping_tenant FOREIGN KEY (role_id, tenant_id) REFERENCES iam_canonical_roles(id, tenant_id)
);
CREATE UNIQUE INDEX uk_legacy_role_mapping_platform ON iam_legacy_role_mappings(source, legacy_code) WHERE tenant_id IS NULL;
CREATE UNIQUE INDEX uk_legacy_role_mapping_tenant ON iam_legacy_role_mappings(tenant_id, source, legacy_code) WHERE tenant_id IS NOT NULL;
CREATE INDEX idx_legacy_role_mapping_role ON iam_legacy_role_mappings(role_id, verification_state);

CREATE FUNCTION validate_legacy_role_mapping_scope() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM iam_canonical_roles r WHERE r.id = NEW.role_id AND r.tenant_id IS NOT DISTINCT FROM NEW.tenant_id) THEN
        RAISE EXCEPTION 'mapping and role tenant differ' USING ERRCODE = '23503';
    END IF;
    RETURN NEW;
END; $$;
CREATE TRIGGER trg_legacy_role_mapping_scope BEFORE INSERT OR UPDATE ON iam_legacy_role_mappings
FOR EACH ROW EXECUTE FUNCTION validate_legacy_role_mapping_scope();

-- History cannot be rewritten by ordinary application operations.
CREATE FUNCTION reject_canonical_role_history_mutation() RETURNS trigger LANGUAGE plpgsql AS $$
BEGIN RAISE EXCEPTION 'canonical role version history is append-only' USING ERRCODE = '42501'; END; $$;
CREATE TRIGGER trg_canonical_role_history_immutable BEFORE UPDATE OR DELETE OR TRUNCATE ON iam_canonical_role_versions
FOR EACH STATEMENT EXECUTE FUNCTION reject_canonical_role_history_mutation();
