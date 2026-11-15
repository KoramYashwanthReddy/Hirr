-- ==============================================================================================
-- Migration V295_47: Enterprise Single Sign-On, Identity Federation & Automated User Provisioning
-- Phase 29: Enterprise Identity Federation, Single Sign-On & Directory Synchronization (Module 133)
-- Invariants Enforced: INV-SSO-01 through INV-SSO-08
-- ==============================================================================================

-- 1. Enterprise SSO Configurations
CREATE TABLE IF NOT EXISTS app_sso_configurations (
    id BIGSERIAL PRIMARY KEY,
    config_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    idp_type VARCHAR(32) NOT NULL, -- OKTA, MICROSOFT_ENTRA, GOOGLE_WORKSPACE, OIDC_GENERIC
    display_name VARCHAR(120) NOT NULL,
    issuer_url VARCHAR(500) NOT NULL,
    client_id VARCHAR(255) NOT NULL,
    client_secret_encrypted VARCHAR(500),
    authorization_endpoint VARCHAR(500) NOT NULL,
    token_endpoint VARCHAR(500) NOT NULL,
    userinfo_endpoint VARCHAR(500),
    jwks_uri VARCHAR(500) NOT NULL,
    corporate_domain VARCHAR(120) NOT NULL,
    enforcement_mode VARCHAR(32) NOT NULL DEFAULT 'OPTIONAL', -- OPTIONAL, REQUIRED_FOR_MEMBERS, DISABLED
    provisioning_mode VARCHAR(32) NOT NULL DEFAULT 'JIT_AND_SCIM', -- JUST_IN_TIME, SCIM_ONLY, JIT_AND_SCIM, MANUAL
    default_company_role VARCHAR(32) NOT NULL DEFAULT 'INTERVIEWER',
    status VARCHAR(32) NOT NULL DEFAULT 'DRAFT', -- DRAFT, PENDING_VALIDATION, VALIDATED, ACTIVE, DISABLED, VALIDATION_FAILED
    last_validated_at TIMESTAMP,
    last_auth_at TIMESTAMP,
    version INT NOT NULL DEFAULT 1,
    created_by VARCHAR(100) NOT NULL,
    updated_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sso_config_company_domain UNIQUE (company_id, corporate_domain)
);

CREATE INDEX IF NOT EXISTS idx_sso_config_company_id ON app_sso_configurations(company_id);
CREATE INDEX IF NOT EXISTS idx_sso_config_corporate_domain ON app_sso_configurations(corporate_domain);
CREATE INDEX IF NOT EXISTS idx_sso_config_status ON app_sso_configurations(status);

