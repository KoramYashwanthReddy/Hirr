# Module 44: Secrets Management, Data Protection & Sensitive-Field Redaction Engine

## Architecture Specification

### 1. Executive Summary
The Secrets Management, Data Protection & Sensitive-Field Redaction Engine provides a defense-in-depth, zero-trust security architecture for HirrApp. It guarantees cryptographic confidentiality, runtime redaction, fail-closed configuration validation, and tamper-evident rotation throughout the lifecycle of credentials, tokens, payment configurations, and sensitive business entities.

### 2. High-Level System Architecture

```mermaid
graph TD
    subgraph Ingestion & Configuration
        ENV[OS Environment / Secret Store] --> SVS[SecretValidationService]
        SVS -->|Validate Key Entropy & Defaults| CFG[Validated Configuration Cache]
        CFG --> SROT[SecretRotationService]
    end

    subgraph Data Protection & Encryption at Rest
        SROT -->|Encrypt with AES-256-GCM| DPES[DataProtectionEncryptionService]
        DPES -->|ENC:v1 Envelope + AAD| DB[(PostgreSQL billing_settings)]
        DB -->|Transparent Decryption| SVC[Payment & Webhook Services]
    end

    subgraph Runtime Redaction & Safe Logging
        HTTP[Incoming HTTP Traffic] --> SHLF[SafeHttpLoggingFilter]
        SHLF --> APP[Spring Security & Controllers]
        APP -->|Logs, Audits, Outbox, Exceptions| SDR[SensitiveDataRedactor]
        SDR --> SINK[Log Sinks & Audits [REDACTED]]
    end

    subgraph Super Admin Governance
        ADMIN[Super Admin Console] --> SAC[SuperAdminSecretsController]
        SAC -->|Zero Plaintext Disclosure| UI[Secrets Vault Modal UI]
    end
```

### 3. Core Principles
1. **Zero Secret Disclosure (SEC-44-01)**: Plaintext secrets are never returned over HTTP GET APIs, never prepopulated in browser forms, and never written to browser storage (`localStorage` / `sessionStorage`).
2. **Fail-Closed Validation (SEC-44-02)**: The application rejects known weak defaults (`secret`, `password`, `jwt_secret`, `123456`) and blocks operation if cryptographic signing keys fail 256-bit entropy requirements.
3. **Authenticated Encryption at Rest (SEC-44-03)**: Application-level credentials in `billing_settings` are stored as versioned authenticated envelopes (`ENC:v1:{ivBase64}:{ctBase64}`) using AES-256-GCM with Associated Authenticated Data (AAD) bound to the setting key.
4. **Transparent Backward Compatibility (SEC-44-04)**: Plaintext legacy database settings are decrypted transparently without service disruption, enabling progressive migration.
5. **Pre-Serialization Redaction (SEC-44-05)**: Redaction occurs before logging, audit trail generation, or exception propagation, sanitizing unstructured text, nested JSON trees, maps, HTTP headers, query params, and connection strings.
6. **Controlled Audited Rotation (SEC-44-06)**: Secret rotation records historical cryptographic version changes, invalidates provider runtime caches, and publishes high-severity security audit events.

### 4. Integration with Related Modules
- **Module 13 (Cryptographic Payment Verification)**: Razorpay key secrets and verification logic consume decrypted credentials transparently.
- **Module 14 (Durable Webhook Ingestion)**: Webhook signature verification decodes webhook secrets on-the-fly without exposing keys in logs.
- **Module 21 (Provider-Backed Refunds)**: Refund orchestration dispatches API requests using secure decrypted keys.
- **Module 38 (Transactional Outbox)**: Outbox payloads are sanitized by `SensitiveDataRedactor` prior to persistence.
- **Module 43 (Billing Audit Trail)**: Rotation actions and security events are logged with tamper-evident SHA-256 hash chaining.
