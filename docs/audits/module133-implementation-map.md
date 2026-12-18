# Module 133 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/sso-identity-federation-user-provisioning-catalog.json`
```json
{
  "system": "HirrApp Ultimate Enterprise Support Platform",
  "phase": 29,
  "module": {
    "id": 133,
    "code": "MODULE-133",
    "name": "Enterprise Single Sign-On, Identity Federation & Automated User Provisioning",
    "canonicalTitle": "Enterprise Single Sign-On, Identity Federation & Automated User Provisioning",
    "phase": 29,
    "phaseName": "Enterprise Identity Federation, Single Sign-On & Directory Synchronization",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "governance": {
    "architecturePattern": "MODULAR_MONOLITH",
    "runtime": "Java 21 LTS / Spring Boot 3.x",
    "persistence": "PostgreSQL 16 with Flyway migrations",
    "federationProtocols": [
      "OIDC",
      "OAUTH2_AUTH_CODE_PKCE",
      "SCIM_2_0"
    ],
    "supportedIdps": [
      {
        "type": "OKTA",
        "displayName": "Okta Workforce Identity Cloud",
        "protocol": "OIDC",
        "supportsScim": true
      },
      {
        "type": "MICROSOFT_ENTRA",
        "displayName": "Microsoft Entra ID (formerly Azure AD)",
        "protocol": "OIDC",
        "supportsScim": true
      },
      {
        "type": "GOOGLE_WORKSPACE",
        "displayName": "Google Workspace Enterprise",
        "protocol": "OIDC",
        "supportsScim": false
      },
      {
        "type": "OIDC_GENERIC",
        "displayName": "Generic OpenID Connect 1.0 Provider",
        "protocol": "OIDC",
        "supportsScim": false
      }
    ],
    "enforcementModes": [
      "OPTIONAL",
      "REQUIRED_FOR_MEMBERS",
      "DISABLED"
    ],
    "scimVersion": "2.0",
    "scimEndpoints": [
      "/api/v1/scim/v2/ServiceProviderConfig",
      "/api/v1/scim/v2/Users",
      "/api/v1/scim/v2/Users/{id}"
    ],
    "invariants": [
      {
        "code": "INV-SSO-01",
        "name": "Company-Scoped Identity Federation & Domain Association",
        "description": "Enterprise SSO configurations are strictly isolated by company_id. Domain association guarantees that only verified corporate email domains can authenticate through a company's identity provider. Cross-tenant configuration hijacking is blocked.",
        "enforcement": "SsoConfigurationService and corporate domain isolation filter"
      },
      {
        "code": "INV-SSO-02",
        "name": "Cryptographic OIDC State & PKCE Nonce Verification",
        "description": "Every OIDC Authorization Code transaction generates a cryptographically secure, short-lived (10-minute expiry) state, nonce, and PKCE code challenge (S256). Replayed, expired, or tampered authorization codes and callback parameters are rejected.",
        "enforcement": "OidcTransactionManager and PKCE state-nonce validator"
      },
      {
        "code": "INV-SSO-03",
        "name": "Strict Token & Claim Validation via Standard JOSE / OIDC",
        "description": "Incoming ID tokens must be validated: trusted issuer matching company SSO configuration, signature verification, approved asymmetric algorithm (RS256/ES256), audience matching client_id, valid expiration, and matching nonce. Untrusted client claims are rejected.",
        "enforcement": "OidcTokenValidator and Spring Security OAuth2 JOSE engine"
      },
      {
        "code": "INV-SSO-04",
        "name": "Stable Federated Identity Key & Safe Account Linking",
        "description": "External identities are mapped by the compound tuple (issuer, provider_subject, company_id). Email matching alone never automatically merges accounts or elevates privileges without explicit verified account control. Unique constraints prevent multi-account mapping collision.",
        "enforcement": "FederatedIdentityManager and account linking verification gate"
      },
      {
        "code": "INV-SSO-05",
        "name": "Non-Privilege Escalation & Default Authorization Boundary",
        "description": "Federated authentication never automatically grants privileged HirrApp roles (SUPER_ADMIN, ADMIN). Default company role mapping is strictly bounded (INTERVIEWER or RECRUITER). Group-to-role mappings require explicit administrative configuration and audit logging.",
        "enforcement": "RoleMappingEngine and privilege escalation barrier"
      },
      {
        "code": "INV-SSO-06",
        "name": "Configurable Company SSO Enforcement & Break-Glass Recovery",
        "description": "Companies can enforce SSO (OPTIONAL, REQUIRED_FOR_MEMBERS, DISABLED). When REQUIRED, password logins for that company are rejected. To prevent lockout during IDP outages, emergency administrative recovery requires explicit break-glass credentials, audited in the ledger.",
        "enforcement": "SsoEnforcementFilter and break-glass emergency handler"
      },
      {
        "code": "INV-SSO-07",
        "name": "SCIM 2.0 Directory Synchronization & Idempotent Provisioning",
        "description": "SCIM 2.0 endpoints authenticate via hashed enterprise bearer tokens. User provisioning, updates (PATCH/PUT), and deactivation (active=false) are idempotent, transactional, and preserve historical recruitment records without hard deletion.",
        "enforcement": "ScimProvisioningService and idempotent membership syncer"
      },
      {
        "code": "INV-SSO-08",
        "name": "Auditor Zero-Mutation Guard & Cryptographic Audit Ledger",
        "description": "Personnel holding ROLE_SUPPORT_AUDITOR or ROLE_SUPPORT_QUALITY_AUDITOR have strictly read-only visibility into SSO configurations, federated identities, SCIM credentials, and sync logs. All mutations are cryptographically logged with SHA-256 event chaining in app_sso_audit_ledger.",
        "enforcement": "SupportSecurityEvaluator auditor zero-mutation gate and SsoAuditLedger"
      }
    ]
  }
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_47__enterprise_sso_identity_federation_user_provisioning.sql` (tables: app_sso_configurations, app_sso_auth_transactions, app_sso_federated_identities, app_sso_role_mappings, app_sso_scim_credentials, app_sso_audit_ledger)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/sso/controller/EnterpriseSsoController.java`
  - Endpoints: /api/v1/company/{companyId}/sso/config, /api/v1/company/{companyId}/sso/config/{configId}, /api/v1/company/{companyId}/sso/config/{configId}/validate, /api/v1/company/{companyId}/sso/config/{configId}/activate, /api/v1/company/{companyId}/sso/config/{configId}/enforce, /api/v1/sso/initiate, /api/v1/sso/callback, /api/v1/company/{companyId}/sso/identities, /api/v1/company/{companyId}/sso/identities/{identityId}/unlink, /api/v1/company/{companyId}/sso/role-mappings, /api/v1/company/{companyId}/sso/role-mappings/{mappingId}, /api/v1/company/{companyId}/sso/scim-credentials, /api/v1/company/{companyId}/sso/scim-credentials/{credentialId}/revoke
  - Methods: getCatalog, getSummary, getAuditLedger, getConfig, createConfig, updateConfig, validateConfig, activateConfig, updateEnforcement, initiateSso, processCallback, listIdentities, unlinkIdentity, listRoleMappings, createRoleMapping, deleteRoleMapping, listScimCredentials, generateScimCredential, revokeScimCredential
- `src/main/java/com/hyrrapp/common/sso/controller/ScimProvisioningController.java`
  - Endpoints: /api/v1/scim/v2/api/v1/scim/v2, /api/v1/scim/v2/ServiceProviderConfig, /api/v1/scim/v2/Users, /api/v1/scim/v2/Users/{id}
  - Methods: getServiceProviderConfig, getUsers, getUser, createUser, patchUser
- `src/main/java/com/hyrrapp/common/sso/dto/ScimServiceProviderConfigDto.java`
- `src/main/java/com/hyrrapp/common/sso/entity/SsoAuditLedgerEntity.java`
- `src/main/java/com/hyrrapp/common/sso/entity/SsoAuthTransactionEntity.java`
- `src/main/java/com/hyrrapp/common/sso/entity/SsoConfigurationEntity.java`
- `src/main/java/com/hyrrapp/common/sso/entity/SsoFederatedIdentityEntity.java`
- `src/main/java/com/hyrrapp/common/sso/entity/SsoRoleMappingEntity.java`
- `src/main/java/com/hyrrapp/common/sso/entity/SsoScimCredentialEntity.java`
- `src/main/java/com/hyrrapp/common/sso/repository/SsoAuditLedgerRepository.java`
- `src/main/java/com/hyrrapp/common/sso/repository/SsoAuthTransactionRepository.java`
- `src/main/java/com/hyrrapp/common/sso/repository/SsoConfigurationRepository.java`
- `src/main/java/com/hyrrapp/common/sso/repository/SsoFederatedIdentityRepository.java`
- `src/main/java/com/hyrrapp/common/sso/repository/SsoRoleMappingRepository.java`
- `src/main/java/com/hyrrapp/common/sso/repository/SsoScimCredentialRepository.java`
- `src/main/java/com/hyrrapp/common/sso/service/impl/EnterpriseSsoServiceImpl.java`
  - Constants: CATALOG_RESOURCE = "architecture/sso-identity-federation-user-provisioning-catalog.json"
  - Methods: getCatalog, getSummary, getConfigByCompany, getConfigById, createConfig, updateConfig, validateConfig, activateConfig, updateEnforcement, initiateSso, processCallback, processCallback, listFederatedIdentities, unlinkFederatedIdentity, listRoleMappings, createRoleMapping, deleteRoleMapping, listScimCredentials, generateScimCredential, revokeScimCredential, getAuditLedger, isSsoRequiredForEmail, validateScimBearerToken, scimGetServiceProviderConfig, scimGetUsers
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
