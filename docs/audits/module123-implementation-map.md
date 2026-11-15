# Module 123 — Secrets Management, Credential Rotation & Production Configuration Security
## Implementation Map & Configuration Hardening Specification

**Project:** HirrApp Ultimate Enterprise Support System  
**Phase:** 25 — Enterprise Tenant Security, Advanced Isolation & Cross-Company Governance  
**Module:** 123 — Secrets Management, Credential Rotation & Production Configuration Security  
**Catalog:** `src/main/resources/architecture/secrets-management-credential-rotation-catalog.json`  

---

## 1. Executive Summary & Purpose

Module 123 establishes an integrated enterprise secrets management, credential rotation, and production configuration security capability for the HirrApp platform. Building upon Module 121 (Tenant Isolation) and Module 122 (Identity & Access Security), Module 123 guarantees that sensitive credentials (database passwords, JWT signing keys, payment provider secrets, email service keys, and webhook signing tokens) are protected from disclosure, validated against production hardening standards, and rotated safely without downtime using dual-key overlap periods.

---

## 2. Invariant Traceability & Enforcement Matrix

| Invariant Code | Invariant Name | Architectural Specification | Enforcement Point |
|---|---|---|---|
| `INV-SEC-01` | Authoritative Centralized Configuration & Environment Separation | Production secrets, credentials, and API keys must never be committed to source control or hardcoded in application default profiles. Configurations are segregated by environment profiles using centralized vaults/environment variables. | `DotenvEnvironmentPostProcessor`, Git secret hooks, profile configuration separation |
| `INV-SEC-02` | Production Startup Configuration Validation | The application fails fast at startup if critical production configuration properties are missing, use weak defaults, or violate security thresholds (JWT secret < 256 bits, debug mode enabled in prod). | `SecretsManagementService.validateProductionConfiguration()`, `StartupConfigValidator` |
| `INV-SEC-03` | Zero Plaintext Secret Exposure | Secrets, credentials, private keys, and tokens must never appear in plaintext in logs, exception traces, HTTP response payloads, or frontend web client code. Administrative views display only safe masked previews. | `SensitiveDataRedactor`, `SecretsManagementService.maskSecretValue()`, DTO projection |
| `INV-SEC-04` | Safe Dual-Key Credential & Cryptographic Rotation | Credential and cryptographic key rotation supports zero-downtime dual-key overlap periods. The new key is activated for signing/writing while the outgoing key remains valid for verifying/reading until the overlap grace window expires. | `app_secret_versions` [ACTIVE, RETIRING, RETIRED, REVOKED], `SecretsManagementService.rotateCredential()` |
| `INV-SEC-05` | JWT Signing Key Rotation & Verification Overlap | When rotating JWT signing secrets, newly issued tokens are signed with the active key version while in-flight tokens signed with retiring keys are validated until expiry, preventing user session invalidation storms. | `JwtTokenProvider` multi-key verification, retirement grace windows |
| `INV-SEC-06` | Production Profile Hardening & Management Endpoint Protection | Management endpoints (Actuator, env, heapdump) are locked down, sensitive endpoints disabled in production, and administrative access restricted to privileged identities with multi-factor authentication. | `SecurityConfig`, `ProductionConfigAuditEntity`, `SupportSecurityEvaluator` |
| `INV-SEC-07` | CI/CD & Build-Time Secret Hygiene | Build pipelines and CI/CD artifacts enforce secret hygiene through placeholder-only configuration templates, automated secret scanning gates, and strict exclusion of local environment (.env) files. | `.gitignore` exclusions, sample environment templates, CI secret scanners |
| `INV-SEC-08` | Immutable Cryptographic Secret & Rotation Audit Ledger | All credential rotation events, configuration audits, retirement actions, and potential secret exposure detections are recorded in an append-only audit ledger secured with SHA-256 payload integrity hashing. | `app_secrets_security_audit_ledger` with SHA-256 integrity digest computation |

---

## 3. Secret Inventory & Dual-Key Overlap Policy

