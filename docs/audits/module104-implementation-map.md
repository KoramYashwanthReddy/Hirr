# Module 104 — Implementation Map & Architecture Specification
## Phase 21 — Security, Privacy & Compliance
### Secrets Management, Encryption, API Protection & Service Identity Security

---

## 1. Executive Summary & Audit Baseline

This document specifies the architectural model, cryptographic controls, database schemas, and API contracts for **Module 104: Secrets Management, Encryption, API Protection & Service Identity Security** in HirrApp.

### 1.1 Repository Security Audit Findings
1. **Application Configuration**:
   - Production (`application-prod.yaml`) correctly relies on environment variables (`${JWT_SECRET}`, `${SPRING_DATASOURCE_PASSWORD}`, etc.) without hardcoded production passwords.
   - Development configuration (`application-dev.yaml`) provides safe development defaults clearly named `dev-jwt-secret-for-local-testing-only...` to prevent confusion with production values.
   - Missing mandatory production secrets must fail closed on production startup.
2. **Cryptographic Usage**:
   - Password hashing uses standard `BCryptPasswordEncoder`.
   - JWT validation currently verifies HMAC signatures using a single static key without key identifier (`kid`) rotation capabilities or multi-key verification.
   - There was **no centralized application-level encryption service** (e.g., AES-256-GCM) for protecting high-risk application payloads, webhook secrets, or sensitive support notes at the entity level.
3. **Service & Workload Identity**:
   - Machine-to-machine integrations previously used either shared static pre-shared keys or ad-hoc tokens.
   - Module 104 introduces a formal `SupportServiceIdentity` subsystem storing SHA-256 hashes of cryptographically random API keys (`hyrr_svc_live_...`), enforcing scoped permissions, rate limits, and constant-time comparisons.
4. **Webhook Security**:
   - External webhooks require authenticated signature verification (`HmacSHA256`) with constant-time equality checks and 300-second replay window validation.
5. **Upstream Integration**:
   - Security events are forwarded to Module 103's `SupportAuditPlatformService` (tamper-evident SHA-256 hash chaining), recording audit events (`SECRET_AUDITED`, `KEY_ROTATION_INITIATED`, `SERVICE_IDENTITY_CREATED`, etc.) without logging secret material.

---

## 2. Cryptographic Architecture Specifications

### 2.1 AES-256-GCM Application Encryption
- **Algorithm**: `AES/GCM/NoPadding`
- **Key Length**: 256 bits (32 bytes)
- **Nonce (IV)**: 12 bytes (96 bits) generated fresh per encryption using `java.security.SecureRandom`. Nonce reuse is mathematically prevented.
- **Authentication Tag**: 128 bits appended to ciphertext.
- **Envelope Serialization Format**:
  `v1:{keyId}:{iv_base64}:{ciphertext_and_tag_base64}`
- **Additional Authenticated Data (AAD)**:
  `{resourceType}:{resourceId}:{fieldIdentifier}` (e.g. `SUPPORT_TICKET:TCK-9921:sensitive_payload`)
  Decryption reconstructs the expected AAD and passes it to `Cipher.updateAAD()`. If an attacker relocates the ciphertext to another ticket or field, GCM authentication fails closed.

### 2.2 JWT Multi-Key Rotation
- **Token Header**: Includes optional `kid` parameter pointing to the active signing key identifier.
- **Key Registry**: Maintains the active signing key (`status = ACTIVE`) and historical retained verification keys (`status = RETAINED`).
- **Algorithm Allowlist**: Explicitly allows `HS256`, `HS384`, `HS512`. Strictly rejects `none`, asymmetric substitution, or unknown algorithms.
- **Legacy Token Backward Compatibility**: Tokens lacking a `kid` header are verified against the primary key, ensuring existing active sessions are not invalidated during rotation.

### 2.3 Service Identity Credential Generation & Verification
- **Credential Format**: `hyrr_svc_live_<32-byte-base64url>`
- **Storage**: The plain credential is shown **only once** to the operator upon creation or rotation. The database stores only the SHA-256 hex digest (`api_key_hash`) and an 8-character prefix for identification (`api_key_prefix`).
- **Authentication**: Constant-time comparison using `java.security.MessageDigest.isEqual` to neutralize timing side-channel attacks.

---

## 3. Database Schema Migration (`V295_18`)

