# Module 104 Implementation Map (Reconstructed from Code Evidence)

## Architecture Catalog: `src/main/resources/architecture/support-secrets-encryption-api-protection-catalog.json`
```json
{
  "module": "MODULE_104",
  "name": "Secrets Management, Encryption, API Protection & Service Identity Security",
  "phase": "PHASE_21_SECURITY_PRIVACY_COMPLIANCE",
  "version": "1.0.0",
  "domains": [
    {
      "code": "SECRETS_MANAGEMENT",
      "name": "Secrets Management & Safe Configuration",
      "description": "Environment-based secret discovery, validation of mandatory production secrets, elimination of hardcoded fallbacks, and secure rotation workflows without leaking secrets to logs or UI."
    },
    {
      "code": "APPLICATION_ENCRYPTION",
      "name": "Application-Level Encryption & Key Management",
      "description": "Authenticated encryption (AES-256-GCM) with cryptographically secure random nonces, Additional Authenticated Data (AAD) context binding, versioned envelope format, and phased key rotation."
    },
    {
      "code": "API_PROTECTION",
      "name": "API Authentication, Authorization & Abuse Protection",
      "description": "JWT signing-key rotation with key identifiers (kid), strict algorithm enforcement (HS256/384/512), server-side RBAC, tenant isolation, and tiered rate limiting on sensitive operations."
    },
    {
      "code": "SERVICE_IDENTITY_SECURITY",
      "name": "Service-to-Service Identity & Webhook Protection",
      "description": "Cryptographically hashed service credentials (SHA-256), scoped service permissions, constant-time HMAC signature verification, and timestamp-window replay attack defense."
    }
  ],
  "secretInventory": [
    {
      "category": "DATABASE_CREDENTIALS",
      "configSource": "SPRING_DATASOURCE_PASSWORD / DB_PASSWORD",
      "owningComponent": "Spring Data JPA / HikariCP",
      "environment": "ALL",
      "rotationMechanism": "Datasource connection pool reload / deployment restart",
      "loggingRestrictions": "STRICTLY_REDACTED",
      "externalSecretsManagerSupported": true
    },
    {
      "category": "JWT_SIGNING_KEYS",
      "configSource": "JWT_SECRET / hyrrapp.jwt.secret",
      "owningComponent": "JwtTokenProvider / SupportJwtKeyRegistry",
      "environment": "ALL",
      "rotationMechanism": "Multi-key rotation via kid (active key + retained verification keys)",
      "loggingRestrictions": "STRICTLY_REDACTED",
      "externalSecretsManagerSupported": true
    },
    {
      "category": "APPLICATION_ENCRYPTION_KEYS",
      "configSource": "SUPPORT_ENCRYPTION_MASTER_KEY / Environment",
      "owningComponent": "SupportEncryptionService",
      "environment": "ALL",
      "rotationMechanism": "Versioned envelope re-encryption with retired key grace period",
      "loggingRestrictions": "STRICTLY_REDACTED",
      "externalSecretsManagerSupported": true
    },
    {
      "category": "SERVICE_IDENTITY_CREDENTIALS",
      "configSource": "Database (SHA-256 hashed API keys)",
      "owningComponent": "SupportServiceIdentityService",
      "environment": "ALL",
      "rotationMechanism": "Zero-downtime dual-key rotation window with immediate revocation",
      "loggingRestrictions": "STRICTLY_REDACTED",
      "externalSecretsManagerSupported": true
    },
    {
      "category": "WEBHOOK_SIGNING_SECRETS",
      "configSource": "RAZORPAY_WEBHOOK_SECRET / Database encrypted envelope",
      "owningComponent": "WebhookSignatureVerifier / SupportSecretManagementService",
      "environment": "ALL",
      "rotationMechanism": "Per-endpoint secret rotation with verification test",
      "loggingRestrictions": "STRICTLY_REDACTED",
      "externalSecretsManagerSupported": true
    },
    {
      "category": "EXTERNAL_API_CREDENTIALS",
      "configSource": "RAZORPAY_KEY_SECRET, OAUTH_GOOGLE_CLIENT_SECRET, MICROSOFT_CLIENT_SECRET",
      "owningComponent": "Integration Services (Billing, OAuth, Calendar)",
      "environment": "ALL",
      "rotationMechanism": "External provider console rotation followed by environment update",
      "loggingRestrictions": "STRICTLY_REDACTED",
      "externalSecretsManagerSupported": true
    },
    {
      "category": "SMTP_MAIL_CREDENTIALS",
      "configSource": "SPRING_MAIL_PASSWORD / MAIL_PASSWORD",
      "owningComponent": "JavaMailSender / NotificationService",
      "environment": "ALL",
      "rotationMechanism": "SMTP provider app-password update and environment restart",
      "loggingRestrictions": "STRICTLY_REDACTED",
      "externalSecretsManagerSupported": true
    },
    {
      "category": "CACHE_REDIS_CREDENTIALS",
      "configSource": "REDIS_PASSWORD / SPRING_DATA_REDIS_PASSWORD",
      "owningComponent": "LettuceConnectionFactory / RedisCacheManager",
      "environment": "ALL",
      "rotationMechanism": "Redis AUTH credential rotation and pool refresh",
      "loggingRestrictions": "STRICTLY_REDACTED",
      "externalSecretsManagerSupported": true
    }
  ],
  "encryptionStandards": {
    "algorithm": "AES/GCM/NoPadding",
    "keyLengthBits": 256,
    "nonceLengthBytes": 12,
    "tagLengthBits": 128,
    "envelopeFormat": "v1:{keyId}:{iv_base64}:{ciphertext_and_tag_base64}",
    "aadBindingPattern": "{resourceType}:{resourceId}:{fieldIdentifier}",
    "secureRandomAlgorithm": "SHA1PRNG or NativePRNG"
  },
  "jwtRotationStandards": {
    "supportedAlgorithms": [
      "HS256",
      "HS384",
      "HS512"
    ],
    "defaultAlgorithm": "HS256",
    "kidHeaderRequired": false,
    "legacyTokenFallback": true,
    "minimumKeyLengthBits": 256,
    "retainedKeyGracePeriodDays": 7,
    "rejectedAlgorithms": [
      "none",
      "RS256_ON_HMAC",
      "UNKNOWN"
    ]
  },
  "serviceIdentityStandards": {
    "keyPrefix": "hyrr_svc_live_",
    "entropyBytes": 32,
    "hashingAlgorithm": "SHA-256",
    "headerName": "X-Service-Key",
    "comparisonMethod": "MessageDigest.isEqual (Constant-Time)",
    "defaultRateLimitRpm": 120,
    "replayWindowSeconds": 300
  },
  "securityInvariants": [
    "INV-SEC-01: No plaintext production secrets or encryption keys may be committed to source code or logged.",
    "INV-SEC-02: Application-level encryption must use AES-256-GCM with a cryptographically secure, unique 12-byte nonce per operation.",
    "INV-SEC-03: Ciphertext envelopes must bind to Additional Authenticated Data (AAD) preventing ciphertext substitution between resources.",
    "INV-SEC-04: All cryptographic signature comparisons and secret validations must use constant-time comparison (MessageDigest.isEqual).",
    "INV-SEC-05: Auditor zero-mutation guard: ROLE_SUPPORT_AUDITOR and ROLE_SUPPORT_QUALITY_AUDITOR have zero mutation permissions on keys or secrets.",
    "INV-SEC-06: Administrative APIs and UI must never return secret values, raw keys, or plaintext credentials after initial issuance.",
    "INV-SEC-07: Webhook signatures must enforce time-bound replay defense with a maximum drift tolerance of 300 seconds.",
    "INV-SEC-08: Decryption must fail closed if the authentication tag fails, the envelope is malformed, or the key is unrecognized."
  ]
}
```