| Secret Key Identifier | Category | Overlap Grace Window | Rotation Interval | Invalidation Action | Test Coverage |
|---|---|---|---|---|---|
| `jwt.signing.secret` | `JWT_SIGNING_KEY` | 24 Hours (1440 min) | 30 Days | Dual-Key Overlap Verification | Scenario 01, 02, 05 |
| `datasource.postgres.password` | `DATABASE_CREDENTIAL` | 48 Hours (2880 min) | 90 Days | Dual-User Staged Migration | Scenario 03, 08 |
| `redis.cluster.password` | `REDIS_CREDENTIAL` | 24 Hours (1440 min) | 90 Days | Multi-Auth Redis Overlap | Scenario 03, 09 |
| `razorpay.api.secret` | `PAYMENT_GATEWAY_KEY` | 48 Hours (2880 min) | 60 Days | Dual Webhook Verification | Scenario 04, 10 |
| `webhook.support.secret` | `WEBHOOK_SIGNING_SECRET` | 72 Hours (4320 min) | 45 Days | Dual HMAC Verification | Scenario 04, 11 |
| `sendgrid.api.key` | `EMAIL_PROVIDER_KEY` | 12 Hours (720 min) | 60 Days | Immediate Switchover | Scenario 06, 12 |
| `encryption.envelope.master` | `ENCRYPTION_MASTER_KEY`| 168 Hours (7 Days) | 180 Days | Dual-Decrypt Active-Encrypt | Scenario 07, 13 |

---

## 4. Production Configuration Hardening Rules

| Rule Identifier | Parameter Checked | Compliance Threshold | Severity | Non-Compliance Action |
|---|---|---|---|---|
| `RULE-01` | `hyrrapp.jwt.secret` | Length >= 32 chars (256 bits), non-trivial | CRITICAL | Block startup / Raise Critical Alert |
| `RULE-02` | `management.endpoints.web.exposure.include` | `health,info,metrics` only (`env,heapdump,beans` excluded) | HIGH | Flag Insecure Management Endpoint |
| `RULE-03` | `logging.level.root` / `spring.jpa.show-sql` | `info` or higher, `show-sql=false` | HIGH | Suppress Verbose/Debug Logging |
| `RULE-04` | `spring.datasource.url` | Must include `sslmode=require` or `ssl=true` | HIGH | Enforce Encrypted Transport |
| `RULE-05` | `cors.allowed-origins` | No wildcard `*` when `allowCredentials=true` | CRITICAL | Block Insecure CORS Configuration |
| `RULE-06` | `springdoc.api-docs.enabled` | Authenticated or disabled on public prod | MEDIUM | Restrict Interactive Documentation |

---

## 5. Database Schema Specification (Migration V295_37)

1. `app_secrets_metadata`:
   - Primary catalog of managed platform secrets, rotation cadence, active version pointer, and rotation due dates.
2. `app_secret_versions`:
   - Version history tracking masked values, status (`ACTIVE`, `RETIRING`, `RETIRED`, `REVOKED`), activation timestamps, and retirement grace expiration dates.
3. `app_credential_rotation_jobs`:
   - Lifecycle records for rotation executions tracking from/to version numbers, actor username, verification outcome, and overlap windows.
4. `app_production_config_audits`:
   - Detailed startup and on-demand configuration compliance evaluations with severity levels and remediation guidance.
5. `app_secrets_security_audit_ledger`:
   - Append-only cryptographic ledger tracking rotation jobs, configuration validations, and secret access with SHA-256 integrity verification.

---

## 6. Access Control & Auditor Zero-Mutation Guard

- **View Secrets & Configuration Dashboard**:
  - Permitted: `ROLE_SUPER_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPPORT_ADMIN`, `ROLE_SUPPORT_MANAGER`, `ROLE_SUPPORT_AUDITOR`, `ROLE_SUPPORT_QUALITY_AUDITOR`, `ROLE_SRE`, `ROLE_PLATFORM_ENGINEER`, `ROLE_DEVOPS_ENGINEER`, `ROLE_SECURITY_ENGINEER`.
- **Manage Secrets & Configuration Settings**:
  - Permitted: `ROLE_SUPER_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPPORT_ADMIN`, `ROLE_SRE`, `ROLE_PLATFORM_ENGINEER`, `ROLE_SECURITY_ENGINEER`.
  - Blocked: `ROLE_SUPPORT_AUDITOR` (**INV-SEC-08 / Auditor Zero-Mutation Guard**).
- **Trigger Credential Rotation**:
  - Permitted: `ROLE_SUPER_ADMIN`, `ROLE_ADMIN`, `ROLE_SUPPORT_ADMIN`, `ROLE_SRE`, `ROLE_SECURITY_ENGINEER`.
  - Blocked: `ROLE_SUPPORT_AUDITOR` (**Auditor Zero-Mutation Guard**).