-- 2. OIDC Authentication Transactions (short-lived, 10m TTL)
CREATE TABLE IF NOT EXISTS app_sso_auth_transactions (
    id BIGSERIAL PRIMARY KEY,
    transaction_id VARCHAR(64) NOT NULL UNIQUE,
    config_id VARCHAR(64) NOT NULL REFERENCES app_sso_configurations(config_id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    state VARCHAR(128) NOT NULL UNIQUE,
    nonce VARCHAR(128) NOT NULL,
    code_verifier VARCHAR(128) NOT NULL,
    redirect_uri VARCHAR(500) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'PENDING', -- PENDING, COMPLETED, EXPIRED, FAILED
    initiated_ip VARCHAR(64),
    expires_at TIMESTAMP NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sso_tx_state ON app_sso_auth_transactions(state);
CREATE INDEX IF NOT EXISTS idx_sso_tx_expires_at ON app_sso_auth_transactions(expires_at);

-- 3. Federated Identities Mapping (Stable compound key)
CREATE TABLE IF NOT EXISTS app_sso_federated_identities (
    id BIGSERIAL PRIMARY KEY,
    federated_identity_id VARCHAR(64) NOT NULL UNIQUE,
    config_id VARCHAR(64) NOT NULL REFERENCES app_sso_configurations(config_id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    external_issuer VARCHAR(500) NOT NULL,
    external_subject VARCHAR(255) NOT NULL,
    email VARCHAR(120) NOT NULL,
    first_name VARCHAR(100),
    last_name VARCHAR(100),
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, SUSPENDED, UNLINKED
    first_authenticated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_authenticated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sso_fed_config_subject UNIQUE (config_id, external_subject)
);

CREATE INDEX IF NOT EXISTS idx_sso_fed_user_id ON app_sso_federated_identities(user_id);
CREATE INDEX IF NOT EXISTS idx_sso_fed_company_id ON app_sso_federated_identities(company_id);
CREATE INDEX IF NOT EXISTS idx_sso_fed_email ON app_sso_federated_identities(email);

-- 4. Group-to-Company-Role Mappings
CREATE TABLE IF NOT EXISTS app_sso_role_mappings (
    id BIGSERIAL PRIMARY KEY,
    mapping_id VARCHAR(64) NOT NULL UNIQUE,
    config_id VARCHAR(64) NOT NULL REFERENCES app_sso_configurations(config_id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    external_group_name VARCHAR(120) NOT NULL,
    target_company_role VARCHAR(32) NOT NULL, -- COMPANY_ADMIN, RECRUITER, HIRING_MANAGER, INTERVIEWER
    is_privileged BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    approved_by VARCHAR(100),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uk_sso_role_config_group UNIQUE (config_id, external_group_name)
);

CREATE INDEX IF NOT EXISTS idx_sso_role_config_id ON app_sso_role_mappings(config_id);

-- 5. SCIM 2.0 Enterprise Bearer Credentials
CREATE TABLE IF NOT EXISTS app_sso_scim_credentials (
    id BIGSERIAL PRIMARY KEY,
    credential_id VARCHAR(64) NOT NULL UNIQUE,
    config_id VARCHAR(64) NOT NULL REFERENCES app_sso_configurations(config_id) ON DELETE CASCADE,
    company_id BIGINT NOT NULL REFERENCES companies(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    token_hash_sha256 VARCHAR(64) NOT NULL UNIQUE,
    token_preview VARCHAR(16) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE', -- ACTIVE, REVOKED, ROTATED
    expires_at TIMESTAMP,
    last_used_at TIMESTAMP,
    created_by VARCHAR(100) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sso_scim_token_hash ON app_sso_scim_credentials(token_hash_sha256);
CREATE INDEX IF NOT EXISTS idx_sso_scim_config_id ON app_sso_scim_credentials(config_id);

-- 6. SSO & SCIM Cryptographic Audit Ledger
CREATE TABLE IF NOT EXISTS app_sso_audit_ledger (
    id BIGSERIAL PRIMARY KEY,
    event_id VARCHAR(64) NOT NULL UNIQUE,
    company_id BIGINT,
    entity_type VARCHAR(64) NOT NULL,
    entity_id VARCHAR(64) NOT NULL,
    action VARCHAR(64) NOT NULL,
    previous_state VARCHAR(64),
    new_state VARCHAR(64),
    actor VARCHAR(100) NOT NULL,
    actor_role VARCHAR(100) NOT NULL,
    sha256_checksum VARCHAR(64) NOT NULL,
    metadata_json TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX IF NOT EXISTS idx_sso_ledger_entity ON app_sso_audit_ledger(entity_type, entity_id);
CREATE INDEX IF NOT EXISTS idx_sso_ledger_company ON app_sso_audit_ledger(company_id);
CREATE INDEX IF NOT EXISTS idx_sso_ledger_created_at ON app_sso_audit_ledger(created_at DESC);

-- Baseline Seed Records (Idempotent)
INSERT INTO app_sso_configurations (
    config_id, company_id, idp_type, display_name, issuer_url, client_id, client_secret_encrypted,
    authorization_endpoint, token_endpoint, userinfo_endpoint, jwks_uri, corporate_domain,
    enforcement_mode, provisioning_mode, default_company_role, status, last_validated_at, last_auth_at,
    version, created_by, updated_by, created_at, updated_at
) VALUES 
(
    'SSO-CFG-TECHCORP', 1, 'OKTA', 'TechCorp Okta Workforce', 'https://techcorp.okta.com/oauth2/default',
    'okta-client-techcorp-01', 'enc:aes256:masked-techcorp-secret',
    'https://techcorp.okta.com/oauth2/default/v1/authorize',
    'https://techcorp.okta.com/oauth2/default/v1/token',
    'https://techcorp.okta.com/oauth2/default/v1/userinfo',
    'https://techcorp.okta.com/oauth2/default/v1/keys',
    'techcorp.internal', 'REQUIRED_FOR_MEMBERS', 'JIT_AND_SCIM', 'INTERVIEWER', 'ACTIVE',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP, 1, 'enterprise-architect', 'enterprise-architect',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
),
(
    'SSO-CFG-GLOBALCORP', 2, 'MICROSOFT_ENTRA', 'GlobalCorp Entra ID', 'https://login.microsoftonline.com/globalcorp-tenant-id/v2.0',
    'entra-client-globalcorp-02', 'enc:aes256:masked-globalcorp-secret',
    'https://login.microsoftonline.com/globalcorp-tenant-id/oauth2/v2.0/authorize',
    'https://login.microsoftonline.com/globalcorp-tenant-id/oauth2/v2.0/token',
    'https://graph.microsoft.com/oidc/userinfo',
    'https://login.microsoftonline.com/globalcorp-tenant-id/discovery/v2.0/keys',
    'globalcorp.com', 'OPTIONAL', 'JUST_IN_TIME', 'RECRUITER', 'VALIDATED',
    CURRENT_TIMESTAMP, NULL, 1, 'admin@globalcorp.com', 'admin@globalcorp.com',
    CURRENT_TIMESTAMP, CURRENT_TIMESTAMP
)
ON CONFLICT (config_id) DO NOTHING;

-- Seed Baseline Role Mappings
INSERT INTO app_sso_role_mappings (
    mapping_id, config_id, company_id, external_group_name, target_company_role, is_privileged, is_active, approved_by, created_at
) VALUES
(
    'MAP-TECH-01', 'SSO-CFG-TECHCORP', 1, 'Eng-Interviewers', 'INTERVIEWER', FALSE, TRUE, 'enterprise-architect', CURRENT_TIMESTAMP
),
(
    'MAP-TECH-02', 'SSO-CFG-TECHCORP', 1, 'Talent-Acquisition', 'RECRUITER', FALSE, TRUE, 'enterprise-architect', CURRENT_TIMESTAMP
)
ON CONFLICT (mapping_id) DO NOTHING;

-- Seed Baseline SCIM Credential
INSERT INTO app_sso_scim_credentials (
    credential_id, config_id, company_id, name, token_hash_sha256, token_preview, status, created_by, created_at
) VALUES
(
    'SCIM-CRED-TECH-01', 'SSO-CFG-TECHCORP', 1, 'Okta Automated Sync Agent',
    'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855', 'scim_live_...e3b0',
    'ACTIVE', 'enterprise-architect', CURRENT_TIMESTAMP
)
ON CONFLICT (credential_id) DO NOTHING;

-- Seed Baseline Audit Entry
INSERT INTO app_sso_audit_ledger (
    event_id, company_id, entity_type, entity_id, action, previous_state, new_state, actor, actor_role, sha256_checksum, metadata_json, created_at
) VALUES
(
    'LEDGER-SSO-INIT-01', 1, 'SSO_CONFIGURATION', 'SSO-CFG-TECHCORP', 'SSO_CONFIG_ACTIVATED', 'VALIDATED', 'ACTIVE',
    'enterprise-architect', 'ROLE_ADMIN', 'f865b53623b121fd34ee5426c792e5c33af8c227', '{"enforcement":"REQUIRED_FOR_MEMBERS"}', CURRENT_TIMESTAMP
)
ON CONFLICT (event_id) DO NOTHING;