## Database Migrations
- `src/main/resources/db/manual/V295_18__secrets_encryption_api_protection_service_identity.sql` (tables: support_security_service_identities, support_security_encryption_keys, support_security_key_rotation_history, support_security_webhook_endpoints)

## Verified Backend Code & Endpoints
- `src/main/java/com/hyrrapp/modules/support/authorization/security/SupportSecurityEvaluator.java`
  - Methods: hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, hasPermission, resolveUserCompanyScope, canAccessTicket, canModifyTicket, canCloseTicket, canAssignTicket, canReadInternalNotes, canCreateInternalNote, canReadAttachments, canReadEmailDeliveries, canRetryEmailDelivery, canAccessChatSession, canAcceptChatSession, canConvertChatToTicket, canViewIdentityResolution, canManageIdentityLinks, canViewDeliveryTracking, canManageDeliveryRecovery, canViewSlaPolicies, canManageSlaPolicies
- `src/main/java/com/hyrrapp/modules/support/security/protection/controller/SupportSecurityProtectionController.java`
  - Endpoints: /api/v1/support/security-protection/api/v1/support/security-protection, /api/v1/support/security-protection/catalog, /api/v1/support/security-protection/secrets/health, /api/v1/support/security-protection/encryption/keys, /api/v1/support/security-protection/encryption/keys/active, /api/v1/support/security-protection/encryption/keys/rotate, /api/v1/support/security-protection/encryption/keys/rotation/{rotationId}, /api/v1/support/security-protection/encryption/keys/rotations, /api/v1/support/security-protection/encryption/encrypt, /api/v1/support/security-protection/encryption/decrypt, /api/v1/support/security-protection/service-identities, /api/v1/support/security-protection/service-identities/{serviceCode}, /api/v1/support/security-protection/service-identities/{serviceCode}/rotate, /api/v1/support/security-protection/service-identities/{serviceCode}/revoke, /api/v1/support/security-protection/webhooks/verify, /api/v1/support/security-protection/jwt/key-status
  - Methods: getCatalog, getSecretHealth, listEncryptionKeys, getActiveKey, rotateEncryptionKey, getRotationStatus, getRecentRotations, encrypt, decrypt, listServiceIdentities, getServiceIdentity, createServiceIdentity, rotateServiceKey, revokeServiceIdentity, verifyWebhookSignature, getJwtKeyStatus
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/CreateServiceIdentityRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/DecryptionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/DecryptionResultDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/EncryptedPayloadEnvelope.java`
  - Methods: toCanonicalString, parse
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/EncryptionKeyMetadataDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/EncryptionRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/EncryptionResultDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/KeyRotationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/KeyRotationStatusDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/SecretHealthStatusDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/SecurityProtectionCatalogDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/ServiceIdentityDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/ServiceKeyIssuedResponse.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/WebhookVerificationRequest.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/dto/WebhookVerificationResultDto.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/entity/SupportEncryptionKeyEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/entity/SupportKeyRotationHistoryEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/entity/SupportServiceIdentityEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/entity/SupportWebhookEndpointEntity.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/repository/SupportEncryptionKeyRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/repository/SupportKeyRotationHistoryRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/repository/SupportServiceIdentityRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/repository/SupportWebhookEndpointRepository.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/service/SupportEncryptionService.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/service/SupportJwtKeyRegistry.java`
  - Constants: ALLOWED_ALGORITHMS = Set.of("HS256", "HS384", "HS512")
  - Methods: init, getActiveSigningKey, getVerificationKey, isAlgorithmAllowed, rotateActiveKey, getKeyStatusSummary
