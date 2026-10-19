# Module 44: Encryption at Rest & Secret Rotation

## Cryptographic Design and Operational Runbook

### 1. Authenticated Encryption at Rest (`DataProtectionEncryptionService`)
- **Algorithm**: `AES/GCM/NoPadding` (AES-256-GCM).
- **Key Derivation**: 256-bit cryptographic keys sourced from `security.data-protection.encryption-key` or hashed fallback for local development.
- **Nonce/IV**: 12-byte cryptographically secure random initialization vector (`SecureRandom`) generated per encryption operation to prevent IV reuse.
- **Envelope Format**:
  ```text
  ENC:v1:{Base64(12-byte IV)}:{Base64(Ciphertext + 128-bit GCM Auth Tag)}
  ```
- **Associated Authenticated Data (AAD)**: The setting key (e.g. `razorpay_key_secret`) is passed as AAD into `cipher.updateAAD()`. This cryptographically binds the ciphertext to its specific configuration attribute, preventing ciphertext relocation attacks across different fields.
- **Backward Compatibility**: Plaintext legacy values without the `ENC:v1:` prefix are decrypted as-is with fallback handling, allowing smooth in-place migration without database locks or downtime.

---

### 2. Controlled Secret Rotation (`SecretRotationService`)
Administrative secret rotation allows Super Admins to rotate credentials without exposing raw values or disrupting operations:
1. **Authorization**: Caller must possess platform Super Admin privileges (`ROLE_SUPER_ADMIN`).
2. **Validation**: The new secret value cannot be empty, masked dots (`••••`), or a weak default (`password`, `secret`, `123456`).
3. **Envelope Encryption**: The new secret is encrypted into a new `ENC:v1:` envelope with fresh IV and incremented `keyVersion`.
4. **Transactional Persistence**:
   - Updates `billing_settings` record with encrypted value, `is_encrypted = true`, and updated timestamp.
   - Inserts audit record into `secret_rotation_history` recording previous version, new version, rotation status (`SUCCESS`), reason, and rotating admin.
5. **Provider Cache Eviction**: Dynamic cached credentials (e.g. Razorpay key secret) are refreshed.
6. **Audit Event**: Dispatches high-severity security event to `BillingAuditTrailService` (`SECRET_ROTATED`), logging only partially masked hints (`••••••••8877`).
