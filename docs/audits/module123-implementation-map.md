# Module 123 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/secrets-management-credential-rotation-catalog.json`
```json
{
  "system": "HirrApp Ultimate Enterprise Support Platform",
  "phase": 25,
  "module": {
    "id": 123,
    "code": "MODULE-123",
    "name": "Secrets Management, Credential Rotation & Production Configuration Security",
    "canonicalTitle": "Secrets Management, Credential Rotation & Production Configuration Security",
    "phase": 25,
    "phaseName": "Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance",
    "status": "ACTIVE",
    "version": "1.0.0"
  },
  "governance": {
    "architecturePattern": "MODULAR_MONOLITH",
    "runtime": "Java 21 LTS / Spring Boot 3.x",
    "persistence": "PostgreSQL 16 with Flyway migrations",
    "secretsManagementPattern": "Safe Dual-Key Cryptographic Rotation & Centralized Configuration Security",
    "zeroPlaintextExposure": true,
    "auditorZeroMutationGuard": true
  },
  "invariants": [
    {
      "code": "INV-SEC-01",
      "name": "Authoritative Centralized Configuration & Environment Separation",
      "description": "Production secrets, credentials, and API keys must never be committed to source control or hardcoded in application default profiles. Configurations are strictly segregated by environment profiles (dev, test, staging, prod) using centralized externalized vaults or environment variables.",
      "enforcement": "Spring Environment, DotenvEnvironmentPostProcessor, and git-secret checks block unencrypted production secrets in source code."
    },
    {
      "code": "INV-SEC-02",
      "name": "Production Startup Configuration Validation",
      "description": "The application must fail fast at startup if critical production configuration properties are missing, use weak defaults, or violate security thresholds (e.g. JWT secret < 256 bits, debug mode enabled in prod, unprotected Actuator endpoints).",
      "enforcement": "SecretsManagementService.validateProductionConfiguration() and StartupConfigValidator perform pre-flight compliance audits."
    },
    {
      "code": "INV-SEC-03",
      "name": "Zero Plaintext Secret Exposure",
      "description": "Secrets, credentials, private keys, and tokens must never appear in plaintext in logs, exception traces, HTTP response payloads, or frontend web client code. Secrets must be safely masked (e.g., sk_live_...4f8a) when rendered in administrative views.",
      "enforcement": "SensitiveDataRedactor, SecretsManagementService.maskSecretValue(), and JSON serialization exclusions prevent plaintext leaks."
    },
    {
      "code": "INV-SEC-04",
      "name": "Safe Dual-Key Credential & Cryptographic Rotation",
      "description": "Credential and cryptographic key rotation must support zero-downtime dual-key overlap periods. During active rotation, the new key is activated for signing/writing while the outgoing key remains valid for verifying/reading until the overlap grace window expires.",
      "enforcement": "app_secret_versions tracks key states [ACTIVE, RETIRING, RETIRED, REVOKED] and SecretsManagementService orchestrates graceful overlap transitions."
    },
    {
      "code": "INV-SEC-05",
      "name": "JWT Signing Key Rotation & Verification Overlap",
      "description": "When rotating JWT signing secrets, newly issued tokens must be signed with the active key version while in-flight tokens signed with retiring keys are validated until expiry, preventing user session invalidation storms.",
      "enforcement": "JwtTokenProvider multi-key verification and AppSecretVersionEntity retirement grace windows."
    },
    {
      "code": "INV-SEC-06",
      "name": "Production Profile Hardening & Management Endpoint Protection",
      "description": "Management and diagnostic endpoints (Actuator, env, heapdump) must be strictly locked down, sensitive endpoints disabled, and administrative access restricted to privileged identities with multi-factor or step-up reauthentication.",
      "enforcement": "SecurityConfig route matchers and ProductionConfigAuditEntity compliance enforcement."
    },
    {
      "code": "INV-SEC-07",
      "name": "CI/CD & Build-Time Secret Hygiene",
      "description": "Build pipelines and CI/CD artifacts must enforce secret hygiene through placeholder-only configuration templates, automated secret scanning gates, and strict exclusion of local environment (.env) files.",
      "enforcement": "Pre-commit and CI verification gates, .gitignore compliance rules, and automated credential pattern scanners."
    },
    {
      "code": "INV-SEC-08",
      "name": "Immutable Cryptographic Secret & Rotation Audit Ledger",
      "description": "All credential rotation events, configuration audits, retirement actions, and potential secret exposure detections must be recorded in an immutable, append-only audit ledger secured with SHA-256 payload integrity hashing.",
      "enforcement": "app_secrets_security_audit_ledger table with SHA-256 integrity digest computation on every mutation."
    }
  ],
  "secretCategories": [
    {
      "category": "DATABASE_CREDENTIAL",
      "description": "PostgreSQL database credentials and connection strings",
      "defaultRotationDays": 90,
      "requiresDualKeyOverlap": true
    },
    {
      "category": "JWT_SIGNING_KEY",
      "description": "Cryptographic HMAC/RSA keys for authentication tokens",
      "defaultRotationDays": 30,
      "requiresDualKeyOverlap": true
    },
    {
      "category": "EMAIL_PROVIDER_KEY",
      "description": "SMTP / SendGrid / SES API keys for support communication",
      "defaultRotationDays": 60,
      "requiresDualKeyOverlap": false
    },
    {
      "category": "REDIS_CREDENTIAL",
      "description": "Redis cluster password and session store credentials",
      "defaultRotationDays": 90,
      "requiresDualKeyOverlap": true
    },
    {
      "category": "WEBHOOK_SIGNING_SECRET",
      "description": "HMAC secret keys for verifying inbound/outbound support webhooks",
      "defaultRotationDays": 45,
      "requiresDualKeyOverlap": true
    },
    {
      "category": "PAYMENT_GATEWAY_KEY",
      "description": "Razorpay / Stripe API secret keys and webhook endpoints",
      "defaultRotationDays": 60,
      "requiresDualKeyOverlap": true
    },
    {
      "category": "ENCRYPTION_MASTER_KEY",
      "description": "Envelope encryption master key (AES-256-GCM) for data at rest",
      "defaultRotationDays": 180,
      "requiresDualKeyOverlap": true
    }
  ],
  "rotationLifecycleStates": [
    "ACTIVE",
    "RETIRING",
    "RETIRED",
    "REVOKED"
  ],
  "complianceRules": [
    {
      "ruleId": "RULE-01",
      "name": "JWT Secret Key Strength",
      "severity": "CRITICAL",
      "description": "Production JWT secret must be at least 256 bits (32 bytes) of high-entropy key material and cannot match known sample values."
    },
    {
      "ruleId": "RULE-02",
      "name": "Actuator Management Exposure Lock",
      "severity": "HIGH",
      "description": "Management endpoints such as /actuator/env, /actuator/heapdump, and /actuator/beans must be disabled or strictly guarded in production."
    },
    {
      "ruleId": "RULE-03",
      "name": "Debug & Verbose Logging Suppression",
      "severity": "HIGH",
      "description": "Framework debug logging and SQL parameter logging must be disabled in production profiles to prevent credential leaks."
    },
    {
      "ruleId": "RULE-04",
      "name": "Database SSL/TLS Enforcement",
      "severity": "HIGH",
      "description": "Database connection URLs must enforce encrypted transport (sslmode=require or equivalent) in production environments."
    },
    {
      "ruleId": "RULE-05",
      "name": "CORS Credential Wildcard Restriction",
      "severity": "CRITICAL",
      "description": "CORS configurations must never combine wildcard origin '*' with allowCredentials=true."
    },
    {
      "ruleId": "RULE-06",
      "name": "Interactive Documentation Hardening",
      "severity": "MEDIUM",
      "description": "Swagger UI / OpenAPI interactive documentation endpoints should be authenticated or disabled on public production endpoints."
    }
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_37__secrets_management_credential_rotation_security.sql` (tables: app_secrets_metadata, app_secret_versions, app_credential_rotation_jobs, app_production_config_audits, app_secrets_security_audit_ledger)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/common/secrets/controller/SecretsManagementController.java`
  - Endpoints: /api/v1/support/secrets-management/api/v1/support/secrets-management, /api/v1/support/secrets-management/catalog, /api/v1/support/secrets-management/summary, /api/v1/support/secrets-management/secrets, /api/v1/support/secrets-management/secrets/{secretKey}/versions, /api/v1/support/secrets-management/rotate, /api/v1/support/secrets-management/retire, /api/v1/support/secrets-management/validate-config, /api/v1/support/secrets-management/audit-ledger
  - Methods: getCatalog, getSummary, getSecrets, getSecretVersions, rotateCredential, retireSecretVersion, validateConfiguration, getAuditLedger
- `src/main/java/com/hyrrapp/common/secrets/dto/ProductionConfigValidationResultDto.java`
- `src/main/java/com/hyrrapp/common/secrets/dto/RetireSecretVersionRequest.java`
- `src/main/java/com/hyrrapp/common/secrets/dto/RotateCredentialRequest.java`
- `src/main/java/com/hyrrapp/common/secrets/dto/RotateCredentialResultDto.java`
- `src/main/java/com/hyrrapp/common/secrets/dto/SecretMetadataDto.java`
- `src/main/java/com/hyrrapp/common/secrets/dto/SecretVersionDto.java`
- `src/main/java/com/hyrrapp/common/secrets/dto/SecretsAuditDto.java`
- `src/main/java/com/hyrrapp/common/secrets/dto/SecretsCatalogDto.java`
- `src/main/java/com/hyrrapp/common/secrets/dto/SecretsSummaryDto.java`
- `src/main/java/com/hyrrapp/common/secrets/entity/AppCredentialRotationJobEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/secrets/entity/AppSecretMetadataEntity.java`
  - Methods: onPrePersist, onPreUpdate
- `src/main/java/com/hyrrapp/common/secrets/entity/AppSecretVersionEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/secrets/entity/ProductionConfigAuditEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/secrets/entity/SecretsSecurityAuditLedgerEntity.java`
  - Methods: onPrePersist
- `src/main/java/com/hyrrapp/common/secrets/repository/AppCredentialRotationJobRepository.java`
- `src/main/java/com/hyrrapp/common/secrets/repository/AppSecretMetadataRepository.java`
- `src/main/java/com/hyrrapp/common/secrets/repository/AppSecretVersionRepository.java`
- `src/main/java/com/hyrrapp/common/secrets/repository/ProductionConfigAuditRepository.java`
- `src/main/java/com/hyrrapp/common/secrets/repository/SecretsSecurityAuditLedgerRepository.java`
- `src/main/java/com/hyrrapp/common/secrets/service/SecretsManagementService.java`
- `src/main/java/com/hyrrapp/common/secrets/service/impl/SecretsManagementServiceImpl.java`
  - Methods: init, getCatalog, getSummary, getSecretsMetadata, getSecretVersions, rotateCredential, retireSecretVersion, validateProductionConfiguration, getAuditLedger, maskSecretValue, recordSecretAudit
- `src/main/java/com/hyrrapp/config/SecurityConfig.java`
  - Methods: securityFilterChain, authenticationManager, passwordEncoder, csrfTokenRepository, corsConfigurationSource
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
