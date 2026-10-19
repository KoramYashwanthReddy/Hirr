# Module 44: Data Classification & Sensitive-Field Redaction

## Specification and Operations Manual

### 1. Data Classification Model
HirrApp classifies all persistent and transient data into 7 formal categories:

| Classification | Description | Handling Requirements | Examples |
|---|---|---|---|
| `PUBLIC` | Freely disclosable public information | No encryption or redaction needed | Public plan tiers, marketing content, standard currency codes |
| `INTERNAL` | Non-public organizational information | Authenticated access only, no client leakage | Internal identifiers, quota limits, tenant names |
| `CONFIDENTIAL` | Business-sensitive operational data | Role-based authorization, rate limited | Invoices, itemized charges, discount percentages |
| `SENSITIVE_PERSONAL` | Personally Identifiable Information (PII) | Masked in diagnostics, export controls | Billing contact emails, phone numbers, tax IDs |
| `AUTHENTICATION_CREDENTIAL` | System and user auth secrets | One-way hashed or envelope encrypted, never logged | Passwords, session tokens, JWTs, OAuth refresh tokens |
| `CRYPTOGRAPHIC_SECRET` | Cryptographic keys & signing secrets | Minimum 256-bit entropy, zero GET leakage, AES-GCM at rest | Webhook secrets, HMAC keys, JWT signing keys |
| `FINANCIALLY_SENSITIVE` | Cardholder & payment gateway payload data | PCI-DSS compliant, tokenized, never logged | CVV/CVC, PANs, cardholder names, auth secrets |

---

### 2. Sensitive Field Registry (`SensitiveFieldRegistry`)
The sensitive field registry centralizes property normalization and matching:
- **Normalized Keys**: `password`, `secret`, `key`, `token`, `credential`, `cvv`, `pan`, `card_number`, `signature`, `auth`, `authorization`, `cookie`, `set-cookie`, `access_token`, `refresh_token`, `api_key`, `webhook_secret`.
- **Sensitive Headers**: `Authorization`, `Proxy-Authorization`, `Cookie`, `Set-Cookie`, `X-Webhook-Secret`, `X-Razorpay-Signature`.
- **Partial Masking**: Operational identifiers (e.g. `rzp_live_secret998877`) retain their last 4 characters (`••••••••8877`) for traceability without secret disclosure.

---

### 3. Redaction Engine Implementation (`SensitiveDataRedactor`)
- **Unstructured Text**: Scans text via regular expressions for key-value assignments (`secret=xyz`, `apiKey: "abc"`), bearer tokens (`Bearer eyJ...`), and database connection strings (`postgresql://user:pass@host:5432/db`).
- **Connection Strings**: Safely removes embedded database/Redis passwords, transforming `postgresql://admin:SecretPass123!@db.internal:5432/prod` into `postgresql://admin:[REDACTED]@db.internal:5432/prod`.
- **JSON Trees**: Traverses Jackson `JsonNode` hierarchies recursively across nested objects and arrays. In case of malformed JSON strings, falls back to regex-based text redaction to prevent raw unredacted leakage.
- **Maps & DTO Collections**: Recursively sanitizes key-value maps prior to serialization.
- **Exception Messages**: Wraps diagnostic messages, stripping internal database connection strings, bearer tokens, and credentials before reaching clients or log files.