- `src/main/java/com/hyrrapp/modules/support/security/protection/service/SupportSecretManagementService.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/service/SupportServiceIdentityService.java`
- `src/main/java/com/hyrrapp/modules/support/security/protection/service/impl/SupportEncryptionServiceImpl.java`
  - Constants: ALGORITHM = "AES/GCM/NoPadding"; GCM_TAG_LENGTH_BITS = 128; GCM_NONCE_LENGTH_BYTES = 12; DEFAULT_PURPOSE = "APPLICATION_DATA_ENCRYPTION"
  - Methods: init, encrypt, encrypt, decrypt, decrypt, listEncryptionKeys, getActiveKeyMetadata, rotateEncryptionKey
- `src/main/java/com/hyrrapp/modules/support/security/protection/service/impl/SupportSecretManagementServiceImpl.java`
  - Constants: CATALOG_RESOURCE_PATH = "architecture/support-secrets-encryption-api-protection-catalog.json"; REPLAY_WINDOW_MILLIS = 300_000L
  - Methods: evaluateSecretHealth, getCatalog, initiateKeyRotation, getRotationStatus, getRecentRotations, verifyWebhookSignature
- `src/main/java/com/hyrrapp/modules/support/security/protection/service/impl/SupportServiceIdentityServiceImpl.java`
  - Constants: KEY_PREFIX = "hyrr_svc_live_"
  - Methods: listServiceIdentities, createServiceIdentity, rotateServiceKey, revokeServiceIdentity, authenticateServiceKey, getServiceIdentity