```sql
-- 1. Service Identities (Machine-to-Machine Credentials)
CREATE TABLE support_security_service_identities (
    id BIGSERIAL PRIMARY KEY,
    service_code VARCHAR(64) UNIQUE NOT NULL,
    service_name VARCHAR(128) NOT NULL,
    company_id BIGINT,
    api_key_prefix VARCHAR(16) NOT NULL,
    api_key_hash VARCHAR(128) NOT NULL,
    allowed_scopes VARCHAR(512) NOT NULL,
    rate_limit_rpm INT NOT NULL DEFAULT 120,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    last_authenticated_at TIMESTAMPTZ,
    expires_at TIMESTAMPTZ,
    revoked_at TIMESTAMPTZ,
    revocation_reason VARCHAR(256)
);

-- 2. Encryption Keys Metadata (NO raw keys stored in DB)
CREATE TABLE support_security_encryption_keys (
    id BIGSERIAL PRIMARY KEY,
    key_identifier VARCHAR(64) UNIQUE NOT NULL,
    algorithm VARCHAR(32) NOT NULL DEFAULT 'AES/GCM/NoPadding',
    key_length_bits INT NOT NULL DEFAULT 256,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    key_checksum VARCHAR(64) NOT NULL,
    purpose VARCHAR(64) NOT NULL,
    activated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    retained_until TIMESTAMPTZ,
    retired_at TIMESTAMPTZ,
    created_by VARCHAR(128) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- 3. Key Rotation History
CREATE TABLE support_security_key_rotation_history (
    id BIGSERIAL PRIMARY KEY,
    rotation_id VARCHAR(64) UNIQUE NOT NULL,
    key_category VARCHAR(64) NOT NULL,
    previous_key_identifier VARCHAR(64),
    new_key_identifier VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    records_migrated INT NOT NULL DEFAULT 0,
    records_failed INT NOT NULL DEFAULT 0,
    initiated_by VARCHAR(128) NOT NULL,
    initiated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    completed_at TIMESTAMPTZ,
    error_message TEXT
);

-- 4. Webhook Security Endpoints
CREATE TABLE support_security_webhook_endpoints (
    id BIGSERIAL PRIMARY KEY,
    endpoint_id VARCHAR(64) UNIQUE NOT NULL,
    company_id BIGINT,
    endpoint_name VARCHAR(128) NOT NULL,
    target_url VARCHAR(512) NOT NULL,
    secret_key_identifier VARCHAR(64) NOT NULL,
    encrypted_secret_payload TEXT NOT NULL,
    signature_algorithm VARCHAR(32) NOT NULL DEFAULT 'HmacSHA256',
    signature_header VARCHAR(64) NOT NULL DEFAULT 'X-Hyrr-Signature-256',
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    consecutive_failures INT NOT NULL DEFAULT 0,
    last_delivery_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP
);
```

---

## 4. API Endpoints Contract (`/api/v1/support/security-protection`)

| Method | Endpoint | Description | Role Required |
| :--- | :--- | :--- | :--- |
| `GET` | `/catalog` | Returns Module 104 architecture catalog | Authenticated |
| `GET` | `/secrets/health` | System secrets configuration health check | Support Admin, Auditor (Read-Only) |
| `GET` | `/encryption/keys` | List encryption key metadata (non-sensitive) | Support Admin, Auditor (Read-Only) |
| `POST` | `/encryption/keys/rotate` | Trigger key rotation workflow | Support Admin (Auditor Blocked) |
| `GET` | `/encryption/keys/rotation/{id}` | Status of key rotation execution | Support Admin, Auditor (Read-Only) |
| `POST` | `/encryption/encrypt` | Encrypt payload with AES-256-GCM & AAD | Support Admin, Service |
| `POST` | `/encryption/decrypt` | Decrypt payload with AAD verification | Support Admin, Service |
| `GET` | `/service-identities` | List registered service identities | Support Admin, Auditor (Read-Only) |
| `POST` | `/service-identities` | Register new service identity (one-time raw key) | Support Admin (Auditor Blocked) |
| `POST` | `/service-identities/{code}/rotate` | Rotate service key (one-time raw key) | Support Admin (Auditor Blocked) |
| `POST` | `/service-identities/{code}/revoke` | Revoke service identity | Support Admin (Auditor Blocked) |
| `POST` | `/webhooks/verify` | Test/verify HMAC webhook signature | Support Admin, Service |
| `GET` | `/jwt/key-status` | View JWT key rotation status & active kid | Support Admin, Auditor (Read-Only) |

---

## 5. Security & Invariant Verification Matrix

| Invariant | Protection Mechanism | Verification Test |
| :--- | :--- | :--- |
| **INV-SEC-01** | Zero plaintext secrets in code or logs | Code scan + safe logging filter |
| **INV-SEC-02** | AES-256-GCM with fresh 12-byte nonce | Unit test inspecting IV randomness & tag validation |
| **INV-SEC-03** | AAD context binding on ciphertext | Negative test checking decryption failure upon AAD mismatch |
| **INV-SEC-04** | Constant-time HMAC comparison | `MessageDigest.isEqual` verified in webhook & API key auth |
| **INV-SEC-05** | Auditor zero-mutation guard | Negative test: `ROLE_SUPPORT_AUDITOR` gets 403 on rotation/creation |
| **INV-SEC-06** | Zero secrets returned in UI/API | Schema check + API response assertions |
| **INV-SEC-07** | Replay window check on webhooks | Negative test verifying rejection of expired timestamps (>300s) |
| **INV-SEC-08** | Multi-key decryption & fail-closed | Unit test verifying invalid tag and unknown kid rejection |

---

## 6. Residual Risk Assessment
- **Master Key Ingestion**: In cloud environments, the encryption master key (`SUPPORT_ENCRYPTION_MASTER_KEY`) should be loaded from AWS Secrets Manager, GCP Secret Manager, or HashiCorp Vault. In containerized environments, injecting via secure environment variables fulfills compliance.
- **Legacy Tokens**: Tokens issued prior to Module 104 without a `kid` header remain valid until standard expiration (24h) via the default key fallback path.

