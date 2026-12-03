CREATE TABLE IF NOT EXISTS role_hierarchy_definitions (
    id BIGSERIAL NOT NULL,
    tenant_id BIGINT,
    name VARCHAR(120) NOT NULL,
    version BIGINT NOT NULL DEFAULT 1,
    status VARCHAR(20) NOT NULL,
    created_by VARCHAR(160) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    published_at TIMESTAMPTZ,
    CONSTRAINT pk_role_hierarchy_definitions PRIMARY KEY (id),
    CONSTRAINT chk_role_hierarchy_definition_status CHECK (status IN ('DRAFT', 'PUBLISHED', 'RETIRED')),
    CONSTRAINT chk_role_hierarchy_definition_version CHECK (version > 0)
);

CREATE INDEX IF NOT EXISTS idx_role_hierarchy_definitions_tenant_status
    ON role_hierarchy_definitions (tenant_id, status);

CREATE TABLE IF NOT EXISTS role_hierarchy_relationships (
    id BIGSERIAL NOT NULL,
    definition_id BIGINT NOT NULL,
    inheriting_role VARCHAR(120) NOT NULL,
    inherited_role VARCHAR(120) NOT NULL,
    relationship_type VARCHAR(32) NOT NULL,
    scope VARCHAR(120),
    provenance VARCHAR(160) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_role_hierarchy_relationships PRIMARY KEY (id),
    CONSTRAINT fk_role_hierarchy_relationship_definition FOREIGN KEY (definition_id)
        REFERENCES role_hierarchy_definitions (id) ON DELETE CASCADE,
    CONSTRAINT uk_role_hierarchy_relationship UNIQUE (definition_id, inheriting_role, inherited_role, relationship_type),
    CONSTRAINT chk_role_hierarchy_relationship_type CHECK (relationship_type IN ('PERMISSION_INHERITANCE', 'ROLE_COMPOSITION')),
    CONSTRAINT chk_role_hierarchy_no_self_edge CHECK (inheriting_role <> inherited_role)
);

CREATE INDEX IF NOT EXISTS idx_role_hierarchy_relationships_definition_from
    ON role_hierarchy_relationships (definition_id, inheriting_role);

CREATE INDEX IF NOT EXISTS idx_role_hierarchy_relationships_definition_to
    ON role_hierarchy_relationships (definition_id, inherited_role);

CREATE TABLE IF NOT EXISTS role_hierarchy_audit_events (
    id BIGSERIAL NOT NULL,
    definition_id BIGINT NOT NULL,
    tenant_id BIGINT,
    action VARCHAR(40) NOT NULL,
    actor VARCHAR(160) NOT NULL,
    details VARCHAR(1000) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL,
    CONSTRAINT pk_role_hierarchy_audit_events PRIMARY KEY (id),
    CONSTRAINT fk_role_hierarchy_audit_definition FOREIGN KEY (definition_id)
        REFERENCES role_hierarchy_definitions (id)
);

CREATE INDEX IF NOT EXISTS idx_role_hierarchy_audit_definition_created
    ON role_hierarchy_audit_events (definition_id, created_at);
