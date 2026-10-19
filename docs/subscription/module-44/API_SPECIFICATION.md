# Module 44: Super Admin Secrets & Data Protection API Specification

## Base URL: `/api/super-admin/billing/secrets`

All endpoints require `ROLE_SUPER_ADMIN` authorization. Plaintext secrets are strictly prohibited from appearing in any response payload.

---

### 1. `GET /api/super-admin/billing/secrets/inventory`
Retrieves sanitized inventory of all platform secrets and security-critical configuration properties.

#### Response `200 OK`
```json
{
  "success": true,
  "data": [
    {
      "key": "razorpay_key_secret",
      "category": "PAYMENT_PROVIDER_CREDENTIAL",
      "classification": "CRYPTOGRAPHIC_SECRET",
      "required": true,
      "configured": true,
      "validationStatus": "VALID",
      "maskedHint": "••••••••8877",
      "isEncrypted": true,
      "keyVersion": "v1",
      "lastRotatedAt": "2026-10-18T16:20:00Z",
      "validationMessage": null
    }
  ]
}
```

---

### 2. `POST /api/super-admin/billing/secrets/validate`
Executes an on-demand validation sweep across all secret categories, verifying entropy, formatting, and weak defaults.

#### Response `200 OK`
```json
{
  "success": true,
  "data": {
    "totalSecrets": 12,
    "validSecrets": 12,
    "invalidSecrets": 0,
    "missingSecrets": 0,
    "evaluatedAt": "2026-10-18T16:25:00Z",
    "healthy": true,
    "issues": []
  }
}
```

---

### 3. `POST /api/super-admin/billing/secrets/rotate`
Rotates a configuration secret under controlled conditions, applying AES-256-GCM envelope encryption and audit recording.

#### Request Body
```json
{
  "secretKey": "razorpay_key_secret",
  "newSecretValue": "rzp_live_newSecretValue998877",
  "reason": "Quarterly credential rotation policy compliance"
}
```

#### Response `200 OK`
```json
{
  "success": true,
  "data": {
    "secretKey": "razorpay_key_secret",
    "status": "SUCCESS",
    "previousKeyVersion": "v1",
    "newKeyVersion": "v2",
    "maskedHint": "••••••••8877",
    "rotatedAt": "2026-10-18T16:25:30Z",
    "rotatedBy": "admin@hyrrapp.com",
    "message": "Secret rotated successfully and re-encrypted with AES-256-GCM."
  }
}
```

---

### 4. `POST /api/super-admin/billing/secrets/redact-preview`
Test endpoint for validating real-time redaction behavior against arbitrary sample text or JSON.

#### Request Body
```json
{
  "rawInput": "Exception: connection failed to postgresql://user:Secret123@db.prod:5432/hyrr with apiKey='rzp_live_test123'"
}
```

#### Response `200 OK`
```json
{
  "success": true,
  "data": {
    "redactedOutput": "Exception: connection failed to postgresql://user:[REDACTED]@db.prod:5432/hyrr with apiKey='[REDACTED]'"
  }
}
```

---

### 5. `GET /api/super-admin/billing/secrets/rotation-history`
Returns historical secret rotation events.
